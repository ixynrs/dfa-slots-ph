package ph.dfaslots.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.dfaslots.app.AppContainer
import ph.dfaslots.app.data.Office
import ph.dfaslots.app.data.OfficeSlotState
import ph.dfaslots.app.data.Region
import ph.dfaslots.app.data.engine.EngineStatus
import ph.dfaslots.app.data.settings.AppSettings
import ph.dfaslots.app.data.settings.EngineMode
import java.time.LocalDate

/** One shared ViewModel for the dashboard, locations and detail screens. */
class SlotsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settings.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val offices: StateFlow<List<Office>> = container.catalog.offices

    /** Exposed for the dashboard's first-run check and detail auto-refresh. */
    val repository = container.repository

    val slotStates: StateFlow<Map<String, OfficeSlotState>> = container.repository.states
    val lastCheckAt: StateFlow<java.time.Instant?> = container.repository.lastCheckAt
    val isChecking: StateFlow<Boolean> = container.repository.isChecking
    val events = container.repository.events
    val engineStatus: StateFlow<EngineStatus> = container.coordinator.statusFlow

    private val _busyAction = MutableStateFlow(false)
    val busyAction: StateFlow<Boolean> = _busyAction.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    val lastSyncAt: Long get() = settings.value.lastSyncAt

    fun consumeMessage() {
        _message.value = null
    }

    fun checkNow() {
        viewModelScope.launch {
            runCatching { container.repository.checkAllSelected() }
                .onFailure { _message.value = "Check failed: ${it.message}" }
        }
    }

    fun checkOne(officeId: String) {
        viewModelScope.launch {
            runCatching { container.repository.checkOffices(listOf(officeId), notify = false) }
        }
    }

    fun toggleSelected(officeId: String) {
        viewModelScope.launch { container.settings.toggleSelected(officeId) }
    }

    fun setAllSelected(selected: Boolean) {
        viewModelScope.launch {
            if (selected) {
                container.settings.setSelected(
                    offices.value.filter { it.active }.map { it.id }.toSet()
                )
            } else {
                container.settings.setSelected(emptySet())
            }
        }
    }

    fun setRegionSelected(region: Region, selected: Boolean) {
        viewModelScope.launch {
            val regionIds = offices.value.filter { it.region == region && it.active }
                .map { it.id }
            val cur = settings.value.selectedOfficeIds
            val next = if (selected) cur + regionIds else cur - regionIds.toSet()
            container.settings.setSelected(next)
        }
    }

    fun toggleFavorite(officeId: String) {
        viewModelScope.launch { container.settings.toggleFavorite(officeId) }
    }

    fun setRequestedSlots(n: Int) {
        viewModelScope.launch {
            container.settings.setRequestedSlots(n)
            container.repository.clearTimeslotCache()
        }
    }

    fun setRefreshInterval(minutes: Int) {
        viewModelScope.launch {
            container.settings.setRefreshInterval(minutes)
            val s = container.settings.flow.first()
            if (s.notifyEnabled) {
                ph.dfaslots.app.work.SlotMonitorWorker.schedule(
                    container.appContext(),
                    maxOf(minutes, 15)
                )
            }
        }
    }

    fun setWindowMonths(months: Int) {
        viewModelScope.launch { container.settings.setWindowMonths(months) }
    }

    fun setEngineMode(mode: EngineMode) {
        viewModelScope.launch { container.settings.setEngineMode(mode) }
    }

    fun setNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settings.setNotifyEnabled(enabled)
            if (enabled) {
                val min = maxOf(settings.value.refreshIntervalMin, 15)
                ph.dfaslots.app.work.SlotMonitorWorker.schedule(
                    container.appContext(), min
                )
            } else {
                ph.dfaslots.app.work.SlotMonitorWorker.cancel(container.appContext())
            }
        }
    }

    suspend fun timeslots(officeId: String, date: LocalDate) =
        container.repository.timeslots(officeId, date)

    fun syncSiteIds() {
        viewModelScope.launch {
            _busyAction.value = true
            val res = container.repository.syncSiteIds()
            _busyAction.value = false
            _message.value = res.fold(
                onSuccess = { count ->
                    if (count > 0) "Live sync learned $count new site ID(s)."
                    else "Synced, but no unknown offices matched. The DFA list may have changed."
                },
                onFailure = { "Sync failed: ${it.message}" }
            )
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _busyAction.value = true
            val s = settings.first()
            val res = container.coordinator.availableDates(
                siteId = "4", // DFA Aseana
                slots = s.requestedSlots,
                from = LocalDate.now(),
                to = LocalDate.now().plusMonths(2)
            )
            _testResult.value = when (res) {
                is ph.dfaslots.app.data.engine.EngineResult.Success ->
                    "Connected - received ${res.data.size} dates from DFA Manila (Aseana)."
                is ph.dfaslots.app.data.engine.EngineResult.NeedsUnlock ->
                    "Cloudflare verification needed - open the unlock screen once."
                is ph.dfaslots.app.data.engine.EngineResult.Blocked ->
                    "Blocked: ${res.reason}"
                is ph.dfaslots.app.data.engine.EngineResult.HttpError ->
                    "HTTP error ${res.code}: ${res.message}"
                is ph.dfaslots.app.data.engine.EngineResult.NetworkError ->
                    "Network error: ${res.error.message ?: "unknown"}"
            }
            _busyAction.value = false
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SlotsViewModel(container) }
        }
    }
}
