package com.grove.plantcare

import android.app.Application
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.notify.GroveNotifications
import com.grove.plantcare.work.ReminderScheduler
import com.grove.plantcare.work.WateringReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GroveApp : Application() {
    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        GroveNotifications.ensureChannels(this)
        scope.launch {
            val settings = container.settingsStore.settings.first()
            WateringReminderScheduler.sync(
                context = this@GroveApp,
                enabled = settings.wateringReminderEnabled,
                hour = settings.wateringReminderHour,
                minute = settings.wateringReminderMinute,
            )
            ReminderScheduler.scheduleAll(
                context = this@GroveApp,
                morningHour = settings.morningHour,
                morningMinute = settings.morningMinute,
                eveningEnabled = settings.eveningColdAlertsEnabled,
                eveningHour = settings.eveningHour,
                eveningMinute = settings.eveningMinute,
            )
        }
    }
}
