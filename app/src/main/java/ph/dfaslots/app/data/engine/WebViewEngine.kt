package ph.dfaslots.app.data.engine

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.DfaEndpoints
import ph.dfaslots.app.data.DfaParsing
import ph.dfaslots.app.data.Timeslot
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/** Lifecycle of the hidden passport.gov.ph page inside the WebView engine. */
sealed class WebState {
    data object Idle : WebState()
    data object Loading : WebState()
    data object Ready : WebState()
    data class Challenge(val url: String) : WebState()
    data class Failed(val message: String) : WebState()
}

/**
 * Loads the real passport.gov.ph page inside an (initially hidden) WebView.
 * Once Cloudflare lets the real browser through, all slot queries are executed
 * as same-origin `fetch()` calls *inside that page* - so they carry the same
 * cookies, TLS fingerprint and anti-forgery token as the site's own AJAX calls.
 *
 * If an interactive Cloudflare challenge appears, [state] flips to
 * [WebState.Challenge] and the UI can show this same WebView (see UnlockWebViewScreen)
 * so the user can pass the check once; cookies persist for later checks.
 */
class WebViewEngine(private val context: Context) : DfaEngine {

    override val name = "In-app browser"

    private val _state = MutableStateFlow<WebState>(WebState.Idle)
    val state: StateFlow<WebState> = _state.asStateFlow()

    private var webView: WebView? = null
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JsResult>>()
    private val idCounter = AtomicInteger(1)
    private val loadMutex = Mutex()
    private var lastReadyAt = 0L

    /** The WebView can be borrowed to display the unlock screen. */
    val sharedWebView: WebView? get() = webView

    data class JsResult(val status: Int, val body: String)

    class EngineUnavailableException(val reason: String) : Exception(reason)

    inner class Bridge {
        @JavascriptInterface
        fun onResult(requestId: String, status: Int, body: String) {
            pending.remove(requestId)?.complete(JsResult(status, body))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val wv = WebView(context)
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.loadsImagesAutomatically = true
        wv.settings.mediaPlaybackRequiresUserGesture = false
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.addJavascriptInterface(Bridge(), "DfaSlotsBridge")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = false
        }
        return wv
    }

    private suspend fun obtainWebView(): WebView = withContext(Dispatchers.Main.immediate) {
        webView ?: createWebView().also { webView = it }
    }

    private suspend fun evalRaw(script: String): String? =
        withContext(Dispatchers.Main.immediate) {
            val wv = webView ?: return@withContext null
            suspendCancellableCoroutine { cont ->
                wv.evaluateJavascript(script) { value -> cont.resume(value) }
            }
        }

    /** Reads document.title - used to detect the Cloudflare interstitial. */
    suspend fun pollTitle(): String {
        val raw = evalRaw("document.title || '';") ?: return ""
        return raw.trim('"')
    }

    fun markReady() {
        lastReadyAt = System.currentTimeMillis()
        _state.value = WebState.Ready
    }

    fun markLoading() {
        _state.value = WebState.Loading
    }

    /**
     * Ensures the appointment page is loaded and Cloudflare-free.
     * Throws [EngineUnavailableException] when the page can't be made ready;
     * check [state] afterwards to distinguish NeedsUnlock from a hard failure.
     */
    private suspend fun ensureReady(): WebView {
        val wv = obtainWebView()
        loadMutex.withLock {
            if (_state.value is WebState.Ready &&
                System.currentTimeMillis() - lastReadyAt < PAGE_TTL_MS
            ) {
                return wv
            }
            _state.value = WebState.Loading
            withContext(Dispatchers.Main.immediate) {
                wv.loadUrl(DfaEndpoints.APPOINTMENT_PAGE)
            }
            var sawChallenge = false
            val deadline = System.currentTimeMillis() + LOAD_TIMEOUT_MS
            while (System.currentTimeMillis() < deadline) {
                delay(400)
                val title = pollTitle()
                if (title.isEmpty()) continue
                if (title.contains("just a moment", true) ||
                    title.contains("attention", true) ||
                    title.contains("verify you are human", true)
                ) {
                    sawChallenge = true
                    _state.value = WebState.Challenge(DfaEndpoints.APPOINTMENT_PAGE)
                    continue
                }
                if (title.isNotBlank()) {
                    markReady()
                    return wv
                }
            }
            if (sawChallenge) {
                _state.value = WebState.Challenge(DfaEndpoints.APPOINTMENT_PAGE)
            } else {
                _state.value = WebState.Failed("Timed out loading passport.gov.ph")
            }
            throw EngineUnavailableException(_state.value.toString())
        }
    }

    private fun buildFetchScript(
        requestId: String,
        path: String,
        params: Map<String, String>
    ): String {
        val entries = params.entries.joinToString("\n") {
            "params.append(${JSONObject.quote(it.key)}, ${JSONObject.quote(it.value)});"
        }
        return """
            (function(){
              try {
                var params = new URLSearchParams();
                $entries
                var tok = '';
                try {
                  var inp = document.querySelector('input[name="__RequestVerificationToken"]');
                  if (inp && inp.value) tok = inp.value;
                  if (!tok) {
                    var m = document.cookie.match(/__RequestVerificationToken=([^;]+)/);
                    if (m) tok = decodeURIComponent(m[1]);
                  }
                } catch (e) {}
                var h = {
                  'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
                  'X-Requested-With': 'XMLHttpRequest'
                };
                if (tok) { h['__RequestVerificationToken'] = tok; h['RequestVerificationToken'] = tok; }
                fetch(${JSONObject.quote(path)}, {
                  method: 'POST',
                  credentials: 'same-origin',
                  headers: h,
                  body: params.toString()
                }).then(function(r){
                  return r.text().then(function(t){ return [r.status, t]; });
                }).then(function(a){
                  DfaSlotsBridge.onResult(${JSONObject.quote(requestId)}, a[0], a[1]);
                }).catch(function(e){
                  DfaSlotsBridge.onResult(${JSONObject.quote(requestId)}, 0, String(e));
                });
              } catch (e) {
                DfaSlotsBridge.onResult(${JSONObject.quote(requestId)}, -1, String(e));
              }
            })();
        """.trimIndent()
    }

    private suspend fun <T> runViaPage(
        path: String,
        params: Map<String, String>,
        handle: (String, Int) -> EngineResult<T>
    ): EngineResult<T> {
        return try {
            val wv = ensureReady()
            val id = "req${idCounter.getAndIncrement()}"
            val deferred = CompletableDeferred<JsResult>()
            pending[id] = deferred
            val script = buildFetchScript(id, path, params)
            withContext(Dispatchers.Main.immediate) {
                wv.evaluateJavascript(script, null)
            }
            val res = withTimeoutOrNull(FETCH_TIMEOUT_MS) { deferred.await() }
            pending.remove(id)
            res ?: return EngineResult.NetworkError(TimeoutException("DFA fetch timed out"))
            if (res.status <= 0) {
                EngineResult.NetworkError(RuntimeException(res.body.take(200)))
            } else {
                handle(res.body, res.status)
            }
        } catch (e: EngineUnavailableException) {
            when (val st = _state.value) {
                is WebState.Challenge -> EngineResult.NeedsUnlock("Cloudflare verification required")
                is WebState.Failed -> EngineResult.Blocked(st.message)
                else -> EngineResult.Blocked(st.toString())
            }
        } catch (e: Exception) {
            EngineResult.NetworkError(e)
        }
    }

    override suspend fun availableDates(
        siteId: String,
        slots: Int,
        from: LocalDate,
        to: LocalDate
    ): EngineResult<List<DateAvailability>> = runViaPage(
        DfaEndpoints.DATES_PATH,
        mapOf(
            "fromDate" to from.toString(),
            "toDate" to to.toString(),
            "siteId" to siteId,
            "requestedSlots" to slots.toString()
        )
    ) { body, status ->
        if (status == 403 && DfaParsing.looksLikeCloudflare(body)) {
            EngineResult.Blocked("Blocked by Cloudflare")
        } else {
            when (val dates = DfaParsing.parseDatesJson(body)) {
                null -> EngineResult.HttpError(status, "Unexpected response from DFA")
                else -> EngineResult.Success(dates)
            }
        }
    }

    override suspend fun timeslots(
        siteId: String,
        date: LocalDate,
        slots: Int
    ): EngineResult<List<Timeslot>> = runViaPage(
        DfaEndpoints.TIMESLOT_PATH,
        mapOf(
            "preferredDate" to date.toString(),
            "siteId" to siteId,
            "requiredSlots" to slots.toString()
        )
    ) { body, status ->
        if (status == 403 && DfaParsing.looksLikeCloudflare(body)) {
            EngineResult.Blocked("Blocked by Cloudflare")
        } else {
            when (val parsed = DfaParsing.parseTimeslotHtml(body)) {
                null -> EngineResult.HttpError(status, "Unexpected response from DFA")
                else -> EngineResult.Success(parsed)
            }
        }
    }

    /**
     * Walks the appointment wizard (accept T&C -> Start Individual) and reads
     * the site <select> options: (optionText, optionValue) pairs.
     * Used to learn site IDs of newly opened DFA offices.
     */
    suspend fun extractSiteOptions(): EngineResult<List<Pair<String, String>>> {
        return try {
            val wv = ensureReady()
            // Accept terms
            withContext(Dispatchers.Main.immediate) {
                wv.evaluateJavascript(
                    """
                    (function(){
                      var cb = document.querySelector('input[type="checkbox"]');
                      if (cb && !cb.checked) cb.click();
                    })();
                    """.trimIndent(), null
                )
            }
            delay(300)
            // Start individual appointment
            withContext(Dispatchers.Main.immediate) {
                wv.evaluateJavascript(
                    """
                    (function(){
                      var b = document.querySelector('button[value="Individual"]') ||
                             document.querySelector('button[value="individual"]');
                      if (!b) {
                        var btns = Array.prototype.slice.call(document.querySelectorAll('button, a'));
                        b = btns.filter(function(x){
                          return (x.textContent || '').toUpperCase().indexOf('INDIVIDUAL') >= 0;
                        })[0];
                      }
                      if (b) { b.click(); return 'clicked'; }
                      return 'nobutton';
                    })();
                    """.trimIndent(), null
                )
            }
            // Wait for the wizard page and read the biggest select box
            val deadline = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline) {
                delay(800)
                // The callback value of evaluateJavascript is the JS result
                // JSON-encoded; returning an array means JSONArray(raw) parses it.
                val raw = evalRaw(
                    """
                    (function(){
                      var best = null; var bestN = 0;
                      var sels = document.querySelectorAll('select');
                      for (var i = 0; i < sels.length; i++) {
                        var opts = sels[i].options;
                        var arr = [];
                        for (var j = 0; j < opts.length; j++) {
                          if (opts[j].value && opts[j].text) arr.push([opts[j].value, opts[j].text]);
                        }
                        if (arr.length > bestN) { bestN = arr.length; best = arr; }
                      }
                      return best ? best : [];
                    })();
                    """.trimIndent()
                ) ?: continue
                val parsed = parseScanResult(raw)
                if (parsed != null && parsed.isNotEmpty()) {
                    markReady() // the wizard page is same-origin; fetches keep working here
                    return EngineResult.Success(parsed)
                }
            }
            EngineResult.HttpError(0, "Could not read the site list from the DFA page")
        } catch (e: EngineUnavailableException) {
            when (val st = _state.value) {
                is WebState.Challenge -> EngineResult.NeedsUnlock("Cloudflare verification required")
                is WebState.Failed -> EngineResult.Blocked(st.message)
                else -> EngineResult.Blocked(st.toString())
            }
        } catch (e: Exception) {
            EngineResult.NetworkError(e)
        }
    }

    private fun parseScanResult(raw: String?): List<Pair<String, String>>? {
        if (raw == null || raw.length < 5) return null
        return try {
            // evaluateJavascript hands back the JS value JSON-encoded; "" arrives as "\"\""
            val arr = JSONArray(raw)
            val out = ArrayList<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val pair = arr.getJSONArray(i)
                if (pair.length() >= 2) out.add(pair.getString(0) to pair.getString(1))
            }
            out
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        private const val LOAD_TIMEOUT_MS = 30_000L
        private const val FETCH_TIMEOUT_MS = 45_000L
        private const val PAGE_TTL_MS = 10 * 60_000L
    }
}
