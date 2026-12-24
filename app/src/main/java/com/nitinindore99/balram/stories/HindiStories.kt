package com.nitinindore99.balram.stories

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class StoryScene {
    AYODHYA_PALACE,
    GURUKUL,
    MITHILA_BOW,
    FOREST_SQUIRREL,
    SHABARI_BERRIES,
    GOLDEN_BRIDGE,
}

data class StoryPage(
    val hindiText: String,
    val scene: StoryScene,
    val bgTopColor: Long,
    val bgBottomColor: Long,
    val accentColor: Long,
)

data class HindiStory(
    val id: String,
    val titleHindi: String,
    val subtitleHindi: String,
    val badgeHindi: String,
    val ageTag: String,
    val moralHindi: String,
    val pages: List<StoryPage>,
)

/**
 * Curated collection of inbuilt Hindi bedtime & value stories narrated by Bal Ram.
 * All stories live 100% offline so kids can listen anytime even without internet or an API key.
 */
object HindiStories {

    val all: List<HindiStory> = listOf(
        HindiStory(
            id = "chanda_mama",
            titleHindi = "चंदा मामा और बाल राम",
            subtitleHindi = "माँ कौशल्या का प्यारा उपाय",
            badgeHindi = "माखन-मिश्री कथा",
            ageTag = "3-7 वर्ष",
            moralHindi = "बुद्धिमानी और प्यार से हर बड़ी मुश्किल भी मुस्कान में बदल जाती है।",
            pages = listOf(
                StoryPage(
                    hindiText = "बहुत समय पहले की बात है, सुंदर अयोध्या के महल में नन्हे बाल राम अपनी माँ कौशल्या की गोद में खेल रहे थे। शाम होते ही आकाश में गोल-मटोल चंदा मामा चमकने लगे।",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF1E2B58L,
                    bgBottomColor = 0xFF3E4E88L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "बाल राम ने आसमान की ओर छोटी उँगली उठाई और मुस्कुराकर बोले — 'माँ! मुझे वह चमकता हुआ सफेद खिलौना चाहिए। मैं चंदा मामा के साथ खेलूँगा!'",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF283566L,
                    bgBottomColor = 0xFF534E92L,
                    accentColor = 0xFFFFE082L,
                ),
                StoryPage(
                    hindiText = "माँ कौशल्या हँस पड़ीं। उन्होंने झट से एक सोने की थाली में साफ-सुथरा जल भरा और आँगन में चाँदनी के नीचे रख दिया। थाली के पानी में पूरा चंदा मामा झिलमिलाने लगा!",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF243B6BL,
                    bgBottomColor = 0xFF4A6FA5L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "पानी में चमकते चंदा को देखकर बाल राम खिलखिलाकर ताली बजाने लगे। माँ ने प्यार से उन्हें गले लगाया और सभी भाइयों ने साथ में मीठी खीर खाई।",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF3B2E68L,
                    bgBottomColor = 0xFF8E5E84L,
                    accentColor = 0xFFFFB300L,
                ),
            ),
        ),
        HindiStory(
            id = "nanhi_gilahari",
            titleHindi = "नन्ही गिलहरी की सेवा",
            subtitleHindi = "छोटे कदमों से बड़ा काम",
            badgeHindi = "प्यार और सेवा",
            ageTag = "4-9 वर्ष",
            moralHindi = "कोई भी काम या मदद छोटी नहीं होती — सच्चा मन ही सबसे बड़ा होता है।",
            pages = listOf(
                StoryPage(
                    hindiText = "समुद्र के किनारे बड़े-बड़े वानर और भालू मिलकर पत्थर उठा रहे थे ताकि लंका जाने के लिए सुंदर पुल बन सके। चारों ओर उत्साह से काम चल रहा था।",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF1565C0L,
                    bgBottomColor = 0xFF4FC3F7L,
                    accentColor = 0xFFFFC107L,
                ),
                StoryPage(
                    hindiText = "तभी एक नन्ही सी गिलहरी भी वहां आई। वह रेत में लोटती, अपने छोटे बालों में रेत भरती और पुल के पत्थरों के बीच खाली जगहों पर झाड़ आती ताकि पथरीली दरारें भर जाएं।",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFF2E7D32L,
                    bgBottomColor = 0xFF81C784L,
                    accentColor = 0xFFFFB74DL,
                ),
                StoryPage(
                    hindiText = "बड़े वानरों ने मुस्कुराते हुए कहा — 'अरे नन्ही दोस्त, कहीं चोट न लग जाए, तुम किनारे बैठो।' यह सुनकर गिलहरी थोड़ा उदास हो गई, लेकिन श्री राम ने सब कुछ देख लिया।",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFF00796BL,
                    bgBottomColor = 0xFF4DB6ACL,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "श्री राम ने नन्ही गिलहरी को प्यार से हथेली पर उठाया और अपनी तीन उँगलियों से उसकी पीठ सहलाई। कहते हैं, उसी प्यार की निशानी आज भी हर गिलहरी की पीठ पर तीन धारियों के रूप में चमकती है!",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFFE65100L,
                    bgBottomColor = 0xFFFFB74DL,
                    accentColor = 0xFFFFF176L,
                ),
            ),
        ),
        HindiStory(
            id = "guru_vashistha",
            titleHindi = "गुरुकुल का मीठा नियम",
            subtitleHindi = "सत्य, विनय और मित्रता",
            badgeHindi = "गुरुकुल सीख",
            ageTag = "5-10 वर्ष",
            moralHindi = "रोज़ सुबह बड़ों को प्रणाम करने और मिलकर पढ़ने से मन हमेशा खुश रहता है।",
            pages = listOf(
                StoryPage(
                    hindiText = "सुबह-सुबह सूरज की सुनहरी किरणें गुरु वशिष्ठ के हरे-भरे आश्रम में चमक रही थीं। कोयल कूक रही थी और नन्हे राम अपने भाइयों लक्ष्मण, भरत और शत्रुघ्न के साथ तैयार हो रहे थे।",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFFEF6C00L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "आश्रम में सभी बच्चे एक साथ बैठते थे — कोई राजकुमार छोटा या बड़ा नहीं था। बाल राम हमेशा सबसे पहले अपने मित्रों की मदद करते और सबके साथ फल बाँटकर खाते।",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFF33691EL,
                    bgBottomColor = 0xFF9CCC65L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "एक दिन गुरुजी ने पूछा — 'बच्चों, सबसे अनमोल धन क्या है?' किसी ने सोना कहा, किसी ने हीरे। बाल राम ने मधुर स्वर में कहा — 'गुरुदेव, मीठी वाणी और सच्ची मित्रता ही सबसे बड़ा धन है!'",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFF6A1B9AL,
                    bgBottomColor = 0xFFBA68C8L,
                    accentColor = 0xFFFFE082L,
                ),
                StoryPage(
                    hindiText = "गुरु वशिष्ठ बहुत प्रसन्न हुए और बोले — 'जो बच्चा सबको साथ लेकर चलता है और सच बोलता है, वह सबका प्रिय बन जाता है।' सभी बच्चे खुशी से मुस्कुरा उठे।",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFFD84315L,
                    bgBottomColor = 0xFFFFAB91L,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "shabari_ke_ber",
            titleHindi = "शबरी माँ के मीठे बेर",
            subtitleHindi = "सच्चे भाव का स्वाद",
            badgeHindi = "भक्ति कथा",
            ageTag = "4-10 वर्ष",
            moralHindi = "उपहार बड़ा या महंगा नहीं, बल्कि प्रेम और आदर से दिया गया होना चाहिए।",
            pages = listOf(
                StoryPage(
                    hindiText = "हरे-भरे जंगल की एक सुंदर कुटिया में शबरी माँ रोज़ आँगन बुहारतीं और फूल बिछाती थीं। उन्हें पूरा विश्वास था कि एक दिन श्री राम और लक्ष्मण उनकी कुटिया में ज़रूर आएंगे।",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF2E7D32L,
                    bgBottomColor = 0xFFA5D6A7L,
                    accentColor = 0xFFFF8A65L,
                ),
                StoryPage(
                    hindiText = "शबरी माँ सुबह-सुबह जंगल से ताज़े बेर तोड़ लाईं। उन्होंने सोचा — 'कहीं कोई खट्टा बेर मेरे राम को न मिल जाए!' इसलिए वह हर बेर को थोड़ा चखतीं और मीठे बेर टोकरी में रख लेतीं।",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF880E4FL,
                    bgBottomColor = 0xFFF06292L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "जब श्री राम कुटिया में पधारे, तो शबरी माँ की आँखों में खुशी के आँसू आ गए। उन्होंने प्रेम से मीठे बेरों की टोकरी आगे बढ़ाई।",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFFBF360CL,
                    bgBottomColor = 0xFFFF8A65L,
                    accentColor = 0xFFFFF176L,
                ),
                StoryPage(
                    hindiText = "श्री राम ने बड़े चाव और मुस्कान के साथ वे मीठे बेर खाए और बोले — 'माँ, इतने प्यार से खिलाए गए ये बेर संसार के सबसे स्वादिष्ट फल हैं!'",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF4A148CL,
                    bgBottomColor = 0xFFAB47BCL,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "shiv_dhanush",
            titleHindi = "फुलवारी और धनुष का चमत्कार",
            subtitleHindi = "शांत मन की शक्ति",
            badgeHindi = "साहस और विनय",
            ageTag = "5-10 वर्ष",
            moralHindi = "असली ताकत शोर मचाने में नहीं, बल्कि शांत, विनम्र और निडर रहने में है।",
            pages = listOf(
                StoryPage(
                    hindiText = "मिथिला की महकती फुलवारी में चारों ओर रंग-बिरंगे फूल खिले थे। युवा राम और लक्ष्मण गुरु विश्वामित्र के लिए सुबह-सुबह ताज़े फूल चुन रहे थे।",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFAD1457L,
                    bgBottomColor = 0xFFF48FB1L,
                    accentColor = 0xFFFFEE58L,
                ),
                StoryPage(
                    hindiText = "राजा जनक के दरबार में एक बहुत विशाल और भारी शिव धनुष रखा था। बड़े-बड़े बलशाली योद्धा भी उस धनुष को तनिक सा हिला नहीं पाए।",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFF4527A0L,
                    bgBottomColor = 0xFF7E57C2L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "जब गुरुजी ने आज्ञा दी, तो श्री राम ने पहले उस धनुष को सिर झुकाकर आदर से प्रणाम किया। उनके मन में ज़रा भी घमंड नहीं था, बस शांति और मुस्कान थी।",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFE65100L,
                    bgBottomColor = 0xFFFFB74DL,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "श्री राम ने सहजता से धनुष को फूल की तरह उठा लिया! पूरा दरबार जय-जयकार और फूलों की वर्षा से गूँज उठा। सभी ने सीखा कि विनम्रता ही सबसे बड़ी शक्ति है।",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFC62828L,
                    bgBottomColor = 0xFFFF8A65L,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "vanar_sena",
            titleHindi = "पत्थरों पर लिखा 'राम' नाम",
            subtitleHindi = "टीमवर्क से बना सागर सेतु",
            badgeHindi = "टीमवर्क कथा",
            ageTag = "4-10 वर्ष",
            moralHindi = "जब सब दोस्त मिलकर एक लक्ष्य के लिए काम करते हैं, तो नामुमकिन भी मुमकिन हो जाता है।",
            pages = listOf(
                StoryPage(
                    hindiText = "नीले विशाल समुद्र के सामने पूरी वानर सेना खड़ी थी। सभी सोच रहे थे — 'इतना बड़ा सागर हम सब मिलकर कैसे पार करेंगे?'",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF0277BDL,
                    bgBottomColor = 0xFF4DD0E1L,
                    accentColor = 0xFFFFEB3BL,
                ),
                StoryPage(
                    hindiText = "तभी नल और नील आगे आए। उन्होंने पत्थर पर प्यार से 'राम' लिखा और जल में छोड़ा। चमत्कार! वह पत्थर डूबा नहीं, बल्कि नाव की तरह तैरने लगा!",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF00695CL,
                    bgBottomColor = 0xFF4DB6ACL,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "यह देख सभी वानर, भालू, पक्षी और गिलहरी एक टीम बन गए। कोई पत्थर लाता, कोई गाना गाता, और कोई पानी में सही जगह सजाता।",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFFF57C00L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "कुछ ही दिनों में चमचमाता हुआ रामसेतु बनकर तैयार हो गया! श्री राम ने सबकी पीठ थपथपाई और कहा — 'एकता और प्रेम में अद्भुत जादू होता है!'",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF283593L,
                    bgBottomColor = 0xFF7986CBL,
                    accentColor = 0xFFFFCA28L,
                ),
            ),
        ),
    )

    fun findById(id: String): HindiStory? = all.firstOrNull { it.id == id }
}

/**
 * Animated procedural storybook illustration rendered on Compose Canvas.
 * Requires zero external bitmap assets while giving every story page rich visual warmth.
 */
@Composable
fun StoryArtCanvas(
    scene: StoryScene,
    topColor: Long,
    bottomColor: Long,
    accentColor: Long,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "storyArt")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "storyPhase",
    )

    Canvas(modifier = modifier) {
        val top = Color(topColor)
        val bottom = Color(bottomColor)
        val accent = Color(accentColor)

        drawRect(
            brush = Brush.verticalGradient(listOf(top, bottom)),
            size = size,
        )

        // Floating golden stars / sparkles common to magical storybooks
        for (i in 0 until 7) {
            val fx = size.width * (0.12f + ((i * 0.14f) % 0.8f))
            val fy = size.height * (0.14f + ((i * 0.19f) % 0.32f))
            val twinkle = 0.55f + 0.45f * sin(phase * 2f * PI.toFloat() + i * 1.1f)
            drawCircle(
                color = accent.copy(alpha = 0.42f * twinkle),
                radius = (size.minDimension * 0.018f) * (0.8f + 0.4f * twinkle),
                center = Offset(fx, fy),
            )
        }

        when (scene) {
            StoryScene.AYODHYA_PALACE -> drawAyodhyaPalace(accent, phase)
            StoryScene.GURUKUL -> drawGurukulScene(accent, phase)
            StoryScene.MITHILA_BOW -> drawMithilaBowScene(accent, phase)
            StoryScene.FOREST_SQUIRREL -> drawSquirrelScene(accent, phase)
            StoryScene.SHABARI_BERRIES -> drawShabariBerriesScene(accent, phase)
            StoryScene.GOLDEN_BRIDGE -> drawBridgeScene(accent, phase)
        }
    }
}

private fun DrawScope.drawAyodhyaPalace(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Glowing full moon
    val moonCenter = Offset(w * 0.76f, h * 0.25f)
    drawCircle(
        color = accent.copy(alpha = 0.22f),
        radius = size.minDimension * 0.20f,
        center = moonCenter,
    )
    drawCircle(
        color = Color(0xFFFFF8E1),
        radius = size.minDimension * 0.12f,
        center = moonCenter,
    )

    // Palace terrace silhouette
    drawRoundRect(
        color = Color(0xFF4A2511).copy(alpha = 0.55f),
        topLeft = Offset(w * 0.08f, h * 0.62f),
        size = Size(w * 0.84f, h * 0.38f),
        cornerRadius = CornerRadius(28f, 28f),
    )
    // Golden dome
    drawCircle(
        color = accent.copy(alpha = 0.85f),
        radius = w * 0.11f,
        center = Offset(w * 0.26f, h * 0.62f),
    )

    // Golden thali with shimmering water reflection of the moon
    val thaliCenter = Offset(w * 0.54f, h * 0.76f)
    drawOval(
        color = accent,
        topLeft = Offset(thaliCenter.x - w * 0.22f, thaliCenter.y - h * 0.09f),
        size = Size(w * 0.44f, h * 0.18f),
    )
    drawOval(
        color = Color(0xFF4FC3F7).copy(alpha = 0.75f),
        topLeft = Offset(thaliCenter.x - w * 0.18f, thaliCenter.y - h * 0.065f),
        size = Size(w * 0.36f, h * 0.13f),
    )
    val ripple = 1f + 0.08f * sin(phase * 2f * PI.toFloat())
    drawOval(
        color = Color(0xFFFFFDE7),
        topLeft = Offset(thaliCenter.x - w * 0.045f * ripple, thaliCenter.y - h * 0.03f * ripple),
        size = Size(w * 0.09f * ripple, h * 0.06f * ripple),
    )
}

private fun DrawScope.drawGurukulScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Warm rising sun
    val sunCenter = Offset(w * 0.5f, h * 0.46f)
    drawCircle(color = accent.copy(alpha = 0.25f), radius = w * 0.22f, center = sunCenter)
    drawCircle(color = accent, radius = w * 0.13f, center = sunCenter)

    // Green hills
    drawOval(
        color = Color(0xFF2E7D32),
        topLeft = Offset(-w * 0.1f, h * 0.62f),
        size = Size(w * 0.75f, h * 0.55f),
    )
    drawOval(
        color = Color(0xFF388E3C),
        topLeft = Offset(w * 0.35f, h * 0.65f),
        size = Size(w * 0.8f, h * 0.55f),
    )

    // Ashram cottage
    val hutX = w * 0.5f
    val hutY = h * 0.64f
    val roof = Path().apply {
        moveTo(hutX - w * 0.18f, hutY)
        lineTo(hutX, hutY - h * 0.22f)
        lineTo(hutX + w * 0.18f, hutY)
        close()
    }
    drawPath(roof, color = Color(0xFF8D4E1D))
    drawRoundRect(
        color = Color(0xFFFFF3E0),
        topLeft = Offset(hutX - w * 0.13f, hutY),
        size = Size(w * 0.26f, h * 0.18f),
        cornerRadius = CornerRadius(12f, 12f),
    )
    // Fluttering saffron flag
    val wave = 6f * sin(phase * 2f * PI.toFloat())
    drawLine(
        color = Color(0xFF5D4037),
        start = Offset(hutX, hutY - h * 0.22f),
        end = Offset(hutX, hutY - h * 0.34f),
        strokeWidth = 6f,
        cap = StrokeCap.Round,
    )
    val flag = Path().apply {
        moveTo(hutX, hutY - h * 0.34f)
        lineTo(hutX + w * 0.08f, hutY - h * 0.30f + wave)
        lineTo(hutX, hutY - h * 0.26f)
        close()
    }
    drawPath(flag, color = Color(0xFFFF6D00))
}

private fun DrawScope.drawMithilaBowScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Radiant golden aura
    val center = Offset(w * 0.5f, h * 0.48f)
    val pulse = 1f + 0.06f * cos(phase * 2f * PI.toFloat())
    drawCircle(color = accent.copy(alpha = 0.22f), radius = w * 0.26f * pulse, center = center)

    // Sacred curved bow
    val bowPath = Path().apply {
        moveTo(center.x - w * 0.24f, center.y + h * 0.14f)
        quadraticTo(center.x, center.y - h * 0.34f, center.x + w * 0.24f, center.y + h * 0.14f)
    }
    drawPath(
        path = bowPath,
        color = Color(0xFFFFD54F),
        style = Stroke(width = 16f, cap = StrokeCap.Round),
    )
    drawLine(
        color = Color(0xFFFFFDE7).copy(alpha = 0.85f),
        start = Offset(center.x - w * 0.24f, center.y + h * 0.14f),
        end = Offset(center.x + w * 0.24f, center.y + h * 0.14f),
        strokeWidth = 4f,
    )

    // Pink garden blossoms along bottom
    for (i in 0..4) {
        val bx = w * (0.14f + i * 0.18f)
        val by = h * 0.80f + (if (i % 2 == 0) 0f else h * 0.04f)
        drawCircle(color = Color(0xFFF48FB1), radius = w * 0.045f, center = Offset(bx, by))
        drawCircle(color = accent, radius = w * 0.018f, center = Offset(bx, by))
    }
}

private fun DrawScope.drawSquirrelScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Warm sunlit beach
    drawRect(
        color = Color(0xFFFFE0B2),
        topLeft = Offset(0f, h * 0.68f),
        size = Size(w, h * 0.32f),
    )
    // Friendly cute stylized squirrel silhouette
    val bounce = 5f * sin(phase * 2f * PI.toFloat())
    val sx = w * 0.48f
    val sy = h * 0.62f + bounce
    // Fluffy tail
    drawOval(
        color = Color(0xFFA15C2F),
        topLeft = Offset(sx - w * 0.16f, sy - h * 0.22f),
        size = Size(w * 0.15f, h * 0.24f),
    )
    // Body
    drawOval(
        color = Color(0xFFC67C4E),
        topLeft = Offset(sx - w * 0.08f, sy - h * 0.08f),
        size = Size(w * 0.20f, h * 0.16f),
    )
    // Head
    drawCircle(color = Color(0xFFD99364), radius = w * 0.065f, center = Offset(sx + w * 0.11f, sy - h * 0.07f))
    drawCircle(color = Color(0xFF212121), radius = w * 0.012f, center = Offset(sx + w * 0.135f, sy - h * 0.085f))
    // Three sacred golden-cream stripes on the squirrel's back
    for (s in 0 until 3) {
        drawLine(
            color = accent,
            start = Offset(sx - w * 0.03f, sy - h * 0.04f + s * 11f),
            end = Offset(sx + w * 0.07f, sy - h * 0.04f + s * 11f),
            strokeWidth = 5f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawShabariBerriesScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Soft green ground
    drawOval(
        color = Color(0xFF2E7D32).copy(alpha = 0.7f),
        topLeft = Offset(-w * 0.1f, h * 0.66f),
        size = Size(w * 1.2f, h * 0.5f),
    )
    // Woven golden basket
    val bx = w * 0.5f
    val by = h * 0.67f
    val basket = Path().apply {
        moveTo(bx - w * 0.18f, by)
        lineTo(bx + w * 0.18f, by)
        lineTo(bx + w * 0.13f, by + h * 0.17f)
        lineTo(bx - w * 0.13f, by + h * 0.17f)
        close()
    }
    drawPath(basket, color = Color(0xFFD48834))
    // Heap of juicy plum-red berries
    val berryPositions = listOf(
        Offset(-0.09f, -0.02f), Offset(0f, -0.05f), Offset(0.09f, -0.02f),
        Offset(-0.045f, -0.08f), Offset(0.05f, -0.085f), Offset(0f, -0.11f),
    )
    berryPositions.forEachIndexed { idx, p ->
        val pop = 1f + 0.05f * sin(phase * 2f * PI.toFloat() + idx)
        drawCircle(
            color = if (idx % 2 == 0) Color(0xFFC2185B) else Color(0xFFD81B60),
            radius = w * 0.042f * pop,
            center = Offset(bx + p.x * w, by + p.y * h),
        )
        drawCircle(
            color = accent.copy(alpha = 0.7f),
            radius = w * 0.01f,
            center = Offset(bx + p.x * w - w * 0.012f, by + p.y * h - w * 0.012f),
        )
    }
}

private fun DrawScope.drawBridgeScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    // Sparkling ocean waves
    val waveShift = 18f * sin(phase * 2f * PI.toFloat())
    drawRect(
        color = Color(0xFF0288D1),
        topLeft = Offset(0f, h * 0.62f),
        size = Size(w, h * 0.38f),
    )
    for (i in 0 until 4) {
        drawOval(
            color = Color(0xFF81D4FA).copy(alpha = 0.38f),
            topLeft = Offset(w * (0.06f + i * 0.24f) + waveShift, h * (0.76f + (i % 2) * 0.05f)),
            size = Size(w * 0.18f, h * 0.04f),
        )
    }
    // Floating sacred stones forming Ram Setu
    for (i in 0 until 5) {
        val sx = w * (0.12f + i * 0.19f)
        val sy = h * 0.62f + 4f * sin(phase * 2f * PI.toFloat() + i * 0.9f)
        drawOval(
            color = Color(0xFFE0C097),
            topLeft = Offset(sx - w * 0.075f, sy - h * 0.045f),
            size = Size(w * 0.15f, h * 0.09f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.65f),
            radius = w * 0.016f,
            center = Offset(sx, sy),
        )
    }
}
