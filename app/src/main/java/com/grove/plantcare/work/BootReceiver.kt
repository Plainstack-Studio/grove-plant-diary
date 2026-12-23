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
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext as GroveApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.settingsStore.settings.first()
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
}
