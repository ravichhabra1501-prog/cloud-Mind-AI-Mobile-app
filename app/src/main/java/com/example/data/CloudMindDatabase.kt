package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CurriculumWeekEntity::class,
        CurriculumModuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CloudMindDatabase : RoomDatabase() {

    abstract fun curriculumDao(): CurriculumDao

    companion object {
        private const val DATABASE_NAME = "cloudmind_curriculum.db"

        @Volatile
        private var INSTANCE: CloudMindDatabase? = null

        fun getInstance(context: Context): CloudMindDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CloudMindDatabase::class.java,
                    DATABASE_NAME
                ).build().also { database ->
                    INSTANCE = database
                }
            }
        }
    }
}
