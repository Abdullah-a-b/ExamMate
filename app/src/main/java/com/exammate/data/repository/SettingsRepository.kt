package com.exammate.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "exammate_settings")

class SettingsRepository(private val context: Context) {

    companion object {
        private val IN_PERSON_DURATION_KEY = intPreferencesKey("in_person_duration")
        private val BLENDED_DURATION_KEY = intPreferencesKey("blended_duration")
        private val EXCLUDED_SUBJECTS_KEY = stringSetPreferencesKey("excluded_subjects")

        val DEFAULT_EXCLUDED_SUBJECTS = setOf(
            "مشروع 1",
            "مشروع 2",
            "مشروع بحث (1)",
            "مشروع بحث 1",
            "تدريب عملي",
            "عمل تطوعي في خدمة المجتمع"
        )
    }

    val inPersonDuration: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[IN_PERSON_DURATION_KEY] ?: 75
    }

    val blendedDuration: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[BLENDED_DURATION_KEY] ?: 50
    }

    val excludedSubjects: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[EXCLUDED_SUBJECTS_KEY] ?: DEFAULT_EXCLUDED_SUBJECTS
    }

    suspend fun setInPersonDuration(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[IN_PERSON_DURATION_KEY] = minutes
        }
    }

    suspend fun setBlendedDuration(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[BLENDED_DURATION_KEY] = minutes
        }
    }

    suspend fun addExcludedSubject(subject: String) {
        val trimmed = subject.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[EXCLUDED_SUBJECTS_KEY] ?: DEFAULT_EXCLUDED_SUBJECTS
            prefs[EXCLUDED_SUBJECTS_KEY] = current + trimmed
        }
    }

    suspend fun removeExcludedSubject(subject: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[EXCLUDED_SUBJECTS_KEY] ?: DEFAULT_EXCLUDED_SUBJECTS
            prefs[EXCLUDED_SUBJECTS_KEY] = current - subject
        }
    }
}
