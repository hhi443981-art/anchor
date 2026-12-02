package com.developer.anchor.domain

/**
 * Day 1 is the calendar day the goal begins. The next local calendar day is day 2.
 * The count does not decrease. Once a later day has been counted, a clock set
 * backward does not display day 1. Only a confirmed reset does that.
 *
 * [seenEpochDay] is the latest calendar day already counted. Pass 0 if none.
 */
fun dayNumber(startEpochDay: Long, todayEpochDay: Long, seenEpochDay: Long = 0L): Int {
    if (startEpochDay <= 0L) return 1
    val countedThrough = maxOf(todayEpochDay, seenEpochDay)
    val effective = maxOf(countedThrough, startEpochDay)
    val delta = effective - startEpochDay
    if (delta >= Int.MAX_VALUE) return Int.MAX_VALUE
    return delta.toInt() + 1
}

data class DayRecord(
    val startEpochDay: Long,
    val seenEpochDay: Long,
)

enum class DayTouch {
    Observe,
    Yes,
    No,
    ProtectionOff,
    ConfirmReset,
}

/**
 * Yes and No leave the stored start date alone. [DayTouch.ProtectionOff] is an
 * incidental stop, such as the system turning the filter off, and also leaves
 * the day alone. The confirmed choice to turn protection off and start again
 * uses [DayTouch.ConfirmReset], the same touch as starting day 1 from today.
 * [DayTouch.Observe] records a later calendar day so a backward clock cannot
 * display day 1 without that confirmation.
 */
fun applyDayTouch(record: DayRecord, today: Long, touch: DayTouch): DayRecord = when (touch) {
    DayTouch.Yes, DayTouch.No, DayTouch.ProtectionOff -> record
    DayTouch.ConfirmReset -> DayRecord(startEpochDay = today, seenEpochDay = today)
    DayTouch.Observe -> {
        if (record.startEpochDay <= 0L) record
        else if (today >= record.startEpochDay && today > record.seenEpochDay) {
            record.copy(seenEpochDay = today)
        } else {
            record
        }
    }
}
