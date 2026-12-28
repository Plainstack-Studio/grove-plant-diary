package com.grove.plantcare.data.changelog

import android.content.Context
import com.grove.plantcare.domain.changelog.ChangelogEntry
import com.grove.plantcare.domain.changelog.ChangelogParser

class ChangelogCatalog(context: Context) {
    private val entries: List<ChangelogEntry> = load(context)

    fun all(): List<ChangelogEntry> = entries

    private fun load(context: Context): List<ChangelogEntry> {
        val json = context.assets.open("changelog.json").bufferedReader().use { it.readText() }
        return ChangelogParser.parse(json)
    }
}
