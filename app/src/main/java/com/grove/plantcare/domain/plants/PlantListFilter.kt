package com.grove.plantcare.domain.plants

import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.schedule.WateringSchedule

enum class PlantStatusFilter { ACTIVE, ARCHIVED }

enum class PlantTagFilter { ALL, INDOOR, OUTDOOR, UNKNOWN, DUE }

data class PlantListItem(
    val nickname: String?,
    val commonName: String,
    val scientificName: String,
    val status: String,
    val placement: String?,
    val nextWateringEpochDay: Long,
)

object PlantListFilter {
    fun matches(
        plant: PlantListItem,
        statusFilter: PlantStatusFilter,
        tagFilter: PlantTagFilter,
        query: String,
        todayEpochDay: Long,
    ): Boolean {
        val status = PlantStatus.fromStorage(plant.status)
        val matchesStatus = when (statusFilter) {
            PlantStatusFilter.ACTIVE -> status.isActive
            PlantStatusFilter.ARCHIVED -> !status.isActive
        }
        if (!matchesStatus) return false

        val placement = PlantPlacement.fromStorage(plant.placement)
        val matchesTag = when (tagFilter) {
            PlantTagFilter.ALL -> true
            PlantTagFilter.INDOOR -> placement.isIndoor
            PlantTagFilter.OUTDOOR -> !placement.isIndoor
            PlantTagFilter.UNKNOWN -> UnknownPlant.isUnknown(plant.scientificName, plant.commonName)
            PlantTagFilter.DUE -> status.isActive && WateringSchedule.isDue(todayEpochDay, plant.nextWateringEpochDay)
        }
        if (!matchesTag) return false

        val haystack = listOfNotNull(
            plant.nickname,
            plant.commonName,
            plant.scientificName,
            placement.label,
            if (UnknownPlant.isUnknown(plant.scientificName, plant.commonName)) UnknownPlant.COMMON_NAME else null,
        ).joinToString(" ").lowercase()
        return query.isBlank() || haystack.contains(query.trim().lowercase())
    }
}
