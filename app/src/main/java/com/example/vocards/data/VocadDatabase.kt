package com.example.vocards.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Project::class, Vocad::class], version = 4, exportSchema = true)
abstract class VocadDatabase : RoomDatabase() {
    abstract fun vocadDao(): VocadDao

    companion object {
        @Volatile
        private var Instance: VocadDatabase? = null

        /** Adds the import set a word belongs to. Existing words keep all their data and get no set. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocads ADD COLUMN setName TEXT")
            }
        }

        private val MIGRATIONS = arrayOf(MIGRATION_3_4)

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
