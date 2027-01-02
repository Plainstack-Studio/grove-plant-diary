package com.grove.plantcare.work

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.grove.plantcare.GroveApp
import com.grove.plantcare.domain.reminder.WateringReminderPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps the saved watering reminder, the shared notification permission, and its schedule in sync. */
object WateringReminderController {
    private val mutex = Mutex()

    fun notificationsAllowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * Reconciles the saved state with notification permission and reschedules or cancels.
     * With [onlyIfChanged], leaves an existing schedule alone unless the stored state changed.
     */
    suspend fun refresh(context: Context, onlyIfChanged: Boolean = false) {
        val app = context.applicationContext as GroveApp
        mutex.withLock {
            val store = app.container.settingsStore
            val settings = store.settings.first()
            val state = WateringReminderPolicy.reconcile(
                enabled = settings.wateringReminderEnabled,
                blockedByPermission = settings.wateringReminderBlockedByPermission,
                notificationsAllowed = notificationsAllowed(app),
            )
            val changed = state.enabled != settings.wateringReminderEnabled ||
                state.blockedByPermission != settings.wateringReminderBlockedByPermission
            if (changed) {
                store.setWateringReminderState(state.enabled, state.blockedByPermission)
            }
            if (!onlyIfChanged || changed) {
                WateringReminderScheduler.sync(
                    context = app,
                    enabled = state.enabled,
                    hour = settings.wateringReminderHour,
                    minute = settings.wateringReminderMinute,
                )
            }
        }
    }

    /** Records the result of the shared notification permission request. */
    suspend fun onPermissionResult(context: Context) {
        val app = context.applicationContext as GroveApp
        app.container.settingsStore.markNotificationPromptDone()
        refresh(app, onlyIfChanged = true)
    }

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext as GroveApp
        mutex.withLock {
            val allowed = notificationsAllowed(app)
            app.container.settingsStore.setWateringReminderState(
                enabled = enabled && allowed,
                blockedByPermission = enabled && !allowed,
            )
            app.container.settingsStore.markNotificationPromptDone()
            val current = app.container.settingsStore.settings.first()
            WateringReminderScheduler.sync(
                context = app,
                enabled = enabled && allowed,
                hour = current.wateringReminderHour,
                minute = current.wateringReminderMinute,
            )
        }
    }
}
