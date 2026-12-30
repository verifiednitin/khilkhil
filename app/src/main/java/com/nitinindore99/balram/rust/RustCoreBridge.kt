package com.nitinindore99.balram.rust

import android.util.Log
import com.nitinindore99.balram.audio.OfflineVoiceCommand

private const val TAG = "RustCoreBridge"

data class BrainTurnOutcome(
    val moodCode: Int,
    val awardedStar: Boolean,
    val triggerDance: Boolean,
    val triggerStory: Boolean,
    val totalStars: Int,
    val extractedName: String,
    val replyHindi: String,
)

/**
 * JNI bridge into native Rust core (`libramji_core.so`).
 * Powers Audio DSP, Devotional Bhajan Synthesis, Echo Guard, Hindi NLU,
 * Companion Brain + Quizzes/Riddles/Stars, Parent Math Gate, Guardrails, and 3D Stage Solver.
 */
object RustCoreBridge {

    val isNativeLoaded: Boolean

    init {
        isNativeLoaded = try {
            System.loadLibrary("ramji_core")
            true
        } catch (t: UnsatisfiedLinkError) {
            Log.w(TAG, "ramji_core native library unavailable, using fallback behavior", t)
            false
        }
    }

    @JvmStatic
    external fun nativeEngineVersion(): String

    @JvmStatic
    external fun nativeComputePcm16Rms(pcmBytes: ByteArray): Float

    @JvmStatic
    external fun nativeEnhancePlaybackPcm24k(pcmBytes: ByteArray, boost: Float): ByteArray

    @JvmStatic
    external fun nativeConditionMicPcm16(pcmBytes: ByteArray, noiseGate: Float): ByteArray

    @JvmStatic
    external fun nativeSynthesizeBhajan(
        sampleRate: Int,
        durationMs: Int,
        bhajanId: Int,
        duckForVocals: Boolean,
    ): ShortArray

    @JvmStatic
    external fun nativeSynthesizeChime(sampleRate: Int, kind: Int): ShortArray

    @JvmStatic
    external fun nativeEchoRecordChunk(durationMs: Long, tailGuardMs: Long, nowMs: Long)

    @JvmStatic
    external fun nativeEchoMarkExternal(durationMs: Long, nowMs: Long)

    @JvmStatic
    external fun nativeEchoIsPlaying(nowMs: Long): Boolean

    @JvmStatic
    external fun nativeEchoIsBusy(nowMs: Long): Boolean

    @JvmStatic
    external fun nativeEchoReset()

    @JvmStatic
    external fun nativeClassifyIntent(spoken: String): Int

    @JvmStatic
    external fun nativeClassifyChoice(spoken: String): Int

    @JvmStatic
    external fun nativeIsDisallowedTopic(spoken: String): Boolean

    @JvmStatic
    external fun nativeSanitizePrompt(spoken: String): String

    @JvmStatic
    external fun nativePoliteRefusalHindi(): String

    @JvmStatic
    external fun nativeBrainSetChildName(name: String)

    @JvmStatic
    external fun nativeBrainGetWelcomeLine(hour24: Int): String

    @JvmStatic
    external fun nativeBrainProcessTurn(spoken: String): String

    @JvmStatic
    external fun nativeBrainStartQuiz(): String

    @JvmStatic
    external fun nativeBrainRecordStory()

    @JvmStatic
    external fun nativeBrainStatsJson(): String

    @JvmStatic
    external fun nativeGenerateMathChallenge(): IntArray

    @JvmStatic
    external fun nativeVerifyMathChallenge(a: Int, b: Int, answer: String): Boolean

    @JvmStatic
    external fun nativeComputeLockoutStep(wrongCount: Int, nowMs: Long): IntArray

    @JvmStatic
    external fun nativeStageCreate(): Long

    @JvmStatic
    external fun nativeStageDestroy(handle: Long)

    @JvmStatic
    external fun nativeStageSetMood(handle: Long, moodCode: Int)

    @JvmStatic
    external fun nativeStageSetDancing(handle: Long, dancing: Boolean)

    @JvmStatic
    external fun nativeStageTriggerWave(handle: Long)

    @JvmStatic
    external fun nativeStageStep(
        handle: Long,
        dtSec: Float,
        rawEnergy: Float,
        clipDurationSec: Float,
    ): FloatArray

    fun intentFromCode(code: Int): OfflineVoiceCommand = when (code) {
        0 -> OfflineVoiceCommand.PLAY_RANDOM_STORY
        1 -> OfflineVoiceCommand.DANCE
        2 -> OfflineVoiceCommand.LAUGH
        3 -> OfflineVoiceCommand.BLESSING
        4 -> OfflineVoiceCommand.ENCOURAGE_FOOD
        5 -> OfflineVoiceCommand.ASK_QUESTION
        6 -> OfflineVoiceCommand.ENABLE_CAMERA
        7 -> OfflineVoiceCommand.OPEN_STORIES
        8 -> OfflineVoiceCommand.OPEN_SETTINGS
        9 -> OfflineVoiceCommand.OPEN_ABOUT
        10 -> OfflineVoiceCommand.CLOSE_PANEL
        11 -> OfflineVoiceCommand.START_QUIZ_OR_RIDDLE
        12 -> OfflineVoiceCommand.SHOW_REWARD_STARS
        13 -> OfflineVoiceCommand.GOOD_HABIT_CHECK
        14 -> OfflineVoiceCommand.NEXT_PAGE
        else -> OfflineVoiceCommand.UNKNOWN_CHAT
    }

    fun parseBrainPacket(raw: String): BrainTurnOutcome {
        val parts = raw.split('|', limit = 7)
        if (parts.size < 7) {
            return BrainTurnOutcome(
                moodCode = 2,
                awardedStar = false,
                triggerDance = false,
                triggerStory = false,
                totalStars = 0,
                extractedName = "",
                replyHindi = raw,
            )
        }
        return BrainTurnOutcome(
            moodCode = parts[0].toIntOrNull() ?: 2,
            awardedStar = parts[1] == "1",
            triggerDance = parts[2] == "1",
            triggerStory = parts[3] == "1",
            totalStars = parts[4].toIntOrNull() ?: 0,
            extractedName = parts[5],
            replyHindi = parts[6],
        )
    }
}
