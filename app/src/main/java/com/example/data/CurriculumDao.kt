package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CurriculumDao {

    @Transaction
    @Query("SELECT * FROM curriculum_weeks ORDER BY weekNumber ASC")
    fun observeWeeksWithModules(): Flow<List<WeekWithModules>>

    @Query("SELECT * FROM curriculum_modules ORDER BY weekNumber ASC, orderIndex ASC")
    fun observeAllModules(): Flow<List<CurriculumModuleEntity>>

    @Query("SELECT COUNT(*) FROM curriculum_modules WHERE isCompleted = 1")
    fun observeCompletedModuleCount(): Flow<Int>

    @Query("SELECT * FROM curriculum_modules WHERE id = :moduleId LIMIT 1")
    suspend fun getModuleById(moduleId: String): CurriculumModuleEntity?

    @Query("SELECT COUNT(*) FROM curriculum_modules")
    suspend fun getModuleCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWeeks(weeks: List<CurriculumWeekEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertModules(modules: List<CurriculumModuleEntity>)

    @Query("UPDATE curriculum_modules SET isCompleted = :isCompleted, completedAt = :completedAt WHERE id = :moduleId")
    suspend fun updateModuleCompletion(
        moduleId: String,
        isCompleted: Boolean,
        completedAt: Long?
    )

    @Query("UPDATE curriculum_modules SET isCompleted = 0, completedAt = NULL")
    suspend fun resetAllCompletions()

    @Transaction
    suspend fun seedCurriculumIfEmpty(
        weeks: List<CurriculumWeekEntity>,
        modules: List<CurriculumModuleEntity>
    ) {
        if (getModuleCount() == 0) {
            insertWeeks(weeks)
            insertModules(modules)
        }
    }
}
