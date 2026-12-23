package com.grove.plantcare.domain.schedule

import java.time.LocalDate

object RepottingSchedule {
    const val DEFAULT_INTERVAL_MONTHS = 15
    val PRESET_MONTHS = listOf(12, 15, 18)

    fun sanitizedIntervalMonths(months: Int): Int = months.coerceIn(1, 60)

    fun nextDueEpochDay(anchorEpochDay: Long, intervalMonths: Int): Long {
        val months = sanitizedIntervalMonths(intervalMonths).toLong()
        return LocalDate.ofEpochDay(anchorEpochDay).plusMonths(months).toEpochDay()
    }

    fun anchorEpochDay(lastRepottedEpochDay: Long?, addedEpochDay: Long): Long =
        lastRepottedEpochDay ?: addedEpochDay

    fun isDue(
        enabled: Boolean,
        lastRepottedEpochDay: Long?,
        addedEpochDay: Long,
        intervalMonths: Int,
        todayEpochDay: Long,
    ): Boolean {
        if (!enabled) return false
        val due = nextDueEpochDay(
            anchorEpochDay(lastRepottedEpochDay, addedEpochDay),
            intervalMonths,
        )
        return todayEpochDay >= due
    }

    fun nextDueAfterRepot(repottedEpochDay: Long, intervalMonths: Int): Long =
        nextDueEpochDay(repottedEpochDay, intervalMonths)
}
