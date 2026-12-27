package com.nitinindore99.balram.renderer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.tan

/**
 * Six distinct interactive body regions on 3D Bal Ram.
 * All reactions remain strictly serene, joyful, and respectful.
 */
enum class BodyZone {
    BELLY,
    CROWN,
    HANDS,
    CHEEKS,
    HEAD,
    FEET,
}

enum class FacialExpressionPreset {
    NEUTRAL,
    BLINK,
    SMILE_WARM,
    GIGGLE,
    SHY_SMILE,
    HAPPY_CLAP,
    REVERENT_BLESSING,
}

data class BodyReactionSpec(
    val zone: BodyZone,
    val preferredClips: List<String>,
    val expression: FacialExpressionPreset,
    val hindiSpeech: String,
    val geminiPromptHint: String,
    val mood: LordRamRenderer.Mood,
    val playChime: Boolean,
)

data class BodyTapEvent(
    val zone: BodyZone,
    val reaction: BodyReactionSpec,
)

object CharacterHitZones {

    private const val CAMERA_TARGET_Y = 1.20f
    private const val BASE_CAMERA_DISTANCE = 6.2f
    private const val PORTRAIT_FIT_FACTOR = 3.8f
    private const val HALF_VERTICAL_FOV_RAD = 15.0 * PI / 180.0

    private val reactionsByZone: Map<BodyZone, List<BodyReactionSpec>> = mapOf(
        BodyZone.BELLY to listOf(
            BodyReactionSpec(
                zone = BodyZone.BELLY,
                preferredClips = listOf("BellyTickle", "Jump", "Dance"),
                expression = FacialExpressionPreset.GIGGLE,
                hindiSpeech = "हाहाहा! अरे वाह, पेट में तो गुदगुदी हो रही है!",
                geminiPromptHint = "उपयोगकर्ता ने प्यार से पेट पर गुदगुदी की! खिलखिलाकर हँसते हुए सरल प्यारी हिंदी में कोई आनंदभरी बात बोलो।",
                mood = LordRamRenderer.Mood.LAUGHING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.BELLY,
                preferredClips = listOf("BellyLaugh", "Dance", "Wave"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "हीही! अरे वाह, खूब हँसी आ गई — माखन-मिश्री याद आ गई!",
                geminiPromptHint = "प्यारी सी गुदगुदी पर मीठी हँसी के साथ आज माखन-मिठाई की सरल हिंदी बात कहो।",
                mood = LordRamRenderer.Mood.LAUGHING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.BELLY,
                preferredClips = listOf("BellyGiggle", "Wave", "Spin"),
                expression = FacialExpressionPreset.GIGGLE,
                hindiSpeech = "अरे अरे! अब बस कीजिए, मैं तो हँस-हँस कर नाचने लगा!",
                geminiPromptHint = "हँसते हुए मज़ाकिया अंदाज़ में सरल हिंदी में कहो कि आपको बहुत खुशी हो रही है।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
        ),
        BodyZone.CROWN to listOf(
            BodyReactionSpec(
                zone = BodyZone.CROWN,
                preferredClips = listOf("CrownAdjust", "HeadTap", "Wave"),
                expression = FacialExpressionPreset.SHY_SMILE,
                hindiSpeech = "अरे अरे, मेरा मुकुट सँभाल कर रखने दो ना — तिरछा हो जाएगा!",
                geminiPromptHint = "उपयोगकर्ता ने आपके सुनहरे मुकुट को छुआ! शर्माते और मुस्कुराते हुए सरल हिंदी में मुकुट सँभालने की बात बोलो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.CROWN,
                preferredClips = listOf("CrownSmile", "Wave", "HeadTap"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "आपको मेरा मोरपंख वाला मुकुट बहुत पसंद आया ना?",
                geminiPromptHint = "मुकुट को प्यार से छूने पर मुस्कुराते हुए सरल हिंदी में धन्यवाद कहो।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.CROWN,
                preferredClips = listOf("CrownShy", "Namaste", "HeadTap"),
                expression = FacialExpressionPreset.REVERENT_BLESSING,
                hindiSpeech = "माँ कौशल्या ने बड़े प्यार से यह मुकुट पहनाया है — हमेशा मुस्कुराते रहो!",
                geminiPromptHint = "माता कौशल्या के दिए मुकुट की सरल प्यारी बात बताकर मंगल आशीष दो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = false,
            ),
        ),
        BodyZone.HANDS to listOf(
            BodyReactionSpec(
                zone = BodyZone.HANDS,
                preferredClips = listOf("HandClap", "Wave", "Spin"),
                expression = FacialExpressionPreset.HAPPY_CLAP,
                hindiSpeech = "ताली बजाओ! शाबाश, बहुत बढ़िया दोस्त!",
                geminiPromptHint = "उपयोगकर्ता ने आपका हाथ पकड़ा! खुश होकर ताली देते हुए सरल हिंदी में उत्साहित बात बोलो।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.HANDS,
                preferredClips = listOf("HandWave", "Spin", "Wave"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "नमस्ते मित्र! चलो साथ मिलकर हाथ हिलाते हैं!",
                geminiPromptHint = "प्यार से हाथ हिलाकर सरल हिंदी में पूछो कि आज क्या नया किया।",
                mood = LordRamRenderer.Mood.IDLE,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.HANDS,
                preferredClips = listOf("HandBless", "Namaste", "Dance"),
                expression = FacialExpressionPreset.REVERENT_BLESSING,
                hindiSpeech = "अच्छे काम करने वाले हाथ हमेशा शुभ होते हैं — सदा खुश रहो!",
                geminiPromptHint = "अच्छे कर्मों और दोस्ती की एक छोटी सरल हिंदी बात कहो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = false,
            ),
        ),
        BodyZone.CHEEKS to listOf(
            BodyReactionSpec(
                zone = BodyZone.CHEEKS,
                preferredClips = listOf("CheekBlush", "HeadTap", "Wave"),
                expression = FacialExpressionPreset.SHY_SMILE,
                hindiSpeech = "अरे… गाल पर छूने से मुझे थोड़ी शर्म आ गई!",
                geminiPromptHint = "उपयोगकर्ता ने प्यार से आपके गाल को छुआ! शर्माकर मुस्कुराते हुए सरल प्यारी हिंदी में जवाब दो।",
                mood = LordRamRenderer.Mood.LAUGHING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.CHEEKS,
                preferredClips = listOf("CheekSmile", "Wave", "Jump"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "आप बहुत स्नेही हो — आपकी मुस्कान देखकर मन खिल उठा!",
                geminiPromptHint = "मीठी मुस्कान के साथ सरल हिंदी में स्नेह भरा जवाब दो।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.CHEEKS,
                preferredClips = listOf("CheekTilt", "HeadTap", "Namaste"),
                expression = FacialExpressionPreset.GIGGLE,
                hindiSpeech = "हीही! अरे वाह, कितने प्यारे मित्र हो आप!",
                geminiPromptHint = "खिलखिलाकर सरल हिंदी में कोई छोटी अच्छी बात कहो।",
                mood = LordRamRenderer.Mood.LAUGHING,
                playChime = true,
            ),
        ),
        BodyZone.HEAD to listOf(
            BodyReactionSpec(
                zone = BodyZone.HEAD,
                preferredClips = listOf("HeadBless", "Namaste", "Wave"),
                expression = FacialExpressionPreset.REVERENT_BLESSING,
                hindiSpeech = "सदा सुखी रहो, शांत रहो और सबका सम्मान करो — मेरा आशीर्वाद साथ है!",
                geminiPromptHint = "उपयोगकर्ता ने सिर पर हाथ रखा! अत्यंत शांत, करुणामय और आशीर्वाद मुद्रा में सरल हिंदी में मंगल आशीष दो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = false,
            ),
            BodyReactionSpec(
                zone = BodyZone.HEAD,
                preferredClips = listOf("HeadTap", "Wave", "Namaste"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "विवेक और धैर्य से हर काम सुंदर हो जाता है!",
                geminiPromptHint = "धैर्य और विनम्रता पर एक छोटी मर्यादित हिंदी बात बोलो।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.HEAD,
                preferredClips = listOf("Namaste", "HeadBless", "Wave"),
                expression = FacialExpressionPreset.REVERENT_BLESSING,
                hindiSpeech = "ईश्वर आपके जीवन में आनंद और प्रकाश भर दें!",
                geminiPromptHint = "सरल, आदरपूर्ण हिंदी में शुभ आशीर्वाद दीजिए।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = false,
            ),
        ),
        BodyZone.FEET to listOf(
            BodyReactionSpec(
                zone = BodyZone.FEET,
                preferredClips = listOf("FeetNamaste", "Namaste", "Wave"),
                expression = FacialExpressionPreset.REVERENT_BLESSING,
                hindiSpeech = "विनम्र प्रणाम! जो दूसरों का आदर करते हैं, वे सदैव आगे बढ़ते हैं।",
                geminiPromptHint = "उपयोगकर्ता ने आपके चरण स्पर्श किए! विनम्र नमस्कार मुद्रा में आदरपूर्वक सरल हिंदी में आशीर्वाद और आभार प्रकट करो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = false,
            ),
            BodyReactionSpec(
                zone = BodyZone.FEET,
                preferredClips = listOf("Namaste", "Wave", "FeetNamaste"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "मित्रों के बीच तो प्रेम और बराबरी का रिश्ता होता है — आइए गले लगें और मुस्कुराएँ!",
                geminiPromptHint = "विनम्रता और स्नेह के साथ कहो कि सबमें समान प्रेम है, सरल हिंदी में बोलो।",
                mood = LordRamRenderer.Mood.BLESSING,
                playChime = true,
            ),
            BodyReactionSpec(
                zone = BodyZone.FEET,
                preferredClips = listOf("Jump", "Namaste", "Wave"),
                expression = FacialExpressionPreset.SMILE_WARM,
                hindiSpeech = "शुभ प्रभात और शुभ मंगल! आपका आज का दिन बहुत सुंदर बीते!",
                geminiPromptHint = "सरल और मर्यादित हिंदी में शुभ दिन की मंगल कामना कीजिए।",
                mood = LordRamRenderer.Mood.SPEAKING,
                playChime = true,
            ),
        ),
    )

    fun resolveBodyZone(
        normX: Float,
        normY: Float,
        aspect: Float,
    ): BodyZone {
        val safeAspect = aspect.coerceAtLeast(0.3f)
        val safeX = normX.coerceIn(0f, 1f)
        val safeY = normY.coerceIn(0f, 1f)

        val camZ = max(BASE_CAMERA_DISTANCE, PORTRAIT_FIT_FACTOR / safeAspect)
        val halfH = camZ * tan(HALF_VERTICAL_FOV_RAD).toFloat()
        val worldY = CAMERA_TARGET_Y + (0.5f - safeY) * 2f * halfH
        val worldX = (safeX - 0.5f) * 2f * halfH * safeAspect

        return when {
            worldY > 1.78f -> BodyZone.CROWN
            worldY > 1.46f -> {
                if (abs(worldX) >= 0.14f) BodyZone.CHEEKS else BodyZone.HEAD
            }
            worldY > 0.80f -> {
                if (abs(worldX) >= 0.24f) BodyZone.HANDS else BodyZone.BELLY
            }
            else -> BodyZone.FEET
        }
    }

    fun pickRotatingReaction(
        zone: BodyZone,
        stepIndex: Int,
    ): BodyReactionSpec {
        val options = reactionsByZone[zone] ?: reactionsByZone.getValue(BodyZone.BELLY)
        return options[(stepIndex.coerceAtLeast(0)) % options.size]
    }

    fun toLegacyTouchZone(zone: BodyZone): LordRamRenderer.TouchZone = when (zone) {
        BodyZone.CROWN -> LordRamRenderer.TouchZone.CROWN
        BodyZone.HEAD, BodyZone.CHEEKS -> LordRamRenderer.TouchZone.FACE
        BodyZone.HANDS -> LordRamRenderer.TouchZone.BOW_HAND
        BodyZone.BELLY, BodyZone.FEET -> LordRamRenderer.TouchZone.HEART
    }

    fun resolveBestClip(
        preferred: List<String>,
        availableClips: Set<String>,
    ): String {
        for (candidate in preferred) {
            if (candidate in availableClips) return candidate
        }
        return BabyRamStageController.CLIP_IDLE
    }
}
