package ph.dfaslots.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "dfa_slots_settings")

enum class EngineMode(val label: String) {
    AUTO("Auto"),
    DIRECT("Direct"),
    WEBVIEW("In-app browser"),
    DEMO("Demo")
}

data class AppSettings(
    val selectedOfficeIds: Set<String> = emptySet(),
    val favoriteOfficeIds: Set<String> = emptySet(),
    val requestedSlots: Int = 1,
    val refreshIntervalMin: Int = 5,
    val notifyEnabled: Boolean = true,
    val engineMode: EngineMode = EngineMode.AUTO,
    val windowMonths: Int = 6,
    val lastSnapshotJson: String = "",
    val syncedSiteIdsJson: String = "",
    val lastSyncAt: Long = 0L
)

class AppSettingsStore(private val context: Context) {

    private object Keys {
        val INITIALIZED = booleanPreferencesKey("selection_initialized")
        val SELECTED = stringSetPreferencesKey("selected_office_ids")
        val FAVORITES = stringSetPreferencesKey("favorite_office_ids")
        val REQUESTED_SLOTS = intPreferencesKey("requested_slots")
        val REFRESH_MIN = intPreferencesKey("refresh_interval_min")
        val NOTIFY = booleanPreferencesKey("notify_enabled")
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val WINDOW_MONTHS = intPreferencesKey("window_months")
        val LAST_SNAPSHOT = stringPreferencesKey("last_snapshot_json")
        val SYNCED_IDS = stringPreferencesKey("synced_site_ids_json")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            selectedOfficeIds = p[Keys.SELECTED] ?: emptySet(),
            favoriteOfficeIds = p[Keys.FAVORITES] ?: emptySet(),
            requestedSlots = (p[Keys.REQUESTED_SLOTS] ?: 1).coerceIn(1, 5),
            refreshIntervalMin = p[Keys.REFRESH_MIN] ?: 5,
            notifyEnabled = p[Keys.NOTIFY] ?: true,
            engineMode = EngineMode.entries.firstOrNull { it.name == p[Keys.ENGINE_MODE] }
                ?: EngineMode.AUTO,
            windowMonths = (p[Keys.WINDOW_MONTHS] ?: 6).coerceIn(1, 12),
            lastSnapshotJson = p[Keys.LAST_SNAPSHOT] ?: "",
            syncedSiteIdsJson = p[Keys.SYNCED_IDS] ?: "",
            lastSyncAt = p[Keys.LAST_SYNC_AT] ?: 0L
        )
    }

    /** On first launch select every known office so the dashboard is immediately useful. */
    suspend fun ensureInitialSelection(allOfficeIds: List<String>) {
        val current = flow.first()
        context.dataStore.edit { p ->
            if (p[Keys.INITIALIZED] != true) {
                if (p[Keys.SELECTED].isNullOrEmpty()) {
                    p[Keys.SELECTED] = allOfficeIds.toSet()
                }
                p[Keys.INITIALIZED] = true
            }
        }
    }

    suspend fun toggleSelected(officeId: String) {
        context.dataStore.edit { p ->
            val cur = p[Keys.SELECTED] ?: emptySet()
            p[Keys.SELECTED] = if (officeId in cur) cur - officeId else cur + officeId
        }
    }

    suspend fun setSelected(officeIds: Set<String>) {
        context.dataStore.edit { it[Keys.SELECTED] = officeIds }
    }

    suspend fun toggleFavorite(officeId: String) {
        context.dataStore.edit { p ->
            val cur = p[Keys.FAVORITES] ?: emptySet()
            p[Keys.FAVORITES] = if (officeId in cur) cur - officeId else cur + officeId
        }
    }

    suspend fun setRequestedSlots(n: Int) {
        context.dataStore.edit { it[Keys.REQUESTED_SLOTS] = n.coerceIn(1, 5) }
    }

    suspend fun setRefreshInterval(minutes: Int) {
        context.dataStore.edit { it[Keys.REFRESH_MIN] = minutes.coerceIn(0, 120) }
    }

    suspend fun setNotifyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY] = enabled }
    }

    suspend fun setEngineMode(mode: EngineMode) {
        context.dataStore.edit { it[Keys.ENGINE_MODE] = mode.name }
    }

    suspend fun setWindowMonths(months: Int) {
        context.dataStore.edit { it[Keys.WINDOW_MONTHS] = months.coerceIn(1, 12) }
    }

    suspend fun setSnapshotJson(json: String) {
        context.dataStore.edit { it[Keys.LAST_SNAPSHOT] = json }
    }

    suspend fun setSyncedSiteIds(json: String) {
        context.dataStore.edit { p ->
            p[Keys.SYNCED_IDS] = json
            p[Keys.LAST_SYNC_AT] = System.currentTimeMillis()
        }
    }
}
