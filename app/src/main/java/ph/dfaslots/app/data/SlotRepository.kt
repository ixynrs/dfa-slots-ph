package ph.dfaslots.app.data

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import ph.dfaslots.app.data.engine.EngineCoordinator
import ph.dfaslots.app.data.engine.EngineResult
import ph.dfaslots.app.data.settings.AppSettings
import ph.dfaslots.app.data.settings.AppSettingsStore
import ph.dfaslots.app.notify.Notifier
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Single source of truth for slot availability across all offices.
 * Checks run with limited concurrency and update state incrementally so the
 * dashboard fills in progressively. Newly opened slots raise notifications,
 * in-app events, and are persisted as a snapshot the background worker diffs.
 */
class SlotRepository(
    private val catalog: OfficeCatalog,
    private val coordinator: EngineCoordinator,
    private val settings: AppSettingsStore,
    private val notifier: Notifier
) {
    private val _states = MutableStateFlow<Map<String, OfficeSlotState>>(emptyMap())
    val states: StateFlow<Map<String, OfficeSlotState>> = _states.asStateFlow()

    private val _lastCheckAt = MutableStateFlow<Instant?>(null)
    val lastCheckAt: StateFlow<Instant?> = _lastCheckAt.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _events = MutableStateFlow<List<SlotEvent>>(emptyList())
    val events: StateFlow<List<SlotEvent>> = _events.asStateFlow()

    private val sweepMutex = Mutex()
    private val timeslotCache = ConcurrentHashMap<String, List<Timeslot>>()

    var hasCheckedOnce: Boolean = false
        private set

    private fun update(officeId: String, transform: (OfficeSlotState) -> OfficeSlotState) {
        _states.value = _states.value.toMutableMap().apply {
            val cur = getOrDefault(officeId, OfficeSlotState(officeId))
            put(officeId, transform(cur))
        }
    }

    suspend fun checkOffices(officeIds: Collection<String>, notify: Boolean = true): List<SlotEvent> {
        if (officeIds.isEmpty()) return emptyList()
        return sweepMutex.withLock {
            val s = settings.flow.first()
            val before = DfaParsing.snapshotFromJson(s.lastSnapshotJson)
            val newly = ArrayList<SlotEvent>()
            _isChecking.value = true
            try {
                val sem = Semaphore(3)
                coroutineScope {
                    officeIds.forEach { id ->
                        launch {
                            sem.withPermit {
                                checkOne(id, s, before)?.let { newly.add(it) }
                            }
                        }
                    }
                }
            } finally {
                _isChecking.value = false
            }
            hasCheckedOnce = true
            _lastCheckAt.value = Instant.now()

            // Persist the new availability snapshot for the background worker.
            val snapshot = _states.value.mapValues { (_, st) ->
                st.dates.filter { it.available }.map { it.date }
            }
            settings.setSnapshotJson(DfaParsing.snapshotToJson(snapshot))

            if (newly.isNotEmpty()) {
                _events.value = (newly + _events.value).take(30)
                if (notify && s.notifyEnabled) notifier.postSlotsFound(newly)
            }
            newly
        }
    }

    suspend fun checkAllSelected(): List<SlotEvent> {
        val s = settings.flow.first()
        return checkOffices(s.selectedOfficeIds)
    }

    private suspend fun checkOne(
        officeId: String,
        s: AppSettings,
        before: Map<String, List<LocalDate>>
    ): SlotEvent? {
        val office = catalog.byId(officeId) ?: return null
        if (office.siteId.isBlank()) {
            update(officeId) {
                it.copy(status = OfficeStatus.UNKNOWN, lastError = "Site ID pending live sync")
            }
            return null
        }
        update(officeId) { it.copy(status = OfficeStatus.CHECKING, lastError = null) }

        val today = LocalDate.now()
        val res = coordinator.availableDates(
            siteId = office.siteId,
            slots = s.requestedSlots,
            from = today,
            to = today.plusMonths(s.windowMonths.toLong())
        )
        val now = Instant.now()
        when (res) {
            is EngineResult.Success -> {
                val dates = res.data
                val avail = dates.filter { it.available }
                val earliest = avail.minByOrNull { it.date }?.date
                val newStatus =
                    if (avail.isEmpty()) OfficeStatus.FULLY_BOOKED else OfficeStatus.AVAILABLE
                update(officeId) {
                    it.copy(
                        status = newStatus,
                        dates = dates,
                        earliestAvailable = earliest,
                        lastChecked = now,
                        lastError = null
                    )
                }
                val beforeDates = before[officeId] ?: emptyList()
                val added = avail.map { it.date }.filterNot { it in beforeDates }
                return if (added.isNotEmpty()) SlotEvent(officeId, office.name, added, now) else null
            }

            is EngineResult.NeedsUnlock -> {
                update(officeId) {
                    it.copy(status = OfficeStatus.UNKNOWN, lastChecked = now,
                        lastError = "One-time verification needed")
                }
            }

            is EngineResult.Blocked -> {
                update(officeId) {
                    it.copy(status = OfficeStatus.UNKNOWN, lastChecked = now, lastError = res.reason)
                }
            }

            is EngineResult.HttpError -> {
                update(officeId) {
                    it.copy(status = OfficeStatus.ERROR, lastChecked = now,
                        lastError = "HTTP ${res.code}")
                }
            }

            is EngineResult.NetworkError -> {
                update(officeId) {
                    it.copy(status = OfficeStatus.ERROR, lastChecked = now,
                        lastError = res.error.message ?: "Network error")
                }
            }
        }
        return null
    }

    suspend fun timeslots(officeId: String, date: LocalDate): EngineResult<List<Timeslot>> {
        val office = catalog.byId(officeId)
            ?: return EngineResult.Blocked("Unknown office")
        if (office.siteId.isBlank()) return EngineResult.Blocked("Site ID pending live sync")
        val key = "${office.siteId}|$date"
        timeslotCache[key]?.let { return EngineResult.Success(it) }
        val s = settings.flow.first()
        val res = coordinator.timeslots(office.siteId, date, s.requestedSlots)
        res.getOrNull()?.let { timeslotCache[key] = it }
        return res
    }

    fun clearTimeslotCache() = timeslotCache.clear()

    /**
     * Runs the in-app browser through the DFA wizard and reads the live site
     * dropdown, filling site IDs for offices that shipped without one.
     */
    suspend fun syncSiteIds(): Result<Int> {
        val res = coordinator.web.extractSiteOptions()
        return when (res) {
            is EngineResult.Success -> {
                val mapping = JSONObject()
                var matched = 0
                for ((value, text) in res.data) {
                    val norm = OfficeCatalog.normalizeName(text)
                    val hit = catalog.offices.value.firstOrNull { o ->
                        o.active && o.siteId.isBlank() && norm.contains(
                            OfficeCatalog.normalizeName(o.name)
                        )
                    }
                    if (hit != null) {
                        mapping.put(hit.id, value)
                        matched++
                    }
                }
                settings.setSyncedSiteIds(mapping.toString())
                Result.success(matched)
            }
            is EngineResult.NeedsUnlock -> Result.failure(IllegalStateException(res.reason))
            is EngineResult.Blocked -> Result.failure(IllegalStateException(res.reason))
            is EngineResult.HttpError -> Result.failure(IllegalStateException("HTTP ${res.code}"))
            is EngineResult.NetworkError ->
                Result.failure(IllegalStateException(res.error.message ?: "network error"))
        }
    }
}
