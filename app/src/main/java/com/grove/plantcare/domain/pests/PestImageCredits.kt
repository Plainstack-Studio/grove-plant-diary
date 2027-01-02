package com.grove.plantcare.domain.pests

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken

/**
 * Attribution for one bundled pest reference picture.
 * Mirrors an entry in the image source's CREDITS.json.
 */
data class PestImageCredit(
    val id: String,
    val title: String = "",
    val author: String = "",
    val sourceUrl: String = "",
    val license: String = "",
    val licenseUrl: String = "",
    /** True when the picture was resized or cropped from the source. */
    val modified: Boolean = false,
) {
    /** Note shown on the credits screen when the picture was changed. */
    val modifiedNote: String?
        get() = if (modified) MODIFIED_NOTE else null

    /** Short visible line shown under the picture, e.g. "Photo: Jane Doe, CC BY 4.0". */
    val attributionLine: String
        get() {
            val who = author.ifBlank { title }
            return when {
                who.isNotBlank() && license.isNotBlank() -> "Photo: $who, $license"
                who.isNotBlank() -> "Photo: $who"
                license.isNotBlank() -> "Photo: $license"
                else -> "Photo credit"
            }
        }

    /** Link opened when the attribution line is tapped. Prefers the source page. */
    val linkUrl: String?
        get() = sourceUrl.takeIf { it.isNotBlank() } ?: licenseUrl.takeIf { it.isNotBlank() }

    companion object {
        const val MODIFIED_NOTE = "Resized/cropped"
    }
}

object PestImageCreditsParser {
    fun parse(json: String): List<PestImageCredit> {
        if (json.isBlank()) return emptyList()
        val type = object : TypeToken<List<PestImageCreditDto>>() {}.type
        val dtos: List<PestImageCreditDto>? = try {
            Gson().fromJson(json, type)
        } catch (_: JsonSyntaxException) {
            null
        }
        return dtos.orEmpty().mapNotNull { dto ->
            val id = dto.id?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            PestImageCredit(
                id = id,
                title = dto.title?.trim().orEmpty(),
                author = dto.author?.trim().orEmpty(),
                sourceUrl = dto.source_url?.trim().orEmpty(),
                license = dto.license?.trim().orEmpty(),
                licenseUrl = dto.license_url?.trim().orEmpty(),
                modified = dto.modified.isTruthy(),
            )
        }
    }
}

/**
 * Checks a set of pest pictures and credits before they are bundled:
 * every pest id needs an image and a credit entry, no credit may point at an
 * unknown pest, required credit fields must be filled, and each image must be
 * at most [MAX_IMAGE_BYTES].
 */
object PestImageCreditsValidator {
    const val MAX_IMAGE_BYTES: Long = 60L * 1024L

    fun validate(
        pestIds: List<String>,
        imageSizes: Map<String, Long>,
        credits: List<PestImageCredit>,
    ): List<String> {
        val problems = mutableListOf<String>()
        val known = pestIds.toSet()
        val creditIds = credits.map { it.id }
        pestIds.forEach { id ->
            if (id !in imageSizes) problems += "Missing image for '$id' (expected $id.webp)"
            if (id !in creditIds) problems += "Missing credit entry for '$id'"
        }
        imageSizes.forEach { (id, size) ->
            if (id !in known) problems += "Image '$id.webp' does not match any pest id"
            if (size > MAX_IMAGE_BYTES) problems += "Image '$id.webp' is $size bytes, over the $MAX_IMAGE_BYTES byte limit"
            if (size <= 0L) problems += "Image '$id.webp' is empty"
        }
        creditIds.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            problems += "Duplicate credit entry for '$it'"
        }
        credits.forEach { credit ->
            if (credit.id !in known) problems += "Credit entry '${credit.id}' does not match any pest id"
            if (credit.author.isBlank()) problems += "Credit entry '${credit.id}' has no author"
            if (credit.license.isBlank()) problems += "Credit entry '${credit.id}' has no license"
            if (credit.sourceUrl.isBlank()) problems += "Credit entry '${credit.id}' has no source_url"
            listOf(credit.sourceUrl, credit.licenseUrl).filter { it.isNotBlank() }.forEach { url ->
                if (!url.startsWith("https://") && !url.startsWith("http://")) {
                    problems += "Credit entry '${credit.id}' has a link that is not http(s): $url"
                }
            }
        }
        return problems
    }
}

/** Accepts a JSON boolean, or the strings "true"/"yes", or a non-empty description of changes. */
private fun com.google.gson.JsonElement?.isTruthy(): Boolean {
    val el = this ?: return false
    if (!el.isJsonPrimitive) return false
    val p = el.asJsonPrimitive
    if (p.isBoolean) return p.asBoolean
    val text = p.asString.trim()
    return text.isNotEmpty() && !text.equals("false", true) && !text.equals("no", true) && !text.equals("none", true)
}

private data class PestImageCreditDto(
    val id: String? = null,
    val title: String? = null,
    val author: String? = null,
    val source_url: String? = null,
    val license: String? = null,
    val license_url: String? = null,
    val modified: com.google.gson.JsonElement? = null,
)
