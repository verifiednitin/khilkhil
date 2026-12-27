package com.nitinindore99.balram.gemini

import android.content.Context
import android.content.SharedPreferences
import com.nitinindore99.balram.BuildConfig
import com.nitinindore99.balram.config.RamjiAppConfig
import org.json.JSONArray
import java.time.LocalDate
import kotlin.random.Random

/**
 * Pure-Kotlin state snapshot for Ramji v2.0 persisted settings & migration logic.
 */
data class RamjiSettingsSnapshot(
    val userName: String = "",
    val voiceSpeed: Float = RamjiAppConfig.DEFAULT_VOICE_SPEED,
    val devotionalMusicEnabled: Boolean = true,
    val dailyLimitMinutes: Int = 0,
    val selectedVoice: String = RamjiAppConfig.DEFAULT_VOICE,
    val selectedModel: String = RamjiAppConfig.DEFAULT_GEMINI_MODEL,
    val customQuestions: List<String> = emptyList(),
)

data class MathGateChallenge(
    val a: Int,
    val b: Int,
) {
    val expectedAnswer: Int get() = a * b
}

class ParentSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    init {
        migrateIfNeeded(prefs)
    }

    fun getSchemaVersion(): Int = prefs.getInt(KEY_SCHEMA_VERSION, 1)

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
        val stored = prefs.getString(KEY_VOICE, RamjiAppConfig.DEFAULT_VOICE)
        return if (stored in RamjiAppConfig.AVAILABLE_VOICES) {
            stored!!
        } else {
            RamjiAppConfig.DEFAULT_VOICE
        }
    }

    fun saveSelectedVoice(voice: String) {
        val clean = if (voice in RamjiAppConfig.AVAILABLE_VOICES) voice else RamjiAppConfig.DEFAULT_VOICE
        prefs.edit().putString(KEY_VOICE, clean).apply()
    }

    fun getSelectedModel(): String {
        val stored = prefs.getString(KEY_MODEL, RamjiAppConfig.DEFAULT_GEMINI_MODEL)
        return if (stored in RamjiAppConfig.SUPPORTED_GEMINI_MODELS) {
            stored!!
        } else {
            RamjiAppConfig.DEFAULT_GEMINI_MODEL
        }
    }

    fun saveSelectedModel(model: String) {
        val clean = if (model in RamjiAppConfig.SUPPORTED_GEMINI_MODELS) {
            model
        } else {
            RamjiAppConfig.DEFAULT_GEMINI_MODEL
        }
        prefs.edit().putString(KEY_MODEL, clean).apply()
    }

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "").orEmpty().trim()

    fun saveUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
    }

    fun getVoiceSpeed(): Float {
        return prefs.getFloat(KEY_VOICE_SPEED, RamjiAppConfig.DEFAULT_VOICE_SPEED)
            .coerceIn(RamjiAppConfig.MIN_VOICE_SPEED, RamjiAppConfig.MAX_VOICE_SPEED)
    }

    fun saveVoiceSpeed(speed: Float) {
        val clamped = speed.coerceIn(RamjiAppConfig.MIN_VOICE_SPEED, RamjiAppConfig.MAX_VOICE_SPEED)
        prefs.edit().putFloat(KEY_VOICE_SPEED, clamped).apply()
    }

    fun isDevotionalMusicEnabled(): Boolean = prefs.getBoolean(KEY_MUSIC_ENABLED, true)

    fun saveDevotionalMusicEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MUSIC_ENABLED, enabled).apply()
    }

    fun getDailyLimitMinutes(): Int = prefs.getInt(KEY_DAILY_LIMIT_MIN, 0).coerceAtLeast(0)

    fun saveDailyLimitMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_DAILY_LIMIT_MIN, minutes.coerceAtLeast(0)).apply()
    }

    fun getUsedSecondsToday(todayKey: String = currentDayKey()): Int {
        val storedDay = prefs.getString(KEY_USAGE_DAY, "")
        return if (storedDay == todayKey) {
            prefs.getInt(KEY_USED_SECONDS_TODAY, 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    fun recordForegroundSeconds(deltaSeconds: Int, todayKey: String = currentDayKey()): Int {
        if (deltaSeconds <= 0) return getUsedSecondsToday(todayKey)
        val current = getUsedSecondsToday(todayKey)
        val updated = current + deltaSeconds
        prefs.edit()
            .putString(KEY_USAGE_DAY, todayKey)
            .putInt(KEY_USED_SECONDS_TODAY, updated)
            .apply()
        return updated
    }

    fun isDailyLimitReached(todayKey: String = currentDayKey()): Boolean {
        val limitMin = getDailyLimitMinutes()
        if (limitMin <= 0) return false
        return getUsedSecondsToday(todayKey) >= limitMin * 60
    }

    fun getCustomQuestions(): List<String> {
        val raw = prefs.getString(KEY_QUESTIONS_JSON, null)
        return parseQuestionsJson(raw).ifEmpty {
            RamjiQuestionEngine.questions.map { it.hindiText }
        }
    }

    fun saveCustomQuestions(questions: List<String>) {
        val cleaned = questions.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit().putString(KEY_QUESTIONS_JSON, serializeQuestionsJson(cleaned)).apply()
    }

    fun pickRandomConfiguredQuestion(
        excludeText: String? = null,
        random: Random = Random.Default,
    ): String {
        val all = getCustomQuestions()
        if (all.isEmpty()) return RamjiQuestionEngine.pickRandom().hindiText
        val filtered = if (!excludeText.isNullOrBlank() && all.size > 1) {
            all.filterNot { it == excludeText }
        } else {
            all
        }
        return filtered[random.nextInt(filtered.size)]
    }

    fun getGateLockoutRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        val until = prefs.getLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
        if (until <= nowMs) return 0
        return ((until - nowMs + 999L) / 1000L).toInt()
    }

    fun recordGateFailedAttempt(nowMs: Long = System.currentTimeMillis()): Int {
        val nextFailures = prefs.getInt(KEY_GATE_WRONG_COUNT, 0) + 1
        return if (nextFailures >= RamjiAppConfig.MAX_MATH_GATE_ATTEMPTS) {
            val until = nowMs + RamjiAppConfig.MATH_GATE_LOCKOUT_SECONDS * 1000L
            prefs.edit()
                .putInt(KEY_GATE_WRONG_COUNT, 0)
                .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, until)
                .apply()
            RamjiAppConfig.MATH_GATE_LOCKOUT_SECONDS
        } else {
            prefs.edit().putInt(KEY_GATE_WRONG_COUNT, nextFailures).apply()
            0
        }
    }

    fun clearGateFailures() {
        prefs.edit()
            .putInt(KEY_GATE_WRONG_COUNT, 0)
            .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun getSnapshot(): RamjiSettingsSnapshot = RamjiSettingsSnapshot(
        userName = getUserName(),
        voiceSpeed = getVoiceSpeed(),
        devotionalMusicEnabled = isDevotionalMusicEnabled(),
        dailyLimitMinutes = getDailyLimitMinutes(),
        selectedVoice = getSelectedVoice(),
        selectedModel = getSelectedModel(),
        customQuestions = getCustomQuestions(),
    )

    companion object {
        private const val PREFS_NAME = "bal_ram_parent_prefs"
        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_VOICE = "gemini_voice"
        private const val KEY_MODEL = "gemini_model"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_VOICE_SPEED = "voice_speed"
        private const val KEY_MUSIC_ENABLED = "devotional_music_enabled"
        private const val KEY_DAILY_LIMIT_MIN = "daily_limit_minutes"
        private const val KEY_USAGE_DAY = "daily_usage_day"
        private const val KEY_USED_SECONDS_TODAY = "daily_used_seconds"
        private const val KEY_QUESTIONS_JSON = "custom_questions_json"
        private const val KEY_GATE_WRONG_COUNT = "gate_wrong_attempts"
        private const val KEY_GATE_LOCKOUT_UNTIL_MS = "gate_lockout_until_ms"

        fun currentDayKey(): String = LocalDate.now().toString()

        fun generateMultiplicationChallenge(random: Random = Random.Default): MathGateChallenge {
            val a = random.nextInt(2, 11) // 2..10 (strictly tables <= 10)
            val b = random.nextInt(2, 6)  // 2..5 (simple mental math for parents)
            return MathGateChallenge(a = a, b = b)
        }

        fun verifyMultiplicationChallenge(a: Int, b: Int, userAnswer: String): Boolean {
            val parsed = userAnswer.trim().toIntOrNull() ?: return false
            return parsed == a * b
        }

        /** Legacy addition validator preserved for backwards compatibility with v1 tests. */
        fun verifyParentChallenge(a: Int, b: Int, userAnswer: String): Boolean {
            val parsed = userAnswer.trim().toIntOrNull() ?: return false
            return parsed == a + b
        }

        internal fun parseQuestionsJson(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.getOrDefault(emptyList())
        }

        internal fun serializeQuestionsJson(questions: List<String>): String {
            return JSONArray().apply {
                questions.forEach { put(it) }
            }.toString()
        }

        /**
         * Preserves v1 API key and voice while upgrading persisted data schema cleanly to v2.
         */
        internal fun migrateIfNeeded(prefs: SharedPreferences) {
            val currentVersion = prefs.getInt(KEY_SCHEMA_VERSION, 1)
            if (currentVersion >= RamjiAppConfig.SETTINGS_SCHEMA_VERSION) {
                return
            }
            val editor = prefs.edit()
            if (!prefs.contains(KEY_QUESTIONS_JSON)) {
                val defaults = RamjiQuestionEngine.questions.map { it.hindiText }
                editor.putString(KEY_QUESTIONS_JSON, serializeQuestionsJson(defaults))
            }
            if (!prefs.contains(KEY_VOICE_SPEED)) {
                editor.putFloat(KEY_VOICE_SPEED, RamjiAppConfig.DEFAULT_VOICE_SPEED)
            }
            if (!prefs.contains(KEY_MUSIC_ENABLED)) {
                editor.putBoolean(KEY_MUSIC_ENABLED, true)
            }
            if (!prefs.contains(KEY_MODEL)) {
                editor.putString(KEY_MODEL, RamjiAppConfig.DEFAULT_GEMINI_MODEL)
            }
            editor.putInt(KEY_SCHEMA_VERSION, RamjiAppConfig.SETTINGS_SCHEMA_VERSION)
            editor.apply()
        }
    }
}
