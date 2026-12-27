package com.doomsday.launcher.incursion

import android.content.Context

private const val DAY = 24 * 60 * 60 * 1000L
private const val AFTERMATH = 10 * 60 * 1000L

/** The moment the two worlds are due to collide. Nothing collides unless a time is set. */
object IncursionClock {
    @Volatile var target = 0L
        private set
    @Volatile var daily = false
        private set
    @Volatile private var start = 0L

    fun store(context: Context) = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)

    fun load(context: Context): Long {
        val store = store(context)
        daily = store.getBoolean("incursionDaily", false)
        target = store.getLong("incursionAt", 0L)
        start = store.getLong("incursionStart", 0L)
        roll()
        return target
    }

    fun set(context: Context, at: Long, everyDay: Boolean) {
        start = System.currentTimeMillis()
        store(context).edit()
            .putLong("incursionAt", at)
            .putLong("incursionStart", start)
            .putBoolean("incursionDaily", everyDay)
            .apply()
        target = at
        daily = everyDay
    }

    fun place(context: Context): String =
        store(context).getString("incursionPlace", null)?.takeIf { it.isNotBlank() } ?: "Earth"

    private fun roll() {
        if (!daily || target <= 0L) return
        while (System.currentTimeMillis() > target + AFTERMATH) target += DAY
    }

    /** Seconds until impact, negative afterwards, or null when no time is set. */
    fun remaining(): Float? {
        roll()
        val at = target
        return if (at <= 0L) null else (at - System.currentTimeMillis()) / 1000f
    }

    /** Seconds between setting the time and the collision, so the approach can fill all of it. */
    fun span(): Float {
        val whole = if (start in 1 until target) target - start else 60 * 60 * 1000L
        return whole.coerceAtMost(DAY) / 1000f
    }

    fun nextDay(at: Long) = at + DAY
}
