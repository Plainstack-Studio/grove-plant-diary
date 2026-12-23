package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.cold.ColdPlantInput
import com.grove.plantcare.domain.cold.ColdRiskReason
import com.grove.plantcare.domain.cold.ColdWeatherEvaluator
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.domain.weather.ForecastQuery
import com.grove.plantcare.domain.weather.WeatherLocation
import org.junit.Test

class ColdWeatherEvaluatorTest {
    private val sampleUserZone = UsdaZone.parse("7a")
    private val hibiscus = ColdPlantInput(
        id = 1,
        displayName = "Patio hibiscus",
        minSafeTempF = 45.0,
        minHardyZone = UsdaZone.parse("10a"),
        active = true,
    )
    private val hardyShrub = ColdPlantInput(
        id = 2,
        displayName = "Hardy shrub",
        minSafeTempF = 20.0,
        minHardyZone = UsdaZone.parse("6a"),
        active = true,
    )
    private val unknownZonePlant = ColdPlantInput(
        id = 4,
        displayName = "Unknown plant",
        minSafeTempF = 40.0,
        minHardyZone = null,
        active = true,
    )
    private val givenAway = hibiscus.copy(id = 3, displayName = "Gifted hibiscus", active = false)

    @Test
    fun sampleUserZoneFlagsTenderPlantBelowSafeTemp() {
        val alert = ColdWeatherEvaluator.evaluatePlant(
            plant = hibiscus,
            overnightLowF = 42.0,
            userZone = sampleUserZone,
        )
        assertThat(alert).isNotNull()
        assertThat(alert!!.reason).isEqualTo(ColdRiskReason.BELOW_SAFE_TEMP)
    }

    @Test
    fun hardyPlantInMatchingUserZoneIsNotFlaggedAboveSafeTemp() {
        val alert = ColdWeatherEvaluator.evaluatePlant(
            plant = hardyShrub,
            overnightLowF = 28.0,
            userZone = sampleUserZone,
        )
        assertThat(alert).isNull()
    }

    @Test
    fun colderUserZoneAddsEarlyWatchForLessHardyPlant() {
        val milderClimate = ColdWeatherEvaluator.evaluatePlant(hibiscus, 48.0, UsdaZone.parse("11a"))
        val sampleClimate = ColdWeatherEvaluator.evaluatePlant(hibiscus, 48.0, sampleUserZone)
        assertThat(milderClimate).isNull()
        assertThat(sampleClimate).isNotNull()
        assertThat(sampleClimate!!.reason).isEqualTo(ColdRiskReason.ZONE_SENSITIVE)
        assertThat(sampleClimate.watchThresholdF).isGreaterThan(hibiscus.minSafeTempF)
    }

    @Test
    fun warmerUserZoneKeepsSamePlantUnflaggedAt48F() {
        val alert = ColdWeatherEvaluator.evaluatePlant(
            plant = hibiscus,
            overnightLowF = 48.0,
            userZone = UsdaZone.parse("11a"),
        )
        assertThat(alert).isNull()
    }

    @Test
    fun absoluteSafeTempStillFlagsEvenInAWarmerZone() {
        val alert = ColdWeatherEvaluator.evaluatePlant(
            plant = hibiscus,
            overnightLowF = 40.0,
            userZone = UsdaZone.parse("11b"),
        )
        assertThat(alert).isNotNull()
        assertThat(alert!!.reason).isEqualTo(ColdRiskReason.BELOW_SAFE_TEMP)
    }

    @Test
    fun unknownPlantZoneUsesSafeTempOnlyAndDoesNotInventAHardyZone() {
        val mildNight = ColdWeatherEvaluator.evaluatePlant(
            plant = unknownZonePlant,
            overnightLowF = 42.0,
            userZone = sampleUserZone,
        )
        val coldNight = ColdWeatherEvaluator.evaluatePlant(
            plant = unknownZonePlant,
            overnightLowF = 38.0,
            userZone = sampleUserZone,
        )
        assertThat(mildNight).isNull()
        assertThat(coldNight).isNotNull()
        assertThat(coldNight!!.reason).isEqualTo(ColdRiskReason.BELOW_SAFE_TEMP)
        assertThat(coldNight.minHardyZone).isNull()
        assertThat(UsdaZone.parseOrNull("")).isNull()
        assertThat(UsdaZone.parseOrNull(null)).isNull()
    }

    @Test
    fun inactivePlantsAreNeverFlagged() {
        val alert = ColdWeatherEvaluator.evaluate(
            plants = listOf(givenAway),
            overnightLowF = 35.0,
            userZone = sampleUserZone,
            locationName = "Sample City",
            latitude = 40.0,
            longitude = -75.0,
            forecastDate = "2026-12-21",
        )
        assertThat(alert.hasRisk).isFalse()
    }

    @Test
    fun zoneParsingAndOrderingCover3aThrough13b() {
        assertThat(UsdaZone.ALL).hasSize(22)
        assertThat(UsdaZone.ALL.first().label).isEqualTo("3a")
        assertThat(UsdaZone.ALL.last().label).isEqualTo("13b")
        assertThat(UsdaZone.parse("7a").isColderThan(UsdaZone.parse("7b"))).isTrue()
        assertThat(UsdaZone.parse("6b").isColderThan(UsdaZone.parse("7a"))).isTrue()
        assertThat(UsdaZone.parseOrNull("7a")?.label).isEqualTo("7a")
    }

    @Test
    fun forecastQueryUsesConfiguredCoordinates() {
        val sample = ForecastQuery.overnightLowUrl(
            WeatherLocation(name = "Sample City", latitude = 40.0, longitude = -75.0),
        )
        assertThat(sample).contains("latitude=40.0000")
        assertThat(sample).contains("longitude=-75.0000")
        assertThat(sample).contains("temperature_unit=fahrenheit")

        val moved = ForecastQuery.overnightLowUrl(
            WeatherLocation(name = "Other City", latitude = 41.5, longitude = -74.25),
        )
        assertThat(moved).contains("latitude=41.5000")
        assertThat(moved).contains("longitude=-74.2500")
        assertThat(moved).doesNotContain("40.0000")
    }

    @Test
    fun geocodeQueryEncodesCityOrZip() {
        val url = ForecastQuery.geocodeUrl("Sample City")
        assertThat(url).startsWith("https://geocoding-api.open-meteo.com/v1/search")
        assertThat(url).contains("Sample")
    }
}
