package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.schedule.WateringSchedule
import org.junit.Test

class WateringScheduleTest {
    @Test
    fun neverWateredPlantIsDueOnAddedDay() {
        val due = WateringSchedule.nextDueEpochDay(
            lastWateredEpochDay = null,
            intervalDays = 4,
            addedEpochDay = 20_000,
        )
        assertThat(due).isEqualTo(20_000)
        assertThat(WateringSchedule.isDue(20_000, due)).isTrue()
    }

    @Test
    fun wateringSchedulesNextDateByInterval() {
        val next = WateringSchedule.nextDueAfterWatering(wateredEpochDay = 20_000, intervalDays = 3)
        assertThat(next).isEqualTo(20_003)
        assertThat(WateringSchedule.isDue(20_002, next)).isFalse()
        assertThat(WateringSchedule.isDue(20_003, next)).isTrue()
    }

    @Test
    fun overdueDaysAreCountedFromDueDate() {
        assertThat(WateringSchedule.daysUntilDue(todayEpochDay = 20_010, nextDueEpochDay = 20_007))
            .isEqualTo(-3)
    }

    @Test
    fun intervalIsAtLeastOneDay() {
        assertThat(WateringSchedule.sanitizedIntervalDays(0)).isEqualTo(1)
        assertThat(WateringSchedule.nextDueAfterWatering(100, 0)).isEqualTo(101)
    }

    @Test
    fun inactivePlantsAreExcludedFromReminders() {
        assertThat(WateringSchedule.isActiveForReminders("ACTIVE")).isTrue()
        assertThat(WateringSchedule.isActiveForReminders("GIVEN_AWAY")).isFalse()
        assertThat(WateringSchedule.isActiveForReminders("LOST")).isFalse()
    }
}
