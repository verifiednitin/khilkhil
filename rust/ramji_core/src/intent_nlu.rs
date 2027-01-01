#[repr(i32)]
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum VoiceIntent {
    PlayRandomStory = 0,
    Dance = 1,
    Laugh = 2,
    Blessing = 3,
    EncourageFood = 4,
    AskQuestion = 5,
    EnableCamera = 6,
    OpenStories = 7,
    OpenSettings = 8,
    OpenAbout = 9,
    ClosePanel = 10,
    StartQuizOrRiddle = 11,
    ShowRewardStars = 12,
    GoodHabitCheck = 13,
    NextPage = 14,
    UnknownChat = 15,
}

pub fn classify_hindi_command(spoken: &str) -> VoiceIntent {
    let text = spoken.trim().to_lowercase();
    if text.is_empty() {
        return VoiceIntent::UnknownChat;
    }

    if contains_any(
        &text,
        &[
            "about", "अबाउट", "एबाउट", "डेवलपर", "developer", "क्रेडिट", "credit", "बारे में",
            "nithin", "नितिन",
        ],
    ) {
        return VoiceIntent::OpenAbout;
    }

    if contains_any(
        &text,
        &[
            "सेटिंग", "setting", "settings", "api key", "आवाज़ बदल", "आवाज बदल",
        ],
    ) {
        return VoiceIntent::OpenSettings;
    }

    if contains_any(&text, &["वापस", "back home", "बंद कर", "close", "बाहर आ"]) {
        return VoiceIntent::ClosePanel;
    }

    if contains_any(
        &text,
        &[
            "कैमरा", "camera", "बैक कैमरा", "फ्रंट कैमरा", "back camera", "front camera",
            "rear camera", "selfie camera", "देखो",
        ],
    ) {
        return VoiceIntent::EnableCamera;
    }

    if contains_any(
        &text,
        &[
            "नाच", "नृत्य", "nacho", "dance", "भजन", "रघुपति", "आरती", "bhajan",
        ],
    ) {
        return VoiceIntent::Dance;
    }

    if contains_any(
        &text,
        &[
            "पहेली", "paheli", "riddle", "क्विज़", "quiz", "गेम खेल", "game khel",
            "प्रश्नोत्तरी", "बूझो",
        ],
    ) {
        return VoiceIntent::StartQuizOrRiddle;
    }

    if contains_any(
        &text,
        &[
            "तारे", "स्टार", "star", "स्कोर", "score", "बैज", "badge", "मेरा इनाम",
        ],
    ) {
        return VoiceIntent::ShowRewardStars;
    }

    if contains_any(
        &text,
        &[
            "अगला पन्ना", "आगे बढ़ा", "नेक्स्ट पेज", "next page",
        ],
    ) {
        return VoiceIntent::NextPage;
    }

    if contains_any(&text, &["कहानी", "कहानिय", "kahani", "story", "stories", "कथा"]) {
        if contains_any(
            &text,
            &["किताब", "सब", "सभी", "लिस्ट", "all", "कहानिय", "stories"],
        ) {
            return VoiceIntent::OpenStories;
        }
        return VoiceIntent::PlayRandomStory;
    }

    if contains_any(
        &text,
        &[
            "खाना", "भोजन", "रोटी", "दाल", "सब्ज़ी", "सब्जी", "दूध", "भूख", "khana",
            "bhojan", "food", "eat",
        ],
    ) {
        return VoiceIntent::EncourageFood;
    }

    if contains_any(
        &text,
        &[
            "ब्रश", "brush", "नहा", "साफ", "मोजे", "मोज़े", "सोने जा", "अच्छी आदत",
            "होमवर्क कर", "पढ़ाई कर ली",
        ],
    ) {
        return VoiceIntent::GoodHabitCheck;
    }

    if contains_any(&text, &["हँस", "हंस", "hans", "laugh", "joke", "गुदगुदी"]) {
        return VoiceIntent::Laugh;
    }

    if contains_any(&text, &["आशीर्वाद", "ashirwad", "bless", "आशीष"]) {
        return VoiceIntent::Blessing;
    }

    if contains_any(&text, &["सवाल", "sawal", "question", "पूछो"]) {
        return VoiceIntent::AskQuestion;
    }

    VoiceIntent::UnknownChat
}

pub fn classify_yes_no_or_choice(spoken: &str) -> Option<i32> {
    let text = spoken.trim().to_lowercase();
    if text.is_empty() {
        return None;
    }
    if contains_any(&text, &["पहला", "1", "एक", "option 1", "फर्स्ट", "first"]) {
        return Some(1);
    }
    if contains_any(&text, &["दूसरा", "2", "दो", "option 2", "सेकंड", "second"]) {
        return Some(2);
    }
    if contains_any(&text, &["तीसरा", "3", "तीन", "option 3", "थर्ड", "third"]) {
        return Some(3);
    }
    if contains_any(&text, &["हाँ", "हां", "yes", "सही", "जी"]) {
        return Some(100);
    }
    if contains_any(&text, &["नहीं", "ना", "no", "गलत"]) {
        return Some(0);
    }
    None
}

fn contains_any(haystack: &str, needles: &[&str]) -> bool {
    needles.iter().any(|n| haystack.contains(n))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn routes_voice_intents_accurately() {
        assert_eq!(classify_hindi_command("अबाउट खोलो"), VoiceIntent::OpenAbout);
        assert_eq!(classify_hindi_command("भजन सुनाओ और नाचो"), VoiceIntent::Dance);
        assert_eq!(
            classify_hindi_command("कोई मज़ेदार पहेली पूछो"),
            VoiceIntent::StartQuizOrRiddle
        );
        assert_eq!(
            classify_hindi_command("मेरे कितने तारे हो गए"),
            VoiceIntent::ShowRewardStars
        );
        assert_eq!(
            classify_hindi_command("सभी कहानियाँ दिखाओ"),
            VoiceIntent::OpenStories
        );
        assert_eq!(
            classify_hindi_command("कहानी सुनाओ"),
            VoiceIntent::PlayRandomStory
        );
        assert_eq!(
            classify_hindi_command("मैंने ब्रश और पढ़ाई कर ली"),
            VoiceIntent::GoodHabitCheck
        );
        assert_eq!(classify_yes_no_or_choice("दूसरा विकल्प"), Some(2));
    }
}
