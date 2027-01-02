package com.grove.plantcare.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grove.plantcare.GroveApp
import com.grove.plantcare.domain.reminder.WaterDuePlants
import com.grove.plantcare.notify.GroveNotifications
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Posts the daily watering reminder, then schedules the next day's run.
 *
 * Scheduled with WorkManager as a one-time request with an initial delay until
 * the chosen local time. WorkManager stores the request in its own database, so
 * it survives app restarts and reboots, and it needs no exact-alarm permission.
 * The trade-off is that delivery is inexact: under Doze or battery optimization
 * the notification can arrive a little after the set time.
 */
class WateringReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as GroveApp
        return try {
            val settings = app.container.settingsStore.settings.first()
            if (!WateringReminderController.notificationsAllowed(applicationContext)) {
                WateringReminderController.refresh(applicationContext, onlyIfChanged = true)
                WateringReminderScheduler.cancel(applicationContext)
                return Result.success()
            }
            if (!settings.wateringReminderEnabled) return Result.success()
            val plants = app.container.plantRepository.getAllPlants()
            val due = WaterDuePlants.from(plants, LocalDate.now().toEpochDay())
            if (due.isNotEmpty()) {
                GroveNotifications.showWateringReminder(applicationContext, due.map { it.displayName })
            }
            WateringReminderScheduler.scheduleNext(
                applicationContext,
                settings.wateringReminderHour,
                settings.wateringReminderMinute,
                afterRun = true,
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
