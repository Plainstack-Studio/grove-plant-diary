package com.grove.plantcare.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlantEntity::class, WateringEventEntity::class, PlantPhotoEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class GroveDatabase : RoomDatabase() {
    abstract fun plantDao(): PlantDao

    companion object {
        fun create(context: Context): GroveDatabase =
            Room.databaseBuilder(context, GroveDatabase::class.java, "grove.db")
                .addMigrations(GroveMigrations.MIGRATION_1_2)
                .build()
    }
}
