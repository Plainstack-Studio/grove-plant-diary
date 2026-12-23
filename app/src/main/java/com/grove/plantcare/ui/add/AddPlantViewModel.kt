package com.grove.plantcare.ui.add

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

enum class AddStep { CHOICE, CAPTURE, IDENTIFYING, MATCHES, MANUAL, CONFIRM }

data class AddPlantUiState(
    val step: AddStep = AddStep.CHOICE,
    val photoPath: String? = null,
    val identifying: Boolean = false,
    val matches: List<IdentificationMatch> = emptyList(),
    val projectUsed: String? = null,
    val missingApiKey: Boolean = false,
    val error: String? = null,
    val query: String = "",
    val suggestions: List<SpeciesSuggestion> = emptyList(),
    val scientificName: String = "",
    val commonName: String = "",
    val nickname: String = "",
    val guide: CareGuide = CareGuide.DEFAULT,
    val saving: Boolean = false,
    val savedPlantId: Long? = null,
)

class AddPlantViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(AddPlantUiState())
    val state: StateFlow<AddPlantUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    fun reset() {
        _state.value = AddPlantUiState()
    }

    fun startManual() {
        _state.value = _state.value.copy(step = AddStep.MANUAL, error = null, missingApiKey = false)
    }

    fun startPhoto() {
        _state.value = _state.value.copy(step = AddStep.CAPTURE, error = null)
    }

    fun createCaptureTarget() = container.imageStore.createCaptureTarget()

    fun onGalleryUri(uri: Uri) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromUri(uri)
            onPhotoReady(path)
        }
    }

    fun onCameraFile(file: File) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromFile(file)
            onPhotoReady(path)
        }
    }

    private suspend fun onPhotoReady(path: String) {
        _state.value = _state.value.copy(
            photoPath = path,
            step = AddStep.IDENTIFYING,
            identifying = true,
            error = null,
        )
        if (!container.settingsStore.hasPlantNetApiKey()) {
            _state.value = _state.value.copy(
                identifying = false,
                missingApiKey = true,
                step = AddStep.MATCHES,
            )
            return
        }
        when (val outcome = container.identificationRepository.identify(path)) {
            IdentificationOutcome.MissingApiKey -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    missingApiKey = true,
                    step = AddStep.MATCHES,
                )
            }
            IdentificationOutcome.QuotaExceeded -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    error = "Pl@ntNet daily identification limit reached. You can enter the species manually.",
                    step = AddStep.MATCHES,
                )
            }
            is IdentificationOutcome.Failed -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    error = outcome.message,
                    step = AddStep.MATCHES,
                )
            }
            is IdentificationOutcome.Matches -> {
                _state.value = _state.value.copy(
                    identifying = false,
                    matches = outcome.matches,
                    projectUsed = outcome.projectUsed,
                    step = AddStep.MATCHES,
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
        val common = match.commonNames.firstOrNull().orEmpty()
        applySpecies(match.scientificName, common)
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
            var guide = container.identificationRepository.matchCare(scientific, common)
            guide = container.identificationRepository.enrichCareNotes(guide)
            _state.value = _state.value.copy(
                scientificName = scientific,
                commonName = common.ifBlank { guide.commonName },
                guide = guide,
                step = AddStep.CONFIRM,
            )
        }
    }

    fun setNickname(value: String) {
        _state.value = _state.value.copy(nickname = value)
    }

    fun updateGuide(guide: CareGuide) {
        _state.value = _state.value.copy(guide = guide)
    }

    fun save() {
        val current = _state.value
        if (current.scientificName.isBlank() && current.commonName.isBlank()) return
        viewModelScope.launch {
            _state.value = current.copy(saving = true)
            val id = container.plantRepository.addPlant(
                nickname = current.nickname,
                scientificName = current.scientificName.ifBlank { current.commonName },
                commonName = current.commonName.ifBlank { current.scientificName },
                coverPhotoPath = current.photoPath,
                guide = current.guide,
            )
            _state.value = _state.value.copy(saving = false, savedPlantId = id)
        }
    }
}
