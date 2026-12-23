package com.grove.plantcare.data.repo

import com.grove.plantcare.data.local.PlantDao
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.local.PlantPhotoEntity
import com.grove.plantcare.data.local.WateringEventEntity
import com.grove.plantcare.data.media.ImageStore
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.schedule.RepottingSchedule
import com.grove.plantcare.domain.schedule.WateringSchedule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class PlantRepository(
    private val dao: PlantDao,
    private val imageStore: ImageStore,
) {
    fun observePlants(): Flow<List<PlantEntity>> = dao.observePlants()
    fun observePlant(id: Long): Flow<PlantEntity?> = dao.observePlant(id)
    fun observeWatering(plantId: Long): Flow<List<WateringEventEntity>> = dao.observeWatering(plantId)
    fun observePhotos(plantId: Long): Flow<List<PlantPhotoEntity>> = dao.observePhotos(plantId)

    suspend fun getPlant(id: Long) = dao.getPlant(id)
    suspend fun getActivePlants() = dao.getActivePlants()
    suspend fun getAllPlants() = dao.getAllPlants()

    suspend fun addPlant(
        nickname: String?,
        scientificName: String,
        commonName: String,
        coverPhotoPath: String?,
        guide: CareGuide,
        today: LocalDate = LocalDate.now(),
    ): Long {
        val now = System.currentTimeMillis()
        val added = today.toEpochDay()
        val interval = WateringSchedule.sanitizedIntervalDays(guide.wateringIntervalDays)
        val plant = PlantEntity(
            nickname = nickname?.trim()?.ifBlank { null },
            scientificName = scientificName.trim(),
            commonName = commonName.trim().ifBlank { scientificName.trim() },
            coverPhotoPath = coverPhotoPath,
            sunlight = guide.sunlight,
            wateringIntervalDays = interval,
            fertilizerSchedule = guide.fertilizerSchedule,
            minSafeTempF = guide.minSafeTempF,
            minHardyZone = guide.minHardyZone,
            careNotes = guide.careNotes,
            lastWateredEpochDay = added,
            nextWateringEpochDay = WateringSchedule.nextDueAfterWatering(added, interval),
            addedEpochDay = added,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        val id = dao.insertPlant(plant)
        if (!coverPhotoPath.isNullOrBlank()) {
            dao.insertPhoto(
                PlantPhotoEntity(
                    plantId = id,
                    filePath = coverPhotoPath,
                    takenAtMillis = now,
                ),
            )
        }
        return id
    }

    suspend fun updatePlant(plant: PlantEntity) {
        dao.updatePlant(plant.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun updateNickname(plantId: Long, nickname: String?) {
        val plant = dao.getPlant(plantId) ?: return
        dao.updatePlant(
            plant.copy(
                nickname = nickname?.trim()?.ifBlank { null },
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateCare(
        plantId: Long,
        sunlight: String,
        wateringIntervalDays: Int,
        fertilizerSchedule: String,
        minSafeTempF: Double,
        minHardyZone: String,
        careNotes: String,
    ) {
        val plant = dao.getPlant(plantId) ?: return
        val interval = WateringSchedule.sanitizedIntervalDays(wateringIntervalDays)
        val next = WateringSchedule.nextDueEpochDay(
            lastWateredEpochDay = plant.lastWateredEpochDay,
            intervalDays = interval,
            addedEpochDay = plant.addedEpochDay,
        )
        dao.updatePlant(
            plant.copy(
                sunlight = sunlight.trim(),
                wateringIntervalDays = interval,
                fertilizerSchedule = fertilizerSchedule.trim(),
                minSafeTempF = minSafeTempF,
                minHardyZone = minHardyZone.trim(),
                careNotes = careNotes.trim(),
                nextWateringEpochDay = next,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateNotes(plantId: Long, notes: String) {
        val plant = dao.getPlant(plantId) ?: return
        dao.updatePlant(plant.copy(notes = notes.trim(), updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun updateRepotSettings(
        plantId: Long,
        enabled: Boolean,
        intervalMonths: Int,
        lastRepottedEpochDay: Long?,
    ) {
        val plant = dao.getPlant(plantId) ?: return
        dao.updatePlant(
            plant.copy(
                repotReminderEnabled = enabled,
                repotIntervalMonths = RepottingSchedule.sanitizedIntervalMonths(intervalMonths),
                lastRepottedEpochDay = lastRepottedEpochDay ?: plant.lastRepottedEpochDay ?: plant.addedEpochDay,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun markWatered(plantId: Long, source: String = "manual", today: LocalDate = LocalDate.now()) {
        val plant = dao.getPlant(plantId) ?: return
        if (!PlantStatus.fromStorage(plant.status).isActive) return
        val day = today.toEpochDay()
        dao.markWatered(
            plant = plant,
            wateredEpochDay = day,
            wateredAtMillis = System.currentTimeMillis(),
            nextDueEpochDay = WateringSchedule.nextDueAfterWatering(day, plant.wateringIntervalDays),
            source = source,
        )
    }

    suspend fun markRepotted(plantId: Long, today: LocalDate = LocalDate.now()) {
        val plant = dao.getPlant(plantId) ?: return
        dao.updatePlant(
            plant.copy(
                lastRepottedEpochDay = today.toEpochDay(),
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun markStatus(plantId: Long, status: PlantStatus, date: LocalDate?, note: String?) {
        val plant = dao.getPlant(plantId) ?: return
        dao.updatePlant(
            plant.copy(
                status = status.name,
                statusEpochDay = date?.toEpochDay(),
                statusNote = note?.trim()?.ifBlank { null },
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addPhoto(plantId: Long, path: String) {
        val plant = dao.getPlant(plantId) ?: return
        dao.insertPhoto(
            PlantPhotoEntity(
                plantId = plantId,
                filePath = path,
                takenAtMillis = System.currentTimeMillis(),
            ),
        )
        if (plant.coverPhotoPath.isNullOrBlank()) {
            dao.updatePlant(plant.copy(coverPhotoPath = path, updatedAtMillis = System.currentTimeMillis()))
        }
    }

    suspend fun deletePlant(plantId: Long) {
        val plant = dao.getPlant(plantId) ?: return
        imageStore.delete(plant.coverPhotoPath)
        dao.deletePlant(plantId)
    }

    fun displayName(plant: PlantEntity): String =
        DisplayName.primary(plant.nickname, plant.commonName, plant.scientificName)
}
