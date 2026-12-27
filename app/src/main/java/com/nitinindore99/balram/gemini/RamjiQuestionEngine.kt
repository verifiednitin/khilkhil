package com.nitinindore99.balram.gemini

import kotlin.random.Random

/**
 * Interactive kid-friendly question catalog asked proactively by Ramji in natural
 * modern spoken Hindi ("आज के समय की हिंदी").
 */
data class KidQuestion(
    val id: String,
    val hindiText: String,
    val geminiInstructionPrompt: String,
    val wantsCameraLook: Boolean = false,
    val quickRepliesHindi: List<String> = emptyList(),
)

object RamjiQuestionEngine {

    val questions: List<KidQuestion> = listOf(
        KidQuestion(
            id = "ask_name",
            hindiText = "बेटा, आपका नाम क्या है?",
            geminiInstructionPrompt =
                "Ask the child cheerfully in natural modern Hindi: 'बेटा, आपका प्यारा नाम क्या है?' Then pause and listen to their answer.",
            quickRepliesHindi = listOf("मेरा नाम...", "मैं आपका दोस्त हूँ!"),
        ),
        KidQuestion(
            id = "ask_food",
            hindiText = "क्या आपने पूरा खाना खाया? चलो बढ़िया खाना खाओ!",
            geminiInstructionPrompt =
                "Ask lovingly and encouragingly in everyday Hindi: 'अरे बेटा, क्या आपने गरम-गरम खाना खाया? दाल-चावल, रोटी-सब्ज़ी और फल खाने से शरीर एकदम तंदुरुस्त और फुर्तीला बनता है — खाना कभी मत टालना! चलो बताओ आज क्या खाया?' Listen and praise or gently inspire them to eat right away.",
            quickRepliesHindi = listOf("हाँ, पूरा खाना खा लिया!", "अभी खाने जा रहा हूँ!"),
        ),
        KidQuestion(
            id = "ask_mom_story",
            hindiText = "Mom ने आपको कहानी सुनाई?",
            geminiInstructionPrompt =
                "Ask playfully in modern Hindi: 'बेटा, Mom ने आपको कोई मज़ेदार कहानी सुनाई क्या?' Then listen warmly.",
            quickRepliesHindi = listOf("हाँ, सुनाई!", "नहीं, आप सुनाओ रामजी!"),
        ),
        KidQuestion(
            id = "ask_study",
            hindiText = "आपने पढ़ाई करी?",
            geminiInstructionPrompt =
                "Ask encouragingly in everyday Hindi: 'शाबाश बेटा! आज आपने थोड़ी पढ़ाई या ड्रॉइंग करी क्या?' Listen to their reply.",
            quickRepliesHindi = listOf("हाँ, कर ली!", "अभी करने वाला हूँ!"),
        ),
        KidQuestion(
            id = "ask_toy",
            hindiText = "अपना प्यारा खिलौना दिखाओ ना!",
            geminiInstructionPrompt =
                "Say excitedly in everyday Hindi while looking through the front camera: 'अरे वाह बेटा, कैमरे के सामने अपना पसंदीदा खिलौना दिखाओ ना! मुझे भी देखना है!' Wait for them to show or describe it.",
            wantsCameraLook = true,
            quickRepliesHindi = listOf("ये देखो मेरा खिलौना!", "अभी लाता हूँ!"),
        ),
        KidQuestion(
            id = "ask_birthday",
            hindiText = "आपका बर्थडे कब है?",
            geminiInstructionPrompt =
                "Ask excitedly in modern Hindi: 'ओह हो! ये बताओ बेटा, आपका बर्थडे कब आता है? केक का मज़ा लेंगे ना!' Then listen.",
            quickRepliesHindi = listOf("जल्दी आने वाला है!", "अभी बहुत दिन हैं"),
        ),
        KidQuestion(
            id = "ask_socks",
            hindiText = "आपने मोजे पहन लिए?",
            geminiInstructionPrompt =
                "Ask affectionately like caring family in modern Hindi: 'अरे चेक करो बेटा, आपने मोजे पहन लिए ना ताकि ठंड न लगे?' Listen to their reply.",
            wantsCameraLook = true,
            quickRepliesHindi = listOf("हाँ, पहन लिए!", "अरे अभी पहनता हूँ!"),
        ),
        KidQuestion(
            id = "ask_sunday",
            hindiText = "संडे कब है?",
            geminiInstructionPrompt =
                "Ask playfully in everyday Hindi: 'बताओ तो चैंपियन, छुट्टी वाला संडे कब आता है और संडे को क्या मस्ती करोगे?' Listen carefully.",
            quickRepliesHindi = listOf("मस्ती का दिन!", "मम्मी-पापा के साथ खेलूँगा!"),
        ),
        KidQuestion(
            id = "ask_mom_today",
            hindiText = "Mom ने आज क्या किया?",
            geminiInstructionPrompt =
                "Ask warmly in modern spoken Hindi: 'अच्छा ये बताओ, आज आपकी Mom ने घर पर क्या-क्या खास किया?' Listen to what the child shares.",
            quickRepliesHindi = listOf("यम्मी खाना बनाया!", "मेरे साथ खेलीं!"),
        ),
        KidQuestion(
            id = "ask_child_story",
            hindiText = "अब आप मुझे कोई कहानी सुनाओ!",
            geminiInstructionPrompt =
                "Invite the child eagerly in everyday Hindi: 'हर बार मैं सुनाता हूँ — चलो आज आप मुझे कोई छोटी सी प्यारी कहानी सुनाओ ना! मैं ध्यान से सुन रहा हूँ!' Wait silently for them.",
            quickRepliesHindi = listOf("एक राजा था...", "आप ही सुनाओ ना!"),
        ),
        KidQuestion(
            id = "ask_counting",
            hindiText = "चलो 1-2-3 सुनाओ!",
            geminiInstructionPrompt =
                "Cheer the child on in playful modern Hindi: 'शाबाश दोस्त! चलो मुझे ज़ोर से 1-2-3 गिनती सुनाओ तो! रेडी... 1... 2...?' Listen as they count.",
            quickRepliesHindi = listOf("1 - 2 - 3 - 4 - 5!", "चलो साथ में गिनें!"),
        ),
    )

    fun pickRandom(
        excludeIds: Set<String> = emptySet(),
        random: Random = Random.Default,
    ): KidQuestion {
        val pool = questions.filterNot { it.id in excludeIds }
        val activePool = if (pool.isNotEmpty()) pool else questions
        return activePool[random.nextInt(activePool.size)]
    }

    fun findById(id: String): KidQuestion? = questions.firstOrNull { it.id == id }
}
