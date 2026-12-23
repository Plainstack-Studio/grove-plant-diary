package com.grove.plantcare.data.care

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.grove.plantcare.domain.care.CareGuide
import com.grove.plantcare.domain.care.CareGuideMatcher
import com.grove.plantcare.domain.care.SpeciesSuggestion

class CareGuideCatalog(context: Context) {
    private val guides: List<CareGuide> = load(context)

    fun all(): List<CareGuide> = guides

    fun match(scientificName: String, commonName: String = ""): CareGuide =
        CareGuideMatcher.match(guides, scientificName, commonName)

    fun searchLocal(query: String): List<SpeciesSuggestion> =
        CareGuideMatcher.searchLocal(guides, query)

    private fun load(context: Context): List<CareGuide> {
        val json = context.assets.open("care_guides.json").bufferedReader().use { it.readText() }
        val type = object : TypeToken<List<CareGuideDto>>() {}.type
        val dtos: List<CareGuideDto> = Gson().fromJson(json, type)
        return dtos.map { it.toDomain() }
    }
}

private data class CareGuideDto(
    val scientificName: String = "",
    val commonName: String = "",
    val aliases: List<String> = emptyList(),
    val sunlight: String = CareGuide.DEFAULT.sunlight,
    val wateringIntervalDays: Int = CareGuide.DEFAULT.wateringIntervalDays,
    val fertilizerSchedule: String = CareGuide.DEFAULT.fertilizerSchedule,
    val minSafeTempF: Double = CareGuide.DEFAULT.minSafeTempF,
    val minHardyZone: String = CareGuide.DEFAULT.minHardyZone,
    val careNotes: String = "",
) {
    fun toDomain() = CareGuide(
        scientificName = scientificName,
        commonName = commonName,
        aliases = aliases,
        sunlight = sunlight,
        wateringIntervalDays = wateringIntervalDays,
        fertilizerSchedule = fertilizerSchedule,
        minSafeTempF = minSafeTempF,
        minHardyZone = minHardyZone,
        careNotes = careNotes,
    )
}
