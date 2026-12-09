package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        BookNoteEntity::class,
        ReadingSessionEntity::class,
        DailyProgressEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class CronoLivroDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: CronoLivroDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN category TEXT NOT NULL DEFAULT 'Geral'")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN dailyPageGoal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE books ADD COLUMN targetFinishDateMillis INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_progress` (`dateKey` TEXT NOT NULL, `pagesRead` INTEGER NOT NULL, `readingSeconds` INTEGER NOT NULL, PRIMARY KEY(`dateKey`))"
                )
            }
        }

        fun getInstance(context: Context): CronoLivroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CronoLivroDatabase::class.java,
                    "cronolivro_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
