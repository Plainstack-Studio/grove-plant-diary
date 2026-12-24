package com.grove.plantcare.domain.schedule

object WateringSchedule {
    fun sanitizedIntervalDays(intervalDays: Int): Int = intervalDays.coerceAtLeast(1)

    /**
     * Next watering is due [intervalDays] after the last watering.
     * A plant that has never been watered is due on its added day.
     */
    fun nextDueEpochDay(
        lastWateredEpochDay: Long?,
        intervalDays: Int,
        addedEpochDay: Long,
    ): Long {
        val interval = sanitizedIntervalDays(intervalDays)
        return if (lastWateredEpochDay == null) {
            addedEpochDay
        } else {
            lastWateredEpochDay + interval
        }
    }

    fun isDue(todayEpochDay: Long, nextDueEpochDay: Long): Boolean =
        todayEpochDay >= nextDueEpochDay

    fun daysUntilDue(todayEpochDay: Long, nextDueEpochDay: Long): Long =
        nextDueEpochDay - todayEpochDay

    fun nextDueAfterWatering(wateredEpochDay: Long, intervalDays: Int): Long =
        wateredEpochDay + sanitizedIntervalDays(intervalDays)

    /**
     * Snooze a due or overdue plant until tomorrow without recording a watering.
     * Using today as the floor keeps a multi-day overdue plant off today's list.
     */
    fun snoozeUntilTomorrow(nextDueEpochDay: Long, todayEpochDay: Long): Long =
        maxOf(nextDueEpochDay, todayEpochDay) + 1

    fun isActiveForReminders(status: String): Boolean =
        status.equals("ACTIVE", ignoreCase = true)
}
