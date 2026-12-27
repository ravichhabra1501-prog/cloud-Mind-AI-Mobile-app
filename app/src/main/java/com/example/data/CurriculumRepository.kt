package com.example.data

import com.example.WeeklyCurriculum
import com.example.getSyllabusData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CurriculumRepository(
    private val curriculumDao: CurriculumDao
) {
    val curriculum: Flow<List<WeeklyCurriculum>> =
        curriculumDao.observeWeeksWithModules()
            .map { weeks -> weeks.map { it.toDomain() } }

    val completedModuleCount: Flow<Int> =
        curriculumDao.observeCompletedModuleCount()

    suspend fun seedIfNeeded(defaultCurriculum: List<WeeklyCurriculum> = getSyllabusData()) {
        curriculumDao.seedCurriculumIfEmpty(
            weeks = defaultCurriculum.toWeekEntities(),
            modules = defaultCurriculum.toModuleEntities()
        )
    }

    suspend fun setModuleCompletion(moduleId: String, isCompleted: Boolean) {
        val completedAt = if (isCompleted) System.currentTimeMillis() else null
        curriculumDao.updateModuleCompletion(
            moduleId = moduleId,
            isCompleted = isCompleted,
            completedAt = completedAt
        )
    }

    suspend fun toggleModuleCompletion(moduleId: String) {
        val existing = curriculumDao.getModuleById(moduleId) ?: return
        val nextState = !existing.isCompleted
        setModuleCompletion(moduleId = moduleId, isCompleted = nextState)
    }

    suspend fun resetAllProgress() {
        curriculumDao.resetAllCompletions()
    }
}
