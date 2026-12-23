package com.grove.plantcare.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantDao {
    @Query("SELECT * FROM plants ORDER BY COALESCE(NULLIF(nickname, ''), commonName, scientificName) COLLATE NOCASE")
    fun observePlants(): Flow<List<PlantEntity>>

    @Query("SELECT * FROM plants WHERE id = :id")
    fun observePlant(id: Long): Flow<PlantEntity?>

    @Query("SELECT * FROM plants WHERE id = :id")
    suspend fun getPlant(id: Long): PlantEntity?

    @Query("SELECT * FROM plants")
    suspend fun getAllPlants(): List<PlantEntity>

    @Query("SELECT * FROM plants WHERE status = 'ACTIVE'")
    suspend fun getActivePlants(): List<PlantEntity>

    @Query("SELECT * FROM watering_events")
    suspend fun getAllWatering(): List<WateringEventEntity>

    @Query("SELECT * FROM plant_photos")
    suspend fun getAllPhotos(): List<PlantPhotoEntity>

    @Query("DELETE FROM watering_events")
    suspend fun deleteAllWatering()

    @Query("DELETE FROM plant_photos")
    suspend fun deleteAllPhotos()

    @Query("DELETE FROM plants")
    suspend fun deleteAllPlants()

    @Insert
    suspend fun insertPlant(plant: PlantEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlantReplace(plant: PlantEntity)

    @Update
    suspend fun updatePlant(plant: PlantEntity)

    @Query("DELETE FROM plants WHERE id = :id")
    suspend fun deletePlant(id: Long)

    @Query("SELECT * FROM watering_events WHERE plantId = :plantId ORDER BY wateredAtMillis DESC")
    fun observeWatering(plantId: Long): Flow<List<WateringEventEntity>>

    @Query("SELECT COUNT(*) FROM watering_events WHERE plantId = :plantId")
    suspend fun wateringCount(plantId: Long): Int

    @Insert
    suspend fun insertWatering(event: WateringEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWateringReplace(event: WateringEventEntity)

    @Query("SELECT * FROM plant_photos WHERE plantId = :plantId ORDER BY takenAtMillis ASC")
    fun observePhotos(plantId: Long): Flow<List<PlantPhotoEntity>>

    @Query("SELECT COUNT(*) FROM plant_photos WHERE plantId = :plantId")
    suspend fun photoCount(plantId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PlantPhotoEntity): Long

    @Query("DELETE FROM plant_photos WHERE id = :id")
    suspend fun deletePhoto(id: Long)

    @Transaction
    suspend fun markWatered(
        plant: PlantEntity,
        wateredEpochDay: Long,
        wateredAtMillis: Long,
        nextDueEpochDay: Long,
        source: String,
    ) {
        insertWatering(
            WateringEventEntity(
                plantId = plant.id,
                wateredEpochDay = wateredEpochDay,
                wateredAtMillis = wateredAtMillis,
                source = source,
            ),
        )
        updatePlant(
            plant.copy(
                lastWateredEpochDay = wateredEpochDay,
                nextWateringEpochDay = nextDueEpochDay,
                updatedAtMillis = wateredAtMillis,
            ),
        )
    }
}
