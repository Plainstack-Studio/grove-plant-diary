package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.profile.PlantStatus
import com.grove.plantcare.domain.profile.ProfileSections
import org.junit.Test

class ProfileSectionsTest {
    @Test
    fun emptyActiveProfileHidesOptionalSections() {
        val visibility = ProfileSections.visibility(
            wateringEventCount = 0,
            notes = "  ",
            photoCount = 0,
            status = PlantStatus.ACTIVE,
        )
        assertThat(visibility.showWateringHistory).isFalse()
        assertThat(visibility.showNotes).isFalse()
        assertThat(visibility.showPhotoTimeline).isFalse()
        assertThat(visibility.showStatus).isFalse()
    }

    @Test
    fun sectionsAppearOnlyAfterDataExists() {
        val visibility = ProfileSections.visibility(
            wateringEventCount = 1,
            notes = "Moved to the east patio",
            photoCount = 2,
            status = PlantStatus.ACTIVE,
        )
        assertThat(visibility.showWateringHistory).isTrue()
        assertThat(visibility.showNotes).isTrue()
        assertThat(visibility.showPhotoTimeline).isTrue()
        assertThat(visibility.showStatus).isFalse()
    }

    @Test
    fun givenAwayOrLostRevealsStatusSection() {
        assertThat(
            ProfileSections.visibility(0, null, 0, PlantStatus.GIVEN_AWAY).showStatus,
        ).isTrue()
        assertThat(
            ProfileSections.visibility(0, null, 0, PlantStatus.LOST).showStatus,
        ).isTrue()
    }
}
