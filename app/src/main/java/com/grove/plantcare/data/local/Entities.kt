package com.grove.plantcare.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "plants")
data class PlantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String? = null,
    val scientificName: String,
    val commonName: String,
    val coverPhotoPath: String? = null,
    val sunlight: String,
    val wateringIntervalDays: Int,
    val fertilizerSchedule: String,
    val minSafeTempF: Double,
    val minHardyZone: String,
    val careNotes: String = "",
    val lastWateredEpochDay: Long? = null,
    val nextWateringEpochDay: Long,
    val addedEpochDay: Long,
    val repotReminderEnabled: Boolean = false,
    val repotIntervalMonths: Int = 15,
    val lastRepottedEpochDay: Long? = null,
    val status: String = "ACTIVE",
    val statusEpochDay: Long? = null,
    val statusNote: String? = null,
    val notes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val placement: String = "OUTDOOR",
)

@Entity(
    tableName = "watering_events",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class WateringEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val wateredEpochDay: Long,
    val wateredAtMillis: Long,
    val source: String = "manual",
)

@Entity(
    tableName = "plant_photos",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class PlantPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val filePath: String,
    val takenAtMillis: Long,
)
