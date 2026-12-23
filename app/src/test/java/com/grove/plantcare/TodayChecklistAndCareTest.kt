package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.care.CareGuideMatcher
import com.grove.plantcare.domain.cold.ColdPlantAlert
import com.grove.plantcare.domain.cold.ColdRiskReason
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.today.ChecklistPlant
import com.grove.plantcare.domain.today.TodayChecklistBuilder
import org.junit.Test

class TodayChecklistAndCareTest {
    private val guides = listOf(
        CareGuide(
            scientificName = "Hibiscus rosa-sinensis",
            commonName = "Tropical hibiscus",
            aliases = listOf("Chinese hibiscus"),
            sunlight = "Full sun",
            wateringIntervalDays = 2,
            fertilizerSchedule = "Every 2 weeks",
            minSafeTempF = 45.0,
            minHardyZone = "10a",
        ),
        CareGuide(
            scientificName = "Monstera deliciosa",
            commonName = "Monstera",
            sunlight = "Bright indirect",
            wateringIntervalDays = 7,
            fertilizerSchedule = "Monthly",
            minSafeTempF = 50.0,
            minHardyZone = "10b",
        ),
    )

    @Test
    fun checklistIncludesDueWateringAndRepottingForActivePlantsOnly() {
        val today = 20_100L
        val plants = listOf(
            ChecklistPlant(
                id = 1,
                displayName = "Front hibiscus",
                scientificName = "Hibiscus rosa-sinensis",
                status = PlantStatus.ACTIVE,
                lastWateredEpochDay = 20_097,
                wateringIntervalDays = 2,
                addedEpochDay = 20_000,
                nextWateringEpochDay = 20_099,
                repotReminderEnabled = true,
                lastRepottedEpochDay = 19_000,
                repotIntervalMonths = 15,
            ),
            ChecklistPlant(
                id = 2,
                displayName = "Gifted monstera",
                scientificName = "Monstera deliciosa",
                status = PlantStatus.GIVEN_AWAY,
                lastWateredEpochDay = 20_000,
                wateringIntervalDays = 2,
                addedEpochDay = 20_000,
                nextWateringEpochDay = 20_002,
                repotReminderEnabled = true,
                lastRepottedEpochDay = 19_000,
                repotIntervalMonths = 12,
            ),
        )
        val cold = listOf(
            ColdPlantAlert(1, "Front hibiscus", 45.0, UsdaZone.parse("10a"), ColdRiskReason.BELOW_SAFE_TEMP, 45.0),
            ColdPlantAlert(2, "Gifted monstera", 50.0, UsdaZone.parse("10b"), ColdRiskReason.BELOW_SAFE_TEMP, 50.0),
        )
        val checklist = TodayChecklistBuilder.build(plants, today, cold)
        assertThat(checklist.watering.map { it.plantId }).containsExactly(1L)
        assertThat(checklist.repotting.map { it.plantId }).containsExactly(1L)
        assertThat(checklist.coldAlerts.map { it.plantId }).containsExactly(1L)
    }

    @Test
    fun careMatcherPrefersExactScientificNameThenGenusThenDefaults() {
        val exact = CareGuideMatcher.match(guides, "Hibiscus rosa-sinensis")
        assertThat(exact.wateringIntervalDays).isEqualTo(2)

        val genus = CareGuideMatcher.match(guides, "Hibiscus acetosella", "Cranberry hibiscus")
        assertThat(genus.scientificName).isEqualTo("Hibiscus acetosella")
        assertThat(genus.minSafeTempF).isEqualTo(45.0)

        val unknown = CareGuideMatcher.match(guides, "Rareus plantus", "Mystery")
        assertThat(unknown.wateringIntervalDays).isEqualTo(CareGuide.DEFAULT.wateringIntervalDays)
        assertThat(unknown.commonName).isEqualTo("Mystery")
        assertThat(unknown.minHardyZone).isEmpty()
        assertThat(CareGuide.DEFAULT.minHardyZone).isEmpty()
    }

    @Test
    fun localAutocompleteFindsCatalogMatches() {
        val hits = CareGuideMatcher.searchLocal(guides, "monst")
        assertThat(hits).hasSize(1)
        assertThat(hits.first().scientificName).isEqualTo("Monstera deliciosa")
    }

    @Test
    fun nicknameWinsOverCommonAndScientificNames() {
        assertThat(DisplayName.primary("Patio queen", "Tropical hibiscus", "Hibiscus rosa-sinensis"))
            .isEqualTo("Patio queen")
        assertThat(DisplayName.primary("  ", "Tropical hibiscus", "Hibiscus rosa-sinensis"))
            .isEqualTo("Tropical hibiscus")
        assertThat(DisplayName.hasNickname(null)).isFalse()
    }
}
