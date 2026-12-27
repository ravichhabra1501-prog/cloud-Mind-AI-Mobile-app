package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.StudySession
import com.example.WeeklyCurriculum

@Entity(tableName = "curriculum_weeks")
data class CurriculumWeekEntity(
    @PrimaryKey val weekNumber: Int,
    val theme: String,
    val description: String
)

@Entity(
    tableName = "curriculum_modules",
    foreignKeys = [
        ForeignKey(
            entity = CurriculumWeekEntity::class,
            parentColumns = ["weekNumber"],
            childColumns = ["weekNumber"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["weekNumber"])]
)
data class CurriculumModuleEntity(
    @PrimaryKey val id: String,
    val weekNumber: Int,
    val orderIndex: Int,
    val title: String,
    val summary: String,
    val labTitle: String,
    val labSummary: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null
)

data class WeekWithModules(
    @Embedded val week: CurriculumWeekEntity,
    @Relation(
        parentColumn = "weekNumber",
        entityColumn = "weekNumber"
    )
    val modules: List<CurriculumModuleEntity>
)

fun WeekWithModules.toDomain(): WeeklyCurriculum {
    return WeeklyCurriculum(
        weekNumber = week.weekNumber,
        theme = week.theme,
        description = week.description,
        sessions = modules
            .sortedBy { it.orderIndex }
            .map { module ->
                StudySession(
                    id = module.id,
                    title = module.title,
                    summary = module.summary,
                    labTitle = module.labTitle,
                    labSummary = module.labSummary,
                    isCompleted = module.isCompleted,
                    completedAt = module.completedAt
                )
            }
    )
}

fun List<WeeklyCurriculum>.toWeekEntities(): List<CurriculumWeekEntity> {
    return map { week ->
        CurriculumWeekEntity(
            weekNumber = week.weekNumber,
            theme = week.theme,
            description = week.description
        )
    }
}

fun List<WeeklyCurriculum>.toModuleEntities(): List<CurriculumModuleEntity> {
    return flatMap { week ->
        week.sessions.mapIndexed { index, session ->
            CurriculumModuleEntity(
                id = session.id,
                weekNumber = week.weekNumber,
                orderIndex = index,
                title = session.title,
                summary = session.summary,
                labTitle = session.labTitle,
                labSummary = session.labSummary,
                isCompleted = session.isCompleted,
                completedAt = session.completedAt
            )
        }
    }
}
