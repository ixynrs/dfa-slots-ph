package ph.dfaslots.app.data.engine

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.Timeslot
import ph.dfaslots.app.data.settings.AppSettingsStore
import ph.dfaslots.app.data.settings.EngineMode
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** What the dashboard status pill shows. */
sealed class EngineStatus {
    data object Idle : EngineStatus()
    data class Using(val engine: String, val at: Long) : EngineStatus()
    data class Blocked(val engine: String, val reason: String) : EngineStatus()
    data class NeedsUnlock(val reason: String) : EngineStatus()
    data class Offline(val reason: String) : EngineStatus()
    data object Demo : EngineStatus()
}

/**
 * Chooses an engine per settings:
 *  - AUTO: direct first (fast when not challenged), then the WebView browser engine,
 *    with a cooldown so a blocked direct attempt doesn't waste time on every office.
 *  - DIRECT / WEBVIEW / DEMO: forced single engine.
 */
class EngineCoordinator(
    context: Context,
    settingsStore: AppSettingsStore
) {
    val direct: DirectEngine
    val web: WebViewEngine
    val demo: DemoEngine = DemoEngine()

    private var currentMode: EngineMode = EngineMode.AUTO
    private var directCooldownUntil: Long = 0L

    val status: MutableStateFlow<EngineStatus> = MutableStateFlow(EngineStatus.Idle)
    val statusFlow: StateFlow<EngineStatus> = status.asStateFlow()

    init {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
        direct = DirectEngine(client)
        web = WebViewEngine(context.applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            settingsStore.flow.collect { currentMode = it.engineMode }
        }
    }

    private fun track(res: EngineResult<*>, engine: String) {
        status.value = when (res) {
            is EngineResult.Success -> EngineStatus.Using(engine, System.currentTimeMillis())
            is EngineResult.Blocked -> EngineStatus.Blocked(engine, res.reason)
            is EngineResult.NeedsUnlock -> EngineStatus.NeedsUnlock(res.reason)
            is EngineResult.HttpError -> EngineStatus.Offline("HTTP ${res.code}: ${res.message}")
            is EngineResult.NetworkError -> EngineStatus.Offline(res.error.message ?: "network error")
        }
    }

    suspend fun availableDates(
        siteId: String,
        slots: Int,
        from: LocalDate,
        to: LocalDate
    ): EngineResult<List<DateAvailability>> {
        if (siteId.isBlank()) {
            return EngineResult.Blocked("Site ID unknown - sync site IDs first")
        }
        return when (currentMode) {
            EngineMode.DEMO -> demo.availableDates(siteId, slots, from, to)
                .also { status.value = EngineStatus.Demo }

            EngineMode.DIRECT -> direct.availableDates(siteId, slots, from, to)
                .also { track(it, direct.name) }

            EngineMode.WEBVIEW -> web.availableDates(siteId, slots, from, to)
                .also { track(it, web.name) }

            EngineMode.AUTO -> {
                val directUsable = System.currentTimeMillis() > directCooldownUntil
                if (directUsable) {
                    val d = direct.availableDates(siteId, slots, from, to)
                    track(d, direct.name)
                    if (d !is EngineResult.Blocked) return d
                    directCooldownUntil = System.currentTimeMillis() + DIRECT_COOLDOWN_MS
                }
                val w = web.availableDates(siteId, slots, from, to)
                track(w, web.name)
                w
            }
        }
    }

    suspend fun timeslots(siteId: String, date: LocalDate, slots: Int): EngineResult<List<Timeslot>> {
        if (siteId.isBlank()) {
            return EngineResult.Blocked("Site ID unknown - sync site IDs first")
        }
        return when (currentMode) {
            EngineMode.DEMO -> demo.timeslots(siteId, date, slots)
            EngineMode.DIRECT -> direct.timeslots(siteId, date, slots).also { track(it, direct.name) }
            EngineMode.WEBVIEW -> web.timeslots(siteId, date, slots).also { track(it, web.name) }
            EngineMode.AUTO -> {
                val directUsable = System.currentTimeMillis() > directCooldownUntil
                if (directUsable) {
                    val d = direct.timeslots(siteId, date, slots)
                    track(d, direct.name)
                    if (d !is EngineResult.Blocked) return d
                    directCooldownUntil = System.currentTimeMillis() + DIRECT_COOLDOWN_MS
                }
                val w = web.timeslots(siteId, date, slots)
                track(w, web.name)
                w
            }
        }
    }

    companion object {
        private const val DIRECT_COOLDOWN_MS = 10 * 60_000L
    }
}
