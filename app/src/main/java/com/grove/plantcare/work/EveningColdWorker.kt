package com.grove.plantcare.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grove.plantcare.GroveApp
import com.grove.plantcare.notify.GroveNotifications
import kotlinx.coroutines.flow.first

class EveningColdWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as GroveApp
        return try {
            val loaded = ChecklistLoader.load(app.container)
            val forecast = loaded.forecast
            if (forecast != null) {
                GroveNotifications.showEveningColdAlert(
                    context = applicationContext,
                    checklist = loaded.checklist,
                    overnightLowF = forecast.overnightLowF,
                    locationName = loaded.settings.locationName,
                )
            }
            val settings = app.container.settingsStore.settings.first()
            if (settings.eveningColdAlertsEnabled) {
                ReminderScheduler.scheduleEvening(applicationContext, settings.eveningHour, settings.eveningMinute)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
