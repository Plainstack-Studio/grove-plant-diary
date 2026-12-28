package com.grove.plantcare.domain.propagation

import com.google.gson.Gson
import com.grove.plantcare.domain.care.CareGuideMatcher

data class PropagationGuide(
    val scientificName: String = "",
    val commonName: String = "",
    val aliases: List<String> = emptyList(),
    val method: String,
    val bestSeason: String,
    val steps: List<String>,
    val expectations: String,
    val speciesSpecific: Boolean = true,
)

data class PropagationLibrary(
    val fallback: PropagationGuide,
    val guides: List<PropagationGuide>,
)

object PropagationParser {
    fun parse(json: String): PropagationLibrary {
        val dto: PropagationFileDto? = Gson().fromJson(json, PropagationFileDto::class.java)
        val fallback = dto?.fallback?.toDomain(speciesSpecific = false) ?: DEFAULT_FALLBACK
        val guides = dto?.guides.orEmpty().map { it.toDomain(speciesSpecific = true) }
        return PropagationLibrary(fallback = fallback, guides = guides)
    }

    val DEFAULT_FALLBACK = PropagationGuide(
        method = "Stem cuttings, division, or seed",
        bestSeason = "Spring to early summer, during active growth",
        steps = listOf(
            "Check how this kind of plant naturally spreads, such as offsets, runners, suckers, or seed.",
            "For stem cuttings, take a healthy tip, remove the lower leaves, and place it in moist, well-draining mix.",
            "For clumping plants, divide the root ball so each piece has roots and shoots.",
            "Keep the new plant warm, in bright indirect light, and lightly moist until it is established.",
        ),
        expectations = "General guidance for plants without a species-specific entry.",
        speciesSpecific = false,
    )
}

object PropagationLookup {
    /**
     * Finds species-specific propagation guidance by scientific name, alias, or common name,
     * then by genus. Returns the general fallback for unknown or unmatched plants.
     */
    fun find(
        library: PropagationLibrary,
        scientificName: String?,
        commonName: String? = "",
    ): PropagationGuide {
        val sci = CareGuideMatcher.normalize(scientificName.orEmpty())
        val common = CareGuideMatcher.normalize(commonName.orEmpty())
        val fallback = library.fallback.copy(speciesSpecific = false)
        if (sci.isBlank() && common.isBlank()) return fallback
        if (common == "unknown" || common == "unknown plant") {
            if (sci.isBlank()) return fallback
        }
        val guides = library.guides

        guides.firstOrNull { sci.isNotBlank() && CareGuideMatcher.normalize(it.scientificName) == sci }
            ?.let { return it }
        guides.firstOrNull { guide ->
            guide.aliases.any {
                val alias = CareGuideMatcher.normalize(it)
                (sci.isNotBlank() && alias == sci) || (common.isNotBlank() && alias == common)
            }
        }?.let { return it }
        guides.firstOrNull { common.isNotBlank() && CareGuideMatcher.normalize(it.commonName) == common }
            ?.let { return it }

        val genus = sci.substringBefore(' ').trim()
        if (genus.length >= 3) {
            guides.firstOrNull {
                val candidate = CareGuideMatcher.normalize(it.scientificName)
                candidate == genus || candidate.startsWith("$genus ")
            }?.let { return it }
        }
        return fallback
    }
}

private data class PropagationFileDto(
    val fallback: PropagationGuideDto? = null,
    val guides: List<PropagationGuideDto>? = null,
)

private data class PropagationGuideDto(
    val scientificName: String? = null,
    val commonName: String? = null,
    val aliases: List<String>? = null,
    val method: String? = null,
    val bestSeason: String? = null,
    val steps: List<String>? = null,
    val expectations: String? = null,
) {
    fun toDomain(speciesSpecific: Boolean) = PropagationGuide(
        scientificName = scientificName.orEmpty(),
        commonName = commonName.orEmpty(),
        aliases = aliases.orEmpty(),
        method = method.orEmpty(),
        bestSeason = bestSeason.orEmpty(),
        steps = steps.orEmpty().filter { it.isNotBlank() },
        expectations = expectations.orEmpty(),
        speciesSpecific = speciesSpecific,
    )
}
