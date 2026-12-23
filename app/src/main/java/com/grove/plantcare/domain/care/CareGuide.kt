package com.grove.plantcare.domain.care

data class CareGuide(
    val scientificName: String,
    val commonName: String,
    val aliases: List<String> = emptyList(),
    val sunlight: String,
    val wateringIntervalDays: Int,
    val fertilizerSchedule: String,
    val minSafeTempF: Double,
    val minHardyZone: String,
    val careNotes: String = "",
) {
    companion object {
        val DEFAULT = CareGuide(
            scientificName = "",
            commonName = "Unknown plant",
            sunlight = "Bright, partial sun",
            wateringIntervalDays = 3,
            fertilizerSchedule = "Feed monthly during the growing season with a balanced fertilizer.",
            minSafeTempF = 40.0,
            minHardyZone = "",
            careNotes = "Care defaults for an unmatched species. Set the hardy zone if you know it, and edit any value after adding the plant.",
        )
    }
}

data class SpeciesSuggestion(
    val scientificName: String,
    val commonName: String,
    val source: String,
)

object CareGuideMatcher {
    fun match(
        guides: List<CareGuide>,
        scientificName: String,
        commonName: String = "",
    ): CareGuide {
        val sci = normalize(scientificName)
        val common = normalize(commonName)
        if (sci.isBlank() && common.isBlank()) return CareGuide.DEFAULT

        guides.firstOrNull { normalize(it.scientificName) == sci }?.let { return it }
        guides.firstOrNull { guide ->
            guide.aliases.any { normalize(it) == sci || (common.isNotBlank() && normalize(it) == common) }
        }?.let { return it }
        guides.firstOrNull { common.isNotBlank() && normalize(it.commonName) == common }?.let { return it }

        val genus = sci.substringBefore(' ').trim()
        if (genus.length >= 3) {
            guides.firstOrNull { normalize(it.scientificName).startsWith("$genus ") }?.let { genusGuide ->
                return genusGuide.copy(
                    scientificName = scientificName.ifBlank { genusGuide.scientificName },
                    commonName = commonName.ifBlank { genusGuide.commonName },
                    careNotes = "Matched by genus ${genusGuide.scientificName.substringBefore(' ')}. Review and edit care values if needed.",
                )
            }
        }

        return CareGuide.DEFAULT.copy(
            scientificName = scientificName,
            commonName = commonName.ifBlank { scientificName.ifBlank { CareGuide.DEFAULT.commonName } },
        )
    }

    fun searchLocal(guides: List<CareGuide>, query: String, limit: Int = 15): List<SpeciesSuggestion> {
        val q = normalize(query)
        if (q.length < 2) return emptyList()
        return guides.asSequence()
            .filter { guide ->
                normalize(guide.scientificName).contains(q) ||
                    normalize(guide.commonName).contains(q) ||
                    guide.aliases.any { normalize(it).contains(q) }
            }
            .take(limit)
            .map {
                SpeciesSuggestion(
                    scientificName = it.scientificName,
                    commonName = it.commonName,
                    source = "local",
                )
            }
            .toList()
    }

    fun normalize(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}
