package com.grove.plantcare.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grove.plantcare.GroveApp
import com.grove.plantcare.notify.GroveNotifications
import kotlinx.coroutines.flow.first

class MorningChecklistWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as GroveApp
        return try {
            val loaded = ChecklistLoader.load(app.container)
            GroveNotifications.showMorningChecklist(
                context = applicationContext,
                checklist = loaded.checklist,
                overnightLowF = loaded.forecast?.overnightLowF,
                locationName = loaded.settings.locationName,
            )
            val settings = app.container.settingsStore.settings.first()
            ReminderScheduler.scheduleMorning(applicationContext, settings.morningHour, settings.morningMinute)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
