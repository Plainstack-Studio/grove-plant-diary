package com.grove.plantcare.domain.reminder

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Time math for the daily watering reminder.
 *
 * All calculations use zoned local time, so a reminder set for 09:00 stays at
 * 09:00 local time across daylight saving changes and time zone changes.
 */
object DailyReminderTime {
    const val DEFAULT_HOUR = 9
    const val DEFAULT_MINUTE = 0

    /**
     * The next occurrence of [hour]:[minute] in [now]'s zone that is strictly
     * after [now]. If today's time has passed (or is exactly now), this is
     * tomorrow's. On a DST spring-forward gap the time shifts forward by the
     * gap; on a fall-back overlap the earlier offset is used.
     */
    fun nextOccurrence(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val today = now.toLocalDate().atTime(time).atZone(now.zone)
        if (today.isAfter(now)) return today
        return now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }

    /**
     * The next run to schedule after a reminder run has just finished.
     * Normally tomorrow's occurrence. If the run happened shortly before the
     * set time (early delivery), today's occurrence is skipped so the reminder
     * is not posted twice in one day. If a run was delayed past midnight, the
     * next occurrence later that day is kept.
     */
    fun nextAfterRun(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
        val next = nextOccurrence(now, hour, minute)
        val earlyWindow = Duration.ofMinutes(EARLY_RUN_WINDOW_MINUTES)
        if (next.toLocalDate() == now.toLocalDate() && Duration.between(now, next) <= earlyWindow) {
            return now.toLocalDate().plusDays(1)
                .atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
                .atZone(now.zone)
        }
        return next
    }

    fun delayAfterRun(now: ZonedDateTime, hour: Int, minute: Int): Duration {
        val delay = Duration.between(now.toInstant(), nextAfterRun(now, hour, minute).toInstant())
        return if (delay.isNegative) Duration.ZERO else delay
    }

    const val EARLY_RUN_WINDOW_MINUTES = 15L

    /** Real elapsed time from [now] until [nextOccurrence]. Never negative. */
    fun delayUntilNext(now: ZonedDateTime, hour: Int, minute: Int): Duration {
        val delay = Duration.between(now.toInstant(), nextOccurrence(now, hour, minute).toInstant())
        return if (delay.isNegative) Duration.ZERO else delay
    }
}
