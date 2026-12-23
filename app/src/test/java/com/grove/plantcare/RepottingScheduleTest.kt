package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.schedule.RepottingSchedule
import java.time.LocalDate
import org.junit.Test

class RepottingScheduleTest {
    private val added = LocalDate.of(2025, 1, 15).toEpochDay()

    @Test
    fun reminderIsOffByDefaultAndNeverDueWhenDisabled() {
        val today = LocalDate.of(2026, 12, 1).toEpochDay()
        assertThat(
            RepottingSchedule.isDue(
                enabled = false,
                lastRepottedEpochDay = added,
                addedEpochDay = added,
                intervalMonths = 15,
                todayEpochDay = today,
            ),
        ).isFalse()
    }

    @Test
    fun defaultFifteenMonthCycleBecomesDueOnAnniversaryMonth() {
        val due = RepottingSchedule.nextDueEpochDay(added, 15)
        assertThat(LocalDate.ofEpochDay(due)).isEqualTo(LocalDate.of(2026, 4, 15))
        assertThat(
            RepottingSchedule.isDue(true, added, added, 15, due - 1),
        ).isFalse()
        assertThat(
            RepottingSchedule.isDue(true, added, added, 15, due),
        ).isTrue()
    }

    @Test
    fun twelveAndEighteenMonthPresetsAreSupported() {
        assertThat(LocalDate.ofEpochDay(RepottingSchedule.nextDueEpochDay(added, 12)))
            .isEqualTo(LocalDate.of(2026, 1, 15))
        assertThat(LocalDate.ofEpochDay(RepottingSchedule.nextDueEpochDay(added, 18)))
            .isEqualTo(LocalDate.of(2026, 7, 15))
    }

    @Test
    fun markingRepottedResetsTheCycle() {
        val repotted = LocalDate.of(2026, 4, 20).toEpochDay()
        val next = RepottingSchedule.nextDueAfterRepot(repotted, 15)
        assertThat(LocalDate.ofEpochDay(next)).isEqualTo(LocalDate.of(2027, 7, 20))
    }

    @Test
    fun missingLastRepottedDateFallsBackToAddedDate() {
        val today = LocalDate.of(2026, 4, 15).toEpochDay()
        assertThat(
            RepottingSchedule.isDue(
                enabled = true,
                lastRepottedEpochDay = null,
                addedEpochDay = added,
                intervalMonths = 15,
                todayEpochDay = today,
            ),
        ).isTrue()
    }
}
