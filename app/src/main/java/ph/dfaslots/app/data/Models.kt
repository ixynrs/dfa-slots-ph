package ph.dfaslots.app.data

import java.time.Instant
import java.time.LocalDate

enum class Region(val label: String) {
    NCR("Metro Manila"),
    LUZON("Luzon"),
    VISAYAS("Visayas"),
    MINDANAO("Mindanao");

    companion object {
        fun fromKey(key: String?): Region =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: LUZON
    }
}

data class Office(
    val id: String,          // stable internal key (site ID when known, otherwise slug)
    val siteId: String,      // numeric DFA site id used by the appointment API ("" = pending live sync)
    val name: String,
    val venue: String,
    val region: Region,
    val note: String? = null,
    val active: Boolean = true
)

data class DateAvailability(
    val date: LocalDate,
    val available: Boolean
)

data class Timeslot(
    val time: String,
    val available: Boolean,
    val rawStatus: String
)

enum class OfficeStatus { UNKNOWN, CHECKING, AVAILABLE, FULLY_BOOKED, ERROR }

data class OfficeSlotState(
    val officeId: String,
    val status: OfficeStatus = OfficeStatus.UNKNOWN,
    val dates: List<DateAvailability> = emptyList(),
    val earliestAvailable: LocalDate? = null,
    val lastChecked: Instant? = null,
    val lastError: String? = null
) {
    val openDates: Int get() = dates.count { it.available }
}

data class SlotEvent(
    val officeId: String,
    val officeName: String,
    val newDates: List<LocalDate>,
    val at: Instant
)
