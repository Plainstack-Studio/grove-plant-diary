package com.grove.plantcare.data.pests

import android.content.Context
import com.grove.plantcare.domain.pests.PestImageCredit
import com.grove.plantcare.domain.pests.PestImageCreditsParser

/**
 * Bundled pest reference pictures and their credits, both optional so the guide
 * still works before pictures are added or if one is missing.
 *
 * Pictures live at assets/pests/<id>.webp and credits at assets/pests/credits.json.
 */
class PestImageCatalog(context: Context) {
    private val assets = context.applicationContext.assets

    private val imageIds: Set<String> = runCatching {
        assets.list(DIR).orEmpty()
            .filter { it.endsWith(EXT) }
            .map { it.removeSuffix(EXT) }
            .toSet()
    }.getOrDefault(emptySet())

    private val credits: List<PestImageCredit> = runCatching {
        assets.open("$DIR/$CREDITS").bufferedReader().use { PestImageCreditsParser.parse(it.readText()) }
    }.getOrDefault(emptyList())

    fun hasImage(pestId: String): Boolean = pestId in imageIds

    /** Coil model for a bundled picture, or null when there is none. */
    fun imageModel(pestId: String): String? =
        if (hasImage(pestId)) "file:///android_asset/$DIR/$pestId$EXT" else null

    fun creditFor(pestId: String): PestImageCredit? = credits.firstOrNull { it.id == pestId }

    /** Credits for pests that actually have a bundled picture, in guide order. */
    fun creditsFor(pestIdsInOrder: List<String>): List<PestImageCredit> =
        pestIdsInOrder.mapNotNull { id -> creditFor(id)?.takeIf { hasImage(id) } }

    companion object {
        const val DIR = "pests"
        const val EXT = ".webp"
        const val CREDITS = "credits.json"
    }
}
