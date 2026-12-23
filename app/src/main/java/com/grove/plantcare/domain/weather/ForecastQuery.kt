package com.grove.plantcare.domain.weather

data class WeatherLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

object ForecastQuery {
    fun overnightLowUrl(location: WeatherLocation): String {
        val lat = formatCoord(location.latitude)
        val lon = formatCoord(location.longitude)
        return "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat" +
            "&longitude=$lon" +
            "&daily=temperature_2m_min" +
            "&temperature_unit=fahrenheit" +
            "&timezone=auto" +
            "&forecast_days=3"
    }

    fun geocodeUrl(query: String): String {
        val encoded = java.net.URLEncoder.encode(query.trim(), Charsets.UTF_8.name())
        return "https://geocoding-api.open-meteo.com/v1/search" +
            "?name=$encoded" +
            "&count=8" +
            "&language=en" +
            "&format=json"
    }

    fun formatCoord(value: Double): String =
        String.format(java.util.Locale.US, "%.4f", value)
}
