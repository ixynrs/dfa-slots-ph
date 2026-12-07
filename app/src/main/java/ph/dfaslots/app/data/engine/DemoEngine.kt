package ph.dfaslots.app.data.engine

import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.Timeslot
import java.time.LocalDate
import kotlin.random.Random

/** Deterministic sample data so the whole experience works offline / for evaluation. */
class DemoEngine : DfaEngine {
    override val name = "Demo data"

    override suspend fun availableDates(
        siteId: String,
        slots: Int,
        from: LocalDate,
        to: LocalDate
    ): EngineResult<List<DateAvailability>> {
        val seed = (siteId.hashCode() * 31 + from.toEpochDay()).toInt()
        val rnd = Random(seed)
        val dates = ArrayList<DateAvailability>()
        var day = from
        var count = 0
        while (day <= to && count < 45) {
            val weekdayOk = day.dayOfWeek.value != 7 // closed Sundays
            val open = weekdayOk && rnd.nextDouble() < 0.22
            if (rnd.nextDouble() < 0.5) { // sparse grid: some days the site has no schedule at all
                dates.add(DateAvailability(day, open))
                count++
            }
            day = day.plusDays(1)
        }
        return EngineResult.Success(dates)
    }

    override suspend fun timeslots(
        siteId: String,
        date: LocalDate,
        slots: Int
    ): EngineResult<List<Timeslot>> {
        val rnd = Random((siteId.hashCode() * 31 + date.toEpochDay()).toInt())
        val out = ArrayList<Timeslot>()
        var minutes = 8 * 60
        val endMinutes = 17 * 60
        while (minutes <= endMinutes) {
            val h = minutes / 60
            val m = minutes % 60
            val ampm = if (h >= 12) "PM" else "AM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            val available = rnd.nextDouble() < 0.45
            out.add(
                Timeslot(
                    time = String.format("%d:%02d %s", h12, m, ampm),
                    available = available,
                    rawStatus = if (available) "Available" else "Fully Booked"
                )
            )
            minutes += if (rnd.nextBoolean()) 30 else 60
        }
        return EngineResult.Success(out)
    }
}
