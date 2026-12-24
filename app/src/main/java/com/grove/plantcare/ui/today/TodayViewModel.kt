package com.grove.plantcare.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.data.repo.OvernightForecast
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.today.TodayChecklist
import com.grove.plantcare.work.ChecklistLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodayUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val forecast: OvernightForecast? = null,
    val checklist: TodayChecklist = TodayChecklist(emptyList(), emptyList(), emptyList()),
    val plantCount: Int = 0,
    val error: String? = null,
)

class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            container.plantRepository.observePlants().collect {
                refresh(showSpinner = false)
            }
        }
        viewModelScope.launch {
            var lastKey: String? = null
            container.settingsStore.settings.collect { settings ->
                val key = "${settings.locationName}|${settings.latitude}|${settings.longitude}|${settings.usdaZone}"
                if (lastKey != null && lastKey != key) {
                    refresh(showSpinner = false)
                }
                lastKey = key
            }
        }
    }

    fun refresh(showSpinner: Boolean = true) {
        viewModelScope.launch {
            if (showSpinner) _state.update { it.copy(loading = true, error = null) }
            runCatching { ChecklistLoader.load(container) }
                .onSuccess { loaded ->
                    _state.value = TodayUiState(
                        loading = false,
                        settings = loaded.settings,
                        forecast = loaded.forecast,
                        checklist = loaded.checklist,
                        plantCount = loaded.plants.count { it.status == "ACTIVE" },
                    )
                }
                .onFailure { err ->
                    _state.update { it.copy(loading = false, error = err.message) }
                }
        }
    }

    fun markWatered(plantId: Long) {
        viewModelScope.launch {
            container.plantRepository.markWatered(plantId, source = "checklist")
            refresh(showSpinner = false)
        }
    }

    fun snoozeWatering(plantId: Long) {
        viewModelScope.launch {
            container.plantRepository.snoozeWatering(plantId)
            refresh(showSpinner = false)
        }
    }

    fun markRepotted(plantId: Long) {
        viewModelScope.launch {
            container.plantRepository.markRepotted(plantId)
            refresh(showSpinner = false)
        }
    }
}
