package ph.dfaslots.app.data.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.DfaEndpoints
import ph.dfaslots.app.data.DfaParsing
import ph.dfaslots.app.data.Timeslot
import java.io.IOException
import java.time.LocalDate

/**
 * Talks to passport.gov.ph directly with OkHttp using browser-like headers.
 * Bootstraps the anti-forgery token and cookies from the appointment page first.
 * Cloudflare typically blocks this path from non-browser clients; the coordinator
 * then fails over to the in-app WebView engine.
 */
class DirectEngine(private val client: OkHttpClient) : DfaEngine {
    override val name = "Direct"

    private var token: String? = null
    private var cookieHeader: String? = null
    private val bootstrapMutex = Mutex()

    private fun reset() {
        token = null
        cookieHeader = null
    }

    private suspend fun bootstrap(): Boolean = withContext(Dispatchers.IO) {
        bootstrapMutex.withLock {
            if (token != null && cookieHeader != null) return@withLock true
            try {
                val req = Request.Builder()
                    .url(DfaEndpoints.APPOINTMENT_PAGE)
                    .header("User-Agent", DfaEndpoints.USER_AGENT)
                    .header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
                    )
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Upgrade-Insecure-Requests", "1")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withLock false
                    val body = resp.body?.string() ?: ""
                    if (DfaParsing.looksLikeCloudflare(body)) return@withLock false

                    val pairs = ArrayList<String>()
                    for (h in resp.headers("set-cookie")) {
                        val nv = h.substringBefore(';')
                        if (nv.contains('=')) pairs.add(nv)
                    }
                    if (pairs.isNotEmpty()) cookieHeader = pairs.joinToString("; ")
                    val t = Jsoup.parse(body)
                        .selectFirst("input[name=__RequestVerificationToken]")
                        ?.attr("value")
                    if (!t.isNullOrEmpty()) token = t
                    token != null
                }
            } catch (e: IOException) {
                false
            }
        }
    }

    private suspend fun <T> postForm(
        url: String,
        params: Map<String, String>,
        parse: (String) -> EngineResult<T>
    ): EngineResult<T> = withContext(Dispatchers.IO) {
        if (!bootstrap()) return@withContext EngineResult.Blocked("Blocked by Cloudflare")
        try {
            val form = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
            }.build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DfaEndpoints.USER_AGENT)
                .header("Referer", DfaEndpoints.APPOINTMENT_PAGE)
                .header("Origin", DfaEndpoints.BASE)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .apply {
                    token?.let { header("__RequestVerificationToken", it) }
                    cookieHeader?.let { header("Cookie", it) }
                }
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.code == 403 || resp.code == 503 || DfaParsing.looksLikeCloudflare(body)) {
                    reset()
                    return@withContext EngineResult.Blocked("Blocked by Cloudflare")
                }
                if (!resp.isSuccessful) {
                    return@withContext EngineResult.HttpError(resp.code, resp.message)
                }
                parse(body)
            }
        } catch (e: IOException) {
            EngineResult.NetworkError(e)
        }
    }

    override suspend fun availableDates(
        siteId: String,
        slots: Int,
        from: LocalDate,
        to: LocalDate
    ): EngineResult<List<DateAvailability>> = postForm(
        DfaEndpoints.BASE + DfaEndpoints.DATES_PATH,
        mapOf(
            "fromDate" to from.toString(),
            "toDate" to to.toString(),
            "siteId" to siteId,
            "requestedSlots" to slots.toString()
        )
    ) { body ->
        when (val dates = DfaParsing.parseDatesJson(body)) {
            null -> EngineResult.HttpError(0, "Unexpected response from DFA")
            else -> EngineResult.Success(dates)
        }
    }

    override suspend fun timeslots(
        siteId: String,
        date: LocalDate,
        slots: Int
    ): EngineResult<List<Timeslot>> = postForm(
        DfaEndpoints.BASE + DfaEndpoints.TIMESLOT_PATH,
        mapOf(
            "preferredDate" to date.toString(),
            "siteId" to siteId,
            "requiredSlots" to slots.toString()
        )
    ) { body ->
        when (val parsed = DfaParsing.parseTimeslotHtml(body)) {
            null -> EngineResult.HttpError(0, "Unexpected response from DFA")
            else -> EngineResult.Success(parsed)
        }
    }
}
