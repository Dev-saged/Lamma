package com.devsaged.lamma.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lamma_settings")

/** User-facing settings: language, theme, sound behavior. */
class SettingsStore(private val context: Context) {

    enum class AppLanguage { AR, EN, SYSTEM }
    enum class AppTheme { SYSTEM, LIGHT, DARK }
    enum class CommentaryLevel { OFF, LIGHT, HEAVY }

    private object Keys {
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val commentary = stringPreferencesKey("commentary")
        val volume = floatPreferencesKey("volume")
        val sfxEnabled = booleanPreferencesKey("sfx_enabled")
    }

    val language: Flow<AppLanguage> = context.dataStore.data.map {
        it[Keys.language]?.let { v -> AppLanguage.valueOf(v) } ?: AppLanguage.AR
    }
    val theme: Flow<AppTheme> = context.dataStore.data.map {
        it[Keys.theme]?.let { v -> AppTheme.valueOf(v) } ?: AppTheme.SYSTEM
    }
    val commentary: Flow<CommentaryLevel> = context.dataStore.data.map {
        it[Keys.commentary]?.let { v -> CommentaryLevel.valueOf(v) } ?: CommentaryLevel.LIGHT
    }
    val volume: Flow<Float> = context.dataStore.data.map { it[Keys.volume] ?: 0.8f }
    val sfxEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.sfxEnabled] ?: true }

    suspend fun setLanguage(v: AppLanguage) = context.dataStore.edit { it[Keys.language] = v.name }
    suspend fun setTheme(v: AppTheme) = context.dataStore.edit { it[Keys.theme] = v.name }
    suspend fun setCommentary(v: CommentaryLevel) = context.dataStore.edit { it[Keys.commentary] = v.name }
    suspend fun setVolume(v: Float) = context.dataStore.edit { it[Keys.volume] = v.coerceIn(0f, 1f) }
    suspend fun setSfxEnabled(v: Boolean) = context.dataStore.edit { it[Keys.sfxEnabled] = v }
}
