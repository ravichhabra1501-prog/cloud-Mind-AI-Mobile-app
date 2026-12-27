package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object StreakGoalCalculator {

    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    fun compute(
        profile: UserProfileDoc?,
        syllabi: List<SyllabusDoc>,
        allSessions: List<SessionDoc>,
        attempts: List<QuizAttemptDoc>,
        activeCompletedCount: Int,
        activeTotalCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): StudyStreakAndGoalSummary {
        val dailyGoal = (profile?.dailyGoalActions ?: 2L).toInt().coerceIn(1, 20)
        val weeklyGoal = (profile?.weeklyGoalSessions ?: 5L).toInt().coerceIn(1, 50)
        val milestoneTarget = (profile?.milestoneTargetSessions ?: 20L).toInt().coerceIn(5, 200)

        val todayKey = dayKeyFromMillis(nowMillis)
        val actionsPerDay = mutableMapOf<Long, Int>()
        val completedSessionsPerDay = mutableMapOf<Long, Int>()

        fun recordAction(ts: Timestamp?, isCompletedSession: Boolean = false) {
            val millis = ts?.toDate()?.time ?: return
            val key = dayKeyFromMillis(millis)
            actionsPerDay[key] = (actionsPerDay[key] ?: 0) + 1
            if (isCompletedSession) {
                completedSessionsPerDay[key] = (completedSessionsPerDay[key] ?: 0) + 1
            }
        }

        // Only count real user study effort (exclude starter DEFAULT syllabus seed)
        syllabi.filter { it.sourceType != "DEFAULT" }.forEach { syl ->
            recordAction(syl.uploadedAt ?: syl.createdAt)
        }
        allSessions.filter { it.completed }.forEach { ses ->
            recordAction(ses.completedAt ?: ses.updatedAt, isCompletedSession = true)
        }
        attempts.forEach { att ->
            recordAction(att.takenAt ?: att.createdAt)
        }

        val sortedActiveDays = actionsPerDay.keys.sorted()
        val totalActiveDays = sortedActiveDays.size
        val studiedToday = (actionsPerDay[todayKey] ?: 0) > 0
        val todayActionsCount = actionsPerDay[todayKey] ?: 0

        // Current consecutive streak ending today (or yesterday if not studied yet today)
        var currentStreak = 0
        var cursor = if (studiedToday) todayKey else todayKey - 1L
        while (actionsPerDay.containsKey(cursor)) {
            currentStreak++
            cursor -= 1L
        }

        // Longest streak across full history
        var longestStreak = 0
        var run = 0
        var prevDay: Long? = null
        for (day in sortedActiveDays) {
            if (prevDay != null && day == prevDay + 1L) {
                run++
            } else {
                run = 1
            }
            if (run > longestStreak) longestStreak = run
            prevDay = day
        }

        // Rolling 7-day activity strip ending today
        val dayFormat = SimpleDateFormat("EEEEE", Locale.getDefault())
        val last7Days = (6 downTo 0).map { offset ->
            val key = todayKey - offset.toLong()
            val cal = calendarForDayKey(key)
            val label = dayFormat.format(Date(cal.timeInMillis)).uppercase(Locale.getDefault()).take(1)
            StreakDayActivity(
                dayKey = key,
                shortLabel = label,
                isToday = offset == 0,
                actionCount = actionsPerDay[key] ?: 0
            )
        }

        val weekCompletedSessions = (0..6).sumOf { offset ->
            completedSessionsPerDay[todayKey - offset.toLong()] ?: 0
        }

        val totalCompletedSessions = allSessions.count { it.completed }
        val totalActions = actionsPerDay.values.sum()
        val customSyllabiCount = syllabi.count { it.sourceType != "DEFAULT" }
        val activeMastered = activeTotalCount > 0 && activeCompletedCount >= activeTotalCount

        val milestones = listOf(
            LearningMilestone(
                id = "first_step",
                title = "First Step",
                description = "Complete your first study session, quiz, or syllabus upload",
                currentValue = totalActions.coerceAtMost(1),
                targetValue = 1,
                unlocked = totalActions >= 1
            ),
            LearningMilestone(
                id = "cloud_starter",
                title = "Momentum Starter",
                description = "Complete 5 course sessions",
                currentValue = totalCompletedSessions.coerceAtMost(5),
                targetValue = 5,
                unlocked = totalCompletedSessions >= 5
            ),
            LearningMilestone(
                id = "streak_builder",
                title = "Streak Builder",
                description = "Study 3 consecutive days",
                currentValue = longestStreak.coerceAtMost(3),
                targetValue = 3,
                unlocked = longestStreak >= 3
            ),
            LearningMilestone(
                id = "quiz_challenger",
                title = "Quiz Challenger",
                description = "Finish 3 timed practice quizzes",
                currentValue = attempts.size.coerceAtMost(3),
                targetValue = 3,
                unlocked = attempts.size >= 3
            ),
            LearningMilestone(
                id = "custom_track",
                title = "Own the Curriculum",
                description = "Upload 1 custom syllabus",
                currentValue = customSyllabiCount.coerceAtMost(1),
                targetValue = 1,
                unlocked = customSyllabiCount >= 1
            ),
            LearningMilestone(
                id = "week_warrior",
                title = "Week Warrior",
                description = "Reach a 7-day study streak",
                currentValue = longestStreak.coerceAtMost(7),
                targetValue = 7,
                unlocked = longestStreak >= 7
            ),
            LearningMilestone(
                id = "personal_goal",
                title = "Goal Achiever",
                description = "Hit your custom target of $milestoneTarget sessions",
                currentValue = totalCompletedSessions.coerceAtMost(milestoneTarget),
                targetValue = milestoneTarget,
                unlocked = totalCompletedSessions >= milestoneTarget
            ),
            LearningMilestone(
                id = "syllabus_conqueror",
                title = "Syllabus Conqueror",
                description = "Complete 100% of your active syllabus",
                currentValue = activeCompletedCount,
                targetValue = activeTotalCount.coerceAtLeast(1),
                unlocked = activeMastered
            )
        )

        return StudyStreakAndGoalSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalActiveDays = totalActiveDays,
            studiedToday = studiedToday,
            last7Days = last7Days,
            activeDaysLast7 = last7Days.count { it.hasActivity },
            todayActionsCount = todayActionsCount,
            dailyGoalActions = dailyGoal,
            weekCompletedSessions = weekCompletedSessions,
            weeklyGoalSessions = weeklyGoal,
            totalCompletedSessions = totalCompletedSessions,
            milestoneTargetSessions = milestoneTarget,
            milestones = milestones,
            unlockedMilestonesCount = milestones.count { it.unlocked }
        )
    }

    private fun dayKeyFromMillis(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val tzOffset = cal.timeZone.getOffset(cal.timeInMillis).toLong()
        return (cal.timeInMillis + tzOffset) / ONE_DAY_MS
    }

    private fun calendarForDayKey(dayKey: Long): Calendar {
        val approxUtc = dayKey * ONE_DAY_MS
        val cal = Calendar.getInstance()
        val tzOffset = cal.timeZone.getOffset(approxUtc).toLong()
        cal.timeInMillis = approxUtc - tzOffset
        cal.set(Calendar.HOUR_OF_DAY, 12)
        return cal
    }
}
