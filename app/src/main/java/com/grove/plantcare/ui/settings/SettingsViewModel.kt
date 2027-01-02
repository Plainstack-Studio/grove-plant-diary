package com.grove.plantcare.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.BuildConfig
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.data.prefs.ThemeMode
import com.grove.plantcare.data.remote.OpenMeteoPlace
import com.grove.plantcare.data.update.UpdateCheckResult
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.work.ReminderScheduler
import com.grove.plantcare.work.WateringReminderController
import com.grove.plantcare.work.WateringReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val apiKey: String = "",
    val apiKeySaved: Boolean = false,
    val locationQuery: String = "",
    val locationResults: List<OpenMeteoPlace> = emptyList(),
    val searching: Boolean = false,
    val message: String? = null,
    val busy: Boolean = false,
    val updateResult: UpdateCheckResult? = null,
    val confirmImportUri: Uri? = null,
)

class SettingsViewModel(
    private val container: AppContainer,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = container.settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )

    private val _ui = MutableStateFlow(
        SettingsUiState(
            apiKey = container.settingsStore.getPlantNetApiKey(),
            apiKeySaved = container.settingsStore.hasPlantNetApiKey(),
        ),
    )
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    val installedVersionLabel: String = "v${BuildConfig.VERSION_NAME.removeSuffix("-debug")}"

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { container.settingsStore.setThemeMode(mode) }
    }

    fun setApiKeyDraft(value: String) {
        _ui.value = _ui.value.copy(apiKey = value, apiKeySaved = false)
    }

    fun saveApiKey() {
        container.settingsStore.setPlantNetApiKey(_ui.value.apiKey)
        _ui.value = _ui.value.copy(
            apiKey = container.settingsStore.getPlantNetApiKey(),
            apiKeySaved = container.settingsStore.hasPlantNetApiKey(),
            message = if (container.settingsStore.hasPlantNetApiKey()) {
                "Pl@ntNet API key saved on this device."
            } else {
                "API key cleared. Photo ID will ask for a key or manual entry."
            },
        )
    }

    fun setMorningTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setMorningTime(hour, minute)
            val current = settings.value
            ReminderScheduler.scheduleAll(
                context = container.appContext,
                morningHour = hour,
                morningMinute = minute,
                eveningEnabled = current.eveningColdAlertsEnabled,
                eveningHour = current.eveningHour,
                eveningMinute = current.eveningMinute,
            )
        }
    }

    fun setEveningAlerts(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            container.settingsStore.setEveningColdAlerts(enabled, current.eveningHour, current.eveningMinute)
            ReminderScheduler.scheduleAll(
                context = container.appContext,
                morningHour = current.morningHour,
                morningMinute = current.morningMinute,
                eveningEnabled = enabled,
                eveningHour = current.eveningHour,
                eveningMinute = current.eveningMinute,
            )
        }
    }

    /** Turns the daily watering reminder on or off and schedules or cancels it. */
    fun setWateringReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            WateringReminderController.setEnabled(container.appContext, enabled)
        }
    }

    fun setWateringReminderBlocked() {
        viewModelScope.launch {
            WateringReminderController.setEnabled(container.appContext, true)
        }
    }

    fun refreshWateringReminder() {
        viewModelScope.launch {
            WateringReminderController.refresh(container.appContext, onlyIfChanged = true)
        }
    }

    fun setWateringReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setWateringReminderTime(hour, minute)
            val current = container.settingsStore.settings.first()
            if (current.wateringReminderEnabled) {
                WateringReminderScheduler.scheduleNext(
                    container.appContext,
                    current.wateringReminderHour,
                    current.wateringReminderMinute,
                )
            }
            _ui.value = _ui.value.copy(
                message = "Watering reminder time saved: %02d:%02d.".format(
                    current.wateringReminderHour,
                    current.wateringReminderMinute,
                ),
            )
        }
    }

    fun setLocationQuery(query: String) {
        _ui.value = _ui.value.copy(locationQuery = query)
    }

    fun searchLocation() {
        val query = _ui.value.locationQuery
        viewModelScope.launch {
            _ui.value = _ui.value.copy(searching = true, message = null)
            val results = container.weatherRepository.searchPlaces(query)
            _ui.value = _ui.value.copy(
                searching = false,
                locationResults = results,
                message = if (results.isEmpty()) "No places found. You can still enter coordinates manually." else null,
            )
        }
    }

    fun applyPlace(place: OpenMeteoPlace) {
        viewModelScope.launch {
            container.settingsStore.setLocation(place.displayName(), place.latitude, place.longitude)
            _ui.value = _ui.value.copy(
                locationResults = emptyList(),
                locationQuery = place.displayName(),
                message = "Location updated. Cold alerts now use this forecast point.",
            )
        }
    }

    fun saveManualLocation(name: String, latitude: String, longitude: String) {
        val lat = latitude.toDoubleOrNull()
        val lon = longitude.toDoubleOrNull()
        if (lat == null || lon == null) {
            _ui.value = _ui.value.copy(message = "Enter valid latitude and longitude.")
            return
        }
        viewModelScope.launch {
            container.settingsStore.setLocation(name, lat, lon)
            _ui.value = _ui.value.copy(message = "Location saved.")
        }
    }

    fun setZone(zone: String) {
        val parsed = UsdaZone.parseOrNull(zone)
        if (parsed == null) {
            _ui.value = _ui.value.copy(message = "Choose a valid USDA zone.")
            return
        }
        viewModelScope.launch {
            container.settingsStore.setUsdaZone(parsed.label)
            _ui.value = _ui.value.copy(
                message = "Growing zone set to ${parsed.label}. Cold warnings will use this zone.",
            )
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(busy = true, message = null)
            runCatching { container.backupRepository.exportTo(uri) }
                .onSuccess { _ui.value = _ui.value.copy(busy = false, message = "Backup exported.") }
                .onFailure { _ui.value = _ui.value.copy(busy = false, message = it.message ?: "Backup export failed.") }
        }
    }

    fun requestImport(uri: Uri) {
        _ui.value = _ui.value.copy(confirmImportUri = uri)
    }

    fun cancelImport() {
        _ui.value = _ui.value.copy(confirmImportUri = null)
    }

    fun confirmImport() {
        val uri = _ui.value.confirmImportUri ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(busy = true, confirmImportUri = null, message = null)
            runCatching { container.backupRepository.importFrom(uri) }
                .onSuccess {
                    _ui.value = _ui.value.copy(
                        busy = false,
                        apiKey = container.settingsStore.getPlantNetApiKey(),
                        apiKeySaved = container.settingsStore.hasPlantNetApiKey(),
                        message = "Backup restored.",
                    )
                    val restored = container.settingsStore.settings.first()
                    if (restored.wateringReminderBlockedByPermission) {
                        _ui.value = _ui.value.copy(
                            message = "Backup restored. The daily watering reminder is off because notifications are not allowed.",
                        )
                    }
                    ReminderScheduler.scheduleAll(
                        context = container.appContext,
                        morningHour = restored.morningHour,
                        morningMinute = restored.morningMinute,
                        eveningEnabled = restored.eveningColdAlertsEnabled,
                        eveningHour = restored.eveningHour,
                        eveningMinute = restored.eveningMinute,
                    )
                }
                .onFailure { _ui.value = _ui.value.copy(busy = false, message = it.message ?: "Backup restore failed.") }
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(busy = true, message = null, updateResult = null)
            runCatching { container.updateRepository.checkForUpdates() }
                .onSuccess { result ->
                    _ui.value = _ui.value.copy(
                        busy = false,
                        updateResult = if (result.upToDate) null else result,
                        message = if (result.upToDate) "You're up to date" else null,
                    )
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        busy = false,
                        message = it.message ?: "Could not check for updates.",
                    )
                }
        }
    }

    fun dismissUpdate() {
        _ui.value = _ui.value.copy(updateResult = null)
    }

    fun installUpdate() {
        val url = _ui.value.updateResult?.apkUrl
        if (url.isNullOrBlank()) {
            _ui.value = _ui.value.copy(message = "This release does not include an APK download.")
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(busy = true)
            runCatching {
                withContext(Dispatchers.IO) {
                    val apk = container.updateRepository.downloadApk(url)
                    container.updateRepository.installApk(apk)
                }
            }.onFailure {
                _ui.value = _ui.value.copy(busy = false, message = it.message ?: "Update download failed.")
            }.onSuccess {
                _ui.value = _ui.value.copy(busy = false, updateResult = null)
            }
        }
    }

    fun exportShowcasePdf() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(busy = true, message = null)
            runCatching {
                val plants = container.plantRepository.getAllPlants()
                val photos = container.database.plantDao().getAllPhotos()
                container.showcasePdfExporter.exportAndShare(plants, photos)
            }.onFailure {
                _ui.value = _ui.value.copy(message = it.message ?: "Could not create the PDF.")
            }
            _ui.value = _ui.value.copy(busy = false)
        }
    }

    fun consumeMessage() {
        _ui.value = _ui.value.copy(message = null)
    }
}
