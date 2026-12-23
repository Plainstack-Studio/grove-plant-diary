package com.grove.plantcare.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.grove.plantcare.GroveApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WateringActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GroveNotifications.ACTION_WATER) return
        val plantId = intent.getLongExtra(GroveNotifications.EXTRA_WATER_PLANT_ID, -1L)
        if (plantId <= 0L) return
        val pending = goAsync()
        val app = context.applicationContext as GroveApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.plantRepository.markWatered(plantId, source = "notification")
            } finally {
                pending.finish()
            }
        }
    }
}
