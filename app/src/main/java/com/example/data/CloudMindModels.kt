package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface UploadState {
    data object Idle : UploadState
    data object Reading : UploadState
    data object Analyzing : UploadState
    data object Saving : UploadState
    data class Success(val syllabusTitle: String) : UploadState
    data class Error(val message: String) : UploadState
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val activeSyllabusId: String? = null,
    val dailyGoalActions: Long = 2L,
    val weeklyGoalSessions: Long = 5L,
    val milestoneTargetSessions: Long = 20L,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyllabusDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileName: String = "",
    val sourceType: String = "DEFAULT",
    val analysisSummary: String = "",
    val keyPoints: List<String> = emptyList(),
    val weekCount: Long = 0L,
    val sessionCount: Long = 0L,
    val quizQuestionCount: Long = 0L,
    @ServerTimestamp val uploadedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syllabusId: String = "",
    val weekNumber: Long = 1L,
    val weekTheme: String = "",
    val weekDescription: String = "",
    val orderIndex: Long = 0L,
    val title: String = "",
    val summary: String = "",
    val labTitle: String = "",
    val labSummary: String = "",
    val keyPoints: List<String> = emptyList(),
    val completed: Boolean = false,
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizQuestionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syllabusId: String = "",
    val orderIndex: Long = 0L,
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctAnswerIndex: Long = 0L,
    val explanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttemptDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syllabusId: String = "",
    val syllabusTitle: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val accuracyPercent: Long = 0L,
    val durationSeconds: Long = 0L,
    val analysisSummary: String = "",
    val keyPoints: List<String> = emptyList(),
    @ServerTimestamp val takenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val syllabusId: String = "general",
    val syllabusTitle: String = "General",
    val title: String = "",
    val transcript: String = "",
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ParsedSessionInput(
    val title: String,
    val summary: String,
    val labTitle: String,
    val labSummary: String,
    val keyPoints: List<String>
)

data class ParsedWeekInput(
    val weekNumber: Int,
    val theme: String,
    val description: String,
    val sessions: List<ParsedSessionInput>
)

data class ParsedQuizQuestionInput(
    val question: String,
    val options: List<String>,
    val correctAnswerIndex: Int,
    val explanation: String
)

data class ParsedSyllabusResult(
    val title: String,
    val fileName: String,
    val sourceType: String,
    val analysisSummary: String,
    val keyPoints: List<String>,
    val weeks: List<ParsedWeekInput>,
    val quizQuestions: List<ParsedQuizQuestionInput>
)

data class QuizAnalysisResult(
    val analysisSummary: String,
    val keyPoints: List<String>
)

data class DiagramNodeInput(
    val id: String,
    val label: String,
    val role: String,
    val step: Int
)

data class DiagramEdgeInput(
    val fromId: String,
    val toId: String,
    val label: String
)

enum class DiagramLayoutType {
    FLOW,
    HIERARCHY,
    CYCLE
}

data class TopicDiagram(
    val title: String,
    val layoutType: DiagramLayoutType,
    val caption: String,
    val nodes: List<DiagramNodeInput>,
    val edges: List<DiagramEdgeInput>
)

data class SubtopicReferenceNote(
    val title: String,
    val explanation: String,
    val keyTakeaway: String,
    val exampleOrTip: String,
    val diagram: TopicDiagram?
)

data class ModuleReferenceGuide(
    val sessionId: String,
    val moduleTitle: String,
    val weekNumber: Int,
    val overview: String,
    val coreExplanation: String,
    val keyTerms: List<String>,
    val topicDiagram: TopicDiagram,
    val subtopics: List<SubtopicReferenceNote>,
    val quickSummary: String,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

sealed interface ReferenceNotesState {
    data object Idle : ReferenceNotesState
    data class Loading(val sessionId: String, val moduleTitle: String) : ReferenceNotesState
    data class Ready(val guide: ModuleReferenceGuide) : ReferenceNotesState
    data class Error(val sessionId: String, val moduleTitle: String, val message: String) : ReferenceNotesState
}

enum class FlashcardFocus(val label: String) {
    BOTH("AWS + Agentic AI"),
    AWS("AWS Cloud"),
    AGENTIC_AI("Agentic AI"),
    SYLLABUS("Active Syllabus")
}

enum class RecallRating {
    AGAIN,
    GOOD,
    EASY
}

data class FlashcardItem(
    val id: String,
    val frontQuestion: String,
    val backAnswer: String,
    val hint: String,
    val category: String,
    val mnemonic: String,
    val difficulty: String
)

data class FlashcardDeckState(
    val deckTitle: String = "AWS & Agentic AI Starter Deck",
    val focus: FlashcardFocus = FlashcardFocus.BOTH,
    val difficultyLabel: String = "Intermediate",
    val cards: List<FlashcardItem> = emptyList(),
    val queueIds: List<String> = emptyList(),
    val masteredIds: Set<String> = emptySet(),
    val isFlipped: Boolean = false,
    val showHint: Boolean = false,
    val againCount: Int = 0,
    val goodCount: Int = 0,
    val easyCount: Int = 0,
    val reviewedCount: Int = 0,
    val isAiGenerated: Boolean = false
) {
    val currentCard: FlashcardItem?
        get() {
            val headId = queueIds.firstOrNull() ?: return null
            return cards.firstOrNull { it.id == headId }
        }
    val remainingCount: Int get() = queueIds.size
    val totalCards: Int get() = cards.size
    val completed: Boolean get() = cards.isNotEmpty() && queueIds.isEmpty()
}

sealed interface FlashcardGenState {
    data object Idle : FlashcardGenState
    data class Generating(val focusLabel: String) : FlashcardGenState
    data class Ready(val cardCount: Int) : FlashcardGenState
    data class Error(val message: String) : FlashcardGenState
}

data class VoiceNotePolishResult(
    val title: String,
    val cleanedTranscript: String,
    val summary: String,
    val keyPoints: List<String>
)

sealed interface VoiceNotePolishState {
    data object Idle : VoiceNotePolishState
    data object Polishing : VoiceNotePolishState
    data class Error(val message: String) : VoiceNotePolishState
}

enum class ActivityKind {
    SYLLABUS_UPLOAD,
    SESSION_COMPLETED,
    QUIZ_ATTEMPT
}

data class DashboardActivityItem(
    val id: String,
    val kind: ActivityKind,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val timestamp: Timestamp,
    val analysis: String,
    val keyPoints: List<String>
)

data class TutorChatMessage(
    val id: String,
    val text: String,
    val fromUser: Boolean,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val latencyMs: Long? = null,
    val modelTag: String? = null
)

data class StreakDayActivity(
    val dayKey: Long,
    val shortLabel: String,
    val isToday: Boolean,
    val actionCount: Int
) {
    val hasActivity: Boolean get() = actionCount > 0
}

data class LearningMilestone(
    val id: String,
    val title: String,
    val description: String,
    val currentValue: Int,
    val targetValue: Int,
    val unlocked: Boolean
) {
    val progress: Float
        get() = if (targetValue <= 0) 0f else (currentValue.toFloat() / targetValue).coerceIn(0f, 1f)
}

data class StudyStreakAndGoalSummary(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val totalActiveDays: Int,
    val studiedToday: Boolean,
    val last7Days: List<StreakDayActivity>,
    val activeDaysLast7: Int,
    val todayActionsCount: Int,
    val dailyGoalActions: Int,
    val weekCompletedSessions: Int,
    val weeklyGoalSessions: Int,
    val totalCompletedSessions: Int,
    val milestoneTargetSessions: Int,
    val milestones: List<LearningMilestone>,
    val unlockedMilestonesCount: Int
) {
    val nextMilestone: LearningMilestone?
        get() = milestones.firstOrNull { !it.unlocked }
}

enum class AppTab(val route: String) {
    DASHBOARD("dashboard"),
    SYLLABUS("syllabus"),
    QUIZ("quiz"),
    TUTOR("tutor"),
    PLANNER("planner")
}

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date)
}

fun formatMillis(millis: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
}

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
