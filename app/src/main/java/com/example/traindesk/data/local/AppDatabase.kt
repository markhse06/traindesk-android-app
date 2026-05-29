package com.example.traindesk.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ClientEntity::class, WorkoutEntity::class, WorkoutPackageEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun baseDao(): BaseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "traindesk_database"
                )
                    .fallbackToDestructiveMigration() // Если поменяем схему базы, она пересоздастся без падения приложения
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
