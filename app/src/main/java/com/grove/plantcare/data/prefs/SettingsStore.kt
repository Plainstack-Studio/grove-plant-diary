package com.grove.plantcare.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.domain.weather.WeatherLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "grove_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
    val wateringReminderEnabled: Boolean = true,
    val wateringReminderHour: Int = 9,
    val wateringReminderMinute: Int = 0,
    val wateringReminderBlockedByPermission: Boolean = false,
    val notificationPromptDone: Boolean = false,
) {
    val hasLocation: Boolean
        get() = latitude != null && longitude != null

    val hasZone: Boolean
        get() = usdaZone.isNotBlank()

    val coldChecksReady: Boolean
        get() = hasLocation && hasZone

    val location: WeatherLocation?
        get() {
            val lat = latitude ?: return null
            val lon = longitude ?: return null
            return WeatherLocation(locationName.ifBlank { "Saved location" }, lat, lon)
        }

    val zone: UsdaZone?
        get() = usdaZone.takeIf { it.isNotBlank() }?.let { runCatching { UsdaZone.parse(it) }.getOrNull() }
}

class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val morningHourKey = intPreferencesKey("morning_hour")
    private val morningMinuteKey = intPreferencesKey("morning_minute")
    private val eveningEnabledKey = booleanPreferencesKey("evening_cold_enabled")
    private val eveningHourKey = intPreferencesKey("evening_hour")
    private val eveningMinuteKey = intPreferencesKey("evening_minute")
    private val locationNameKey = stringPreferencesKey("location_name")
    private val latitudeKey = doublePreferencesKey("latitude")
    private val longitudeKey = doublePreferencesKey("longitude")
    private val zoneKey = stringPreferencesKey("usda_zone")
    private val cachedLowKey = doublePreferencesKey("cached_overnight_low_f")
    private val cachedDateKey = stringPreferencesKey("cached_forecast_date")
    private val cachedFetchedKey = stringPreferencesKey("cached_forecast_fetched")
    private val wateringReminderEnabledKey = booleanPreferencesKey("watering_reminder_enabled")
    private val wateringReminderHourKey = intPreferencesKey("watering_reminder_hour")
    private val wateringReminderMinuteKey = intPreferencesKey("watering_reminder_minute")
    private val wateringReminderBlockedKey = booleanPreferencesKey("watering_reminder_blocked")
    private val notificationPromptDoneKey = booleanPreferencesKey("notification_prompt_done")

    private val secretPrefs: SharedPreferences by lazy { createSecretPrefs(context) }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM),
            morningHour = prefs[morningHourKey] ?: 7,
            morningMinute = prefs[morningMinuteKey] ?: 30,
            eveningColdAlertsEnabled = prefs[eveningEnabledKey] ?: true,
            eveningHour = prefs[eveningHourKey] ?: 18,
            eveningMinute = prefs[eveningMinuteKey] ?: 0,
            locationName = prefs[locationNameKey].orEmpty(),
            latitude = prefs[latitudeKey],
            longitude = prefs[longitudeKey],
            usdaZone = prefs[zoneKey].orEmpty(),
            cachedOvernightLowF = prefs[cachedLowKey],
            cachedForecastDate = prefs[cachedDateKey],
            cachedForecastFetchedAtMillis = prefs[cachedFetchedKey]?.toLongOrNull(),
            wateringReminderEnabled = prefs[wateringReminderEnabledKey] ?: true,
            wateringReminderHour = prefs[wateringReminderHourKey] ?: 9,
            wateringReminderMinute = prefs[wateringReminderMinuteKey] ?: 0,
            wateringReminderBlockedByPermission = prefs[wateringReminderBlockedKey] ?: false,
            notificationPromptDone = prefs[notificationPromptDoneKey] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setMorningTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[morningHourKey] = hour.coerceIn(0, 23)
            it[morningMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setEveningColdAlerts(enabled: Boolean, hour: Int = 18, minute: Int = 0) {
        context.settingsDataStore.edit {
            it[eveningEnabledKey] = enabled
            it[eveningHourKey] = hour.coerceIn(0, 23)
            it[eveningMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setWateringReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[wateringReminderEnabledKey] = enabled
            it[wateringReminderBlockedKey] = false
        }
    }

    suspend fun setWateringReminderState(enabled: Boolean, blockedByPermission: Boolean) {
        context.settingsDataStore.edit {
            it[wateringReminderEnabledKey] = enabled
            it[wateringReminderBlockedKey] = blockedByPermission
        }
    }

    suspend fun markNotificationPromptDone() {
        context.settingsDataStore.edit { it[notificationPromptDoneKey] = true }
    }

    suspend fun setWateringReminderTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[wateringReminderHourKey] = hour.coerceIn(0, 23)
            it[wateringReminderMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setLocation(name: String, latitude: Double, longitude: Double) {
        context.settingsDataStore.edit {
            it[locationNameKey] = name.trim().ifBlank { "Saved location" }
            it[latitudeKey] = latitude.coerceIn(-90.0, 90.0)
            it[longitudeKey] = longitude.coerceIn(-180.0, 180.0)
        }
    }

    suspend fun setUsdaZone(zone: String) {
        val parsed = runCatching { UsdaZone.parse(zone) }.getOrNull() ?: return
        context.settingsDataStore.edit { it[zoneKey] = parsed.label }
    }

    suspend fun restoreSettings(settings: AppSettings) {
        context.settingsDataStore.edit {
            it[themeKey] = settings.themeMode.name
            it[morningHourKey] = settings.morningHour.coerceIn(0, 23)
            it[morningMinuteKey] = settings.morningMinute.coerceIn(0, 59)
            it[eveningEnabledKey] = settings.eveningColdAlertsEnabled
            it[eveningHourKey] = settings.eveningHour.coerceIn(0, 23)
            it[eveningMinuteKey] = settings.eveningMinute.coerceIn(0, 59)
            it[wateringReminderEnabledKey] = settings.wateringReminderEnabled
            it[wateringReminderHourKey] = settings.wateringReminderHour.coerceIn(0, 23)
            it[wateringReminderMinuteKey] = settings.wateringReminderMinute.coerceIn(0, 59)
            it[wateringReminderBlockedKey] = settings.wateringReminderBlockedByPermission
            val lat = settings.latitude
            val lon = settings.longitude
            if (lat != null && lon != null) {
                it[locationNameKey] = settings.locationName.trim().ifBlank { "Saved location" }
                it[latitudeKey] = lat.coerceIn(-90.0, 90.0)
                it[longitudeKey] = lon.coerceIn(-180.0, 180.0)
            } else {
                it.remove(locationNameKey)
                it.remove(latitudeKey)
                it.remove(longitudeKey)
                it.remove(cachedLowKey)
                it.remove(cachedDateKey)
                it.remove(cachedFetchedKey)
            }
            val restoredZone = settings.usdaZone.takeIf { zone -> zone.isNotBlank() }
                ?.let { zone -> runCatching { UsdaZone.parse(zone).label }.getOrNull() }
            if (restoredZone != null) {
                it[zoneKey] = restoredZone
            } else {
                it.remove(zoneKey)
            }
            settings.cachedOvernightLowF?.let { low -> it[cachedLowKey] = low }
            settings.cachedForecastDate?.let { date -> it[cachedDateKey] = date }
            settings.cachedForecastFetchedAtMillis?.let { fetched -> it[cachedFetchedKey] = fetched.toString() }
        }
    }

    suspend fun cacheForecast(overnightLowF: Double, forecastDate: String, fetchedAtMillis: Long) {
        context.settingsDataStore.edit { prefs ->
            val sameLow = prefs[cachedLowKey] == overnightLowF
            val sameDate = prefs[cachedDateKey] == forecastDate
            if (sameLow && sameDate) return@edit
            prefs[cachedLowKey] = overnightLowF
            prefs[cachedDateKey] = forecastDate
            prefs[cachedFetchedKey] = fetchedAtMillis.toString()
        }
    }

    fun getPlantNetApiKey(): String = secretPrefs.getString(KEY_PLANTNET, "").orEmpty()

    fun setPlantNetApiKey(key: String) {
        secretPrefs.edit().putString(KEY_PLANTNET, key.trim()).apply()
    }

    fun hasPlantNetApiKey(): Boolean = getPlantNetApiKey().isNotBlank()

    private fun createSecretPrefs(context: Context): SharedPreferences {
        return try {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "grove_secrets",
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Exception) {
            context.getSharedPreferences("grove_secrets_fallback", Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val KEY_PLANTNET = "plantnet_api_key"
    }
}
