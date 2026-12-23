package com.grove.plantcare.data.repo

import com.grove.plantcare.data.alerts.ApiAlertCenter
import com.grove.plantcare.data.alerts.ApiLimitAlert
import com.grove.plantcare.data.care.CareGuideCatalog
import com.grove.plantcare.data.media.ImageStore
import com.grove.plantcare.data.prefs.SettingsStore
import com.grove.plantcare.data.remote.NetworkModule
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.care.SpeciesSuggestion
import com.grove.plantcare.domain.limits.ApiLimitPolicy
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

data class IdentificationMatch(
    val scientificName: String,
    val commonNames: List<String>,
    val score: Double,
    val family: String?,
)

sealed class IdentificationOutcome {
    data class Matches(
        val matches: List<IdentificationMatch>,
        val projectUsed: String,
        val remainingIdentificationRequests: Int? = null,
    ) : IdentificationOutcome()
    data object MissingApiKey : IdentificationOutcome()
    data object QuotaExceeded : IdentificationOutcome()
    data class Failed(val message: String) : IdentificationOutcome()
}

class IdentificationRepository(
    private val settingsStore: SettingsStore,
    private val imageStore: ImageStore,
    private val catalog: CareGuideCatalog,
    private val alerts: ApiAlertCenter,
) {
    suspend fun identify(photoPath: String): IdentificationOutcome {
        val key = settingsStore.getPlantNetApiKey()
        if (key.isBlank()) return IdentificationOutcome.MissingApiKey
        val bytes = imageStore.jpegBytesForUpload(photoPath)
        val useful = runIdentify("useful", key, bytes)
        if (useful is IdentificationOutcome.QuotaExceeded) return useful
        if (useful is IdentificationOutcome.Matches && useful.matches.isNotEmpty()) {
            maybeWarnRemaining(useful.remainingIdentificationRequests)
            return useful
        }
        val all = runIdentify("all", key, bytes)
        val outcome = when {
            all is IdentificationOutcome.QuotaExceeded -> all
            all is IdentificationOutcome.Matches && all.matches.isNotEmpty() -> all
            useful is IdentificationOutcome.Failed && all is IdentificationOutcome.Failed -> all
            useful is IdentificationOutcome.Matches -> useful
            else -> all
        }
        if (outcome is IdentificationOutcome.Matches) {
            maybeWarnRemaining(outcome.remainingIdentificationRequests)
        }
        return outcome
    }

    suspend fun autocomplete(query: String): List<SpeciesSuggestion> {
        val local = catalog.searchLocal(query)
        val remote = runCatching {
            NetworkModule.iNaturalist.autocomplete(query).results.mapNotNull { taxon ->
                val name = taxon.name?.trim().orEmpty()
                if (name.isBlank()) return@mapNotNull null
                SpeciesSuggestion(
                    scientificName = name,
                    commonName = taxon.preferredCommonName.orEmpty(),
                    source = "inaturalist",
                )
            }
        }.getOrDefault(emptyList())
        val merged = LinkedHashMap<String, SpeciesSuggestion>()
        (local + remote).forEach { suggestion ->
            val key = suggestion.scientificName.lowercase()
            if (!merged.containsKey(key)) merged[key] = suggestion
        }
        return merged.values.take(15)
    }

    fun matchCare(scientificName: String, commonName: String): CareGuide =
        catalog.match(scientificName, commonName)

    suspend fun enrichCareNotes(guide: CareGuide): CareGuide {
        if (guide.careNotes.isNotBlank() && guide.scientificName.isNotBlank() &&
            catalog.match(guide.scientificName, guide.commonName).scientificName.isNotBlank() &&
            catalog.all().any { it.scientificName.equals(guide.scientificName, ignoreCase = true) }
        ) {
            return guide
        }
        val title = guide.scientificName.ifBlank { guide.commonName }.replace(' ', '_')
        if (title.isBlank()) return guide
        val extract = runCatching {
            NetworkModule.wikipedia.summary(title).extract
        }.getOrNull()?.trim().orEmpty()
        if (extract.isBlank()) return guide
        val snippet = extract.take(420)
        val notes = listOf(guide.careNotes, snippet).filter { it.isNotBlank() }.joinToString("\n\n")
        return guide.copy(careNotes = notes)
    }

    private fun maybeWarnRemaining(remaining: Int?) {
        if (ApiLimitPolicy.shouldWarnPlantNetRemaining(remaining)) {
            alerts.show(ApiLimitAlert.PlantNetRemaining(remaining ?: 0))
        }
    }

    private suspend fun runIdentify(project: String, apiKey: String, bytes: ByteArray): IdentificationOutcome {
        return try {
            val image = MultipartBody.Part.createFormData(
                "images",
                "plant.jpg",
                bytes.toRequestBody("image/jpeg".toMediaType()),
            )
            val organs = "auto".toRequestBody("text/plain".toMediaType())
            val response = NetworkModule.plantNet.identify(
                project = project,
                apiKey = apiKey,
                images = image,
                organs = organs,
            )
            val matches = response.results.mapNotNull { result ->
                val species = result.species ?: return@mapNotNull null
                val scientific = species.scientificNameWithoutAuthor
                    ?: species.scientificName
                    ?: return@mapNotNull null
                IdentificationMatch(
                    scientificName = scientific,
                    commonNames = species.commonNames,
                    score = result.score,
                    family = species.family?.scientificNameWithoutAuthor ?: species.family?.scientificName,
                )
            }
            IdentificationOutcome.Matches(matches, project, response.remainingIdentificationRequests)
        } catch (http: HttpException) {
            val body = runCatching { http.response()?.errorBody()?.string() }.getOrNull()
            when {
                ApiLimitPolicy.isQuotaOrRateLimit(http.code(), body) -> {
                    alerts.show(ApiLimitAlert.PlantNetQuotaExceeded)
                    IdentificationOutcome.QuotaExceeded
                }
                http.code() == 404 -> IdentificationOutcome.Matches(emptyList(), project)
                http.code() == 401 || http.code() == 403 ->
                    IdentificationOutcome.Failed("Pl@ntNet rejected the API key. Check the key in Settings.")
                else ->
                    IdentificationOutcome.Failed("Identification failed (${http.code()}). You can enter the species manually.")
            }
        } catch (t: Throwable) {
            IdentificationOutcome.Failed(t.message ?: "Identification failed. You can enter the species manually.")
        }
    }
}
