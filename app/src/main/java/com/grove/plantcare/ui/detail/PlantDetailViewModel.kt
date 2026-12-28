package com.grove.plantcare.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.local.PlantPhotoEntity
import com.grove.plantcare.data.local.WateringEventEntity
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.propagation.PropagationGuide
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.profile.ProfileSectionVisibility
import com.grove.plantcare.domain.profile.ProfileSections
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class PlantDetailUiState(
    val plant: PlantEntity? = null,
    val watering: List<WateringEventEntity> = emptyList(),
    val photos: List<PlantPhotoEntity> = emptyList(),
    val photoRevision: Long = 0L,
    val sections: ProfileSectionVisibility = ProfileSections.visibility(0, null, 0, PlantStatus.ACTIVE),
    val propagation: PropagationGuide? = null,
)

class PlantDetailViewModel(
    private val container: AppContainer,
    private val plantId: Long,
) : ViewModel() {
    private val photoRevision = MutableStateFlow(0L)

    val state: StateFlow<PlantDetailUiState> = combine(
        container.plantRepository.observePlant(plantId),
        container.plantRepository.observeWatering(plantId),
        container.plantRepository.observePhotos(plantId),
        photoRevision,
    ) { plant, watering, photos, revision ->
        val status = PlantStatus.fromStorage(plant?.status)
        PlantDetailUiState(
            plant = plant,
            watering = watering,
            photos = photos,
            photoRevision = revision,
            sections = ProfileSections.visibility(
                wateringEventCount = watering.size,
                notes = plant?.notes,
                photoCount = photos.size,
                status = status,
            ),
            propagation = plant?.let {
                container.propagationCatalog.find(it.scientificName, it.commonName)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlantDetailUiState())

    fun createCaptureTarget() = container.imageStore.createCaptureTarget()

    fun markWatered() {
        viewModelScope.launch { container.plantRepository.markWatered(plantId, source = "detail") }
    }

    fun saveNickname(nickname: String) {
        viewModelScope.launch { container.plantRepository.updateNickname(plantId, nickname) }
    }

    fun saveNotes(notes: String) {
        viewModelScope.launch { container.plantRepository.updateNotes(plantId, notes) }
    }

    fun saveCare(
        sunlight: String,
        wateringIntervalDays: Int,
        fertilizerSchedule: String,
        minSafeTempF: Double,
        minHardyZone: String,
        careNotes: String,
    ) {
        viewModelScope.launch {
            container.plantRepository.updateCare(
                plantId,
                sunlight,
                wateringIntervalDays,
                fertilizerSchedule,
                minSafeTempF,
                minHardyZone,
                careNotes,
            )
        }
    }

    fun setPlacement(placement: PlantPlacement) {
        viewModelScope.launch { container.plantRepository.updatePlacement(plantId, placement) }
    }

    fun saveRepot(enabled: Boolean, months: Int, lastRepotted: LocalDate?) {
        viewModelScope.launch {
            container.plantRepository.updateRepotSettings(
                plantId,
                enabled,
                months,
                lastRepotted?.toEpochDay(),
            )
        }
    }

    fun markRepotted() {
        viewModelScope.launch { container.plantRepository.markRepotted(plantId) }
    }

    fun markStatus(status: PlantStatus, date: LocalDate?, note: String?) {
        viewModelScope.launch { container.plantRepository.markStatus(plantId, status, date, note) }
    }

    fun addPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromUri(uri)
            container.plantRepository.addPhoto(plantId, path)
        }
    }

    fun addPhotoFromFile(file: File) {
        viewModelScope.launch {
            val path = container.imageStore.persistFromFile(file)
            container.plantRepository.addPhoto(plantId, path)
        }
    }

    fun rotatePhoto(path: String) {
        viewModelScope.launch {
            container.plantRepository.rotatePhoto(path)
            photoRevision.value = photoRevision.value + 1
        }
    }

    fun deletePlant(onDeleted: () -> Unit) {
        viewModelScope.launch {
            container.plantRepository.deletePlant(plantId)
            onDeleted()
        }
    }
}
