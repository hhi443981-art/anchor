package com.developer.anchor.domain

/**
 * Turning protection off is a separate question from the pause.
 * On the pause, Yes still lets the urge pass and does not move the day.
 * Here, going ahead turns protection off and starts day 1 from today.
 * Going back leaves protection on, leaves the day where it is, and listed sites stay blocked.
 */
enum class ProtectionOffChoice {
    Cancel,
    Confirm,
}

data class ProtectionOffDecision(
    val protectionStaysOn: Boolean,
    val sitesStayBlocked: Boolean,
    val day: DayRecord,
)

fun protectionOffDecision(
    record: DayRecord,
    today: Long,
    choice: ProtectionOffChoice,
): ProtectionOffDecision = when (choice) {
    ProtectionOffChoice.Cancel -> ProtectionOffDecision(
        protectionStaysOn = true,
        sitesStayBlocked = true,
        day = record,
    )
    ProtectionOffChoice.Confirm -> ProtectionOffDecision(
        protectionStaysOn = false,
        sitesStayBlocked = false,
        day = applyDayTouch(record, today, DayTouch.ConfirmReset),
    )
}
