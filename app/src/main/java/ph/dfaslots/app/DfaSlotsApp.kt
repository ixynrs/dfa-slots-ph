package ph.dfaslots.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ph.dfaslots.app.data.OfficeCatalog
import ph.dfaslots.app.data.SlotRepository
import ph.dfaslots.app.data.engine.EngineCoordinator
import ph.dfaslots.app.data.settings.AppSettingsStore
import ph.dfaslots.app.notify.Notifier
import ph.dfaslots.app.work.SlotMonitorWorker

/** Manual DI container owned by the Application. */
class AppContainer(private val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = AppSettingsStore(context)
    val notifier = Notifier(context)
    val catalog = OfficeCatalog(context, settings)
    val coordinator = EngineCoordinator(context, settings)
    val repository = SlotRepository(catalog, coordinator, settings, notifier)

    /** officeId delivered by a notification deep link, consumed by the nav host. */
    val deepLinkOfficeId = MutableStateFlow<String?>(null)

    fun appContext(): Context = context

    init {
        appScope.launch {
            catalog.loadBundled()
            val s = settings.flow.first()
            if (s.notifyEnabled) {
                SlotMonitorWorker.schedule(
                    context,
                    maxOf(s.refreshIntervalMin, 15)
                )
            }
        }
    }
}

class DfaSlotsApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.ensureChannel()
    }
}
