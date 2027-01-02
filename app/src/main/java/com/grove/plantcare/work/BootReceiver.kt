package com.grove.plantcare.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.grove.plantcare.GroveApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESCHEDULE_ACTIONS) return
        val pending = goAsync()
        val app = context.applicationContext as GroveApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.settingsStore.settings.first()
                WateringReminderScheduler.sync(
                    context = app,
                    enabled = settings.wateringReminderEnabled,
                    hour = settings.wateringReminderHour,
                    minute = settings.wateringReminderMinute,
                )
                ReminderScheduler.scheduleAll(
                    context = app,
                    morningHour = settings.morningHour,
                    morningMinute = settings.morningMinute,
                    eveningEnabled = settings.eveningColdAlertsEnabled,
                    eveningHour = settings.eveningHour,
                    eveningMinute = settings.eveningMinute,
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /**
         * WorkManager restores pending work after a reboot on its own. Rescheduling
         * here also re-anchors each reminder to local time after the clock or time
         * zone changes, including daylight saving transitions.
         */
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
