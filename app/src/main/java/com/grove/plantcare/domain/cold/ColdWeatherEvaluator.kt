package com.grove.plantcare.domain.cold

data class ColdPlantInput(
    val id: Long,
    val displayName: String,
    val minSafeTempF: Double,
    val minHardyZone: UsdaZone?,
    val active: Boolean,
    val indoor: Boolean = false,
)

enum class ColdRiskReason {
    BELOW_SAFE_TEMP,
    ZONE_SENSITIVE,
}

data class ColdPlantAlert(
    val plantId: Long,
    val displayName: String,
    val minSafeTempF: Double,
    val minHardyZone: UsdaZone?,
    val reason: ColdRiskReason,
    val watchThresholdF: Double,
)

data class ColdWeatherAlert(
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val zone: UsdaZone,
    val overnightLowF: Double,
    val forecastDate: String,
    val plants: List<ColdPlantAlert>,
) {
    val hasRisk: Boolean get() = plants.isNotEmpty()
}

/**
 * Overnight cold-risk rules driven by the user's current location forecast and USDA zone.
 *
 * 1. Always flag an active plant when the overnight low is below its minimum safe temperature.
 * 2. When the user's zone is colder than the plant's hardiness zone, apply an early-watch
 *    buffer so tender plants are flagged before the absolute damage threshold.
 */
object ColdWeatherEvaluator {
    fun zoneWatchBufferF(userZone: UsdaZone, plantHardyZone: UsdaZone): Double {
        val steps = userZone.halfStepsColderThan(plantHardyZone)
        return (steps * 2.0).coerceAtMost(8.0)
    }

    fun watchThresholdF(
        plant: ColdPlantInput,
        userZone: UsdaZone,
    ): Double {
        val plantZone = plant.minHardyZone ?: return plant.minSafeTempF
        val hardy = plantZone.hardyIn(userZone)
        val buffer = if (hardy) 0.0 else zoneWatchBufferF(userZone, plantZone)
        return plant.minSafeTempF + buffer
    }

    fun evaluatePlant(
        plant: ColdPlantInput,
        overnightLowF: Double,
        userZone: UsdaZone,
    ): ColdPlantAlert? {
        if (!plant.active || plant.indoor) return null
        val threshold = watchThresholdF(plant, userZone)
        if (overnightLowF >= threshold) return null
        val reason = if (overnightLowF < plant.minSafeTempF) {
            ColdRiskReason.BELOW_SAFE_TEMP
        } else {
            ColdRiskReason.ZONE_SENSITIVE
        }
        return ColdPlantAlert(
            plantId = plant.id,
            displayName = plant.displayName,
            minSafeTempF = plant.minSafeTempF,
            minHardyZone = plant.minHardyZone,
            reason = reason,
            watchThresholdF = threshold,
        )
    }

    fun evaluate(
        plants: List<ColdPlantInput>,
        overnightLowF: Double,
        userZone: UsdaZone,
        locationName: String,
        latitude: Double,
        longitude: Double,
        forecastDate: String,
    ): ColdWeatherAlert {
        val flagged = plants.mapNotNull { evaluatePlant(it, overnightLowF, userZone) }
            .sortedBy { it.displayName.lowercase() }
        return ColdWeatherAlert(
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            zone = userZone,
            overnightLowF = overnightLowF,
            forecastDate = forecastDate,
            plants = flagged,
        )
    }
}
