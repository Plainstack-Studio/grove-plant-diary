package com.grove.plantcare.domain.profile

enum class PlantStatus {
    ACTIVE,
    GIVEN_AWAY,
    LOST,
    ;

    val isActive: Boolean get() = this == ACTIVE

    companion object {
        fun fromStorage(raw: String?): PlantStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

data class ProfileSectionVisibility(
    val showWateringHistory: Boolean,
    val showNotes: Boolean,
    val showPhotoTimeline: Boolean,
    val showStatus: Boolean,
)

object ProfileSections {
    fun visibility(
        wateringEventCount: Int,
        notes: String?,
        photoCount: Int,
        status: PlantStatus,
    ): ProfileSectionVisibility = ProfileSectionVisibility(
        showWateringHistory = wateringEventCount > 0,
        showNotes = !notes.isNullOrBlank(),
        showPhotoTimeline = photoCount > 0,
        showStatus = status != PlantStatus.ACTIVE,
    )
}
