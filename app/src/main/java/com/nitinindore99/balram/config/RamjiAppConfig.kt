package com.nitinindore99.balram.config

/**
 * Central application configuration for Ramji v2.0.
 * Keeps selectable Gemini Live model names, censorship thresholds, math gate constants,
 * and character asset discovery paths in one place.
 */
object RamjiAppConfig {
    const val DEFAULT_GEMINI_MODEL = "gemini-live-1"
    val SUPPORTED_GEMINI_MODELS = listOf("gemini-live-1", "gemini-4-live")

    const val DEFAULT_VOICE = "Fola"
    val AVAILABLE_VOICES = listOf("Fola", "Puck", "Achird", "Sulafat", "Leda", "Kore")

    const val CHARACTER_ASSETS_DIR = "character"
    const val MOBILE_CHARACTER_ASSET = "character/ramji_mobile.glb"
    const val FALLBACK_CHARACTER_ASSET = "Character/baby_ram.glb"
    const val ENVIRONMENT_STAGE_ASSET = "Environment/ayodhya_stage.glb"

    const val DEVOTIONAL_DANCE_MIN_DURATION_MS = 16_000L

    const val SETTINGS_SCHEMA_VERSION = 3
    const val MAX_MATH_GATE_ATTEMPTS = 3
    const val MATH_GATE_LOCKOUT_SECONDS = 30

    const val DEFAULT_VOICE_SPEED = 1.04f
    const val MIN_VOICE_SPEED = 0.75f
    const val MAX_VOICE_SPEED = 1.35f

    val DAILY_LIMIT_MINUTES_OPTIONS = listOf(0, 15, 30, 45, 60)

    const val WELCOME_INTRO_LINE = "हेलो दोस्तों, मैं हु रामलला, आपका प्यारा दोस्त"
    const val WELCOME_INITIAL_DELAY_MS = 2_000L
    const val WELCOME_FOLLOWUP_WAIT_MS = 7_000L
    const val ANSWER_WAIT_MIN_MS = 10_000L
    const val QUIET_IDLE_WAVE_INTERVAL_MS = 14_500L
    const val QUIET_QUESTION_INTERVAL_MS = 60_000L
}
