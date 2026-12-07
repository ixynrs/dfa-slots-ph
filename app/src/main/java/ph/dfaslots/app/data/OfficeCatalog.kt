package ph.dfaslots.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import ph.dfaslots.app.data.settings.AppSettingsStore

/**
 * The DFA office list: bundled catalog (assets/dfa_offices.json) merged with
 * site IDs discovered by the live "Sync site IDs" flow.
 */
class OfficeCatalog(
    private val context: Context,
    private val settings: AppSettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val bundled = MutableStateFlow<List<Office>>(emptyList())
    private var syncedIds: Map<String, String> = emptyMap()

    val offices: StateFlow<List<Office>> =
        combine(bundled, settings.flow) { b, s ->
            syncedIds = parseSynced(s.syncedSiteIdsJson)
            applySynced(b, syncedIds)
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    suspend fun loadBundled() {
        bundled.value = readBundled()
        settings.ensureInitialSelection(bundled.value.map { it.id })
    }

    fun byId(id: String): Office? = offices.value.firstOrNull { it.id == id }

    private fun readBundled(): List<Office> {
        return try {
            val text = context.assets.open("dfa_offices.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONObject(text).getJSONArray("offices")
            val out = ArrayList<Office>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Office(
                        id = o.getString("id"),
                        siteId = o.optString("siteId", ""),
                        name = o.getString("name"),
                        venue = o.getString("venue"),
                        region = Region.fromKey(o.optString("region")),
                        note = if (o.has("note")) o.getString("note") else null,
                        active = o.optBoolean("active", true)
                    )
                )
            }
            out.sortedWith(compareBy({ it.region }, { it.name }))
        } catch (t: Throwable) {
            emptyList()
        }
    }

    private fun parseSynced(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return try {
            val o = JSONObject(json)
            val out = HashMap<String, String>()
            for (key in o.keys()) {
                val v = o.optString(key, "")
                if (v.isNotBlank()) out[key] = v
            }
            out
        } catch (t: Throwable) {
            emptyMap()
        }
    }

    private fun applySynced(list: List<Office>, synced: Map<String, String>): List<Office> =
        list.map { o -> if (o.siteId.isBlank()) o.copy(siteId = synced[o.id] ?: "") else o }

    companion object {
        /** "DFA NCR East (SM Megamall)" -> "dfancreaste..." ; digits and letters only. */
        fun normalizeName(s: String): String =
            s.filter { it.isLetterOrDigit() }.lowercase()
    }
}
