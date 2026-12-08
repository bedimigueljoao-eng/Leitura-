package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BookEntity::class, BookNoteEntity::class, ReadingSessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CronoLivroDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: CronoLivroDatabase? = null

        fun getInstance(context: Context): CronoLivroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CronoLivroDatabase::class.java,
                    "cronolivro_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
