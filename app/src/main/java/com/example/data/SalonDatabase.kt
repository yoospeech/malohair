package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [HairstyleEntity::class, TryOnHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SalonDatabase : RoomDatabase() {
    abstract fun hairstyleDao(): HairstyleDao
    abstract fun historyDao(): TryOnHistoryDao

    companion object {
        @Volatile
        private var instance: SalonDatabase? = null

        fun getInstance(context: Context): SalonDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SalonDatabase::class.java,
                    "ai_hair_salon.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
