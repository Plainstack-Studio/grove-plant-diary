package com.grove.plantcare.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.grove.plantcare.MainActivity
import com.grove.plantcare.R
import com.grove.plantcare.domain.today.TodayChecklist

object GroveNotifications {
    const val CHANNEL_MORNING = "morning_checklist"
    const val CHANNEL_COLD = "cold_alerts"
    const val EXTRA_OPEN_TODAY = "open_today"
    const val EXTRA_OPEN_PLANTS = "open_plants"
    const val CHANNEL_WATERING_REMINDER = "daily_watering_reminder"
    const val ID_WATERING_REMINDER = 3
    const val EXTRA_WATER_PLANT_ID = "water_plant_id"
    const val ACTION_WATER = "com.grove.plantcare.ACTION_WATER"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MORNING,
                context.getString(R.string.channel_morning),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.channel_morning_desc)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_COLD,
                context.getString(R.string.channel_cold),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_cold_desc)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_WATERING_REMINDER,
                context.getString(R.string.channel_watering_reminder),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.channel_watering_reminder_desc)
            },
        )
    }

    /** Daily watering reminder. Does nothing when [plantNames] is empty. */
    fun showWateringReminder(context: Context, plantNames: List<String>) {
        if (plantNames.isEmpty()) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            102,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PLANTS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val count = plantNames.size
        val title = if (count == 1) "1 plant needs water today" else "$count plants need water today"
        val body = plantNames.joinToString(", ")
        val style = NotificationCompat.InboxStyle().setSummaryText(title)
        plantNames.forEach { style.addLine(it) }
        val notification = NotificationCompat.Builder(context, CHANNEL_WATERING_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_leaf)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        notifySafe(context, ID_WATERING_REMINDER, notification)
    }

    fun showMorningChecklist(context: Context, checklist: TodayChecklist, overnightLowF: Double?, locationName: String) {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            100,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TODAY, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val wateringCount = checklist.watering.size
        val title = when {
            checklist.coldAlerts.isNotEmpty() && wateringCount > 0 ->
                "Cold night ahead · $wateringCount plants to water"
            checklist.coldAlerts.isNotEmpty() -> "Bring tender plants inside"
            wateringCount > 0 -> "$wateringCount plants need water today"
            checklist.repotting.isNotEmpty() -> "Repotting reminders"
            else -> "Grove morning check"
        }
        val body = buildString {
            if (checklist.coldAlerts.isNotEmpty() && overnightLowF != null) {
                append("Overnight low near ${overnightLowF.toInt()}°F in $locationName. ")
                append(checklist.coldAlerts.joinToString { it.displayName })
                append(". ")
            }
            if (checklist.watering.isNotEmpty()) {
                append("Water: ")
                append(checklist.watering.joinToString { it.displayName })
                append(". ")
            }
            if (checklist.repotting.isNotEmpty()) {
                append("Repot: ")
                append(checklist.repotting.joinToString { it.displayName })
                append(".")
            }
            if (isBlank()) append("No watering, repotting, or cold alerts today.")
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_MORNING)
            .setSmallIcon(R.drawable.ic_stat_leaf)
            .setContentTitle(title)
            .setContentText(body.trim())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.trim()))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        checklist.watering.take(2).forEachIndexed { index, item ->
            val waterIntent = Intent(context, WateringActionReceiver::class.java).apply {
                action = ACTION_WATER
                putExtra(EXTRA_WATER_PLANT_ID, item.plantId)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                200 + index,
                waterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Water ${item.displayName.take(18)}", pending)
        }

        notifySafe(context, 1, builder.build())
    }

    fun showEveningColdAlert(context: Context, checklist: TodayChecklist, overnightLowF: Double, locationName: String) {
        if (checklist.coldAlerts.isEmpty()) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TODAY, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val names = checklist.coldAlerts.joinToString { it.displayName }
        val text = "Overnight low near ${overnightLowF.toInt()}°F in $locationName. Bring in: $names."
        val notification = NotificationCompat.Builder(context, CHANNEL_COLD)
            .setSmallIcon(R.drawable.ic_stat_leaf)
            .setContentTitle("Cold-weather plant alert")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notifySafe(context, 2, notification)
    }

    private fun notifySafe(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted yet.
        }
    }
}
