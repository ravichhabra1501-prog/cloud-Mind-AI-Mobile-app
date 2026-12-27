package com.example

import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

data class StudySession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val summary: String,
    val labTitle: String,
    val labSummary: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null
)

data class WeeklyCurriculum(
    val weekNumber: Int,
    val theme: String,
    val description: String,
    val sessions: List<StudySession>
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class QuizQuestion(
    val id: Int,
    val question: String,
    val options: List<String>,
    val correctAnswerIndex: Int,
    val explanation: String
)

data class ChartPoint(
    val label: String,
    val studyHours: Float,
    val complexity: Float,
    val theme: String
)

data class ArchNodeDetail(
    val title: String,
    val techDetails: String,
    val learningOutcome: String
)

enum class ParserState {
    IDLE,
    PROCESSING,
    SUCCESS
}

data class TabItem(
    val id: String,
    val title: String,
    val icon: ImageVector
) {
    val label: String get() = title
}
