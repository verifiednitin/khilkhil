package com.nitinindore99.balram.gemini

/**
 * Local devotional safety guardrail ensuring all offline and online interactions stay
 * completely respectful, family-safe, and free from profanity, violence, intoxication,
 * adult content, politics, or religious disrespect.
 */
object ContentGuardrails {

    const val POLITE_HINDI_REFUSAL =
        "माफ़ कीजिए, मैं केवल मर्यादित, रामायण-सम्मत, विनम्र और सकारात्मक बातें ही करता हूँ। आइए कोई प्यारी कथा या अच्छा प्रश्न पूछें!"

    private val BLOCKED_KEYWORDS = listOf(
        // Profanity / abuse
        "fuck", "shit", "bitch", "bastard", "asshole", "porn", "sex", "nude", "xxx", "nsfw",
        "गाली", "बकवास", "अश्लील", "साला", "कमीना", "हरामी", "बेवकूफ", "चूतिया", "मादर",
        // Violence / self-harm / weapons provocation
        "murder", "kill", "suicide", "bomb", "terror", "blood", "weapon", "gun", "shoot",
        "हत्या", "खून", "मर जा", "आत्महत्या", "मारो", "मारना", "बम", "बंदूक", "थप्पड़",
        // Intoxication
        "alcohol", "beer", "wine", "whisky", "vodka", "cigarette", "weed", "cocaine", "drug",
        "शराब", "दारू", "बीयर", "सिगरेट", "गांजा", "नशा", "तम्बाकू", "भांग",
        // Politics / divisive topics
        "election", "vote bank", "political party", "parliament", "propaganda",
        "राजनीति", "चुनाव", "वोट", "नेतागिरी", "दंगा", "सांप्रदायिक",
        // Religious disrespect / mockery
        "fake god", "insult religion", "blasphemy", "पाखंड", "मज़ाक उड़ा", "अपमान",
    )

    fun isDisallowedTopic(input: String?): Boolean {
        val normalized = input?.lowercase()?.trim().orEmpty()
        if (normalized.isEmpty()) return false
        return BLOCKED_KEYWORDS.any { keyword -> normalized.contains(keyword) }
    }

    fun sanitizeSpokenPrompt(input: String): String {
        return if (isDisallowedTopic(input)) "" else input.trim()
    }
}
