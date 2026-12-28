package com.grove.plantcare.data.propagation

import android.content.Context
import com.grove.plantcare.domain.propagation.PropagationGuide
import com.grove.plantcare.domain.propagation.PropagationLibrary
import com.grove.plantcare.domain.propagation.PropagationLookup
import com.grove.plantcare.domain.propagation.PropagationParser

class PropagationCatalog(context: Context) {
    private val library: PropagationLibrary = load(context)

    fun all(): List<PropagationGuide> = library.guides

    fun find(scientificName: String?, commonName: String? = ""): PropagationGuide =
        PropagationLookup.find(library, scientificName, commonName)

    private fun load(context: Context): PropagationLibrary {
        val json = context.assets.open("propagation_guides.json").bufferedReader().use { it.readText() }
        return PropagationParser.parse(json)
    }
}
