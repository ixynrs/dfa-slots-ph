package ph.dfaslots.app.data.engine

import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.Timeslot
import java.time.LocalDate

/** Result of every engine call. Blocked = Cloudflare wall, NeedsUnlock = interactive verification pending. */
sealed class EngineResult<out T> {
    data class Success<T>(val data: T) : EngineResult<T>()
    data class Blocked(val reason: String) : EngineResult<Nothing>()
    data class NeedsUnlock(val reason: String) : EngineResult<Nothing>()
    data class HttpError(val code: Int, val message: String) : EngineResult<Nothing>()
    data class NetworkError(val error: Throwable) : EngineResult<Nothing>()

    fun getOrNull(): T? = (this as? Success<T>)?.data
    val isData: Boolean get() = this is Success<*>
}

interface DfaEngine {
    val name: String

    /**
     * Available appointment dates for a site within [from]..[to].
     * The DFA API ignores the range in practice and returns the next ~3 months.
     */
    suspend fun availableDates(
        siteId: String,
        slots: Int,
        from: LocalDate,
        to: LocalDate
    ): EngineResult<List<DateAvailability>>

    /** Time slots (with availability) for one specific date at a site. */
    suspend fun timeslots(siteId: String, date: LocalDate, slots: Int): EngineResult<List<Timeslot>>
}
