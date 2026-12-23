package com.grove.plantcare.data.remote

import com.google.gson.annotations.SerializedName

data class PlantNetResponse(
    val bestMatch: String? = null,
    val results: List<PlantNetResult> = emptyList(),
    val remainingIdentificationRequests: Int? = null,
)

data class PlantNetResult(
    val score: Double = 0.0,
    val species: PlantNetSpecies? = null,
)

data class PlantNetSpecies(
    val scientificNameWithoutAuthor: String? = null,
    val scientificName: String? = null,
    val commonNames: List<String> = emptyList(),
    val genus: PlantNetTaxon? = null,
    val family: PlantNetTaxon? = null,
)

data class PlantNetTaxon(
    val scientificNameWithoutAuthor: String? = null,
    val scientificName: String? = null,
)

data class INaturalistAutocompleteResponse(
    val results: List<INaturalistTaxon> = emptyList(),
)

data class INaturalistTaxon(
    val id: Long = 0,
    val name: String? = null,
    @SerializedName("preferred_common_name") val preferredCommonName: String? = null,
    val rank: String? = null,
    @SerializedName("iconic_taxon_name") val iconicTaxonName: String? = null,
)

data class OpenMeteoForecastResponse(
    val daily: OpenMeteoDaily? = null,
)

data class OpenMeteoDaily(
    val time: List<String> = emptyList(),
    @SerializedName("temperature_2m_min") val temperatureMin: List<Double> = emptyList(),
)

data class OpenMeteoGeocodeResponse(
    val results: List<OpenMeteoPlace> = emptyList(),
)

data class OpenMeteoPlace(
    val id: Long = 0,
    val name: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String? = null,
    val admin1: String? = null,
    val timezone: String? = null,
    val postcodes: List<String> = emptyList(),
) {
    fun displayName(): String {
        val parts = listOfNotNull(
            name?.takeIf { it.isNotBlank() },
            admin1?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() },
        )
        return parts.joinToString(", ")
    }
}

data class WikipediaSummary(
    val title: String? = null,
    val extract: String? = null,
)

data class GitHubRelease(
    @SerializedName("tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

data class GitHubAsset(
    val name: String? = null,
    @SerializedName("browser_download_url") val browserDownloadUrl: String? = null,
    @SerializedName("content_type") val contentType: String? = null,
)
