package com.grove.plantcare.data.pests

import android.content.Context
import com.grove.plantcare.domain.pests.PestGuide
import com.grove.plantcare.domain.pests.PestGuideParser
import com.grove.plantcare.domain.pests.PestGuideSearch

class PestGuideCatalog(context: Context) {
    private val guides: List<PestGuide> = load(context)

    fun all(): List<PestGuide> = guides

    fun search(query: String): List<PestGuide> = PestGuideSearch.filter(guides, query)

    private fun load(context: Context): List<PestGuide> {
        val json = context.assets.open("pest_guides.json").bufferedReader().use { it.readText() }
        return PestGuideParser.parse(json)
    }
}
