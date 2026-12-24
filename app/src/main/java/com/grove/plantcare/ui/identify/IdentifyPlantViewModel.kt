package com.grove.plantcare.ui.identify

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.repo.IdentificationMatch
import com.grove.plantcare.data.repo.IdentificationOutcome
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.care.SpeciesSuggestion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class IdentifyStep { CHOICE, CAPTURE, IDENTIFYING, MATCHES, MANUAL }

data class IdentifyPlantUiState(
    val step: IdentifyStep = IdentifyStep.CHOICE,
    val coverPhotoPath: String? = null,
    val photoPath: String? = null,
    val identifying: Boolean = false,
    val matches: List<IdentificationMatch> = emptyList(),
    val missingApiKey: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val suggestions: List<SpeciesSuggestion> = emptyList(),
    val identified: Boolean = false,
)

class IdentifyPlantViewModel(
    private val container: AppContainer,
    private val plantId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(IdentifyPlantUiState())
    val state: StateFlow<IdentifyPlantUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val plant = container.plantRepository.getPlant(plantId)
            _state.value = _state.value.copy(coverPhotoPath = plant?.coverPhotoPath)
        }
    }

    fun startManual() {
        _state.value = _state.value.copy(step = IdentifyStep.MANUAL, error = null, missingApiKey = false)
    }

    fun startPhoto() {
        _state.value = _state.value.copy(step = IdentifyStep.CAPTURE, error = null)
    }

    fun identifyCoverPhoto() {
        val path = _state.value.coverPhotoPath ?: return
        viewModelScope.launch { onPhotoReady(path, persistAsPlantPhoto = false) }
    }

    fun createCaptureTarget() = container.imageStore.createCaptureTarget()

    fun onGalleryUri(uri: Uri) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromUri(uri)
            onPhotoReady(path, persistAsPlantPhoto = true)
        }
    }

    fun onCameraFile(file: File) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromFile(file)
            onPhotoReady(path, persistAsPlantPhoto = true)
        }
    }

    private suspend fun onPhotoReady(path: String, persistAsPlantPhoto: Boolean) {
        if (persistAsPlantPhoto) {
            container.plantRepository.addPhoto(plantId, path)
        }
        _state.value = _state.value.copy(
            photoPath = path,
            step = IdentifyStep.IDENTIFYING,
            identifying = true,
            error = null,
        )
        if (!container.settingsStore.hasPlantNetApiKey()) {
            _state.value = _state.value.copy(
                identifying = false,
                missingApiKey = true,
                step = IdentifyStep.MATCHES,
            )
            return
        }
        when (val outcome = container.identificationRepository.identify(path)) {
            IdentificationOutcome.MissingApiKey -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    missingApiKey = true,
                    step = IdentifyStep.MATCHES,
                )
            }
            IdentificationOutcome.QuotaExceeded -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    error = "Pl@ntNet daily identification limit reached. You can enter the species manually.",
                    step = IdentifyStep.MATCHES,
                )
            }
            is IdentificationOutcome.Failed -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    error = outcome.message,
                    step = IdentifyStep.MATCHES,
                )
            }
            is IdentificationOutcome.Matches -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    matches = outcome.matches,
                    step = IdentifyStep.MATCHES,
                    error = if (outcome.matches.isEmpty()) {
                        "No confident match. Try another photo or enter the species manually."
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun confirmMatch(match: IdentificationMatch) {
        applySpecies(match.scientificName, match.commonNames.firstOrNull().orEmpty())
    }

    fun onQueryChange(query: String) {
        _state.value = _state.value.copy(query = query)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(220)
            val suggestions = if (query.trim().length < 2) {
                emptyList()
            } else {
                container.identificationRepository.autocomplete(query)
            }
            _state.value = _state.value.copy(suggestions = suggestions)
        }
    }

    fun pickSuggestion(suggestion: SpeciesSuggestion) {
        applySpecies(suggestion.scientificName, suggestion.commonName)
    }

    fun applyManualTyped() {
        val typed = _state.value.query.trim()
        if (typed.isBlank()) return
        applySpecies(typed, typed)
    }

    private fun applySpecies(scientific: String, common: String) {
        viewModelScope.launch {
            var guide: CareGuide = container.identificationRepository.matchCare(scientific, common)
            guide = container.identificationRepository.enrichCareNotes(guide)
            container.plantRepository.identifyPlant(
                plantId = plantId,
                scientificName = scientific,
                commonName = common.ifBlank { guide.commonName },
                guide = guide,
            )
            _state.value = _state.value.copy(identified = true)
        }
    }
}
