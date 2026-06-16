package com.jeiel85.daybits.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class UserSettingsRepository(private val context: Context) {

    companion object {
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val RECORDING_DURATION = intPreferencesKey("recording_duration")
        val AUTO_GEN_HOUR = intPreferencesKey("auto_gen_hour")
        val AUTO_GEN_MINUTE = intPreferencesKey("auto_gen_minute")
    }

    val recordingDuration: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[RECORDING_DURATION] ?: 3
    }

    val reminderHour: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[REMINDER_HOUR] ?: 18
    }

    val reminderMinute: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[REMINDER_MINUTE] ?: 0
    }

    val autoGenHour: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[AUTO_GEN_HOUR] ?: 22
    }

    val autoGenMinute: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[AUTO_GEN_MINUTE] ?: 0
    }

    suspend fun setRecordingDuration(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[RECORDING_DURATION] = seconds
        }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { preferences ->
            preferences[REMINDER_HOUR] = hour
            preferences[REMINDER_MINUTE] = minute
        }
    }

    suspend fun setAutoGenerateTime(hour: Int, minute: Int) {
        context.dataStore.edit { preferences ->
            preferences[AUTO_GEN_HOUR] = hour
            preferences[AUTO_GEN_MINUTE] = minute
        }
    }
}
