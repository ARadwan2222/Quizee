package com.example.vocards.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(entities = [Project::class, Vocad::class], version = 3, exportSchema = true)
abstract class VocadDatabase : RoomDatabase() {
    abstract fun vocadDao(): VocadDao

    companion object {
        @Volatile
        private var Instance: VocadDatabase? = null

        // Add explicit migrations here for every future version bump, e.g.
        // val MIGRATION_3_4 = object : Migration(3, 4) { override fun migrate(db: SupportSQLiteDatabase) { ... } }
        private val MIGRATIONS = emptyArray<Migration>()

        fun getDatabase(context: Context): VocadDatabase {
            return Instance ?: synchronized(this) {
                Instance ?: Room.databaseBuilder(
                    context.applicationContext, VocadDatabase::class.java, "vocad_database"
                )
                    .addMigrations(*MIGRATIONS)
                    // Schemas for v1/v2 were never exported, so only those legacy versions may be wiped.
                    .fallbackToDestructiveMigrationFrom(true, 1, 2)
                    .build()
                    .also { Instance = it }
            }
        }
    }
}
