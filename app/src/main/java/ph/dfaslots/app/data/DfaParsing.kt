package ph.dfaslots.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Tolerant parsers for the DFA appointment system responses.
 * The endpoint shapes come from community reverse-engineering and may drift,
 * so every parser is defensive and returns null on anything unexpected.
 */
object DfaParsing {

    private val MANILA: ZoneId = ZoneId.of("Asia/Manila")
    private val TIME_RE = Regex("""\d{1,2}:\d{2}\s*([AaPp]\.?[Mm]\.?)?""")

    fun looksLikeCloudflare(body: String): Boolean {
        val head = body.take(4000).lowercase(Locale.ROOT)
        return head.contains("just a moment") ||
            head.contains("challenges.cloudflare.com") ||
            head.contains("attention required") ||
            head.contains("cf-browser-verification")
    }

    /** [{AppointmentDate: <millis>, IsAvailable: bool}] -> sorted list; null when not recognizable. */
    fun parseDatesJson(body: String): List<DateAvailability>? {
        return try {
            val text = body.trim()
            if (!text.startsWith("[")) return null
            val arr = JSONArray(text)
            val out = ArrayList<DateAvailability>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val date = parseAppointmentDate(o) ?: continue
                out.add(DateAvailability(date, parseBool(o, "IsAvailable")))
            }
            out.sortedBy { it.date }
        } catch (t: Throwable) {
            null
        }
    }

    private fun parseAppointmentDate(o: JSONObject): LocalDate? {
        // Numeric epoch millis
        runCatching {
            val v = o.optLong("AppointmentDate")
            if (v > 100_000_000_000L) {
                return Instant.ofEpochMilli(v).atZone(MANILA).toLocalDate()
            }
        }
        // String forms: "/Date(123...)/", "2026-12-05T00:00:00", "2026-12-05"
        runCatching {
            val s = o.optString("AppointmentDate")
            if (s.isBlank()) return null
            if (s.startsWith("/Date(")) {
                val num = s.removePrefix("/Date(").removeSuffix(")/").toLongOrNull()
                if (num != null && num > 100_000_000_000L) {
                    return Instant.ofEpochMilli(num).atZone(MANILA).toLocalDate()
                }
                return null
            }
            val iso = s.takeWhile { it != 'T' && it != ' ' }
            return LocalDate.parse(iso)
        }
        return null
    }

    private fun parseBool(o: JSONObject, key: String): Boolean {
        return when (val v = o.opt(key)) {
            is Boolean -> v
            is Int -> v != 0
            is Long -> v != 0L
            is String -> v.equals("true", ignoreCase = true) || v == "1"
            else -> false
        }
    }

    /**
     * The timeslot endpoint answers with HTML: each <label> holds spans where
     * one span is the time (e.g. "10:30 AM") and another is the status
     * ("Available" / "Fully Booked" / ...). Fallback to regex when the DOM changed.
     */
    fun parseTimeslotHtml(html: String): List<Timeslot>? {
        return try {
            val doc = Jsoup.parse(html)
            val labels = doc.select("label")
            val out = ArrayList<Timeslot>()
            for (label in labels) {
                val spans = label.select("span").map { it.text().trim() }.filter { it.isNotEmpty() }
                if (spans.isEmpty()) continue
                val timeSpan = spans.firstOrNull { TIME_RE.containsMatchIn(it) } ?: continue
                val time = TIME_RE.find(timeSpan)!!.value.trim()
                val statusText = spans.firstOrNull { s ->
                    val l = s.lowercase(Locale.ROOT)
                    l.contains("available") || l.contains("full") ||
                        l.contains("booked") || l.contains("closed")
                } ?: ""
                out.add(Timeslot(time = time, available = isAvailable(statusText), rawStatus = statusText.ifEmpty { "?" }))
            }
            if (out.isEmpty()) regexTimeslots(html) else out.distinctBy { it.time }
        } catch (t: Throwable) {
            regexTimeslots(html)
        }
    }

    private fun isAvailable(statusText: String): Boolean {
        val l = statusText.lowercase(Locale.ROOT)
        if (l.isBlank()) return false
        if (l.contains("not available") || l.contains("unavailable")) return false
        if (l.contains("fully") || l.contains("booked") || l.contains("closed")) return false
        return l.contains("available")
    }

    private fun regexTimeslots(html: String): List<Timeslot>? {
        val out = ArrayList<Timeslot>()
        val labelRe = Regex("""(?is)<label[^>]*>(.*?)</label>""")
        val tagRe = Regex("""(?is)<[^>]+>""")
        for (m in labelRe.findAll(html)) {
            val text = tagRe.replace(m.groupValues[1], " ").replace("&nbsp;", " ")
            val tm = TIME_RE.find(text) ?: continue
            val l = text.lowercase(Locale.ROOT)
            out.add(Timeslot(tm.value.trim(), isAvailable(l), text.trim().take(60)))
        }
        return if (out.isEmpty()) null else out.distinctBy { it.time }
    }

    /** Snapshot serialization: {officeId: [iso dates]} */
    fun snapshotToJson(map: Map<String, List<LocalDate>>): String {
        val o = JSONObject()
        for ((k, v) in map) {
            o.put(k, JSONArray(v.map { it.toString() }))
        }
        return o.toString()
    }

    fun snapshotFromJson(json: String): Map<String, List<LocalDate>> {
        if (json.isBlank()) return emptyMap()
        return try {
            val o = JSONObject(json)
            val out = LinkedHashMap<String, List<LocalDate>>()
            for (key in o.keys()) {
                val arr = o.getJSONArray(key)
                val dates = ArrayList<LocalDate>(arr.length())
                for (i in 0 until arr.length()) {
                    runCatching { dates.add(LocalDate.parse(arr.getString(i))) }
                }
                out[key] = dates
            }
            out
        } catch (t: Throwable) {
            emptyMap()
        }
    }
}
