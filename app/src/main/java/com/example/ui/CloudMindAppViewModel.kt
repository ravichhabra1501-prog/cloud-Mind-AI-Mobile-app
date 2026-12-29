package com.example.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityKind
import com.example.data.CloudMindRepository
import com.example.data.DashboardActivityItem
import com.example.data.FlashcardDeckState
import com.example.data.FlashcardFocus
import com.example.data.FlashcardGenState
import com.example.data.GeminiAiService
import com.example.data.ModuleReferenceGuide
import com.example.data.PlannerPrefsStore
import com.example.data.QuizAttemptDoc
import com.example.data.QuizQuestionDoc
import com.example.data.RecallRating
import com.example.data.ReferenceNotesState
import com.example.data.SessionDoc
import com.example.data.StreakGoalCalculator
import com.example.data.StudyStreakAndGoalSummary
import com.example.data.SyllabusDoc
import com.example.data.TutorChatMessage
import com.example.data.UiState
import com.example.data.UploadState
import com.example.data.UserProfileDoc
import com.example.data.formatDuration
import com.google.firebase.Timestamp
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class PlannerScheduleState(
    val dailyGoalMinutes: Int = 45,
    val reminderHourLabel: String = "08:00 AM",
    val remindersEnabled: Boolean = true,
    val selectedDays: Set<String> = setOf("Mon", "Tue", "Wed", "Thu", "Fri")
)

enum class QuizDifficulty(val label: String) {
    FOUNDATIONS("Foundations"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced")
}

sealed interface ModuleQuizGenState {
    data object Idle : ModuleQuizGenState
    data class Generating(val moduleTitle: String) : ModuleQuizGenState
    data class Ready(val moduleTitle: String) : ModuleQuizGenState
    data class Error(val message: String) : ModuleQuizGenState
}

data class QuizSessionState(
    val syllabusId: String = "",
    val questions: List<QuizQuestionDoc> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val score: Int = 0,
    val missedQuestions: List<String> = emptyList(),
    val elapsedSeconds: Int = 0,
    val finished: Boolean = false,
    val analyzing: Boolean = false,
    val lastAttemptAnalysis: String = "",
    val lastAttemptKeyPoints: List<String> = emptyList(),
    val lastAttemptId: String? = null,
    val isModulePractice: Boolean = false,
    val moduleTitle: String? = null,
    val difficultyLabel: String? = null
)

data class DashboardSummary(
    val activeSyllabus: SyllabusDoc?,
    val allSyllabi: List<SyllabusDoc>,
    val activeSessions: List<SessionDoc>,
    val allSessions: List<SessionDoc>,
    val quizAttempts: List<QuizAttemptDoc>,
    val activityTimeline: List<DashboardActivityItem>,
    val activeCompletedCount: Int,
    val activeTotalCount: Int,
    val overallCompletedCount: Int,
    val overallTotalCount: Int,
    val bestAccuracyPercent: Int,
    val averageQuizDurationSeconds: Long,
    val latestQuizAttempt: QuizAttemptDoc?,
    val streakGoalSummary: StudyStreakAndGoalSummary
)

class CloudMindAppViewModel(
    private val repository: CloudMindRepository,
    private val aiService: GeminiAiService,
    private val userId: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val userPhotoUrl: String? = null,
    private val plannerPrefsStore: PlannerPrefsStore? = null,
    private val appCheckDiagnosticProvider: (String) -> String = { raw ->
        "Firebase App Check token is invalid for this build. Debug builds need the device debug token registered in Firebase Console → App Check, and Release builds require reCAPTCHA Enterprise configured for this package & SHA-256. Details: $raw"
    }
) : ViewModel() {

    private companion object {
        const val TAG = "CloudMindVM"
        const val STOP_TIMEOUT_MS = 5_000L
        const val MAX_UPLOAD_BYTES = 18 * 1024 * 1024L
    }

    private val streamRetryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val profileState: StateFlow<UiState<UserProfileDoc?>> = streamRetryTrigger
        .flatMapLatest {
            repository.observeProfile(userId)
                .map<UserProfileDoc?, UiState<UserProfileDoc?>> { UiState.Success(it) }
                .catch { emit(unwrapStreamError(it, "Unable to load user profile")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val syllabiState: StateFlow<UiState<List<SyllabusDoc>>> = streamRetryTrigger
        .flatMapLatest {
            repository.observeSyllabi(userId)
                .map<List<SyllabusDoc>, UiState<List<SyllabusDoc>>> { UiState.Success(it) }
                .catch { emit(unwrapStreamError(it, "Unable to load syllabi")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val sessionsState: StateFlow<UiState<List<SessionDoc>>> = streamRetryTrigger
        .flatMapLatest {
            repository.observeAllSessions(userId)
                .map<List<SessionDoc>, UiState<List<SessionDoc>>> { UiState.Success(it) }
                .catch { emit(unwrapStreamError(it, "Unable to load sessions")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val questionsState: StateFlow<UiState<List<QuizQuestionDoc>>> = streamRetryTrigger
        .flatMapLatest {
            repository.observeAllQuizQuestions(userId)
                .map<List<QuizQuestionDoc>, UiState<List<QuizQuestionDoc>>> { UiState.Success(it) }
                .catch { emit(unwrapStreamError(it, "Unable to load quiz questions")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val attemptsState: StateFlow<UiState<List<QuizAttemptDoc>>> = streamRetryTrigger
        .flatMapLatest {
            repository.observeQuizAttempts(userId)
                .map<List<QuizAttemptDoc>, UiState<List<QuizAttemptDoc>>> { UiState.Success(it) }
                .catch { emit(unwrapStreamError(it, "Unable to load quiz history")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dashboardState: StateFlow<UiState<DashboardSummary>> = combine(
        profileState,
        syllabiState,
        sessionsState,
        attemptsState
    ) { prof, syls, sess, atts ->
        when {
            syls is UiState.Error -> UiState.Error(syls.message)
            sess is UiState.Error -> UiState.Error(sess.message)
            atts is UiState.Error -> UiState.Error(atts.message)
            prof is UiState.Error -> UiState.Error(prof.message)
            syls is UiState.Success && sess is UiState.Success && atts is UiState.Success && prof is UiState.Success -> {
                val syllabi = syls.data
                val allSessions = sess.data
                val attempts = atts.data
                val activeId = prof.data?.activeSyllabusId
                val activeSyllabus = syllabi.firstOrNull { it.id == activeId } ?: syllabi.firstOrNull()
                val activeSessions = if (activeSyllabus != null) {
                    allSessions.filter { it.syllabusId == activeSyllabus.id }
                } else emptyList()

                val timeline = buildTimeline(syllabi, allSessions, attempts)
                val bestAccuracy = attempts.maxOfOrNull { it.accuracyPercent.toInt() } ?: 0
                val avgDuration = if (attempts.isNotEmpty()) {
                    attempts.map { it.durationSeconds }.average().toLong()
                } else 0L

                val activeCompleted = activeSessions.count { it.completed }
                val streakGoal = StreakGoalCalculator.compute(
                    profile = prof.data,
                    syllabi = syllabi,
                    allSessions = allSessions,
                    attempts = attempts,
                    activeCompletedCount = activeCompleted,
                    activeTotalCount = activeSessions.size
                )

                UiState.Success(
                    DashboardSummary(
                        activeSyllabus = activeSyllabus,
                        allSyllabi = syllabi,
                        activeSessions = activeSessions,
                        allSessions = allSessions,
                        quizAttempts = attempts,
                        activityTimeline = timeline,
                        activeCompletedCount = activeCompleted,
                        activeTotalCount = activeSessions.size,
                        overallCompletedCount = allSessions.count { it.completed },
                        overallTotalCount = allSessions.size,
                        bestAccuracyPercent = bestAccuracy,
                        averageQuizDurationSeconds = avgDuration,
                        latestQuizAttempt = attempts.firstOrNull(),
                        streakGoalSummary = streakGoal
                    )
                )
            }
            else -> UiState.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _uploadState = MutableStateFlow<UploadState>(UploadState.Idle)
    val uploadState: StateFlow<UploadState> = _uploadState.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _quizState = MutableStateFlow(QuizSessionState())
    val quizState: StateFlow<QuizSessionState> = _quizState.asStateFlow()

    private val _moduleQuizGenState = MutableStateFlow<ModuleQuizGenState>(ModuleQuizGenState.Idle)
    val moduleQuizGenState: StateFlow<ModuleQuizGenState> = _moduleQuizGenState.asStateFlow()

    private val referenceNotesCache = mutableMapOf<String, ModuleReferenceGuide>()
    private val _cachedNoteSessionIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedNoteSessionIds: StateFlow<Set<String>> = _cachedNoteSessionIds.asStateFlow()

    private val _referenceNotesState = MutableStateFlow<ReferenceNotesState>(ReferenceNotesState.Idle)
    val referenceNotesState: StateFlow<ReferenceNotesState> = _referenceNotesState.asStateFlow()
    private var notesJob: Job? = null

    private val _flashcardDeckState = MutableStateFlow(
        FlashcardDeckState(
            cards = starterAwsAgenticFlashcards,
            queueIds = starterAwsAgenticFlashcards.map { it.id },
            isAiGenerated = false
        )
    )
    val flashcardDeckState: StateFlow<FlashcardDeckState> = _flashcardDeckState.asStateFlow()

    private val _flashcardGenState = MutableStateFlow<FlashcardGenState>(FlashcardGenState.Idle)
    val flashcardGenState: StateFlow<FlashcardGenState> = _flashcardGenState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<TutorChatMessage>>(
        listOf(
            TutorChatMessage(
                id = "welcome",
                text = "Welcome to CloudMind AI Tutor. Ask me to explain any module, lab exercise, or quiz question from your active syllabus.",
                fromUser = false
            )
        )
    )
    val chatMessages: StateFlow<List<TutorChatMessage>> = _chatMessages.asStateFlow()

    private val _chatStreaming = MutableStateFlow(false)
    val chatStreaming: StateFlow<Boolean> = _chatStreaming.asStateFlow()

    private val _fastAiMode = MutableStateFlow(true)
    val fastAiMode: StateFlow<Boolean> = _fastAiMode.asStateFlow()

    private val _plannerState = MutableStateFlow(plannerPrefsStore?.load() ?: PlannerScheduleState())
    val plannerState: StateFlow<PlannerScheduleState> = _plannerState.asStateFlow()

    private var timerJob: Job? = null
    private var seedInProgress = false
    @Volatile private var autoAuthRetryAttempted = false
    @Volatile private var autoSeedRetryAttempted = false
    @Volatile private var authRecoveryInProgress = false

    init {
        ensureSeeded()
    }

    fun retryWorkspace() {
        autoAuthRetryAttempted = false
        autoSeedRetryAttempted = false
        val needsForceRefresh = hasAnyStreamError()
        viewModelScope.launch {
            repository.warmUpAuthToken(userId, forceRefresh = needsForceRefresh)
            streamRetryTrigger.value += 1
            ensureSeeded()
        }
    }

    fun ensureSeeded() {
        if (seedInProgress) return
        seedInProgress = true
        viewModelScope.launch {
            repository.ensureUserSeeded(userId, userDisplayName, userEmail, userPhotoUrl)
                .onSuccess {
                    if (hasAnyStreamError() && !autoSeedRetryAttempted) {
                        autoSeedRetryAttempted = true
                        Log.i(TAG, "Seed succeeded while streams had errors; retrying snapshot listeners once.")
                        streamRetryTrigger.value += 1
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "Initial seed failed", e)
                    _actionError.value = formatFirestoreUserMessage(
                        e,
                        "Failed to initialize your cloud workspace."
                    )
                }
            seedInProgress = false
        }
    }

    private fun hasAnyStreamError(): Boolean =
        profileState.value is UiState.Error ||
            syllabiState.value is UiState.Error ||
            sessionsState.value is UiState.Error ||
            questionsState.value is UiState.Error ||
            attemptsState.value is UiState.Error

    private fun maybeRecoverAuthAndRetryStreams(error: Throwable) {
        if (autoAuthRetryAttempted || authRecoveryInProgress || !repository.isAuthOrPermissionError(error)) {
            return
        }
        autoAuthRetryAttempted = true
        authRecoveryInProgress = true
        viewModelScope.launch {
            try {
                Log.w(TAG, "Stream hit auth/permission error; refreshing ID token and retrying once.")
                val refreshed = repository.warmUpAuthToken(userId, forceRefresh = true)
                if (refreshed) {
                    streamRetryTrigger.value += 1
                    ensureSeeded()
                }
            } finally {
                authRecoveryInProgress = false
            }
        }
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun dismissUploadState() {
        _uploadState.value = UploadState.Idle
    }

    fun selectSyllabus(syllabusId: String) {
        viewModelScope.launch {
            repository.setActiveSyllabus(userId, syllabusId)
                .onFailure { _actionError.value = formatFirestoreUserMessage(it, "Could not switch syllabus.") }
        }
    }

    fun updateStudyGoals(
        dailyGoalActions: Int,
        weeklyGoalSessions: Int,
        milestoneTargetSessions: Int,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateStudyGoals(
                userId = userId,
                dailyGoalActions = dailyGoalActions,
                weeklyGoalSessions = weeklyGoalSessions,
                milestoneTargetSessions = milestoneTargetSessions
            )
                .onSuccess { onSaved() }
                .onFailure { _actionError.value = formatFirestoreUserMessage(it, "Could not save study goals.") }
        }
    }

    fun toggleSession(session: SessionDoc) {
        viewModelScope.launch {
            repository.toggleSessionCompletion(userId, session.id, !session.completed)
                .onFailure { _actionError.value = formatFirestoreUserMessage(it, "Could not update session.") }
        }
    }

    fun resetActiveSyllabusProgress(sessions: List<SessionDoc>) {
        if (sessions.isEmpty()) return
        viewModelScope.launch {
            repository.resetSyllabusProgress(userId, sessions.map { it.id })
                .onFailure { _actionError.value = formatFirestoreUserMessage(it, "Could not reset progress.") }
        }
    }

    fun deleteSyllabus(syllabus: SyllabusDoc, allSyllabi: List<SyllabusDoc>) {
        val fallbackId = allSyllabi.firstOrNull { it.id != syllabus.id }?.id
        viewModelScope.launch {
            repository.deleteSyllabus(userId, syllabus.id, fallbackId)
                .onFailure { _actionError.value = formatFirestoreUserMessage(it, "Could not delete syllabus.") }
        }
    }

    fun uploadSyllabusFromUri(context: Context, uri: Uri) {
        if (_uploadState.value is UploadState.Reading ||
            _uploadState.value is UploadState.Analyzing ||
            _uploadState.value is UploadState.Saving
        ) return

        viewModelScope.launch {
            _uploadState.value = UploadState.Reading
            try {
                val filePayload = withContext(Dispatchers.IO) { readFilePayload(context, uri) }
                if (filePayload.bytes.isEmpty()) {
                    _uploadState.value = UploadState.Error("The selected file is empty. Please choose a PDF or text syllabus with content.")
                    return@launch
                }
                if (filePayload.bytes.size > MAX_UPLOAD_BYTES) {
                    _uploadState.value = UploadState.Error("Please choose a file smaller than 18 MB.")
                    return@launch
                }

                val isPdf = filePayload.mimeType.contains("pdf", ignoreCase = true) ||
                    filePayload.fileName.endsWith(".pdf", ignoreCase = true)
                val extractedText = if (!isPdf) {
                    val decoded = filePayload.bytes.toString(Charsets.UTF_8)
                    if (decoded.isBlank()) {
                        _uploadState.value = UploadState.Error("The selected text file has no readable content.")
                        return@launch
                    }
                    decoded
                } else null

                _uploadState.value = UploadState.Analyzing
                val parsedResult = aiService.parseSyllabusDocument(
                    fileName = filePayload.fileName,
                    mimeType = filePayload.mimeType,
                    fileBytes = if (isPdf) filePayload.bytes else null,
                    extractedText = extractedText
                )

                val parsed = parsedResult.getOrElse { error ->
                    _uploadState.value = UploadState.Error(
                        formatAiUserMessage(error, "Could not analyze syllabus with AI. Please try again.")
                    )
                    return@launch
                }

                _uploadState.value = UploadState.Saving
                repository.saveUploadedSyllabus(userId, parsed)
                    .onSuccess {
                        _uploadState.value = UploadState.Success(parsed.title)
                    }
                    .onFailure { error ->
                        _uploadState.value = UploadState.Error(
                            formatFirestoreUserMessage(error, "Failed to save syllabus to your account.")
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Syllabus upload error", e)
                _uploadState.value = UploadState.Error(
                    e.localizedMessage ?: "Unable to read the selected document."
                )
            }
        }
    }

    fun startQuizIfNeeded(syllabusId: String, questions: List<QuizQuestionDoc>) {
        val current = _quizState.value
        if (current.syllabusId == syllabusId && current.questions.isNotEmpty() && (!current.finished || current.isModulePractice)) {
            return
        }
        startNewQuiz(syllabusId, questions)
    }

    fun startNewQuiz(syllabusId: String, questions: List<QuizQuestionDoc>) {
        stopQuizTimer()
        _quizState.value = QuizSessionState(
            syllabusId = syllabusId,
            questions = questions,
            currentIndex = 0,
            selectedOptionIndex = null,
            score = 0,
            missedQuestions = emptyList(),
            elapsedSeconds = 0,
            finished = false,
            analyzing = false,
            isModulePractice = false,
            moduleTitle = null,
            difficultyLabel = null
        )
        if (questions.isNotEmpty()) {
            startQuizTimer()
        }
    }

    fun retakeCurrentQuiz() {
        val current = _quizState.value
        if (current.questions.isEmpty()) return
        stopQuizTimer()
        _quizState.value = current.copy(
            currentIndex = 0,
            selectedOptionIndex = null,
            score = 0,
            missedQuestions = emptyList(),
            elapsedSeconds = 0,
            finished = false,
            analyzing = false,
            lastAttemptAnalysis = "",
            lastAttemptKeyPoints = emptyList(),
            lastAttemptId = null
        )
        startQuizTimer()
    }

    fun resetModuleQuizGenState() {
        _moduleQuizGenState.value = ModuleQuizGenState.Idle
    }

    fun generateModulePracticeQuiz(
        syllabus: SyllabusDoc,
        session: SessionDoc,
        questionCount: Int,
        difficulty: QuizDifficulty,
        onReady: () -> Unit
    ) {
        if (_moduleQuizGenState.value is ModuleQuizGenState.Generating) return
        _moduleQuizGenState.value = ModuleQuizGenState.Generating(session.title)

        viewModelScope.launch {
            val result = aiService.generateModulePracticeQuiz(
                syllabusTitle = syllabus.title,
                weekNumber = session.weekNumber.toInt(),
                weekTheme = session.weekTheme,
                moduleTitle = session.title,
                moduleSummary = session.summary,
                labTitle = session.labTitle,
                labSummary = session.labSummary,
                keyPoints = session.keyPoints,
                questionCount = questionCount,
                difficulty = difficulty.label
            )

            result.onSuccess { generated ->
                val docs = generated.mapIndexed { idx, q ->
                    QuizQuestionDoc(
                        id = "mod_${session.id}_$idx",
                        userId = userId,
                        syllabusId = syllabus.id,
                        orderIndex = idx.toLong(),
                        question = q.question,
                        options = q.options,
                        correctAnswerIndex = q.correctAnswerIndex.toLong(),
                        explanation = q.explanation
                    )
                }
                stopQuizTimer()
                _quizState.value = QuizSessionState(
                    syllabusId = syllabus.id,
                    questions = docs,
                    currentIndex = 0,
                    selectedOptionIndex = null,
                    score = 0,
                    missedQuestions = emptyList(),
                    elapsedSeconds = 0,
                    finished = false,
                    analyzing = false,
                    isModulePractice = true,
                    moduleTitle = session.title,
                    difficultyLabel = difficulty.label
                )
                startQuizTimer()
                _moduleQuizGenState.value = ModuleQuizGenState.Ready(session.title)
                onReady()
            }.onFailure { error ->
                _moduleQuizGenState.value = ModuleQuizGenState.Error(
                    formatAiUserMessage(error, "Failed to generate practice quiz. Please try again.")
                )
            }
        }
    }

    fun openReferenceNotes(
        syllabus: SyllabusDoc,
        session: SessionDoc,
        forceRefresh: Boolean = false
    ) {
        val cached = referenceNotesCache[session.id]
        if (cached != null && !forceRefresh) {
            _referenceNotesState.value = ReferenceNotesState.Ready(cached)
            return
        }

        notesJob?.cancel()
        _referenceNotesState.value = ReferenceNotesState.Loading(session.id, session.title)
        notesJob = viewModelScope.launch {
            aiService.generateReferenceNotes(
                syllabusTitle = syllabus.title,
                session = session
            ).onSuccess { guide ->
                referenceNotesCache[session.id] = guide
                _cachedNoteSessionIds.value = referenceNotesCache.keys.toSet()
                _referenceNotesState.value = ReferenceNotesState.Ready(guide)
            }.onFailure { error ->
                _referenceNotesState.value = ReferenceNotesState.Error(
                    sessionId = session.id,
                    moduleTitle = session.title,
                    message = formatAiUserMessage(error, "Could not generate reference notes. Please try again.")
                )
            }
        }
    }

    fun dismissReferenceNotes() {
        notesJob?.cancel()
        notesJob = null
        _referenceNotesState.value = ReferenceNotesState.Idle
    }

    fun flipFlashcard() {
        val current = _flashcardDeckState.value
        if (current.currentCard == null) return
        _flashcardDeckState.value = current.copy(isFlipped = !current.isFlipped)
    }

    fun toggleFlashcardHint() {
        val current = _flashcardDeckState.value
        if (current.currentCard == null) return
        _flashcardDeckState.value = current.copy(showHint = !current.showHint)
    }

    fun rateFlashcard(rating: RecallRating) {
        val current = _flashcardDeckState.value
        val activeId = current.queueIds.firstOrNull() ?: return
        val remaining = current.queueIds.drop(1).toMutableList()

        val updatedMastered = when (rating) {
            RecallRating.EASY -> current.masteredIds + activeId
            RecallRating.GOOD -> current.masteredIds
            RecallRating.AGAIN -> current.masteredIds - activeId
        }

        if (rating == RecallRating.AGAIN) {
            // Active recall re-queuing: bring weak cards back 2 spots later (or end if short)
            val insertAt = 2.coerceAtMost(remaining.size)
            remaining.add(insertAt, activeId)
        }

        _flashcardDeckState.value = current.copy(
            queueIds = remaining,
            masteredIds = updatedMastered,
            isFlipped = false,
            showHint = false,
            againCount = if (rating == RecallRating.AGAIN) current.againCount + 1 else current.againCount,
            goodCount = if (rating == RecallRating.GOOD) current.goodCount + 1 else current.goodCount,
            easyCount = if (rating == RecallRating.EASY) current.easyCount + 1 else current.easyCount,
            reviewedCount = current.reviewedCount + 1
        )
    }

    fun shuffleFlashcards() {
        val current = _flashcardDeckState.value
        if (current.queueIds.size <= 1) return
        _flashcardDeckState.value = current.copy(
            queueIds = current.queueIds.shuffled(),
            isFlipped = false,
            showHint = false
        )
    }

    fun restartFlashcards() {
        val current = _flashcardDeckState.value
        if (current.cards.isEmpty()) return
        _flashcardDeckState.value = current.copy(
            queueIds = current.cards.map { it.id },
            masteredIds = emptySet(),
            isFlipped = false,
            showHint = false,
            againCount = 0,
            goodCount = 0,
            easyCount = 0,
            reviewedCount = 0
        )
    }

    fun resetFlashcardGenState() {
        _flashcardGenState.value = FlashcardGenState.Idle
    }

    fun generateFlashcardDeck(
        focus: FlashcardFocus,
        syllabus: SyllabusDoc?,
        cardCount: Int,
        difficulty: QuizDifficulty
    ) {
        if (_flashcardGenState.value is FlashcardGenState.Generating) return
        _flashcardGenState.value = FlashcardGenState.Generating(focus.label)

        viewModelScope.launch {
            aiService.generateFlashcardDeck(
                focus = focus,
                syllabusTitle = syllabus?.title,
                keyPoints = syllabus?.keyPoints ?: emptyList(),
                cardCount = cardCount,
                difficulty = difficulty.label
            ).onSuccess { (deckTitle, cards) ->
                _flashcardDeckState.value = FlashcardDeckState(
                    deckTitle = deckTitle,
                    focus = focus,
                    difficultyLabel = difficulty.label,
                    cards = cards,
                    queueIds = cards.map { it.id },
                    masteredIds = emptySet(),
                    isFlipped = false,
                    showHint = false,
                    againCount = 0,
                    goodCount = 0,
                    easyCount = 0,
                    reviewedCount = 0,
                    isAiGenerated = true
                )
                _flashcardGenState.value = FlashcardGenState.Ready(cards.size)
            }.onFailure { error ->
                _flashcardGenState.value = FlashcardGenState.Error(
                    formatAiUserMessage(error, "Failed to generate flashcards. Please try again.")
                )
            }
        }
    }

    fun selectQuizOption(index: Int) {
        val current = _quizState.value
        if (current.finished || current.selectedOptionIndex != null) return
        val q = current.questions.getOrNull(current.currentIndex) ?: return
        val isCorrect = index == q.correctAnswerIndex.toInt()
        _quizState.value = current.copy(
            selectedOptionIndex = index,
            score = if (isCorrect) current.score + 1 else current.score,
            missedQuestions = if (isCorrect) current.missedQuestions else current.missedQuestions + q.question
        )
    }

    fun advanceQuiz(syllabusTitle: String) {
        val current = _quizState.value
        if (current.selectedOptionIndex == null) return
        if (current.currentIndex + 1 < current.questions.size) {
            _quizState.value = current.copy(
                currentIndex = current.currentIndex + 1,
                selectedOptionIndex = null
            )
            return
        }

        // Complete quiz, stop timer, save immediately, and run AI analysis.
        stopQuizTimer()
        val total = current.questions.size.coerceAtLeast(1)
        val accuracy = (current.score * 100) / total
        val fallbackSummary = "Completed $total questions in ${formatDuration(current.elapsedSeconds.toLong())} with $accuracy% accuracy (${current.score}/$total)."
        val fallbackPoints = if (current.missedQuestions.isEmpty()) {
            listOf("Perfect accuracy across all questions.", "Ready to advance to the next syllabus milestone.")
        } else {
            current.missedQuestions.take(4).map { "Review: ${it.take(120)}" }
        }

        _quizState.value = current.copy(
            finished = true,
            analyzing = true,
            lastAttemptAnalysis = fallbackSummary,
            lastAttemptKeyPoints = fallbackPoints
        )

        val effectiveTitle = if (current.isModulePractice && !current.moduleTitle.isNullOrBlank()) {
            "${syllabusTitle.take(65)} • ${current.moduleTitle.take(75)}"
        } else {
            syllabusTitle
        }

        viewModelScope.launch {
            val savedId = repository.recordQuizAttempt(
                userId = userId,
                syllabusId = current.syllabusId,
                syllabusTitle = effectiveTitle,
                score = current.score,
                totalQuestions = total,
                durationSeconds = current.elapsedSeconds,
                initialAnalysis = fallbackSummary,
                initialKeyPoints = fallbackPoints
            ).getOrElse { error ->
                _actionError.value = formatFirestoreUserMessage(error, "Could not save quiz result.")
                _quizState.value = _quizState.value.copy(analyzing = false)
                return@launch
            }

            _quizState.value = _quizState.value.copy(lastAttemptId = savedId)

            aiService.analyzeQuizPerformance(
                syllabusTitle = effectiveTitle,
                score = current.score,
                totalQuestions = total,
                durationSeconds = current.elapsedSeconds,
                missedQuestionsSummary = current.missedQuestions
            ).onSuccess { result ->
                _quizState.value = _quizState.value.copy(
                    analyzing = false,
                    lastAttemptAnalysis = result.analysisSummary,
                    lastAttemptKeyPoints = result.keyPoints
                )
                repository.updateQuizAttemptAnalysis(
                    userId = userId,
                    attemptId = savedId,
                    analysisSummary = result.analysisSummary,
                    keyPoints = result.keyPoints
                )
            }.onFailure {
                _quizState.value = _quizState.value.copy(analyzing = false)
            }
        }
    }

    fun setFastAiMode(enabled: Boolean) {
        _fastAiMode.value = enabled
    }

    fun sendTutorMessage(
        syllabus: SyllabusDoc?,
        userText: String
    ) {
        val clean = userText.trim()
        if (clean.isEmpty()) return
        if (_chatStreaming.value) {
            _actionError.value = "AI Tutor is still finishing the previous reply. Please wait a moment and try again."
            return
        }

        val isFast = _fastAiMode.value
        val modelLabel = if (isFast) "Fast" else "Deep"
        val startMs = System.currentTimeMillis()
        val priorHistory = _chatMessages.value
        val userMsg = TutorChatMessage(id = UUID.randomUUID().toString(), text = clean, fromUser = true)
        val aiMsgId = UUID.randomUUID().toString()
        val placeholderAi = TutorChatMessage(id = aiMsgId, text = "", fromUser = false, modelTag = modelLabel)

        _chatMessages.value = priorHistory + userMsg + placeholderAi
        _chatStreaming.value = true

        viewModelScope.launch {
            val buffer = StringBuilder()
            try {
                aiService.streamTutorResponse(
                    syllabusTitle = syllabus?.title ?: "CloudMind Curriculum",
                    syllabusAnalysis = syllabus?.analysisSummary ?: "",
                    keyPoints = syllabus?.keyPoints ?: emptyList(),
                    history = priorHistory,
                    userMessage = clean,
                    fastMode = isFast
                ).collect { chunk ->
                    buffer.append(chunk)
                    val snapshot = buffer.toString()
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = snapshot) else msg
                    }
                }
                val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (buffer.isBlank()) {
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) {
                            msg.copy(
                                text = "I couldn't generate a response for that prompt. Please try rephrasing.",
                                isError = true
                            )
                        } else msg
                    }
                } else {
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(latencyMs = elapsedMs, modelTag = modelLabel) else msg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor streaming failed", e)
                val friendly = formatAiUserMessage(e, "Tutor is temporarily unavailable. Please try again.")
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) {
                        msg.copy(
                            text = friendly,
                            isError = true
                        )
                    } else msg
                }
            } finally {
                _chatStreaming.value = false
            }
        }
    }

    fun updatePlanner(updater: (PlannerScheduleState) -> PlannerScheduleState) {
        val updated = updater(_plannerState.value)
        _plannerState.value = updated
        plannerPrefsStore?.save(updated)
    }

    private fun startQuizTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && !_quizState.value.finished) {
                delay(1_000L)
                if (!_quizState.value.finished) {
                    _quizState.value = _quizState.value.copy(
                        elapsedSeconds = _quizState.value.elapsedSeconds + 1
                    )
                }
            }
        }
    }

    private fun stopQuizTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun buildTimeline(
        syllabi: List<SyllabusDoc>,
        sessions: List<SessionDoc>,
        attempts: List<QuizAttemptDoc>
    ): List<DashboardActivityItem> {
        val items = mutableListOf<DashboardActivityItem>()
        val syllabusMap = syllabi.associateBy { it.id }

        syllabi.forEach { syl ->
            val ts = syl.uploadedAt ?: syl.createdAt ?: return@forEach
            items.add(
                DashboardActivityItem(
                    id = "syl_${syl.id}",
                    kind = ActivityKind.SYLLABUS_UPLOAD,
                    title = syl.title,
                    subtitle = "${syl.fileName} • ${syl.sessionCount} sessions",
                    badgeText = if (syl.sourceType == "DEFAULT") "Starter" else "Uploaded",
                    timestamp = ts,
                    analysis = syl.analysisSummary,
                    keyPoints = syl.keyPoints
                )
            )
        }

        sessions.filter { it.completed }.forEach { ses ->
            val ts = ses.completedAt ?: ses.updatedAt ?: return@forEach
            val sylTitle = syllabusMap[ses.syllabusId]?.title ?: "Course"
            items.add(
                DashboardActivityItem(
                    id = "ses_${ses.id}",
                    kind = ActivityKind.SESSION_COMPLETED,
                    title = ses.title,
                    subtitle = "$sylTitle • Week ${ses.weekNumber}",
                    badgeText = "Completed",
                    timestamp = ts,
                    analysis = ses.summary.ifBlank { ses.labSummary },
                    keyPoints = ses.keyPoints
                )
            )
        }

        attempts.forEach { att ->
            val ts = att.takenAt ?: att.createdAt ?: return@forEach
            items.add(
                DashboardActivityItem(
                    id = "qa_${att.id}",
                    kind = ActivityKind.QUIZ_ATTEMPT,
                    title = "${att.syllabusTitle} Quiz",
                    subtitle = "Score ${att.score}/${att.totalQuestions} (${att.accuracyPercent}%) • Time ${formatDuration(att.durationSeconds)}",
                    badgeText = "${att.accuracyPercent}%",
                    timestamp = ts,
                    analysis = att.analysisSummary,
                    keyPoints = att.keyPoints
                )
            )
        }

        return items.sortedByDescending { it.timestamp.seconds }
    }

    private fun readFilePayload(context: Context, uri: Uri): FilePayload {
        val resolver = context.contentResolver
        var displayName = "syllabus_upload"
        var declaredSize = -1L
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) {
                    val name = cursor.getString(nameIdx)
                    if (!name.isNullOrBlank()) displayName = name
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    declaredSize = cursor.getLong(sizeIdx)
                }
            }
        }
        if (declaredSize > MAX_UPLOAD_BYTES) {
            throw IllegalStateException("Please choose a file smaller than 18 MB.")
        }
        val mimeType = resolver.getType(uri) ?: "text/plain"
        val bytes = resolver.openInputStream(uri)?.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_UPLOAD_BYTES) {
                    throw IllegalStateException("Please choose a file smaller than 18 MB.")
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("Could not open the selected file.")
        return FilePayload(displayName, mimeType, bytes)
    }

    private fun unwrapStreamError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        maybeRecoverAuthAndRetryStreams(root)
        return UiState.Error(formatFirestoreUserMessage(root, fallback))
    }

    private fun formatFirestoreUserMessage(error: Throwable, fallback: String): String {
        val authError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseAuthInvalidUserException>()
            .firstOrNull()
        if (authError != null) {
            return "Your Google sign-in session is no longer valid. Please sign out and sign in again."
        }
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (fsError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Database access was denied. Sign out and sign back in, and if you're using a sideloaded debug APK, confirm Firebase App Check isn't blocking unregistered debug tokens."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your login session expired or could not be verified. Please sign out and sign in again with Google."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Unable to reach the Cloud Mind database right now. Check your internet connection and tap Retry."
            else -> error.localizedMessage ?: fallback
        }
    }

    private fun formatAiUserMessage(error: Throwable, fallback: String): String {
        val raw = error.localizedMessage.orEmpty()
        return when {
            raw.contains("app check", ignoreCase = true) ||
                raw.contains("attestation", ignoreCase = true) ||
                raw.contains("403") ->
                appCheckDiagnosticProvider(raw)
            error is RequestTimeoutException ||
                error is TimeoutCancellationException ||
                raw.contains("timed out", ignoreCase = true) ||
                raw.contains("deadline exceeded", ignoreCase = true) ->
                "The AI request timed out. Please check your internet connection and try again."
            raw.contains("401") || raw.contains("unauthenticated", ignoreCase = true) ->
                "Your sign-in session could not be verified for AI access. Please sign out and sign in again."
            else -> raw.ifBlank { fallback }
        }
    }

    override fun onCleared() {
        stopQuizTimer()
        notesJob?.cancel()
        super.onCleared()
    }

    private data class FilePayload(
        val fileName: String,
        val mimeType: String,
        val bytes: ByteArray
    )
}
