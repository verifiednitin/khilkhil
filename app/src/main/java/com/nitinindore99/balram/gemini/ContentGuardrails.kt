package com.nitinindore99.balram.gemini

import com.nitinindore99.balram.rust.RustCoreBridge

/**
 * Child-safe devotional guardrails backed natively by Rust (`ramji_core::guardrails`).
 */
object ContentGuardrails {

    val POLITE_HINDI_REFUSAL: String
        get() = if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativePoliteRefusalHindi()
        } else {
            "माफ़ कीजिए, मैं केवल मर्यादित, रामायण-सम्मत, विनम्र और सकारात्मक बातें ही करता हूँ। आइए कोई प्यारी कथा, पहेली या अच्छा प्रश्न पूछें!"
        }

    fun isDisallowedTopic(input: String?): Boolean {
        val clean = input.orEmpty()
        if (clean.isBlank()) return false
        return if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeIsDisallowedTopic(clean)
        } else {
            false
        }
    }

    fun sanitizeSpokenPrompt(input: String): String {
        return if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeSanitizePrompt(input)
        } else {
            input.trim()
        }
    }
}
