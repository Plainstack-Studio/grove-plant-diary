package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.grove.plantcare.data.backup.BackupSettings
import com.grove.plantcare.data.backup.GroveBackup
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.domain.reminder.WateringReminderPolicy
import org.junit.Test

class WateringReminderBackupTest {
    private val gson = Gson()

    private fun roundTrip(settings: AppSettings): BackupSettings {
        val json = gson.toJson(GroveBackup(settings = BackupSettings.from(settings)))
        return gson.fromJson(json, GroveBackup::class.java).settings
    }

    @Test
    fun reminderIsOnByDefaultAtNineAm() {
        val settings = AppSettings()
        assertThat(settings.wateringReminderEnabled).isTrue()
        assertThat(settings.wateringReminderHour).isEqualTo(9)
        assertThat(settings.wateringReminderMinute).isEqualTo(0)
        assertThat(settings.notificationPromptDone).isFalse()

        val restored = roundTrip(settings).toAppSettings()
        assertThat(restored.wateringReminderEnabled).isTrue()
        assertThat(restored.wateringReminderHour).isEqualTo(9)
        assertThat(restored.wateringReminderMinute).isEqualTo(0)
    }

    @Test
    fun backupRoundTripKeepsEnabledReminderAndCustomTime() {
        val settings = AppSettings(
            wateringReminderEnabled = true,
            wateringReminderHour = 18,
            wateringReminderMinute = 45,
        )
        val current = AppSettings(
            wateringReminderEnabled = false,
            wateringReminderHour = 6,
            wateringReminderMinute = 10,
            notificationPromptDone = true,
        )
        val restored = roundTrip(settings).toAppSettings(current, notificationsAllowed = true)
        assertThat(restored.wateringReminderEnabled).isTrue()
        assertThat(restored.wateringReminderBlockedByPermission).isFalse()
        assertThat(restored.wateringReminderHour).isEqualTo(18)
        assertThat(restored.wateringReminderMinute).isEqualTo(45)
        assertThat(restored.notificationPromptDone).isTrue()
    }

    @Test
    fun backupRoundTripKeepsDisabledReminderAndMidnightTime() {
        val settings = AppSettings(
            wateringReminderEnabled = false,
            wateringReminderHour = 0,
            wateringReminderMinute = 0,
        )
        val restored = roundTrip(settings).toAppSettings(AppSettings(), notificationsAllowed = true)
        assertThat(restored.wateringReminderEnabled).isFalse()
        assertThat(restored.wateringReminderBlockedByPermission).isFalse()
        assertThat(restored.wateringReminderHour).isEqualTo(0)
        assertThat(restored.wateringReminderMinute).isEqualTo(0)
    }

    @Test
    fun restoringEnabledReminderWithoutPermissionKeepsItOff() {
        val backup = roundTrip(
            AppSettings(wateringReminderEnabled = true, wateringReminderHour = 7, wateringReminderMinute = 5),
        )
        val restored = backup.toAppSettings(AppSettings(), notificationsAllowed = false)
        assertThat(restored.wateringReminderEnabled).isFalse()
        assertThat(restored.wateringReminderBlockedByPermission).isTrue()
        assertThat(restored.wateringReminderHour).isEqualTo(7)
        assertThat(restored.wateringReminderMinute).isEqualTo(5)
    }

    @Test
    fun restoringDisabledReminderWithoutPermissionDoesNotMarkItBlocked() {
        val restored = roundTrip(AppSettings(wateringReminderEnabled = false))
            .toAppSettings(AppSettings(), notificationsAllowed = false)
        assertThat(restored.wateringReminderEnabled).isFalse()
        assertThat(restored.wateringReminderBlockedByPermission).isFalse()
    }

    @Test
    fun olderBackupKeepsCurrentReminderSettings() {
        val json = """{"formatVersion":1,"settings":{"morningHour":7,"morningMinute":30}}"""
        val backup = gson.fromJson(json, GroveBackup::class.java).settings
        assertThat(backup.wateringReminderEnabled).isNull()

        val current = AppSettings(
            wateringReminderEnabled = false,
            wateringReminderHour = 12,
            wateringReminderMinute = 30,
        )
        val restored = backup.toAppSettings(current, notificationsAllowed = true)
        assertThat(restored.wateringReminderEnabled).isFalse()
        assertThat(restored.wateringReminderHour).isEqualTo(12)
        assertThat(restored.wateringReminderMinute).isEqualTo(30)

        val defaults = backup.toAppSettings()
        assertThat(defaults.wateringReminderEnabled).isTrue()
        assertThat(defaults.wateringReminderHour).isEqualTo(9)
        assertThat(defaults.wateringReminderMinute).isEqualTo(0)
    }

    @Test
    fun restoredTimeIsClampedToValidRange() {
        val restored = BackupSettings(
            wateringReminderEnabled = true,
            wateringReminderHour = 99,
            wateringReminderMinute = -4,
        ).toAppSettings()
        assertThat(restored.wateringReminderHour).isEqualTo(23)
        assertThat(restored.wateringReminderMinute).isEqualTo(0)
    }

    @Test
    fun permissionChangesReconcileReminderState() {
        val denied = WateringReminderPolicy.reconcile(true, false, notificationsAllowed = false)
        assertThat(denied.enabled).isFalse()
        assertThat(denied.blockedByPermission).isTrue()

        val granted = WateringReminderPolicy.reconcile(
            denied.enabled,
            denied.blockedByPermission,
            notificationsAllowed = true,
        )
        assertThat(granted.enabled).isTrue()
        assertThat(granted.blockedByPermission).isFalse()

        val userOff = WateringReminderPolicy.reconcile(false, false, notificationsAllowed = true)
        assertThat(userOff.enabled).isFalse()
        assertThat(userOff.blockedByPermission).isFalse()
    }

    @Test
    fun initialPermissionIsRequestedOnlyOnceOnAndroid13AndLater() {
        fun ask(sdk: Int = 33, done: Boolean = false, allowed: Boolean = false) =
            WateringReminderPolicy.shouldAskInitialPermission(sdk, done, allowed, reminderWanted = true)

        assertThat(ask()).isTrue()
        assertThat(ask(done = true)).isFalse()
        assertThat(ask(allowed = true)).isFalse()
        assertThat(ask(sdk = 32)).isFalse()
    }
}
