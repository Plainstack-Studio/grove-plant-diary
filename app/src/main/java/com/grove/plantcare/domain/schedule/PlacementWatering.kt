package com.grove.plantcare.domain.schedule

import com.grove.plantcare.domain.profile.PlantPlacement
import kotlin.math.roundToInt

/**
 * Indoor plants usually dry out more slowly than the same species outdoors, so
 * Grove lengthens the watering interval when a plant is tagged Indoor and
 * shortens it again when the tag flips back to Outdoor. Users can still edit
 * the interval by hand after the automatic rewrite.
 */
object PlacementWatering {
    const val INDOOR_INTERVAL_MULTIPLIER = 2

    fun intervalForPlacement(outdoorIntervalDays: Int, placement: PlantPlacement): Int {
        val outdoor = WateringSchedule.sanitizedIntervalDays(outdoorIntervalDays)
        return if (placement.isIndoor) {
            WateringSchedule.sanitizedIntervalDays(outdoor * INDOOR_INTERVAL_MULTIPLIER)
        } else {
            outdoor
        }
    }

    fun rewriteOnPlacementChange(
        currentIntervalDays: Int,
        from: PlantPlacement,
        to: PlantPlacement,
    ): Int {
        val current = WateringSchedule.sanitizedIntervalDays(currentIntervalDays)
        if (from == to) return current
        return if (to.isIndoor) {
            WateringSchedule.sanitizedIntervalDays(current * INDOOR_INTERVAL_MULTIPLIER)
        } else {
            WateringSchedule.sanitizedIntervalDays(
                (current.toDouble() / INDOOR_INTERVAL_MULTIPLIER).roundToInt(),
            )
        }
    }
}
