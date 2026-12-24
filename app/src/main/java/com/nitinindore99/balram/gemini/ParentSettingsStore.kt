package com.nitinindore99.balram.gemini

import android.content.Context
import com.nitinindore99.balram.BuildConfig

class ParentSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "bal_ram_parent_prefs",
        Context.MODE_PRIVATE,
    )

    fun getGeminiApiKey(): String {
        val saved = prefs.getString(KEY_API_KEY, null)?.trim()
        if (!saved.isNullOrBlank()) return saved
        return BuildConfig.DEFAULT_GEMINI_API_KEY.trim()
    }

    fun hasCustomOrBuildKey(): Boolean = getGeminiApiKey().isNotBlank()

    fun saveGeminiApiKey(apiKey: String) {
        prefs.edit().putString(KEY_API_KEY, apiKey.trim()).apply()
    }

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun getSelectedVoice(): String {
        val stored = prefs.getString(KEY_VOICE, GeminiLiveProtocol.DEFAULT_VOICE)
        return if (stored in GeminiLiveProtocol.AVAILABLE_VOICES) {
            stored!!
        } else {
            GeminiLiveProtocol.DEFAULT_VOICE
        }
    }

    fun saveSelectedVoice(voice: String) {
        prefs.edit().putString(KEY_VOICE, voice).apply()
    }

    companion object {
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_VOICE = "gemini_voice"

        fun verifyParentChallenge(a: Int, b: Int, userAnswer: String): Boolean {
            val parsed = userAnswer.trim().toIntOrNull() ?: return false
            return parsed == a + b
        }
    }
}
