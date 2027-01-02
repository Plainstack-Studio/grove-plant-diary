package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.domain.pests.PestGuideParser
import com.grove.plantcare.domain.pests.PestImageCreditsParser
import com.grove.plantcare.domain.pests.PestImageCreditsValidator
import com.grove.plantcare.domain.reminder.DailyReminderTime
import com.grove.plantcare.domain.reminder.WaterDuePlants
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class GroveV13FeaturesTest {
    private fun assetFile(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.first { it.exists() }
    }

    private fun plant(
        id: Long,
        name: String,
        nextWatering: Long,
        status: String = "ACTIVE",
        nickname: String? = null,
    ) = PlantEntity(
        id = id,
        nickname = nickname,
        scientificName = "Testus plantus",
        commonName = name,
        sunlight = "Bright",
        wateringIntervalDays = 7,
        fertilizerSchedule = "",
        minSafeTempF = 40.0,
        minHardyZone = "9a",
        nextWateringEpochDay = nextWatering,
        addedEpochDay = 100,
        status = status,
        createdAtMillis = 0,
        updatedAtMillis = 0,
    )

    // ---- Due-plant query ----

    @Test
    fun duePlantsIncludeTodayAndOverdueActivePlantsOnly() {
        val today = 200L
        val plants = listOf(
            plant(1, "Due today", 200),
            plant(2, "Overdue", 195),
            plant(3, "Due tomorrow", 201),
            plant(4, "Archived and overdue", 190, status = "GIVEN_AWAY"),
            plant(5, "Lost and due", 200, status = "LOST"),
        )
        val due = WaterDuePlants.from(plants, today)
        assertThat(due.map { it.plantId }).containsExactly(2L, 1L).inOrder()
        assertThat(due.first().daysOverdue).isEqualTo(5L)
    }

    @Test
    fun duePlantsAreEmptyWhenNothingIsDue() {
        val due = WaterDuePlants.from(listOf(plant(1, "Later", 300)), 200L)
        assertThat(due).isEmpty()
    }

    @Test
    fun duePlantsUseNicknameWhenPresent() {
        val due = WaterDuePlants.from(listOf(plant(1, "Pothos", 200, nickname = "Kitchen pothos")), 200L)
        assertThat(due.single().displayName).isEqualTo("Kitchen pothos")
    }

    @Test
    fun duePlantsFallBackToScheduleWhenNextWateringMissing() {
        // nextWateringEpochDay 0 means "not stored": never watered, so due on the added day (100).
        val due = WaterDuePlants.from(listOf(plant(1, "Never watered", 0)), 150L)
        assertThat(due.map { it.plantId }).containsExactly(1L)
    }

    // ---- Scheduler time math ----

    private val newYork = ZoneId.of("America/New_York")

    private fun at(zone: ZoneId, y: Int, mo: Int, d: Int, h: Int, mi: Int): ZonedDateTime =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone)

    @Test
    fun nextRunIsLaterTodayWhenTimeHasNotPassed() {
        val now = at(newYork, 2027, 1, 5, 7, 15)
        val next = DailyReminderTime.nextOccurrence(now, 9, 0)
        assertThat(next).isEqualTo(at(newYork, 2027, 1, 5, 9, 0))
        assertThat(DailyReminderTime.delayUntilNext(now, 9, 0)).isEqualTo(Duration.ofMinutes(105))
    }

    @Test
    fun nextRunRollsOverToTomorrowWhenTimeHasPassedOrIsNow() {
        assertThat(DailyReminderTime.nextOccurrence(at(newYork, 2027, 1, 5, 9, 30), 9, 0))
            .isEqualTo(at(newYork, 2027, 1, 6, 9, 0))
        assertThat(DailyReminderTime.nextOccurrence(at(newYork, 2027, 1, 5, 9, 0), 9, 0))
            .isEqualTo(at(newYork, 2027, 1, 6, 9, 0))
        // Month and year boundaries.
        assertThat(DailyReminderTime.nextOccurrence(at(newYork, 2026, 12, 31, 23, 0), 9, 0))
            .isEqualTo(at(newYork, 2027, 1, 1, 9, 0))
    }

    @Test
    fun springForwardKeepsLocalTimeAndShortensElapsedDelay() {
        // DST starts March 14, 2027 in New York: 2:00 AM jumps to 3:00 AM.
        val now = at(newYork, 2027, 3, 13, 23, 0)
        val next = DailyReminderTime.nextOccurrence(now, 9, 0)
        assertThat(next.toLocalDate()).isEqualTo(LocalDate.of(2027, 3, 14))
        assertThat(next.hour).isEqualTo(9)
        assertThat(DailyReminderTime.delayUntilNext(now, 9, 0)).isEqualTo(Duration.ofHours(9))
    }

    @Test
    fun fallBackKeepsLocalTimeAndLengthensElapsedDelay() {
        // DST ends November 7, 2027 in New York: 2:00 AM falls back to 1:00 AM.
        val now = at(newYork, 2027, 11, 6, 23, 0)
        val next = DailyReminderTime.nextOccurrence(now, 9, 0)
        assertThat(next.toLocalDate()).isEqualTo(LocalDate.of(2027, 11, 7))
        assertThat(next.hour).isEqualTo(9)
        assertThat(DailyReminderTime.delayUntilNext(now, 9, 0)).isEqualTo(Duration.ofHours(11))
    }

    @Test
    fun reminderTimeInsideSpringForwardGapMovesForward() {
        val now = at(newYork, 2027, 3, 14, 1, 0)
        val next = DailyReminderTime.nextOccurrence(now, 2, 30)
        assertThat(next.toLocalDate()).isEqualTo(LocalDate.of(2027, 3, 14))
        assertThat(next.hour).isEqualTo(3)
        assertThat(next.minute).isEqualTo(30)
    }

    @Test
    fun timeZoneChangeRecomputesAgainstNewLocalTime() {
        val instant = at(ZoneId.of("UTC"), 2027, 1, 5, 13, 0).toInstant()
        val tokyo = instant.atZone(ZoneId.of("Asia/Tokyo")) // 22:00 local
        val losAngeles = instant.atZone(ZoneId.of("America/Los_Angeles")) // 05:00 local
        assertThat(DailyReminderTime.nextOccurrence(tokyo, 9, 0).toLocalDate()).isEqualTo(LocalDate.of(2027, 1, 6))
        assertThat(DailyReminderTime.nextOccurrence(losAngeles, 9, 0).toLocalDate()).isEqualTo(LocalDate.of(2027, 1, 5))
        assertThat(DailyReminderTime.nextOccurrence(tokyo, 9, 0).hour).isEqualTo(9)
    }

    @Test
    fun afterRunSchedulesTomorrowEvenIfDeliveredSlightlyEarly() {
        val early = at(newYork, 2027, 1, 5, 8, 55)
        assertThat(DailyReminderTime.nextAfterRun(early, 9, 0)).isEqualTo(at(newYork, 2027, 1, 6, 9, 0))
        val onTime = at(newYork, 2027, 1, 5, 9, 2)
        assertThat(DailyReminderTime.nextAfterRun(onTime, 9, 0)).isEqualTo(at(newYork, 2027, 1, 6, 9, 0))
    }

    @Test
    fun afterRunDelayedPastMidnightKeepsThatDaysOccurrence() {
        val late = at(newYork, 2027, 1, 6, 0, 30)
        assertThat(DailyReminderTime.nextAfterRun(late, 9, 0)).isEqualTo(at(newYork, 2027, 1, 6, 9, 0))
    }

    @Test
    fun defaultReminderTimeIsNineAm() {
        assertThat(DailyReminderTime.DEFAULT_HOUR).isEqualTo(9)
        assertThat(DailyReminderTime.DEFAULT_MINUTE).isEqualTo(0)
    }

    // ---- Credits validation ----

    private val pestIds = listOf("a", "b")
    private fun creditsJson(extra: String = "") = """
        [
          {"id":"a","title":"File:A.jpg","author":"Ann","source_url":"https://example.org/a","license":"CC BY 4.0","license_url":"https://creativecommons.org/licenses/by/4.0","modified":true},
          {"id":"b","title":"File:B.jpg","author":"Bob","source_url":"https://example.org/b","license":"CC0","license_url":"https://creativecommons.org/publicdomain/zero/1.0/","modified":false}$extra
        ]
    """.trimIndent()

    @Test
    fun creditsParserReadsBooleanModified() {
        val credits = PestImageCreditsParser.parse(creditsJson())
        assertThat(credits).hasSize(2)
        assertThat(credits[0].modified).isTrue()
        assertThat(credits[0].modifiedNote).isEqualTo("Resized/cropped")
        assertThat(credits[1].modified).isFalse()
        assertThat(credits[1].modifiedNote).isNull()
        assertThat(credits[0].attributionLine).isEqualTo("Photo: Ann, CC BY 4.0")
    }

    @Test
    fun creditsParserHandlesMissingOrInvalidJson() {
        assertThat(PestImageCreditsParser.parse("")).isEmpty()
        assertThat(PestImageCreditsParser.parse("{not json")).isEmpty()
    }

    @Test
    fun validationPassesForCompleteSet() {
        val problems = PestImageCreditsValidator.validate(
            pestIds,
            mapOf("a" to 10_000L, "b" to 60L * 1024L),
            PestImageCreditsParser.parse(creditsJson()),
        )
        assertThat(problems).isEmpty()
    }

    @Test
    fun validationFlagsMissingImageMissingCreditOversizeAndUnknownIds() {
        val credits = PestImageCreditsParser.parse(
            creditsJson(""",{"id":"zz","author":"Z","source_url":"https://example.org/z","license":"CC0"}"""),
        ).filter { it.id != "b" }
        val problems = PestImageCreditsValidator.validate(
            pestIds,
            mapOf("a" to 60L * 1024L + 1, "qq" to 100L),
            credits,
        )
        assertThat(problems.any { it.contains("Missing image for 'b'") }).isTrue()
        assertThat(problems.any { it.contains("Missing credit entry for 'b'") }).isTrue()
        assertThat(problems.any { it.contains("over the") }).isTrue()
        assertThat(problems.any { it.contains("'qq.webp' does not match") }).isTrue()
        assertThat(problems.any { it.contains("'zz' does not match") }).isTrue()
    }

    @Test
    fun bundledPestImagesAndCreditsAreCompleteWhenPresent() {
        val dir = assetFile("pest_guides.json").parentFile.resolve("pests")
        val ids = PestGuideParser.parse(assetFile("pest_guides.json").readText()).map { it.id }
        assertThat(ids).hasSize(10)
        val creditsFile = dir.resolve("credits.json")
        if (!creditsFile.exists()) return // pictures not bundled yet
        val sizes = dir.listFiles().orEmpty().filter { it.extension == "webp" }.associate { it.nameWithoutExtension to it.length() }
        val credits = PestImageCreditsParser.parse(creditsFile.readText())
        assertThat(PestImageCreditsValidator.validate(ids, sizes, credits)).isEmpty()
        assertThat(credits.map { it.id }).containsExactlyElementsIn(ids).inOrder()
    }
}
