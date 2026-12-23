package com.grove.plantcare.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

fun formatEpochDay(epochDay: Long?): String {
    if (epochDay == null) return "—"
    return LocalDate.ofEpochDay(epochDay).format(dateFormat)
}

fun formatTempF(value: Double): String = "${value.toInt()}°F"
