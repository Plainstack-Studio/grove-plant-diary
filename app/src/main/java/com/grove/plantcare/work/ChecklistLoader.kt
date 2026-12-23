package com.grove.plantcare.work

import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.data.repo.OvernightForecast
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.today.ChecklistPlant
import com.grove.plantcare.domain.today.TodayChecklist
import com.grove.plantcare.domain.today.TodayChecklistBuilder
import kotlinx.coroutines.flow.first
import java.time.LocalDate

data class LoadedChecklist(
    val settings: AppSettings,
    val forecast: OvernightForecast?,
    val checklist: TodayChecklist,
    val plants: List<PlantEntity>,
)

object ChecklistLoader {
    suspend fun load(container: AppContainer, today: LocalDate = LocalDate.now()): LoadedChecklist {
        val settings = container.settingsStore.settings.first()
        val plants = container.plantRepository.getAllPlants()
        val forecast = if (settings.coldChecksReady) {
            container.weatherRepository.refreshForecast(settings)
        } else {
            null
        }
        val cold = if (forecast != null && settings.coldChecksReady) {
            container.weatherRepository.evaluate(settings, forecast, plants)?.plants.orEmpty()
        } else {
            emptyList()
        }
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
        val checklist = TodayChecklistBuilder.build(checklistPlants, today.toEpochDay(), cold)
        return LoadedChecklist(settings, forecast, checklist, plants)
    }
}
