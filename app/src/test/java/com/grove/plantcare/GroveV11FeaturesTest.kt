package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.grove.plantcare.data.backup.BackupRepository
import com.grove.plantcare.data.local.GroveMigrations
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.domain.cold.ColdPlantInput
import com.grove.plantcare.domain.cold.ColdWeatherEvaluator
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.domain.media.PhotoOrientation
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.plants.PlantListFilter
import com.grove.plantcare.domain.plants.PlantListItem
import com.grove.plantcare.domain.plants.PlantStatusFilter
import com.grove.plantcare.domain.plants.PlantTagFilter
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.schedule.PlacementWatering
import com.grove.plantcare.domain.schedule.WateringSchedule
import org.junit.Test

class GroveV11FeaturesTest {
    private val sampleUserZone = UsdaZone.parse("7a")

    @Test
    fun roomMigrationAddsPlacementDefaultingExistingPlantsToOutdoor() {
        assertThat(GroveMigrations.ADD_PLACEMENT_SQL).contains("ALTER TABLE plants ADD COLUMN placement")
        assertThat(GroveMigrations.ADD_PLACEMENT_SQL).contains("NOT NULL DEFAULT 'OUTDOOR'")
        assertThat(PlantPlacement.fromStorage(null)).isEqualTo(PlantPlacement.OUTDOOR)
        assertThat(PlantPlacement.fromStorage("")).isEqualTo(PlantPlacement.OUTDOOR)
        assertThat(PlantPlacement.fromStorage("indoor")).isEqualTo(PlantPlacement.INDOOR)
    }

    @Test
    fun indoorPlacementLengthensWateringAndOutdoorRestoresAShorterInterval() {
        assertThat(PlacementWatering.intervalForPlacement(3, PlantPlacement.OUTDOOR)).isEqualTo(3)
        assertThat(PlacementWatering.intervalForPlacement(3, PlantPlacement.INDOOR)).isEqualTo(6)
        assertThat(
            PlacementWatering.rewriteOnPlacementChange(3, PlantPlacement.OUTDOOR, PlantPlacement.INDOOR),
        ).isEqualTo(6)
        assertThat(
            PlacementWatering.rewriteOnPlacementChange(6, PlantPlacement.INDOOR, PlantPlacement.OUTDOOR),
        ).isEqualTo(3)
        assertThat(
            PlacementWatering.rewriteOnPlacementChange(7, PlantPlacement.INDOOR, PlantPlacement.OUTDOOR),
        ).isEqualTo(4)
    }

    @Test
    fun indoorPlantsAreExcludedFromOvernightColdAlerts() {
        val outdoor = ColdPlantInput(
            id = 1,
            displayName = "Patio hibiscus",
            minSafeTempF = 45.0,
            minHardyZone = UsdaZone.parse("10a"),
            active = true,
            indoor = false,
        )
        val indoor = outdoor.copy(id = 2, displayName = "Kitchen hibiscus", indoor = true)
        val alert = ColdWeatherEvaluator.evaluate(
            plants = listOf(outdoor, indoor),
            overnightLowF = 38.0,
            userZone = sampleUserZone,
            locationName = "Sample City",
            latitude = 40.0,
            longitude = -75.0,
            forecastDate = "2026-12-21",
        )
        assertThat(alert.plants.map { it.plantId }).containsExactly(1L)
        assertThat(ColdWeatherEvaluator.evaluatePlant(indoor, 38.0, sampleUserZone)).isNull()
    }

    @Test
    fun unknownPlantsAreRecognizedAndDisplayClearly() {
        assertThat(UnknownPlant.isUnknown("", "Unknown")).isTrue()
        assertThat(UnknownPlant.isUnknown("  ", "Unknown plant")).isTrue()
        assertThat(UnknownPlant.isUnknown("", "")).isTrue()
        assertThat(UnknownPlant.isUnknown("Monstera deliciosa", "Monstera")).isFalse()
        assertThat(DisplayName.primary(null, "Unknown", "")).isEqualTo("Unknown")
        assertThat(DisplayName.primary("Porch pot", "Unknown", "")).isEqualTo("Porch pot")
        assertThat(DisplayName.primary(null, "", "")).isEqualTo("Unknown")
    }

    @Test
    fun snoozeMovesDueDateToTomorrowWithoutChangingTheInterval() {
        assertThat(WateringSchedule.snoozeUntilTomorrow(nextDueEpochDay = 20_100, todayEpochDay = 20_100))
            .isEqualTo(20_101)
        assertThat(WateringSchedule.snoozeUntilTomorrow(nextDueEpochDay = 20_097, todayEpochDay = 20_100))
            .isEqualTo(20_101)
        assertThat(WateringSchedule.isDue(20_100, 20_101)).isFalse()
    }

    @Test
    fun plantFiltersCombineStatusSearchAndTags() {
        val today = 20_100L
        val outdoorDue = PlantListItem(
            nickname = "Patio hibiscus",
            commonName = "Tropical hibiscus",
            scientificName = "Hibiscus rosa-sinensis",
            status = "ACTIVE",
            placement = "OUTDOOR",
            nextWateringEpochDay = 20_099,
        )
        val indoorUnknown = outdoorDue.copy(
            nickname = "Shelf pot",
            commonName = "Unknown",
            scientificName = "",
            placement = "INDOOR",
            nextWateringEpochDay = 20_110,
        )
        val archived = outdoorDue.copy(status = "GIVEN_AWAY", nickname = "Gifted hibiscus")

        assertThat(
            PlantListFilter.matches(outdoorDue, PlantStatusFilter.ACTIVE, PlantTagFilter.ALL, "", today),
        ).isTrue()
        assertThat(
            PlantListFilter.matches(outdoorDue, PlantStatusFilter.ACTIVE, PlantTagFilter.OUTDOOR, "patio", today),
        ).isTrue()
        assertThat(
            PlantListFilter.matches(outdoorDue, PlantStatusFilter.ACTIVE, PlantTagFilter.INDOOR, "", today),
        ).isFalse()
        assertThat(
            PlantListFilter.matches(indoorUnknown, PlantStatusFilter.ACTIVE, PlantTagFilter.UNKNOWN, "shelf", today),
        ).isTrue()
        assertThat(
            PlantListFilter.matches(outdoorDue, PlantStatusFilter.ACTIVE, PlantTagFilter.DUE, "", today),
        ).isTrue()
        assertThat(
            PlantListFilter.matches(indoorUnknown, PlantStatusFilter.ACTIVE, PlantTagFilter.DUE, "", today),
        ).isFalse()
        assertThat(
            PlantListFilter.matches(archived, PlantStatusFilter.ACTIVE, PlantTagFilter.ALL, "", today),
        ).isFalse()
        assertThat(
            PlantListFilter.matches(archived, PlantStatusFilter.ARCHIVED, PlantTagFilter.OUTDOOR, "gifted", today),
        ).isTrue()
    }

    @Test
    fun exifOrientationMapsToUprightPixelTransforms() {
        assertThat(PhotoOrientation.needsCorrection(PhotoOrientation.NORMAL)).isFalse()
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.ROTATE_90).rotationDegrees).isEqualTo(90)
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.ROTATE_180).rotationDegrees).isEqualTo(180)
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.ROTATE_270).rotationDegrees).isEqualTo(270)
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.FLIP_HORIZONTAL).flipHorizontal).isTrue()
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.TRANSPOSE).rotationDegrees).isEqualTo(90)
        assertThat(PhotoOrientation.transformFor(PhotoOrientation.TRANSPOSE).flipHorizontal).isTrue()
        assertThat(PhotoOrientation.sizeAfterClockwise90(1200, 800)).isEqualTo(800 to 1200)
    }

    @Test
    fun backupImportDefaultsMissingPlacementToOutdoorAndKeepsUnknownPlants() {
        val gson = Gson()
        val legacyJson = """
            {
              "id": 4,
              "nickname": "Porch pot",
              "scientificName": "",
              "commonName": "Unknown",
              "sunlight": "Bright, partial sun",
              "wateringIntervalDays": 3,
              "fertilizerSchedule": "Monthly",
              "minSafeTempF": 40.0,
              "minHardyZone": "",
              "nextWateringEpochDay": 20100,
              "addedEpochDay": 20090,
              "createdAtMillis": 1,
              "updatedAtMillis": 1
            }
        """.trimIndent()
        val imported = BackupRepository.sanitizeImportedPlant(gson.fromJson(legacyJson, PlantEntity::class.java))
        assertThat(imported.placement).isEqualTo("OUTDOOR")
        assertThat(UnknownPlant.isUnknown(imported.scientificName, imported.commonName)).isTrue()
        assertThat(imported.commonName).isEqualTo("Unknown")

        val indoor = imported.copy(placement = "INDOOR", scientificName = "Monstera deliciosa", commonName = "Monstera")
        val roundTrip = BackupRepository.sanitizeImportedPlant(
            gson.fromJson(gson.toJson(indoor), PlantEntity::class.java),
        )
        assertThat(roundTrip.placement).isEqualTo("INDOOR")
        assertThat(roundTrip.scientificName).isEqualTo("Monstera deliciosa")
    }
}
