package com.grove.plantcare.domain.changelog

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.grove.plantcare.domain.update.VersionCompare

data class ChangelogEntry(
    val version: String,
    val date: String,
    val highlights: List<String>,
) {
    val versionLabel: String
        get() = if (version.startsWith("v", ignoreCase = true)) version else "v$version"
}

object ChangelogParser {
    fun parse(json: String): List<ChangelogEntry> {
        val type = object : TypeToken<List<ChangelogDto>>() {}.type
        val dtos: List<ChangelogDto>? = Gson().fromJson(json, type)
        return newestFirst(dtos.orEmpty().map { it.toDomain() })
    }

    fun newestFirst(entries: List<ChangelogEntry>): List<ChangelogEntry> =
        entries.sortedWith { a, b ->
            when {
                VersionCompare.isNewer(a.version, b.version) -> -1
                VersionCompare.isNewer(b.version, a.version) -> 1
                else -> b.date.compareTo(a.date)
            }
        }

    fun containsVersion(entries: List<ChangelogEntry>, version: String): Boolean {
        val target = VersionCompare.normalize(version)
        return entries.any { VersionCompare.normalize(it.version) == target }
    }
}

private data class ChangelogDto(
    val version: String? = null,
    val date: String? = null,
    val highlights: List<String>? = null,
) {
    fun toDomain() = ChangelogEntry(
        version = version.orEmpty().trim(),
        date = date.orEmpty().trim(),
        highlights = highlights.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
    )
}
