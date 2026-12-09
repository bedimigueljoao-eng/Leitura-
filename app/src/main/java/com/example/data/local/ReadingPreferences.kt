package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class ReadingGoalAndAlarmSettings(
    val dailyPagesGoal: Int = 20,
    val alarmEnabled: Boolean = false,
    val alarmHour: Int = 20,
    val alarmMinute: Int = 0
) {
    val formattedAlarmTime: String
        get() = String.format(Locale.getDefault(), "%02d:%02d", alarmHour, alarmMinute)
}

class ReadingPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<ReadingGoalAndAlarmSettings> = _settings.asStateFlow()

    fun getCurrent(): ReadingGoalAndAlarmSettings = readSettings()

    private fun readSettings(): ReadingGoalAndAlarmSettings {
        return ReadingGoalAndAlarmSettings(
            dailyPagesGoal = prefs.getInt(KEY_DAILY_PAGES_GOAL, 20).coerceAtLeast(0),
            alarmEnabled = prefs.getBoolean(KEY_ALARM_ENABLED, false),
            alarmHour = prefs.getInt(KEY_ALARM_HOUR, 20).coerceIn(0, 23),
            alarmMinute = prefs.getInt(KEY_ALARM_MINUTE, 0).coerceIn(0, 59)
        )
    }

    fun setDailyPagesGoal(pages: Int) {
        prefs.edit().putInt(KEY_DAILY_PAGES_GOAL, pages.coerceAtLeast(0)).apply()
        _settings.value = readSettings()
    }

    fun setAlarm(enabled: Boolean, hour: Int, minute: Int) {
        prefs.edit()
            .putBoolean(KEY_ALARM_ENABLED, enabled)
            .putInt(KEY_ALARM_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_ALARM_MINUTE, minute.coerceIn(0, 59))
            .apply()
        _settings.value = readSettings()
    }

    companion object {
        private const val PREFS_NAME = "cronolivro_prefs"
        private const val KEY_DAILY_PAGES_GOAL = "daily_pages_goal"
        private const val KEY_ALARM_ENABLED = "alarm_enabled"
        private const val KEY_ALARM_HOUR = "alarm_hour"
        private const val KEY_ALARM_MINUTE = "alarm_minute"
    }
}
