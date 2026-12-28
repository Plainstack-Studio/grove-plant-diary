package com.grove.plantcare.domain.pests

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class PestGuide(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val summary: String = "",
    val setting: String = "",
    val symptoms: List<String> = emptyList(),
    val howToSpot: String = "",
    val hosts: String = "",
    val treatments: List<String> = emptyList(),
    val prevention: List<String> = emptyList(),
)

object PestGuideParser {
    fun parse(json: String): List<PestGuide> {
        val type = object : TypeToken<List<PestGuideDto>>() {}.type
        val dtos: List<PestGuideDto>? = Gson().fromJson(json, type)
        return dtos.orEmpty().map { it.toDomain() }
    }
}

object PestGuideSearch {
    /**
     * Returns guides matching every word in [query] across name, aliases, summary,
     * setting, symptoms, host notes, treatments, and prevention. A blank query returns all guides.
     */
    fun filter(guides: List<PestGuide>, query: String): List<PestGuide> {
        val words = normalize(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return guides
        return guides.filter { guide ->
            val haystack = normalize(
                listOf(
                    guide.name,
                    guide.aliases.joinToString(" "),
                    guide.summary,
                    guide.setting,
                    guide.symptoms.joinToString(" "),
                    guide.howToSpot,
                    guide.hosts,
                    guide.treatments.joinToString(" "),
                    guide.prevention.joinToString(" "),
                ).joinToString(" "),
            )
            words.all { haystack.contains(it) }
        }
    }

    private fun normalize(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}

private data class PestGuideDto(
    val id: String? = null,
    val name: String? = null,
    val aliases: List<String>? = null,
    val summary: String? = null,
    val setting: String? = null,
    val symptoms: List<String>? = null,
    val howToSpot: String? = null,
    val hosts: String? = null,
    val treatments: List<String>? = null,
    val prevention: List<String>? = null,
) {
    fun toDomain() = PestGuide(
        id = id.orEmpty().ifBlank { name.orEmpty().lowercase().replace(' ', '-') },
        name = name.orEmpty(),
        aliases = aliases.orEmpty(),
        summary = summary.orEmpty(),
        setting = setting.orEmpty(),
        symptoms = symptoms.orEmpty(),
        howToSpot = howToSpot.orEmpty(),
        hosts = hosts.orEmpty(),
        treatments = treatments.orEmpty(),
        prevention = prevention.orEmpty(),
    )
}
