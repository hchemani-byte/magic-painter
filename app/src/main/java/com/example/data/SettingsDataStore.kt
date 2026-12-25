package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "airdraw_settings")

data class UserSettings(
    val soundEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val environmentBlendingEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val showArGrid: Boolean = true,
    val handTrackingEnabled: Boolean = true,
    val handTrackingSensitivity: Float = 0.72f,
    val glowIntensity: Float = 0.85f,
    val cameraDimLevel: Float = 0.14f,
    val onboardingCompleted: Boolean = false,
    val bestChallengeScores: Map<String, Int> = emptyMap(),
    val totalStars: Int = 0,
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val VOICE = booleanPreferencesKey("voice_enabled")
        val ENV_BLENDING = booleanPreferencesKey("environment_blending_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val AR_GRID = booleanPreferencesKey("show_ar_grid")
        val HAND_TRACKING = booleanPreferencesKey("hand_tracking_enabled")
        val HAND_SENSITIVITY = floatPreferencesKey("hand_tracking_sensitivity")
        val GLOW = floatPreferencesKey("glow_intensity")
        val CAMERA_DIM = floatPreferencesKey("camera_dim_level")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val BEST_SCORES = stringPreferencesKey("best_challenge_scores")
        val TOTAL_STARS = androidx.datastore.preferences.core.intPreferencesKey("total_stars")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            voiceEnabled = prefs[Keys.VOICE] ?: true,
            environmentBlendingEnabled = prefs[Keys.ENV_BLENDING] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            showArGrid = prefs[Keys.AR_GRID] ?: true,
            handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: true,
            handTrackingSensitivity = prefs[Keys.HAND_SENSITIVITY] ?: 0.72f,
            glowIntensity = prefs[Keys.GLOW] ?: 0.85f,
            cameraDimLevel = prefs[Keys.CAMERA_DIM] ?: 0.14f,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            bestChallengeScores = decodeScores(prefs[Keys.BEST_SCORES]),
            totalStars = prefs[Keys.TOTAL_STARS] ?: 0,
        )
    }

    suspend fun setSoundEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.SOUND] = value }
    }

    suspend fun setVoiceEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.VOICE] = value }
    }

    suspend fun setEnvironmentBlendingEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.ENV_BLENDING] = value }
    }

    suspend fun setVibrationEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION] = value }
    }

    suspend fun setShowArGrid(value: Boolean) {
        context.dataStore.edit { it[Keys.AR_GRID] = value }
    }

    suspend fun setHandTrackingEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.HAND_TRACKING] = value }
    }

    suspend fun setHandTrackingSensitivity(value: Float) {
        context.dataStore.edit { it[Keys.HAND_SENSITIVITY] = value.coerceIn(0.3f, 1.0f) }
    }

    suspend fun setGlowIntensity(value: Float) {
        context.dataStore.edit { it[Keys.GLOW] = value.coerceIn(0.2f, 1.5f) }
    }

    suspend fun setCameraDimLevel(value: Float) {
        context.dataStore.edit { it[Keys.CAMERA_DIM] = value.coerceIn(0f, 0.72f) }
    }

    suspend fun setOnboardingCompleted(value: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = value }
    }

    suspend fun saveBestChallengeScore(shapeKey: String, score: Int) {
        context.dataStore.edit { prefs ->
            val current = decodeScores(prefs[Keys.BEST_SCORES]).toMutableMap()
            val prev = current[shapeKey] ?: 0
            if (score > prev) {
                current[shapeKey] = score
                prefs[Keys.BEST_SCORES] = encodeScores(current)
            }
        }
    }

    suspend fun addStars(delta: Int) {
        if (delta <= 0) return
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.TOTAL_STARS] ?: 0
            prefs[Keys.TOTAL_STARS] = (prev + delta).coerceAtMost(99999)
        }
    }

    private fun decodeScores(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: return@mapNotNull null)
                else null
            }
            .toMap()
    }

    private fun encodeScores(map: Map<String, Int>): String =
        map.entries.joinToString(",") { "${it.key}:${it.value}" }
}
