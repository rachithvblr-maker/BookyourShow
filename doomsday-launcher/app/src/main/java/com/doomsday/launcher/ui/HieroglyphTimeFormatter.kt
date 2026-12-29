package com.doomsday.launcher.ui

/**
 * Writes times and dates with real Egyptian numerals: a heel-bone sign for each ten, strokes for
 * units and "nefer" for zero. The djed pillar separates hours from minutes, the crescent marks
 * the month and the sun disk marks the day.
 */
object HieroglyphTimeFormatter {
    private const val TEN = 0x13386
    private const val ONE = 0x133FA
    private const val ZERO = "𓄤"

    /** For 0 to 59. */
    fun number(value: Int): String {
        if (value <= 0) return ZERO
        val out = StringBuilder()
        if (value >= 10) out.appendCodePoint(TEN + value / 10 - 1)
        if (value % 10 > 0) out.appendCodePoint(ONE + value % 10 - 1)
        return out.toString()
    }

    fun time(hour: Int, minute: Int) = "${number(hour)} 𓊽 ${number(minute)}"

    fun date(day: Int, month: Int) = "𓇹${number(month)}  𓇳${number(day)}"
}
