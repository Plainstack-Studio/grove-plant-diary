package com.grove.plantcare.domain.profile

enum class PlantPlacement {
    INDOOR,
    OUTDOOR,
    ;

    val isIndoor: Boolean get() = this == INDOOR

    val label: String
        get() = when (this) {
            INDOOR -> "Indoor"
            OUTDOOR -> "Outdoor"
        }

    companion object {
        const val DEFAULT_STORAGE = "OUTDOOR"

        fun fromStorage(raw: String?): PlantPlacement =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OUTDOOR
    }
}
