package com.grove.plantcare.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.grove.plantcare.domain.profile.PlantPlacement

object GroveMigrations {
    const val ADD_PLACEMENT_SQL =
        "ALTER TABLE plants ADD COLUMN placement TEXT NOT NULL DEFAULT '${PlantPlacement.DEFAULT_STORAGE}'"

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(ADD_PLACEMENT_SQL)
        }
    }
}
