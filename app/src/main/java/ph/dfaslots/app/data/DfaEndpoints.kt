package ph.dfaslots.app.data

object DfaEndpoints {
    const val BASE = "https://www.passport.gov.ph"
    const val APPOINTMENT_PAGE = "$BASE/appointment"

    /** POST form-encoded fromDate, toDate, siteId, requestedSlots -> JSON array of {AppointmentDate, IsAvailable} */
    const val DATES_PATH = "/appointment/timeslot/available"

    /** POST form-encoded preferredDate, siteId, requiredSlots -> HTML with per-timeslot availability */
    const val TIMESLOT_PATH = "/appointment/timeslot"

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
}
