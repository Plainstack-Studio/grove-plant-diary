package com.grove.plantcare.domain.today

import com.grove.plantcare.domain.cold.ColdPlantAlert
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.schedule.RepottingSchedule
import com.grove.plantcare.domain.schedule.WateringSchedule

data class ChecklistPlant(
    val id: Long,
    val displayName: String,
    val scientificName: String,
    val status: PlantStatus,
    val lastWateredEpochDay: Long?,
    val wateringIntervalDays: Int,
    val addedEpochDay: Long,
    val nextWateringEpochDay: Long,
    val repotReminderEnabled: Boolean,
    val lastRepottedEpochDay: Long?,
    val repotIntervalMonths: Int,
)

data class WateringChecklistItem(
    val plantId: Long,
    val displayName: String,
    val scientificName: String,
    val daysOverdue: Long,
)

data class RepotChecklistItem(
    val plantId: Long,
    val displayName: String,
    val scientificName: String,
)

data class TodayChecklist(
    val watering: List<WateringChecklistItem>,
    val repotting: List<RepotChecklistItem>,
    val coldAlerts: List<ColdPlantAlert>,
) {
    val isEmpty: Boolean
        get() = watering.isEmpty() && repotting.isEmpty() && coldAlerts.isEmpty()
}

object TodayChecklistBuilder {
    fun build(
        plants: List<ChecklistPlant>,
        todayEpochDay: Long,
        coldAlerts: List<ColdPlantAlert>,
    ): TodayChecklist {
        val active = plants.filter { it.status.isActive }
        val watering = active.mapNotNull { plant ->
            val dueDay = plant.nextWateringEpochDay.takeIf { it > 0 }
                ?: WateringSchedule.nextDueEpochDay(
                    plant.lastWateredEpochDay,
                    plant.wateringIntervalDays,
                    plant.addedEpochDay,
                )
            if (!WateringSchedule.isDue(todayEpochDay, dueDay)) return@mapNotNull null
            WateringChecklistItem(
                plantId = plant.id,
                displayName = plant.displayName,
                scientificName = plant.scientificName,
                daysOverdue = todayEpochDay - dueDay,
            )
        }.sortedWith(compareByDescending<WateringChecklistItem> { it.daysOverdue }.thenBy { it.displayName })

        val repotting = active.mapNotNull { plant ->
            val due = RepottingSchedule.isDue(
                enabled = plant.repotReminderEnabled,
                lastRepottedEpochDay = plant.lastRepottedEpochDay,
                addedEpochDay = plant.addedEpochDay,
                intervalMonths = plant.repotIntervalMonths,
                todayEpochDay = todayEpochDay,
            )
            if (!due) return@mapNotNull null
            RepotChecklistItem(
                plantId = plant.id,
                displayName = plant.displayName,
                scientificName = plant.scientificName,
            )
        }.sortedBy { it.displayName.lowercase() }

        val activeIds = active.map { it.id }.toSet()
        return TodayChecklist(
            watering = watering,
            repotting = repotting,
            coldAlerts = coldAlerts.filter { it.plantId in activeIds },
        )
    }
}
