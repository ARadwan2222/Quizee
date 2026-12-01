package com.example.vocards.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferences(
    private val context: Context,
    private val cipher: SecretCipher = TinkSecretCipher(context)
) {
    companion object {
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_MOBILE = stringPreferencesKey("user_mobile")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DARK_MODE = androidx.datastore.preferences.core.booleanPreferencesKey("dark_mode")
        val DAILY_GOAL = androidx.datastore.preferences.core.intPreferencesKey("daily_goal")
        val DEFAULT_TASK_SIZE = androidx.datastore.preferences.core.intPreferencesKey("default_task_size")
        val FIRST_TIME_USE = androidx.datastore.preferences.core.booleanPreferencesKey("first_time_use")
        val USER_INTEREST = stringPreferencesKey("user_interest")
        val NOTIFICATIONS_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("notifications_enabled")
        val SOUND_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("sound_enabled")
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[NOTIFICATIONS_ENABLED] ?: true }
    val soundEnabled: Flow<Boolean> = context.dataStore.data.map { it[SOUND_ENABLED] ?: true }

    suspend fun saveNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[SOUND_ENABLED] = enabled }
    }

    val userInterest: Flow<String?> = context.dataStore.data.map { it[USER_INTEREST] }

    suspend fun saveUserInterest(interest: String) {
        context.dataStore.edit { it[USER_INTEREST] = interest }
    }

    val firstTimeUse: Flow<Boolean> = context.dataStore.data.map { it[FIRST_TIME_USE] ?: true }

    suspend fun setFirstTimeUse(isFirst: Boolean) {
        context.dataStore.edit { it[FIRST_TIME_USE] = isFirst }
    }

    val darkMode: Flow<Boolean?> = context.dataStore.data.map { it[DARK_MODE] }
    val dailyGoal: Flow<Int> = context.dataStore.data.map { it[DAILY_GOAL] ?: 10 }
    val defaultTaskSize: Flow<Int> = context.dataStore.data.map { it[DEFAULT_TASK_SIZE] ?: 5 }

    suspend fun saveDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[DARK_MODE] = enabled }
    }

    suspend fun saveDailyGoal(goal: Int) {
        context.dataStore.edit { it[DAILY_GOAL] = goal }
    }

    suspend fun saveDefaultTaskSize(size: Int) {
        context.dataStore.edit { it[DEFAULT_TASK_SIZE] = size }
    }

    val appLanguage: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[APP_LANGUAGE] ?: "en"
    }

    suspend fun saveLanguage(lang: String) {
        context.dataStore.edit { preferences ->
            preferences[APP_LANGUAGE] = lang
        }
    }

    val userEmail: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[USER_EMAIL]
    }

    val userMobile: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[USER_MOBILE]
    }

    val aiApiKey: Flow<String?> = context.dataStore.data.map { preferences ->
        SecretStorage.open(cipher, preferences[AI_API_KEY])
    }

    suspend fun saveUserEmail(email: String) {
        context.dataStore.edit { preferences ->
            preferences[USER_EMAIL] = email
        }
    }

    suspend fun clearUser() {
        context.dataStore.edit { preferences ->
            preferences.remove(USER_EMAIL)
            preferences.remove(USER_MOBILE)
            preferences[FIRST_TIME_USE] = true
        }
    }

    suspend fun saveUserMobile(mobile: String) {
        context.dataStore.edit { preferences ->
            preferences[USER_MOBILE] = mobile
        }
    }

    suspend fun saveAiApiKey(key: String) {
        val sealed = if (key.isBlank()) null else SecretStorage.seal(cipher, key.trim())
        context.dataStore.edit { preferences ->
            if (sealed == null) preferences.remove(AI_API_KEY) else preferences[AI_API_KEY] = sealed
        }
    }

    /** Re-saves a plaintext API key (written by older versions) in encrypted form. Safe to call repeatedly. */
    suspend fun migrateLegacySecrets() {
        context.dataStore.edit { preferences ->
            val stored = preferences[AI_API_KEY]
            if (!stored.isNullOrEmpty() && !SecretStorage.isSealed(stored)) {
                preferences[AI_API_KEY] = SecretStorage.seal(cipher, stored)
            }
        }
    }
}
