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
import kotlin.random.Random

enum class StoryScene {
    AYODHYA_PALACE,
    GURUKUL,
    MITHILA_BOW,
    FOREST_SQUIRREL,
    SHABARI_BERRIES,
    GOLDEN_BRIDGE,
    KITCHEN_KHEER,
    PLAY_TOYS,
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
 * Curated inbuilt Hindi stories optimized for kids in natural everyday modern Hindi
 * ("आज के समय की बोलचाल वाली हिंदी"). Plays both with Gemini AI live narration and offline TTS.
 */
object HindiStories {

    val all: List<HindiStory> = listOf(
        HindiStory(
            id = "chanda_mama",
            titleHindi = "चंदा मामा और बाल राम",
            subtitleHindi = "मम्मी का सुपर-स्मार्ट आइडिया!",
            badgeHindi = "चंदा स्टोरी",
            ageTag = "3-7 साल",
            moralHindi = "प्यार और दिमाग लगाओ तो हर बड़ी प्रॉब्लम मुस्कुराहट में बदल जाती है!",
            pages = listOf(
                StoryPage(
                    hindiText = "बहुत मज़ेदार बात है! शाम के टाइम अयोध्या के सुंदर आँगन में नन्हे रामजी अपनी मम्मी कौशल्या की गोद में मस्ती कर रहे थे। तभी आसमान में गोल-मटोल चंदा मामा चमकने लगे!",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF1E2B58L,
                    bgBottomColor = 0xFF3E4E88L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "छोटे रामजी ने ऊपर उँगली दिखाई और मुस्कुराकर बोले — 'मम्मी! मुझे तो वो चमकता हुआ सफेद खिलौना चाहिए! मुझे चंदा मामा से खेलना है!'",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF283566L,
                    bgBottomColor = 0xFF534E92L,
                    accentColor = 0xFFFFE082L,
                ),
                StoryPage(
                    hindiText = "मम्मी हँस पड़ीं! उन्होंने फटाफट एक बड़ी सोने की थाली में साफ पानी भरा और चाँदनी में रख दिया। वाह! पानी में पूरा चंदा मामा झिलमिलाने लगा!",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF243B6BL,
                    bgBottomColor = 0xFF4A6FA5L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "थाली में चंदा को हिलता देखकर बाल रामजी खिलखिलाकर ताली बजाने लगे! फिर सब भाइयों ने मिलकर गरमागरम मीठी खीर खाई।",
                    scene = StoryScene.AYODHYA_PALACE,
                    bgTopColor = 0xFF3B2E68L,
                    bgBottomColor = 0xFF8E5E84L,
                    accentColor = 0xFFFFB300L,
                ),
            ),
        ),
        HindiStory(
            id = "nanhi_gilahari",
            titleHindi = "नन्ही गिलहरी की सुपर हेल्प",
            subtitleHindi = "छोटी सी दोस्त का बड़ा कमाल",
            badgeHindi = "हेल्पिंग स्टोरी",
            ageTag = "4-9 साल",
            moralHindi = "कोई भी मदद छोटी नहीं होती — साफ दिल से की गई कोशिश सबसे बड़ी होती है!",
            pages = listOf(
                StoryPage(
                    hindiText = "समुद्र के किनारे सारे बड़े वानर और भालू मिलकर बड़े-बड़े पत्थर उठा रहे थे ताकि लंका जाने के लिए मस्त पुल बन जाए। चारों तरफ फुल एनर्जी थी!",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF1565C0L,
                    bgBottomColor = 0xFF4FC3F7L,
                    accentColor = 0xFFFFC107L,
                ),
                StoryPage(
                    hindiText = "तभी वहाँ एक छोटी सी क्यूट गिलहरी आ गई! वो रेत में लोटती, अपने बालों में रेत भरती और पत्थरों के बीच की खाली जगहों पर डाल आती ताकि पुल पक्का बने!",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFF2E7D32L,
                    bgBottomColor = 0xFF81C784L,
                    accentColor = 0xFFFFB74DL,
                ),
                StoryPage(
                    hindiText = "एक बड़े बंदर भैया ने हँसते हुए कहा — 'अरे नन्ही दोस्त, कहीं लग न जाए, तुम साइड में बैठो ना।' गिलहरी थोड़ा उदास हो गई, लेकिन रामजी ने सब देख लिया!",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFF00796BL,
                    bgBottomColor = 0xFF4DB6ACL,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "रामजी ने प्यारी गिलहरी को हथेली पर उठाया और प्यार से अपनी तीन उँगलियों से उसकी पीठ सहलाई! कहते हैं, आज भी हर गिलहरी की पीठ पर वो तीन प्यारी लाइनें चमकती हैं!",
                    scene = StoryScene.FOREST_SQUIRREL,
                    bgTopColor = 0xFFE65100L,
                    bgBottomColor = 0xFFFFB74DL,
                    accentColor = 0xFFFFF176L,
                ),
            ),
        ),
        HindiStory(
            id = "guru_vashistha",
            titleHindi = "गुरुकुल की दोस्ती और नियम",
            subtitleHindi = "मीठी बोली सबसे बड़ा जादू",
            badgeHindi = "स्कूल सीख",
            ageTag = "5-10 साल",
            moralHindi = "रोज़ पढ़ाई करना, दोस्तों से प्यार करना और मीठा बोलना हमें सबसे अच्छा बनाता है!",
            pages = listOf(
                StoryPage(
                    hindiText = "सुबह-सुबह सूरज निकलते ही गुरु वशिष्ठ के हरे-भरे स्कूल में चिड़िया चहचहाने लगीं। नन्हे रामजी अपने भाइयों लक्ष्मण, भरत और शत्रुघ्न के साथ जल्दी तैयार हो गए!",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFFEF6C00L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "वहाँ सब बच्चे एक साथ बैठकर पढ़ते और खेलते थे — कोई छोटा या बड़ा नहीं था! रामजी हमेशा दोस्तों के साथ अपना टिफिन और फल बाँटकर खाते थे।",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFF33691EL,
                    bgBottomColor = 0xFF9CCC65L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "एक दिन टीचर ने पूछा — 'बच्चों, दुनिया की सबसे कीमती चीज़ क्या है?' रामजी ने मुस्कुराकर कहा — 'गुरुजी, मीठी बोली और सच्ची दोस्ती ही सबसे बड़ा खज़ाना है!'",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFF6A1B9AL,
                    bgBottomColor = 0xFFBA68C8L,
                    accentColor = 0xFFFFE082L,
                ),
                StoryPage(
                    hindiText = "गुरुजी इतने खुश हुए कि उन्होंने रामजी को शाबाशी दी! सारे दोस्त ताली बजाकर मुस्कुराने लगे और फिर सब साथ खेलने भागे।",
                    scene = StoryScene.GURUKUL,
                    bgTopColor = 0xFFD84315L,
                    bgBottomColor = 0xFFFFAB91L,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "shabari_ke_ber",
            titleHindi = "शबरी दादी के मीठे बेर",
            subtitleHindi = "प्यार का सबसे यम्मी स्वाद",
            badgeHindi = "प्यारी स्टोरी",
            ageTag = "4-10 साल",
            moralHindi = "गिफ्ट बड़ा या महंगा होना ज़रूरी नहीं — प्यार और अच्छे मन से दिया हर तोहफा खास होता है!",
            pages = listOf(
                StoryPage(
                    hindiText = "हरे-भरे जंगल की एक सुंदर कुटिया में शबरी दादी रहती थीं। वो रोज़ आँगन साफ करतीं और ताज़े फूल सजातीं क्योंकि उन्हें पूरा यकीन था कि एक दिन रामजी ज़रूर आएंगे!",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF2E7D32L,
                    bgBottomColor = 0xFFA5D6A7L,
                    accentColor = 0xFFFF8A65L,
                ),
                StoryPage(
                    hindiText = "शबरी दादी सुबह-सुबह मीठे-मीठे बेर तोड़ लाईं। उन्होंने सोचा — 'अरे कहीं खट्टा बेर मेरे प्यारे रामजी के मुँह में न चला जाए!' इसलिए वो हर बेर पहले थोड़ा सा चखकर चुन रही थीं।",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF880E4FL,
                    bgBottomColor = 0xFFF06292L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "जब रामजी और लक्ष्मण कुटिया में आए, तो दादी खुशी से उछल पड़ीं! उन्होंने बड़े प्यार से टोकरी आगे बढ़ाई।",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFFBF360CL,
                    bgBottomColor = 0xFFFF8A65L,
                    accentColor = 0xFFFFF176L,
                ),
                StoryPage(
                    hindiText = "रामजी ने बड़े चाव से वो मीठे बेर खाए और बोले — 'दादी! इतने प्यार से दिए गए ये बेर दुनिया का सबसे यम्मी और बेस्ट खाना हैं!'",
                    scene = StoryScene.SHABARI_BERRIES,
                    bgTopColor = 0xFF4A148CL,
                    bgBottomColor = 0xFFAB47BCL,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "shiv_dhanush",
            titleHindi = "फुलवारी और धनुष का कमाल",
            subtitleHindi = "शांत रहने से मिलती है सुपरपावर!",
            badgeHindi = "साहस स्टोरी",
            ageTag = "5-10 साल",
            moralHindi = "असली ताक़त गुस्से या चिल्लाने में नहीं, बल्कि शांत, विनम्र और निडर रहने में होती है!",
            pages = listOf(
                StoryPage(
                    hindiText = "मिथिला के सुंदर बगीचे में रंग-बिरंगे फूल खिले थे। रामजी और लक्ष्मण सुबह की फ्रेश हवा में टहलते हुए ताज़े फूल चुन रहे थे।",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFAD1457L,
                    bgBottomColor = 0xFFF48FB1L,
                    accentColor = 0xFFFFEE58L,
                ),
                StoryPage(
                    hindiText = "राजा जनक के महल में एक बहुत बड़ा और भारी धनुष रखा था। बड़े-बड़े बॉडीबिल्डर योद्धा भी आए, पर किसी से वो ज़रा भी नहीं हिला!",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFF4527A0L,
                    bgBottomColor = 0xFF7E57C2L,
                    accentColor = 0xFFFFCA28L,
                ),
                StoryPage(
                    hindiText = "तब रामजी आगे बढ़े। उन्होंने धनुष को पहले प्यार से नमस्ते किया — उनके मन में ज़रा भी घमंड नहीं था, बस एक शांत सी मुस्कान थी!",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFE65100L,
                    bgBottomColor = 0xFFFFB74DL,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "और मैजिक! रामजी ने उस भारी धनुष को फूल की तरह आसानी से उठा लिया! पूरे महल में तालियाँ बजीं और फूलों की बारिश हो गई!",
                    scene = StoryScene.MITHILA_BOW,
                    bgTopColor = 0xFFC62828L,
                    bgBottomColor = 0xFFFF8A65L,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "vanar_sena",
            titleHindi = "पानी पर तैरने वाले पत्थर",
            subtitleHindi = "टीमवर्क से बना रामसेतु",
            badgeHindi = "टीमवर्क स्टोरी",
            ageTag = "4-10 साल",
            moralHindi = "जब सारे दोस्त मिलकर टीम बनकर काम करते हैं, तो नामुमकिन काम भी फटाफट हो जाता है!",
            pages = listOf(
                StoryPage(
                    hindiText = "नीले विशाल समुद्र के सामने पूरी वानर टीम खड़ी थी! सब सोच रहे थे — 'यार, इतना बड़ा समुद्र हम सब कैसे क्रॉस करेंगे?'",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF0277BDL,
                    bgBottomColor = 0xFF4DD0E1L,
                    accentColor = 0xFFFFEB3BL,
                ),
                StoryPage(
                    hindiText = "तभी नल और नील भैया आगे आए! उन्होंने पत्थर पर प्यार से 'राम' लिखा और पानी में रखा — अरे वाह! पत्थर डूबा ही नहीं, नाव की तरह तैरने लगा!",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF00695CL,
                    bgBottomColor = 0xFF4DB6ACL,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "फिर क्या था! सारे बंदर, भालू और नन्ही गिलहरी एक मस्त टीम बन गए। कोई पत्थर लाता, कोई गाना गाता, और सब मिलकर पुल बनाने लगे।",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFFF57C00L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "कुछ ही दिनों में चमकता हुआ रामसेतु रेडी हो गया! रामजी ने सबकी पीठ थपथपाई और हँसकर बोले — 'टीमवर्क में सच में कमाल का जादू होता है!'",
                    scene = StoryScene.GOLDEN_BRIDGE,
                    bgTopColor = 0xFF283593L,
                    bgBottomColor = 0xFF7986CBL,
                    accentColor = 0xFFFFCA28L,
                ),
            ),
        ),
        HindiStory(
            id = "mummy_kheer",
            titleHindi = "मम्मी की रसोई और मीठी खीर",
            subtitleHindi = "हेल्प और शेयरिंग का मज़ा",
            badgeHindi = "फैमिली स्टोरी",
            ageTag = "3-8 साल",
            moralHindi = "मम्मी-पापा की छोटी-छोटी मदद करने और खाना शेयर करने से घर में खुशियाँ भर जाती हैं!",
            pages = listOf(
                StoryPage(
                    hindiText = "एक संडे की सुबह, रसोई से इलायची और दूध की मस्त खुशबू आ रही थी! नन्हे रामजी भागे-भागे गए — 'Mom! आज तो संडे है, क्या स्पेशल बन रहा है?'",
                    scene = StoryScene.KITCHEN_KHEER,
                    bgTopColor = 0xFFD84315L,
                    bgBottomColor = 0xFFFFB74DL,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "मम्मी ने मुस्कुराकर कहा — 'बेटा, आज बादाम वाली मीठी खीर बन रही है! क्या तुम काजू-किशमिश के कटोरे लाने में मेरी मदद करोगे?'",
                    scene = StoryScene.KITCHEN_KHEER,
                    bgTopColor = 0xFFBF360CL,
                    bgBottomColor = 0xFFFFAB91L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "रामजी ने झट से साफ हाथ धोए, मोजे और कपड़े ठीक किए और सावधानी से मम्मी की हेल्प की! फिर अपने भाइयों को भी बुला लाए।",
                    scene = StoryScene.KITCHEN_KHEER,
                    bgTopColor = 0xFFE65100L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFEE58L,
                ),
                StoryPage(
                    hindiText = "जब सबने साथ बैठकर खीर खाई, तो रामजी बोले — 'Mom के हाथ की खीर में प्यार घुला होता है! चलो एक-एक चम्मच और लेते हैं!'",
                    scene = StoryScene.KITCHEN_KHEER,
                    bgTopColor = 0xFF6A1B9AL,
                    bgBottomColor = 0xFFCE93D8L,
                    accentColor = 0xFFFFD54FL,
                ),
            ),
        ),
        HindiStory(
            id = "khilona_123",
            titleHindi = "खिलौने गिनो: 1-2-3!",
            subtitleHindi = "खेल के बाद जगह पर रखना",
            badgeHindi = "1-2-3 स्टोरी",
            ageTag = "3-7 साल",
            moralHindi = "खेलने के बाद अपने खिलौने 1-2-3 गिनकर वापस रखना बहुत अच्छी आदत है!",
            pages = listOf(
                StoryPage(
                    hindiText = "अयोध्या के प्ले-रूम में खूब सारे खिलौने बिखरे थे — एक प्यारा लकड़ी का घोड़ा, दो रंगीन लट्टू और तीन सुंदर गेंदें! रामजी और लक्ष्मण खेल में बिज़ी थे।",
                    scene = StoryScene.PLAY_TOYS,
                    bgTopColor = 0xFF00838FL,
                    bgBottomColor = 0xFF4DD0E1L,
                    accentColor = 0xFFFFD54FL,
                ),
                StoryPage(
                    hindiText = "तभी खेलते-खेलते उनका सबसे छोटा खिलौना घोड़ा सोफे के नीचे छुप गया! रामजी ने कहा — 'अरे, चलो 1-2-3 गेम खेलकर सब खिलौने ढूँढते हैं!'",
                    scene = StoryScene.PLAY_TOYS,
                    bgTopColor = 0xFF2E7D32L,
                    bgBottomColor = 0xFF81C784L,
                    accentColor = 0xFFFFEE58L,
                ),
                StoryPage(
                    hindiText = "दोनों ने काउंटिंग शुरू की — 'एक, दो, तीन!' एक नंबर पर गेंद मिली, दो पर लट्टू, और तीन बोलते ही सोफे के नीचे से प्यारा घोड़ा भी मिल गया! हुर्रे!",
                    scene = StoryScene.PLAY_TOYS,
                    bgTopColor = 0xFFF57C00L,
                    bgBottomColor = 0xFFFFCC80L,
                    accentColor = 0xFFFFF59DL,
                ),
                StoryPage(
                    hindiText = "उसी दिन से रामजी ने तय किया — हर दिन खेलने के बाद 1-2-3 गिनकर सारे खिलौने बॉक्स में रखेंगे, ताकि मम्मी हमेशा खुश रहें!",
                    scene = StoryScene.PLAY_TOYS,
                    bgTopColor = 0xFF3949ABL,
                    bgBottomColor = 0xFF9FA8DAL,
                    accentColor = 0xFFFFCA28L,
                ),
            ),
        ),
    )

    fun findById(id: String): HindiStory? = all.firstOrNull { it.id == id }

    fun pickRandom(
        excludeId: String? = null,
        random: Random = Random.Default,
    ): HindiStory {
        val pool = if (excludeId != null && all.size > 1) {
            all.filterNot { it.id == excludeId }
        } else {
            all
        }
        return pool[random.nextInt(pool.size)]
    }
}

/**
 * Animated procedural storybook illustration rendered on Compose Canvas.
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
            StoryScene.KITCHEN_KHEER -> drawKheerScene(accent, phase)
            StoryScene.PLAY_TOYS -> drawToysScene(accent, phase)
        }
    }
}

private fun DrawScope.drawAyodhyaPalace(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    val moonCenter = Offset(w * 0.76f, h * 0.25f)
    drawCircle(color = accent.copy(alpha = 0.22f), radius = size.minDimension * 0.20f, center = moonCenter)
    drawCircle(color = Color(0xFFFFF8E1), radius = size.minDimension * 0.12f, center = moonCenter)

    drawRoundRect(
        color = Color(0xFF4A2511).copy(alpha = 0.55f),
        topLeft = Offset(w * 0.08f, h * 0.62f),
        size = Size(w * 0.84f, h * 0.38f),
        cornerRadius = CornerRadius(28f, 28f),
    )
    drawCircle(color = accent.copy(alpha = 0.85f), radius = w * 0.11f, center = Offset(w * 0.26f, h * 0.62f))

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
    val sunCenter = Offset(w * 0.5f, h * 0.46f)
    drawCircle(color = accent.copy(alpha = 0.25f), radius = w * 0.22f, center = sunCenter)
    drawCircle(color = accent, radius = w * 0.13f, center = sunCenter)

    drawOval(color = Color(0xFF2E7D32), topLeft = Offset(-w * 0.1f, h * 0.62f), size = Size(w * 0.75f, h * 0.55f))
    drawOval(color = Color(0xFF388E3C), topLeft = Offset(w * 0.35f, h * 0.65f), size = Size(w * 0.8f, h * 0.55f))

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
    val center = Offset(w * 0.5f, h * 0.48f)
    val pulse = 1f + 0.06f * cos(phase * 2f * PI.toFloat())
    drawCircle(color = accent.copy(alpha = 0.22f), radius = w * 0.26f * pulse, center = center)

    val bowPath = Path().apply {
        moveTo(center.x - w * 0.24f, center.y + h * 0.14f)
        quadraticTo(center.x, center.y - h * 0.34f, center.x + w * 0.24f, center.y + h * 0.14f)
    }
    drawPath(path = bowPath, color = Color(0xFFFFD54F), style = Stroke(width = 16f, cap = StrokeCap.Round))
    drawLine(
        color = Color(0xFFFFFDE7).copy(alpha = 0.85f),
        start = Offset(center.x - w * 0.24f, center.y + h * 0.14f),
        end = Offset(center.x + w * 0.24f, center.y + h * 0.14f),
        strokeWidth = 4f,
    )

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
    drawRect(color = Color(0xFFFFE0B2), topLeft = Offset(0f, h * 0.68f), size = Size(w, h * 0.32f))
    val bounce = 5f * sin(phase * 2f * PI.toFloat())
    val sx = w * 0.48f
    val sy = h * 0.62f + bounce
    drawOval(color = Color(0xFFA15C2F), topLeft = Offset(sx - w * 0.16f, sy - h * 0.22f), size = Size(w * 0.15f, h * 0.24f))
    drawOval(color = Color(0xFFC67C4E), topLeft = Offset(sx - w * 0.08f, sy - h * 0.08f), size = Size(w * 0.20f, h * 0.16f))
    drawCircle(color = Color(0xFFD99364), radius = w * 0.065f, center = Offset(sx + w * 0.11f, sy - h * 0.07f))
    drawCircle(color = Color(0xFF212121), radius = w * 0.012f, center = Offset(sx + w * 0.135f, sy - h * 0.085f))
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
    drawOval(color = Color(0xFF2E7D32).copy(alpha = 0.7f), topLeft = Offset(-w * 0.1f, h * 0.66f), size = Size(w * 1.2f, h * 0.5f))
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
    val waveShift = 18f * sin(phase * 2f * PI.toFloat())
    drawRect(color = Color(0xFF0288D1), topLeft = Offset(0f, h * 0.62f), size = Size(w, h * 0.38f))
    for (i in 0 until 4) {
        drawOval(
            color = Color(0xFF81D4FA).copy(alpha = 0.38f),
            topLeft = Offset(w * (0.06f + i * 0.24f) + waveShift, h * (0.76f + (i % 2) * 0.05f)),
            size = Size(w * 0.18f, h * 0.04f),
        )
    }
    for (i in 0 until 5) {
        val sx = w * (0.12f + i * 0.19f)
        val sy = h * 0.62f + 4f * sin(phase * 2f * PI.toFloat() + i * 0.9f)
        drawOval(color = Color(0xFFE0C097), topLeft = Offset(sx - w * 0.075f, sy - h * 0.045f), size = Size(w * 0.15f, h * 0.09f))
        drawCircle(color = accent.copy(alpha = 0.65f), radius = w * 0.016f, center = Offset(sx, sy))
    }
}

private fun DrawScope.drawKheerScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFFFFE0B2).copy(alpha = 0.55f), topLeft = Offset(0f, h * 0.68f), size = Size(w, h * 0.32f))
    val cx = w * 0.5f
    val cy = h * 0.68f
    // Warm golden kheer bowl
    drawOval(color = Color(0xFFD97706), topLeft = Offset(cx - w * 0.20f, cy - h * 0.06f), size = Size(w * 0.40f, h * 0.20f))
    drawOval(color = Color(0xFFFFF8E1), topLeft = Offset(cx - w * 0.17f, cy - h * 0.08f), size = Size(w * 0.34f, h * 0.11f))
    // Saffron & almond sprinkles
    drawCircle(color = Color(0xFFFF5722), radius = w * 0.015f, center = Offset(cx - w * 0.05f, cy - h * 0.02f))
    drawCircle(color = Color(0xFFFFA000), radius = w * 0.014f, center = Offset(cx + w * 0.06f, cy - h * 0.03f))
    // Rising warm aroma swirls
    for (i in 0..2) {
        val drift = 8f * sin(phase * 2f * PI.toFloat() + i * 1.4f)
        drawCircle(
            color = accent.copy(alpha = 0.45f),
            radius = w * 0.022f,
            center = Offset(cx + (i - 1) * w * 0.08f + drift, cy - h * (0.20f + 0.06f * i)),
        )
    }
}

private fun DrawScope.drawToysScene(accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFFFFECB3).copy(alpha = 0.5f), topLeft = Offset(0f, h * 0.72f), size = Size(w, h * 0.28f))
    val hop = 6f * absSin(phase * 2f * PI.toFloat())
    // Colorful bouncy balls & blocks (1-2-3 theme)
    drawCircle(color = Color(0xFFE91E63), radius = w * 0.075f, center = Offset(w * 0.28f, h * 0.65f - hop))
    drawRoundRect(
        color = Color(0xFF3F51B5),
        topLeft = Offset(w * 0.43f, h * 0.58f),
        size = Size(w * 0.14f, w * 0.14f),
        cornerRadius = CornerRadius(14f, 14f),
    )
    drawCircle(color = accent, radius = w * 0.065f, center = Offset(w * 0.72f, h * 0.66f - hop * 0.6f))
    drawCircle(color = Color.White.copy(alpha = 0.7f), radius = w * 0.018f, center = Offset(w * 0.26f, h * 0.62f - hop))
}

private fun absSin(angle: Float): Float = kotlin.math.abs(sin(angle))
