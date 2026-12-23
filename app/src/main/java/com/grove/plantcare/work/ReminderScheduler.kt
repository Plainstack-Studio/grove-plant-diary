package com.grove.plantcare.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val MORNING_WORK = "grove_morning_checklist"
    const val EVENING_WORK = "grove_evening_cold"

    fun scheduleAll(
        context: Context,
        morningHour: Int,
        morningMinute: Int,
        eveningEnabled: Boolean,
        eveningHour: Int,
        eveningMinute: Int,
    ) {
        scheduleMorning(context, morningHour, morningMinute)
        if (eveningEnabled) {
            scheduleEvening(context, eveningHour, eveningMinute)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(EVENING_WORK)
        }
    }

    fun scheduleMorning(context: Context, hour: Int, minute: Int) {
        val delay = delayUntil(hour, minute)
        val request = OneTimeWorkRequestBuilder<MorningChecklistWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            MORNING_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun scheduleEvening(context: Context, hour: Int, minute: Int) {
        val delay = delayUntil(hour, minute)
        val request = OneTimeWorkRequestBuilder<EveningColdWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            EVENING_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun delayUntil(hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now()): Duration {
        var target = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target)
    }
}
