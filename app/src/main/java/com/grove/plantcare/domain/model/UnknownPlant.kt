package com.grove.plantcare.domain.model

object UnknownPlant {
    const val COMMON_NAME = "Unknown"
    const val SCIENTIFIC_NAME = ""

    fun isUnknown(scientificName: String?, commonName: String?): Boolean {
        val scientific = scientificName?.trim().orEmpty()
        val common = commonName?.trim().orEmpty()
        if (scientific.isNotEmpty()) return false
        return common.isEmpty() ||
            common.equals(COMMON_NAME, ignoreCase = true) ||
            common.equals("Unknown plant", ignoreCase = true)
    }

    fun displayCommonName(scientificName: String?, commonName: String?): String {
        if (isUnknown(scientificName, commonName)) return COMMON_NAME
        return commonName?.trim().orEmpty().ifBlank { scientificName?.trim().orEmpty() }
    }
}
