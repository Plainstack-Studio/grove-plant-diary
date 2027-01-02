package com.grove.plantcare.domain.reminder

import com.grove.plantcare.data.prefs.AppSettings

data class WateringReminderState(
    val enabled: Boolean,
    /** True when the reminder would be on, but notifications are not allowed. */
    val blockedByPermission: Boolean,
)

object WateringReminderPolicy {
    /**
     * Reconciles the saved reminder with the notification permission shared by all
     * Grove notifications.
     */
    fun reconcile(
        enabled: Boolean,
        blockedByPermission: Boolean,
        notificationsAllowed: Boolean,
    ): WateringReminderState = when {
        notificationsAllowed && blockedByPermission -> WateringReminderState(true, false)
        !notificationsAllowed && (enabled || blockedByPermission) -> WateringReminderState(false, true)
        else -> WateringReminderState(enabled, false)
    }

    fun shouldAskInitialPermission(
        sdkInt: Int,
        promptDone: Boolean,
        notificationsAllowed: Boolean,
        reminderWanted: Boolean,
    ): Boolean = sdkInt >= 33 && !promptDone && !notificationsAllowed && reminderWanted

    fun wanted(settings: AppSettings): Boolean =
        settings.wateringReminderEnabled || settings.wateringReminderBlockedByPermission
}
