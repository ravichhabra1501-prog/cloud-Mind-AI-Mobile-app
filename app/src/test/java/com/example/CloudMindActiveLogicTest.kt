package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FlashcardDeckState
import com.example.data.FlashcardItem
import com.example.data.GeminiAiService
import com.example.data.PlannerPrefsStore
import com.example.data.QuizAttemptDoc
import com.example.data.SessionDoc
import com.example.data.StreakGoalCalculator
import com.example.data.SyllabusDoc
import com.example.data.UserProfileDoc
import com.example.data.extractDebugTokenFromMessage
import com.example.data.formatDuration
import com.example.data.formatTimestamp
import com.example.ui.PlannerScheduleState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudMindActiveLogicTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun streakCalculator_emptyHistory_returnsZeroes() {
        val summary = StreakGoalCalculator.compute(
            profile = null,
            syllabi = listOf(
                SyllabusDoc(
                    id = "default_cloudmind",
                    sourceType = "DEFAULT",
                    uploadedAt = Timestamp(Date(1_760_000_000_000L))
                )
            ),
            allSessions = emptyList(),
            attempts = emptyList(),
            activeCompletedCount = 0,
            activeTotalCount = 12,
            nowMillis = 1_760_000_000_000L
        )
        assertEquals(0, summary.currentStreakDays)
        assertEquals(0, summary.longestStreakDays)
        assertFalse(summary.studiedToday)
        assertEquals(0, summary.todayActionsCount)
        assertEquals(7, summary.last7Days.size)
        assertEquals(0, summary.unlockedMilestonesCount)
    }

    @Test
    fun streakCalculator_consecutiveDaysAndMilestones() {
        val now = 1_760_500_000_000L // fixed mid-day anchor
        val sessions = listOf(
            SessionDoc(id = "s1", completed = true, completedAt = Timestamp(Date(now))),
            SessionDoc(id = "s2", completed = true, completedAt = Timestamp(Date(now - dayMs))),
            SessionDoc(id = "s3", completed = true, completedAt = Timestamp(Date(now - 2 * dayMs))),
            SessionDoc(id = "s4", completed = false)
        )
        val attempts = listOf(
            QuizAttemptDoc(id = "a1", takenAt = Timestamp(Date(now - 5 * dayMs))),
            QuizAttemptDoc(id = "a2", takenAt = Timestamp(Date(now - 6 * dayMs))),
            QuizAttemptDoc(id = "a3", takenAt = Timestamp(Date(now - 7 * dayMs)))
        )
        val customSyl = SyllabusDoc(
            id = "syl_custom",
            sourceType = "PDF",
            uploadedAt = Timestamp(Date(now - 8 * dayMs))
        )

        val summary = StreakGoalCalculator.compute(
            profile = UserProfileDoc(dailyGoalActions = 3L, weeklyGoalSessions = 4L, milestoneTargetSessions = 10L),
            syllabi = listOf(customSyl),
            allSessions = sessions,
            attempts = attempts,
            activeCompletedCount = 3,
            activeTotalCount = 4,
            nowMillis = now
        )

        assertEquals(3, summary.currentStreakDays)
        assertEquals(4, summary.longestStreakDays) // -5, -6, -7, -8
        assertTrue(summary.studiedToday)
        assertEquals(1, summary.todayActionsCount)
        assertEquals(3, summary.weekCompletedSessions)
        assertEquals(3, summary.dailyGoalActions)
        assertEquals(4, summary.weeklyGoalSessions)
        assertEquals(10, summary.milestoneTargetSessions)

        val unlockedIds = summary.milestones.filter { it.unlocked }.map { it.id }.toSet()
        assertTrue("first_step" in unlockedIds)
        assertTrue("streak_builder" in unlockedIds)
        assertTrue("quiz_challenger" in unlockedIds)
        assertTrue("custom_track" in unlockedIds)
        assertFalse("syllabus_conqueror" in unlockedIds)
    }

    @Test
    fun streakCalculator_preservesStreakFromYesterday() {
        val now = 1_760_500_000_000L
        val sessions = listOf(
            SessionDoc(id = "s1", completed = true, completedAt = Timestamp(Date(now - dayMs))),
            SessionDoc(id = "s2", completed = true, completedAt = Timestamp(Date(now - 2 * dayMs)))
        )
        val summary = StreakGoalCalculator.compute(
            profile = null,
            syllabi = emptyList(),
            allSessions = sessions,
            attempts = emptyList(),
            activeCompletedCount = 2,
            activeTotalCount = 4,
            nowMillis = now
        )
        assertFalse(summary.studiedToday)
        assertEquals(2, summary.currentStreakDays)
    }

    @Test
    fun flashcardDeckState_tracksCurrentRemainingAndCompleted() {
        val card1 = FlashcardItem("c1", "Q1", "A1", "H1", "AWS", "M1", "Easy")
        val card2 = FlashcardItem("c2", "Q2", "A2", "H2", "AI", "M2", "Hard")

        val active = FlashcardDeckState(
            cards = listOf(card1, card2),
            queueIds = listOf("c1", "c2")
        )
        assertEquals(card1, active.currentCard)
        assertEquals(2, active.remainingCount)
        assertFalse(active.completed)

        val done = active.copy(queueIds = emptyList(), masteredIds = setOf("c1", "c2"))
        assertNull(done.currentCard)
        assertEquals(0, done.remainingCount)
        assertTrue(done.completed)
    }

    @Test
    fun plannerPrefsStore_persistsAndIsolatesUsers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeA = PlannerPrefsStore(context, "user_alpha")
        val storeB = PlannerPrefsStore(context, "user_beta")

        val defaults = storeA.load()
        assertEquals(45, defaults.dailyGoalMinutes)
        assertTrue(defaults.remindersEnabled)

        val updated = PlannerScheduleState(
            dailyGoalMinutes = 999, // should clamp to 180
            reminderHourLabel = "06:30 PM",
            remindersEnabled = false,
            selectedDays = setOf("Tue", "Thu", "Sat")
        )
        storeA.save(updated)

        val reloadedA = storeA.load()
        assertEquals(180, reloadedA.dailyGoalMinutes)
        assertEquals("06:30 PM", reloadedA.reminderHourLabel)
        assertFalse(reloadedA.remindersEnabled)
        assertEquals(setOf("Tue", "Thu", "Sat"), reloadedA.selectedDays)

        // Different user remains untouched
        val loadedB = storeB.load()
        assertEquals(45, loadedB.dailyGoalMinutes)
        assertTrue(loadedB.remindersEnabled)
    }

    @Test
    fun geminiAiService_cleanJsonText_stripsMarkdownFencesAndPreamble() {
        val service = GeminiAiService()
        val fenced = """
            ```json
            {"title":"Test Syllabus","weeks":[]}
            ```
        """.trimIndent()
        assertEquals("""{"title":"Test Syllabus","weeks":[]}""", service.cleanJsonText(fenced))

        val withPreamble = "Here is the JSON:\n{\"ok\":true}\nDone."
        assertEquals("""{"ok":true}""", service.cleanJsonText(withPreamble))
    }

    @Test
    fun geminiAiService_isTransientAiFailure_distinguishesAppCheckFromRateLimits() {
        val service = GeminiAiService()
        assertFalse(service.isTransientAiFailure(IllegalStateException("HTTP 403: Firebase App Check token is invalid.")))
        assertFalse(service.isTransientAiFailure(IllegalStateException("App attestation failed for this device")))
        assertFalse(service.isTransientAiFailure(IllegalStateException("HTTP 401 unauthorized")))
        assertFalse(service.isTransientAiFailure(IllegalStateException("HTTP 400 invalid argument")))
        assertTrue(service.isTransientAiFailure(IllegalStateException("HTTP 429 too many requests")))
        assertTrue(service.isTransientAiFailure(IllegalStateException("HTTP 503 service unavailable")))
        assertTrue(service.isTransientAiFailure(IllegalStateException("Model overloaded due to high demand")))
    }

    @Test
    fun formatHelpers_handleEdgeCases() {
        assertEquals("00:00", formatDuration(-10L))
        assertEquals("02:05", formatDuration(125L))
        assertEquals("Just now", formatTimestamp(null))
    }

    @Test
    fun extractDebugTokenFromMessage_parsesUuidOnlyWhenPresent() {
        val uuid = "123e4567-e89b-12d3-a456-426614174000"
        val msg = "App Check rejected this Debug APK build.\nDebug token: $uuid\nRegister it."
        assertEquals(uuid, extractDebugTokenFromMessage(msg))
        assertNull(extractDebugTokenFromMessage("App Check attestation failed on Release build."))
    }
}
