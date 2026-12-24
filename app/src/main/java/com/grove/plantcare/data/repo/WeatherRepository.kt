package com.grove.plantcare.data.repo

import com.grove.plantcare.data.alerts.ApiAlertCenter
import com.grove.plantcare.data.alerts.ApiLimitAlert
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.prefs.AppSettings
import com.grove.plantcare.data.prefs.SettingsStore
import com.grove.plantcare.data.remote.NetworkModule
import com.grove.plantcare.data.remote.OpenMeteoPlace
import com.grove.plantcare.domain.cold.ColdPlantInput
import com.grove.plantcare.domain.cold.ColdWeatherAlert
import com.grove.plantcare.domain.cold.ColdWeatherEvaluator
import com.grove.plantcare.domain.cold.UsdaZone
import com.grove.plantcare.domain.limits.ApiLimitPolicy
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.profile.PlantPlacement
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.weather.ForecastQuery
import kotlinx.coroutines.flow.first
import retrofit2.HttpException

data class OvernightForecast(
    val overnightLowF: Double,
    val forecastDate: String,
    val fromCache: Boolean,
)

class WeatherRepository(
    private val settingsStore: SettingsStore,
    private val alerts: ApiAlertCenter,
) {
    suspend fun searchPlaces(query: String): List<OpenMeteoPlace> {
        if (query.trim().length < 2) return emptyList()
        val url = ForecastQuery.geocodeUrl(query)
        return try {
            NetworkModule.openMeteo.geocode(url).results
        } catch (http: HttpException) {
            if (ApiLimitPolicy.isQuotaOrRateLimit(http.code(), runCatching { http.response()?.errorBody()?.string() }.getOrNull())) {
                alerts.show(ApiLimitAlert.WeatherRateLimited)
            }
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun refreshForecast(settings: AppSettings? = null): OvernightForecast? {
        val current = settings ?: settingsStore.settings.first()
        val location = current.location ?: return null
        if (!current.hasZone) return null
        val url = ForecastQuery.overnightLowUrl(location)
        val remote = try {
            val response = NetworkModule.openMeteo.forecast(url)
            val daily = response.daily
            val low = daily?.temperatureMin?.firstOrNull()
            val date = daily?.time?.firstOrNull().orEmpty()
            if (low == null) null else OvernightForecast(low, date, fromCache = false)
        } catch (http: HttpException) {
            if (ApiLimitPolicy.isQuotaOrRateLimit(http.code(), runCatching { http.response()?.errorBody()?.string() }.getOrNull())) {
                alerts.show(ApiLimitAlert.WeatherRateLimited)
            }
            null
        } catch (_: Exception) {
            null
        }
        if (remote != null) {
            settingsStore.cacheForecast(remote.overnightLowF, remote.forecastDate, System.currentTimeMillis())
            return remote
        }
        if (!current.coldChecksReady) return null
        val cachedLow = current.cachedOvernightLowF ?: return null
        return OvernightForecast(
            overnightLowF = cachedLow,
            forecastDate = current.cachedForecastDate.orEmpty(),
            fromCache = true,
        )
    }

    fun evaluate(
        settings: AppSettings,
        forecast: OvernightForecast,
        plants: List<PlantEntity>,
    ): ColdWeatherAlert? {
        val zone = settings.zone ?: return null
        val latitude = settings.latitude ?: return null
        val longitude = settings.longitude ?: return null
        val inputs = plants.map { plant ->
            ColdPlantInput(
                id = plant.id,
                displayName = DisplayName.primary(plant.nickname, plant.commonName, plant.scientificName),
                minSafeTempF = plant.minSafeTempF,
                minHardyZone = UsdaZone.parseOrNull(plant.minHardyZone),
                active = PlantStatus.fromStorage(plant.status).isActive,
                indoor = PlantPlacement.fromStorage(plant.placement).isIndoor,
            )
        }
        return ColdWeatherEvaluator.evaluate(
            plants = inputs,
            overnightLowF = forecast.overnightLowF,
            userZone = zone,
            locationName = settings.locationName,
            latitude = latitude,
            longitude = longitude,
            forecastDate = forecast.forecastDate,
        )
    }
}
