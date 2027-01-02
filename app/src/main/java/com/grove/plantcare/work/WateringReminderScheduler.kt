package com.grove.plantcare.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.grove.plantcare.domain.reminder.DailyReminderTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object WateringReminderScheduler {
    const val WORK_NAME = "grove_daily_watering_reminder"

    /**
     * Schedules the next daily watering reminder if [enabled], otherwise cancels it.
     * Replaces any pending run, so calling this again (app start, boot, time or
     * time zone change, settings change) re-anchors the reminder to local time.
     */
    fun sync(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        if (enabled && WateringReminderController.notificationsAllowed(context)) scheduleNext(context, hour, minute) else cancel(context)
    }

    fun scheduleNext(context: Context, hour: Int, minute: Int, afterRun: Boolean = false) {
        val now = ZonedDateTime.now()
        val delay = if (afterRun) {
            DailyReminderTime.delayAfterRun(now, hour, minute)
        } else {
            DailyReminderTime.delayUntilNext(now, hour, minute)
        }
        if (!WateringReminderController.notificationsAllowed(context)) {
            cancel(context)
            return
        }
        val request = OneTimeWorkRequestBuilder<WateringReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .addTag(WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
