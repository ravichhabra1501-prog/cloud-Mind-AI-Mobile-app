package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.PlannerScheduleState

class PlannerPrefsStore(private val prefs: SharedPreferences) {
    constructor(context: Context, userId: String) : this(
        context.applicationContext.getSharedPreferences(
            "cloudmind_planner_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}",
            Context.MODE_PRIVATE
        )
    )

    private companion object {
        const val KEY_DAILY_MINUTES = "daily_goal_minutes"
        const val KEY_REMINDER_HOUR = "reminder_hour_label"
        const val KEY_REMINDERS_ENABLED = "reminders_enabled"
        const val KEY_SELECTED_DAYS = "selected_days"
        val DEFAULT_DAYS = setOf("Mon", "Tue", "Wed", "Thu", "Fri")
    }

    fun load(): PlannerScheduleState {
        val minutes = prefs.getInt(KEY_DAILY_MINUTES, 45).coerceIn(15, 180)
        val hour = prefs.getString(KEY_REMINDER_HOUR, "08:00 AM").orEmpty().ifBlank { "08:00 AM" }
        val enabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, true)
        val storedDays = prefs.getStringSet(KEY_SELECTED_DAYS, null)
        val days = storedDays?.toSet() ?: DEFAULT_DAYS
        return PlannerScheduleState(
            dailyGoalMinutes = minutes,
            reminderHourLabel = hour,
            remindersEnabled = enabled,
            selectedDays = days
        )
    }

    fun save(state: PlannerScheduleState) {
        prefs.edit()
            .putInt(KEY_DAILY_MINUTES, state.dailyGoalMinutes.coerceIn(15, 180))
            .putString(KEY_REMINDER_HOUR, state.reminderHourLabel)
            .putBoolean(KEY_REMINDERS_ENABLED, state.remindersEnabled)
            .putStringSet(KEY_SELECTED_DAYS, state.selectedDays.toSet())
            .apply()
    }
}
