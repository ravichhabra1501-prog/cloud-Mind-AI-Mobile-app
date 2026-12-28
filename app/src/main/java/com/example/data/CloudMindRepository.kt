package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.getQuizQuestions
import com.example.getSyllabusData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class CloudMindRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private companion object {
        const val TAG = "CloudMindRepo"
        const val USERS = "users"
        const val SYLLABI = "syllabi"
        const val SESSIONS = "sessions"
        const val QUIZ_QUESTIONS = "quizQuestions"
        const val QUIZ_ATTEMPTS = "quizAttempts"
        const val VOICE_NOTES = "voiceNotes"
        const val DEFAULT_SYLLABUS_ID = "default_cloudmind"
        const val TOKEN_WARMUP_TIMEOUT_MS = 8_000L
    }

    private fun userDoc(userId: String) = db.collection(USERS).document(userId)
    private fun syllabiCol(userId: String) = userDoc(userId).collection(SYLLABI)
    private fun sessionsCol(userId: String) = userDoc(userId).collection(SESSIONS)
    private fun questionsCol(userId: String) = userDoc(userId).collection(QUIZ_QUESTIONS)
    private fun attemptsCol(userId: String) = userDoc(userId).collection(QUIZ_ATTEMPTS)
    private fun voiceNotesCol(userId: String) = userDoc(userId).collection(VOICE_NOTES)

    private fun requireActiveUid(expectedUid: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync data.")
        check(current == expectedUid) { "Account changed; refusing cross-user write." }
        return current
    }

    fun observeProfile(userId: String): Flow<UserProfileDoc?> =
        userDoc(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
            }
            .catch { error ->
                logStreamError(error, OperationType.GET, "$USERS/$userId", userId)
                throw error
            }

    fun observeSyllabi(userId: String): Flow<List<SyllabusDoc>> =
        syllabiCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    SyllabusDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.uploadedAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "$USERS/$userId/$SYLLABI", userId)
                throw error
            }

    fun observeAllSessions(userId: String): Flow<List<SessionDoc>> =
        sessionsCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    SessionDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareBy<SessionDoc> { it.weekNumber }.thenBy { it.orderIndex })
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "$USERS/$userId/$SESSIONS", userId)
                throw error
            }

    fun observeAllQuizQuestions(userId: String): Flow<List<QuizQuestionDoc>> =
        questionsCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    QuizQuestionDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.orderIndex }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "$USERS/$userId/$QUIZ_QUESTIONS", userId)
                throw error
            }

    fun observeQuizAttempts(userId: String): Flow<List<QuizAttemptDoc>> =
        attemptsCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    QuizAttemptDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.takenAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "$USERS/$userId/$QUIZ_ATTEMPTS", userId)
                throw error
            }

    fun observeVoiceNotes(userId: String): Flow<List<VoiceNoteDoc>> =
        voiceNotesCol(userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    VoiceNoteDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "$USERS/$userId/$VOICE_NOTES", userId)
                throw error
            }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    fun isAuthOrPermissionError(error: Throwable): Boolean {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return fsError?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
            fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    suspend fun warmUpAuthToken(userId: String, forceRefresh: Boolean = false): Boolean {
        val user = auth.currentUser ?: return false
        if (user.uid != userId) return false
        return try {
            val result = withTimeoutOrNull(TOKEN_WARMUP_TIMEOUT_MS) {
                user.getIdToken(forceRefresh).await()
            }
            if (result == null) {
                Log.w(TAG, "ID token fetch timed out (forceRefresh=$forceRefresh)")
            }
            !result?.token.isNullOrBlank()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ID token refresh failed (forceRefresh=$forceRefresh): ${e.message}")
            false
        }
    }

    suspend fun ensureUserSeeded(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String? = null
    ): Result<Unit> = runMutation(OperationType.WRITE, "$USERS/$userId") {
        val uid = requireActiveUid(userId)
        warmUpAuthToken(uid, forceRefresh = false)

        try {
            seedUserWorkspaceInternal(uid, displayName, email, photoUrl)
        } catch (e: FirebaseFirestoreException) {
            if (isAuthOrPermissionError(e)) {
                Log.w(TAG, "Firestore returned ${e.code} during seed; refreshing ID token and retrying once.")
                if (warmUpAuthToken(uid, forceRefresh = true)) {
                    seedUserWorkspaceInternal(uid, displayName, email, photoUrl)
                } else {
                    throw e
                }
            } else {
                throw e
            }
        }
    }

    private suspend fun seedUserWorkspaceInternal(
        uid: String,
        displayName: String,
        email: String?,
        photoUrl: String?
    ) {
        val profileRef = userDoc(uid)
        val profileSnap = profileRef.get().await()
        val existingSyllabi = syllabiCol(uid).get().await()

        val safeDisplayName = displayName.trim().ifBlank { "CloudMind Learner" }.take(100)
        val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(150)
        val safePhotoUrl = photoUrl?.trim()
            ?.takeIf { it.startsWith("https://") && it.length <= 500 }

        val shouldSeedDefault = existingSyllabi.isEmpty
        if (!profileSnap.exists()) {
            val profileData = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to safeDisplayName,
                "activeSyllabusId" to DEFAULT_SYLLABUS_ID,
                "lastLoginAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeEmail != null) {
                profileData["email"] = safeEmail
            }
            if (safePhotoUrl != null) {
                profileData["photoUrl"] = safePhotoUrl
            }
            profileRef.set(profileData).await()
        } else {
            val syncData = mutableMapOf<String, Any>(
                "displayName" to safeDisplayName,
                "lastLoginAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeEmail != null) {
                syncData["email"] = safeEmail
            }
            if (safePhotoUrl != null) {
                syncData["photoUrl"] = safePhotoUrl
            }
            profileRef.update(syncData).await()
        }

        if (shouldSeedDefault) {
            seedDefaultCloudMindCurriculum(uid)
        }
    }

    private suspend fun seedDefaultCloudMindCurriculum(uid: String) {
        val weeks = getSyllabusData()
        val quiz = getQuizQuestions()
        val totalSessions = weeks.sumOf { it.sessions.size }

        val batch = db.batch()
        val sylRef = syllabiCol(uid).document(DEFAULT_SYLLABUS_ID)
        batch.set(
            sylRef,
            mapOf(
                "userId" to uid,
                "title" to "CloudMind AWS AI Architecture",
                "fileName" to "cloudmind_starter_curriculum.pdf",
                "sourceType" to "DEFAULT",
                "analysisSummary" to "A structured 6-week serverless AI engineering track spanning S3 event pipelines, LLM schema parsing, autonomous LangChain search agents, RAG vector retrieval, EventBridge reminders, and secure AWS CDK deployment.",
                "keyPoints" to listOf(
                    "Event-driven S3 -> Lambda ingestion eliminates polling overhead.",
                    "Structured JSON schema prompting produces reliable NoSQL records.",
                    "Vector chunking & semantic similarity power real-time RAG Q&A.",
                    "EventBridge cron rules automate daily study checks and SNS alerts.",
                    "JWT authorization and CORS protect serverless REST endpoints."
                ),
                "weekCount" to weeks.size,
                "sessionCount" to totalSessions,
                "quizQuestionCount" to quiz.size,
                "uploadedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        var orderIdx = 0
        weeks.forEach { week ->
            week.sessions.forEach { session ->
                val sessionId = "${DEFAULT_SYLLABUS_ID}_${session.id}"
                batch.set(
                    sessionsCol(uid).document(sessionId),
                    mapOf(
                        "userId" to uid,
                        "syllabusId" to DEFAULT_SYLLABUS_ID,
                        "weekNumber" to week.weekNumber,
                        "weekTheme" to week.theme.take(200),
                        "weekDescription" to week.description.take(1000),
                        "orderIndex" to orderIdx++,
                        "title" to session.title.take(200),
                        "summary" to session.summary.take(2000),
                        "labTitle" to session.labTitle.take(200),
                        "labSummary" to session.labSummary.take(1000),
                        "keyPoints" to listOf(
                            session.summary.take(160),
                            "Lab: ${session.labTitle}".take(160)
                        ),
                        "completed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        quiz.forEachIndexed { idx, q ->
            val qId = "${DEFAULT_SYLLABUS_ID}_q_${q.id}"
            batch.set(
                questionsCol(uid).document(qId),
                mapOf(
                    "userId" to uid,
                    "syllabusId" to DEFAULT_SYLLABUS_ID,
                    "orderIndex" to idx,
                    "question" to q.question.take(1000),
                    "options" to q.options.take(6).map { it.take(300) },
                    "correctAnswerIndex" to q.correctAnswerIndex.coerceIn(0, (q.options.size - 1).coerceAtLeast(0)),
                    "explanation" to q.explanation.take(1500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.commit().await()
        Log.d(TAG, "Seeded default CloudMind curriculum for $uid")
    }

    suspend fun setActiveSyllabus(userId: String, syllabusId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "$USERS/$userId") {
            val uid = requireActiveUid(userId)
            userDoc(uid).update(
                mapOf(
                    "activeSyllabusId" to syllabusId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun updateStudyGoals(
        userId: String,
        dailyGoalActions: Int,
        weeklyGoalSessions: Int,
        milestoneTargetSessions: Int
    ): Result<Unit> = runMutation(OperationType.UPDATE, "$USERS/$userId") {
        val uid = requireActiveUid(userId)
        userDoc(uid).update(
            mapOf(
                "dailyGoalActions" to dailyGoalActions.coerceIn(1, 20),
                "weeklyGoalSessions" to weeklyGoalSessions.coerceIn(1, 50),
                "milestoneTargetSessions" to milestoneTargetSessions.coerceIn(5, 200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveUploadedSyllabus(
        userId: String,
        parsed: ParsedSyllabusResult
    ): Result<String> = runMutation(OperationType.CREATE, "$USERS/$userId/$SYLLABI") {
        val uid = requireActiveUid(userId)
        val syllabusId = "syl_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        try {
            commitUploadedSyllabus(uid, syllabusId, parsed)
        } catch (e: FirebaseFirestoreException) {
            if (isAuthOrPermissionError(e)) {
                Log.w(TAG, "Firestore returned ${e.code} saving syllabus; refreshing ID token and retrying once.")
                if (warmUpAuthToken(uid, forceRefresh = true)) {
                    commitUploadedSyllabus(uid, syllabusId, parsed)
                } else {
                    throw e
                }
            } else {
                throw e
            }
        }
        syllabusId
    }

    private suspend fun commitUploadedSyllabus(
        uid: String,
        syllabusId: String,
        parsed: ParsedSyllabusResult
    ) {
        val flatSessions = mutableListOf<Triple<ParsedWeekInput, ParsedSessionInput, Int>>()
        var orderIdx = 0
        parsed.weeks.take(52).forEach { week ->
            week.sessions.forEach { session ->
                if (flatSessions.size < 180) {
                    flatSessions.add(Triple(week, session, orderIdx++))
                }
            }
        }
        val questions = parsed.quizQuestions.take(25)

        val batch = db.batch()
        batch.set(
            syllabiCol(uid).document(syllabusId),
            mapOf(
                "userId" to uid,
                "title" to parsed.title.trim().ifBlank { "Uploaded Syllabus" }.take(150),
                "fileName" to parsed.fileName.trim().ifBlank { "syllabus" }.take(200),
                "sourceType" to if (parsed.sourceType in listOf("PDF", "TEXT", "DEFAULT")) parsed.sourceType else "TEXT",
                "analysisSummary" to parsed.analysisSummary.take(3000),
                "keyPoints" to parsed.keyPoints.take(20).map { it.take(300) },
                "weekCount" to parsed.weeks.size.coerceIn(0, 52),
                "sessionCount" to flatSessions.size,
                "quizQuestionCount" to questions.size,
                "uploadedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        flatSessions.forEachIndexed { idx, (week, session, order) ->
            val sessionId = "${syllabusId}_s_$idx"
            batch.set(
                sessionsCol(uid).document(sessionId),
                mapOf(
                    "userId" to uid,
                    "syllabusId" to syllabusId,
                    "weekNumber" to week.weekNumber.coerceIn(1, 52),
                    "weekTheme" to week.theme.ifBlank { "Week ${week.weekNumber}" }.take(200),
                    "weekDescription" to week.description.take(1000),
                    "orderIndex" to order,
                    "title" to session.title.ifBlank { "Study Session ${idx + 1}" }.take(200),
                    "summary" to session.summary.take(2000),
                    "labTitle" to session.labTitle.take(200),
                    "labSummary" to session.labSummary.take(1000),
                    "keyPoints" to session.keyPoints.take(10).map { it.take(250) },
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        questions.forEachIndexed { idx, q ->
            val validOptions = q.options.filter { it.isNotBlank() }.take(6).map { it.take(300) }
            if (validOptions.size >= 2) {
                val safeCorrect = q.correctAnswerIndex.coerceIn(0, validOptions.size - 1)
                batch.set(
                    questionsCol(uid).document("${syllabusId}_q_$idx"),
                    mapOf(
                        "userId" to uid,
                        "syllabusId" to syllabusId,
                        "orderIndex" to idx,
                        "question" to q.question.ifBlank { "Review question ${idx + 1}" }.take(1000),
                        "options" to validOptions,
                        "correctAnswerIndex" to safeCorrect,
                        "explanation" to q.explanation.take(1500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        // Update active syllabus pointer atomically
        batch.update(
            userDoc(uid),
            mapOf(
                "activeSyllabusId" to syllabusId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
    }

    suspend fun toggleSessionCompletion(
        userId: String,
        sessionId: String,
        completed: Boolean
    ): Result<Unit> = runMutation(OperationType.UPDATE, "$USERS/$userId/$SESSIONS/$sessionId") {
        val uid = requireActiveUid(userId)
        val updates = mutableMapOf<String, Any>(
            "completed" to completed,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        updates["completedAt"] = if (completed) FieldValue.serverTimestamp() else FieldValue.delete()
        sessionsCol(uid).document(sessionId).update(updates).await()
    }

    suspend fun resetSyllabusProgress(
        userId: String,
        sessionIds: List<String>
    ): Result<Unit> = runMutation(OperationType.UPDATE, "$USERS/$userId/$SESSIONS") {
        val uid = requireActiveUid(userId)
        sessionIds.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { id ->
                batch.update(
                    sessionsCol(uid).document(id),
                    mapOf(
                        "completed" to false,
                        "completedAt" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
    }

    suspend fun deleteSyllabus(
        userId: String,
        syllabusId: String,
        fallbackSyllabusId: String?
    ): Result<Unit> = runMutation(OperationType.DELETE, "$USERS/$userId/$SYLLABI/$syllabusId") {
        val uid = requireActiveUid(userId)
        val sessionSnaps = sessionsCol(uid).whereEqualTo("syllabusId", syllabusId).get().await()
        val questionSnaps = questionsCol(uid).whereEqualTo("syllabusId", syllabusId).get().await()

        val allRefs = buildList {
            add(syllabiCol(uid).document(syllabusId))
            sessionSnaps.documents.forEach { add(it.reference) }
            questionSnaps.documents.forEach { add(it.reference) }
        }

        allRefs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }

        if (fallbackSyllabusId != null) {
            userDoc(uid).update(
                mapOf(
                    "activeSyllabusId" to fallbackSyllabusId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun recordQuizAttempt(
        userId: String,
        syllabusId: String,
        syllabusTitle: String,
        score: Int,
        totalQuestions: Int,
        durationSeconds: Int,
        initialAnalysis: String,
        initialKeyPoints: List<String>
    ): Result<String> = runMutation(OperationType.CREATE, "$USERS/$userId/$QUIZ_ATTEMPTS") {
        val uid = requireActiveUid(userId)
        val safeTotal = totalQuestions.coerceIn(1, 200)
        val safeScore = score.coerceIn(0, safeTotal)
        val accuracy = ((safeScore.toFloat() / safeTotal) * 100f).toInt().coerceIn(0, 100)
        val attemptId = "qa_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        attemptsCol(uid).document(attemptId).set(
            mapOf(
                "userId" to uid,
                "syllabusId" to syllabusId.take(128),
                "syllabusTitle" to syllabusTitle.ifBlank { "Course Quiz" }.take(150),
                "score" to safeScore,
                "totalQuestions" to safeTotal,
                "accuracyPercent" to accuracy,
                "durationSeconds" to durationSeconds.coerceIn(0, 86400),
                "analysisSummary" to initialAnalysis.take(3000),
                "keyPoints" to initialKeyPoints.take(15).map { it.take(300) },
                "takenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        attemptId
    }

    suspend fun updateQuizAttemptAnalysis(
        userId: String,
        attemptId: String,
        analysisSummary: String,
        keyPoints: List<String>
    ): Result<Unit> = runMutation(OperationType.UPDATE, "$USERS/$userId/$QUIZ_ATTEMPTS/$attemptId") {
        val uid = requireActiveUid(userId)
        attemptsCol(uid).document(attemptId).update(
            mapOf(
                "analysisSummary" to analysisSummary.take(3000),
                "keyPoints" to keyPoints.take(15).map { it.take(300) }
            )
        ).await()
    }

    suspend fun saveVoiceNote(
        userId: String,
        syllabusId: String,
        syllabusTitle: String,
        title: String,
        transcript: String,
        summary: String,
        keyPoints: List<String>,
        durationSeconds: Long
    ): Result<String> = runMutation(OperationType.CREATE, "$USERS/$userId/$VOICE_NOTES") {
        val uid = requireActiveUid(userId)
        val safeTranscript = transcript.trim().take(10000)
        require(safeTranscript.isNotEmpty()) { "Transcript cannot be empty." }
        val safeTitle = title.trim().ifBlank {
            safeTranscript.split(Regex("\\s+")).take(5).joinToString(" ").ifBlank { "Voice Note" }
        }.take(150)
        val safeSyllabusId = syllabusId.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) } ?: "general"
        val noteId = "vn_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        voiceNotesCol(uid).document(noteId).set(
            mapOf(
                "userId" to uid,
                "syllabusId" to safeSyllabusId,
                "syllabusTitle" to syllabusTitle.trim().ifBlank { "General" }.take(150),
                "title" to safeTitle,
                "transcript" to safeTranscript,
                "summary" to summary.trim().take(2000),
                "keyPoints" to keyPoints.map { it.trim() }.filter { it.isNotEmpty() }.take(10).map { it.take(250) },
                "durationSeconds" to durationSeconds.coerceIn(0L, 7200L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        noteId
    }

    suspend fun updateVoiceNote(
        userId: String,
        noteId: String,
        syllabusId: String,
        syllabusTitle: String,
        title: String,
        transcript: String,
        summary: String,
        keyPoints: List<String>,
        durationSeconds: Long
    ): Result<Unit> = runMutation(OperationType.UPDATE, "$USERS/$userId/$VOICE_NOTES/$noteId") {
        val uid = requireActiveUid(userId)
        val safeTranscript = transcript.trim().take(10000)
        require(safeTranscript.isNotEmpty()) { "Transcript cannot be empty." }
        val safeTitle = title.trim().ifBlank { "Voice Note" }.take(150)
        val safeSyllabusId = syllabusId.trim().takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) } ?: "general"

        voiceNotesCol(uid).document(noteId).update(
            mapOf(
                "syllabusId" to safeSyllabusId,
                "syllabusTitle" to syllabusTitle.trim().ifBlank { "General" }.take(150),
                "title" to safeTitle,
                "transcript" to safeTranscript,
                "summary" to summary.trim().take(2000),
                "keyPoints" to keyPoints.map { it.trim() }.filter { it.isNotEmpty() }.take(10).map { it.take(250) },
                "durationSeconds" to durationSeconds.coerceIn(0L, 7200L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteVoiceNote(
        userId: String,
        noteId: String
    ): Result<Unit> = runMutation(OperationType.DELETE, "$USERS/$userId/$VOICE_NOTES/$noteId") {
        val uid = requireActiveUid(userId)
        voiceNotesCol(uid).document(noteId).delete().await()
    }

    private suspend inline fun <T> runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
