package com.grove.plantcare.data.backup

import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.local.PlantPhotoEntity
import com.grove.plantcare.data.local.WateringEventEntity
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.data.prefs.ThemeMode
import com.grove.plantcare.domain.reminder.WateringReminderPolicy

data class GroveBackup(
    val formatVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: BackupSettings = BackupSettings(),
    val plantNetApiKey: String = "",
    val plants: List<PlantEntity> = emptyList(),
    val watering: List<WateringEventEntity> = emptyList(),
    val photos: List<BackupPhoto> = emptyList(),
)

data class BackupSettings(
    val themeMode: String = ThemeMode.SYSTEM.name,
    val morningHour: Int = 7,
    val morningMinute: Int = 30,
    val eveningColdAlertsEnabled: Boolean = true,
    val eveningHour: Int = 18,
    val eveningMinute: Int = 0,
    val locationName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val usdaZone: String = "",
    val cachedOvernightLowF: Double? = null,
    val cachedForecastDate: String? = null,
    val cachedForecastFetchedAtMillis: Long? = null,
    // Nullable so backups from before v1.3.0 can be told apart from explicit values.
    val wateringReminderEnabled: Boolean? = null,
    val wateringReminderHour: Int? = null,
    val wateringReminderMinute: Int? = null,
) {
    fun toAppSettings(): AppSettings = toAppSettings(current = null, notificationsAllowed = true)

    /**
     * Restores settings for this device. Older backups without reminder settings
     * keep the reminder settings already on this device. A reminder restored as
     * on stays off when notifications are not allowed.
     */
    fun toAppSettings(current: AppSettings?, notificationsAllowed: Boolean): AppSettings {
        val coordsComplete = latitude != null && longitude != null
        val reminder = WateringReminderPolicy.reconcile(
            enabled = wateringReminderEnabled ?: current?.wateringReminderEnabled ?: true,
            blockedByPermission = wateringReminderEnabled == null && (current?.wateringReminderBlockedByPermission ?: false),
            notificationsAllowed = notificationsAllowed,
        )
        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
            morningHour = morningHour,
            morningMinute = morningMinute,
            eveningColdAlertsEnabled = eveningColdAlertsEnabled,
            eveningHour = eveningHour,
            eveningMinute = eveningMinute,
            locationName = if (coordsComplete) locationName.trim() else "",
            latitude = if (coordsComplete) latitude else null,
            longitude = if (coordsComplete) longitude else null,
            usdaZone = usdaZone.trim(),
            cachedOvernightLowF = cachedOvernightLowF,
            cachedForecastDate = cachedForecastDate,
            cachedForecastFetchedAtMillis = cachedForecastFetchedAtMillis,
            wateringReminderEnabled = reminder.enabled,
            wateringReminderHour = (wateringReminderHour ?: current?.wateringReminderHour ?: 9).coerceIn(0, 23),
            wateringReminderMinute = (wateringReminderMinute ?: current?.wateringReminderMinute ?: 0).coerceIn(0, 59),
            wateringReminderBlockedByPermission = reminder.blockedByPermission,
            notificationPromptDone = current?.notificationPromptDone ?: false,
        )
    }

    companion object {
        fun from(settings: AppSettings) = BackupSettings(
            themeMode = settings.themeMode.name,
            morningHour = settings.morningHour,
            morningMinute = settings.morningMinute,
            eveningColdAlertsEnabled = settings.eveningColdAlertsEnabled,
            eveningHour = settings.eveningHour,
            eveningMinute = settings.eveningMinute,
            locationName = settings.locationName,
            latitude = settings.latitude,
            longitude = settings.longitude,
            usdaZone = settings.usdaZone,
            cachedOvernightLowF = settings.cachedOvernightLowF,
            cachedForecastDate = settings.cachedForecastDate,
            cachedForecastFetchedAtMillis = settings.cachedForecastFetchedAtMillis,
            wateringReminderEnabled = settings.wateringReminderEnabled || settings.wateringReminderBlockedByPermission,
            wateringReminderHour = settings.wateringReminderHour,
            wateringReminderMinute = settings.wateringReminderMinute,
        )
    }
}

data class BackupPhoto(
    val id: Long,
    val plantId: Long,
    val fileName: String,
    val takenAtMillis: Long,
    val originalPath: String? = null,
)

fun PlantPhotoEntity.toBackupPhoto(fileName: String) = BackupPhoto(
    id = id,
    plantId = plantId,
    fileName = fileName,
    takenAtMillis = takenAtMillis,
    originalPath = filePath,
)
