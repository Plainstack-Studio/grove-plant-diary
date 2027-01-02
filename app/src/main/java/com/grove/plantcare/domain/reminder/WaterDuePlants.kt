package com.grove.plantcare.domain.reminder

import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.today.ChecklistPlant
import com.grove.plantcare.domain.today.TodayChecklistBuilder
import com.grove.plantcare.domain.today.WateringChecklistItem

/**
 * Plants that need water today, using the same watering-due logic as the Today
 * checklist: active plants whose next watering day is today or earlier.
 * Watering only; no weather or fertilizer input.
 */
object WaterDuePlants {
    fun from(plants: List<PlantEntity>, todayEpochDay: Long): List<WateringChecklistItem> {
        val checklistPlants = plants.map { plant ->
            ChecklistPlant(
                id = plant.id,
                displayName = DisplayName.primary(plant.nickname, plant.commonName, plant.scientificName),
                scientificName = plant.scientificName,
                status = PlantStatus.fromStorage(plant.status),
                lastWateredEpochDay = plant.lastWateredEpochDay,
                wateringIntervalDays = plant.wateringIntervalDays,
                addedEpochDay = plant.addedEpochDay,
                nextWateringEpochDay = plant.nextWateringEpochDay,
                repotReminderEnabled = plant.repotReminderEnabled,
                lastRepottedEpochDay = plant.lastRepottedEpochDay,
                repotIntervalMonths = plant.repotIntervalMonths,
            )
        }
        return TodayChecklistBuilder.build(checklistPlants, todayEpochDay, emptyList()).watering
    }
}
