package com.grove.plantcare.ui.add

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.repo.IdentificationMatch
import com.grove.plantcare.data.repo.IdentificationOutcome
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.care.SpeciesSuggestion
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.schedule.PlacementWatering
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
    val photoRevision: Long = 0L,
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
    val unknown: Boolean = false,
    val placement: PlantPlacement = PlantPlacement.OUTDOOR,
    val outdoorWateringIntervalDays: Int = CareGuide.DEFAULT.wateringIntervalDays,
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

    fun startUnknown() {
        applyUnknown()
    }

    fun createCaptureTarget() = container.imageStore.createCaptureTarget()

    fun onGalleryUri(uri: Uri) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromUri(uri)
            if (_state.value.step == AddStep.CONFIRM) {
                _state.value = _state.value.copy(photoPath = path, photoRevision = 0L)
            } else {
                onPhotoReady(path)
            }
        }
    }

    fun onCameraFile(file: File) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromFile(file)
            if (_state.value.step == AddStep.CONFIRM) {
                _state.value = _state.value.copy(photoPath = path, photoRevision = 0L)
            } else {
                onPhotoReady(path)
            }
        }
    }

    fun rotatePhoto() {
        val path = _state.value.photoPath ?: return
        viewModelScope.launch {
            container.imageStore.rotateClockwise90(path)
            _state.value = _state.value.copy(photoRevision = _state.value.photoRevision + 1)
        }
    }

    private suspend fun onPhotoReady(path: String) {
        _state.value = _state.value.copy(
            photoPath = path,
            photoRevision = 0L,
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
                    error = "Pl@ntNet daily identification limit reached. You can enter the species manually or save this plant as Unknown.",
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
                        "No confident match. Try another photo, enter the species manually, or save as Unknown."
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

    private fun applyUnknown() {
        val placement = _state.value.placement
        val outdoor = CareGuide.DEFAULT.wateringIntervalDays
        _state.value = _state.value.copy(
            unknown = true,
            scientificName = UnknownPlant.SCIENTIFIC_NAME,
            commonName = UnknownPlant.COMMON_NAME,
            outdoorWateringIntervalDays = outdoor,
            guide = CareGuide.DEFAULT.copy(
                wateringIntervalDays = PlacementWatering.intervalForPlacement(outdoor, placement),
            ),
            step = AddStep.CONFIRM,
            error = null,
        )
    }

    private fun applySpecies(scientific: String, common: String) {
        viewModelScope.launch {
            var guide = container.identificationRepository.matchCare(scientific, common)
            guide = container.identificationRepository.enrichCareNotes(guide)
            val placement = _state.value.placement
            val outdoor = guide.wateringIntervalDays
            _state.value = _state.value.copy(
                unknown = false,
                scientificName = scientific,
                commonName = common.ifBlank { guide.commonName },
                outdoorWateringIntervalDays = outdoor,
                guide = guide.copy(
                    wateringIntervalDays = PlacementWatering.intervalForPlacement(outdoor, placement),
                ),
                step = AddStep.CONFIRM,
            )
        }
    }

    fun setNickname(value: String) {
        _state.value = _state.value.copy(nickname = value)
    }

    fun setPlacement(placement: PlantPlacement) {
        val current = _state.value
        if (current.placement == placement) return
        val rewritten = PlacementWatering.rewriteOnPlacementChange(
            currentIntervalDays = current.guide.wateringIntervalDays,
            from = current.placement,
            to = placement,
        )
        _state.value = current.copy(
            placement = placement,
            guide = current.guide.copy(wateringIntervalDays = rewritten),
        )
    }

    fun updateGuide(guide: CareGuide) {
        _state.value = _state.value.copy(guide = guide)
    }

    fun save() {
        val current = _state.value
        if (!current.unknown && current.scientificName.isBlank() && current.commonName.isBlank()) return
        viewModelScope.launch {
            _state.value = current.copy(saving = true)
            val id = container.plantRepository.addPlant(
                nickname = current.nickname,
                scientificName = if (current.unknown) UnknownPlant.SCIENTIFIC_NAME else current.scientificName.ifBlank { current.commonName },
                commonName = if (current.unknown) UnknownPlant.COMMON_NAME else current.commonName.ifBlank { current.scientificName },
                coverPhotoPath = current.photoPath,
                guide = current.guide,
                placement = current.placement,
            )
            _state.value = _state.value.copy(saving = false, savedPlantId = id)
        }
    }
}
