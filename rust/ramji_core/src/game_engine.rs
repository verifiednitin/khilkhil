use crate::intent_nlu::{classify_yes_no_or_choice, VoiceIntent};

#[derive(Debug, Clone)]
pub struct KidQuizItem {
    pub id: &'static str,
    pub prompt_hindi: &'static str,
    pub accepted_keywords: &'static [&'static str],
    pub correct_option: i32, // 1, 2, or 3
    pub praise_hindi: &'static str,
    pub hint_hindi: &'static str,
}

const QUIZ_POOL: &[KidQuizItem] = &[
    KidQuizItem {
        id: "riddle_kite",
        prompt_hindi: "पहेली सुनिए! बिना पंख आसमान में उड़ती हूँ, डोर से बंधी लहराती हूँ — बताओ मैं कौन? पहला पतंग, दूसरा मछली, या तीसरा कार?",
        accepted_keywords: &["पतंग", "patang", "kite"],
        correct_option: 1,
        praise_hindi: "वाह शाबाश! बिल्कुल सही — वो रंग-बिरंगी पतंग है! आपको मिला एक चमकीला दिव्य तारा!",
        hint_hindi: "अरे वाह अच्छी कोशिश! सोचो मकर संक्रांति पर छत से धागे में क्या उड़ाते हैं?",
    },
    KidQuizItem {
        id: "ramayana_sanjeevani",
        prompt_hindi: "रामायण क्विज़! लक्ष्मण जी के लिए संजीवनी बूटी का पूरा पहाड़ कौन उड़ा लाया था? पहला हनुमान जी, दूसरा शेर, या तीसरा हाथी?",
        accepted_keywords: &["हनुमान", "hanuman", "बजरंगबली"],
        correct_option: 1,
        praise_hindi: "जय बजरंगबली! बिल्कुल सही जवाब — पवनपुत्र हनुमान जी! यह रहा आपका नया दिव्य तारा!",
        hint_hindi: "सोचो — श्री राम के सबसे शक्तिशाली और प्यारे भक्त वानर वीर कौन हैं?",
    },
    KidQuizItem {
        id: "riddle_rainbow",
        prompt_hindi: "मज़ेदार पहेली! बारिश के बाद आसमान में सात रंगों का प्यारा पुल बन जाता है — वो क्या है? पहला इंद्रधनुष, दूसरा कुर्सी, या तीसरा तकिया?",
        accepted_keywords: &["इंद्रधनुष", "rainbow", "धनुष"],
        correct_option: 1,
        praise_hindi: "अरे वाह चैंपियन! सात रंगों वाला इंद्रधनुष बिल्कुल सही है! एक दिव्य तारा आपके नाम!",
        hint_hindi: "आसमान में धूप और बारिश के साथ सात रंगों की धनुष जैसी चीज़ दिखती है!",
    },
    KidQuizItem {
        id: "ramayana_squirrel",
        prompt_hindi: "कहानी क्विज़! समुद्र पर पुल बनाने में अपनी छोटी-छोटी रेत डालकर किसने मदद की? पहला कौवा, दूसरा नन्ही गिलहरी, या तीसरा कछुआ?",
        accepted_keywords: &["गिलहरी", "squirrel", "gilhari"],
        correct_option: 2,
        praise_hindi: "शाबाश दोस्त! नन्ही गिलहरी ने प्यार से मदद की थी! आपको एक प्यारा तारा मिला!",
        hint_hindi: "छोटी सी फुरतीली दोस्त जिसकी पीठ पर आज भी तीन धारियाँ हैं!",
    },
    KidQuizItem {
        id: "math_2_4",
        prompt_hindi: "चलो आसान गणित खेलें! मेरे पास 4 लड्डू हैं और माँ ने 4 लड्डू और दिए — कुल कितने लड्डू हुए? पहला छह, दूसरा आठ, या तीसरा दस?",
        accepted_keywords: &["आठ", "8", "eight", "aath"],
        correct_option: 2,
        praise_hindi: "एकदम सुपर स्मार्ट! चार और चार मिलकर आठ लड्डू हो गए! ले लो अपना चमकीला तारा!",
        hint_hindi: "उँगलियों पर गिनो: 4 के बाद 5, 6, 7... और चौथी उँगली पर क्या आता है?",
    },
    KidQuizItem {
        id: "ramayana_fruits",
        prompt_hindi: "माता शबरी ने श्री राम जी को बड़े प्यार से चख-चख कर कौन-से मीठे फल खिलाए थे? पहला करेला, दूसरा मीठे बेर, या तीसरा नींबू?",
        accepted_keywords: &["बेर", "ber", "berry", "berries"],
        correct_option: 2,
        praise_hindi: "वाह क्या बात है! शबरी माता के मीठे बेर हमेशा प्रेम की निशानी हैं! एक तारा आपके लिए!",
        hint_hindi: "खट्टे नहीं, छोटे-छोटे गोल लाल-हरे मीठे फल होते हैं!",
    },
];

#[derive(Debug, Clone)]
pub struct BrainOutcome {
    pub reply_hindi: String,
    pub mood_code: i32,          // 0=IDLE, 1=LISTENING, 2=SPEAKING, 3=LAUGHING, 4=BLESSING
    pub awarded_star: bool,
    pub trigger_dance: bool,
    pub trigger_story: bool,
    pub extracted_name: Option<String>,
    pub total_stars: i32,
}

#[derive(Debug, Default)]
pub struct CompanionBrain {
    pub child_name: String,
    pub stars_earned: i32,
    pub habits_today: i32,
    pub quizzes_solved: i32,
    pub stories_listened: i32,
    pub active_quiz_idx: Option<usize>,
    next_quiz_cursor: usize,
    reply_cycle: usize,
}

impl CompanionBrain {
    pub fn set_child_name(&mut self, name: &str) {
        let clean = name.trim();
        if !clean.is_empty() {
            self.child_name = clean.to_string();
        }
    }

    pub fn build_welcome_greeting(&self, hour_24: i32) -> String {
        let time_wish = match hour_24 {
            5..=11 => "सुप्रभात!",
            12..=16 => "शुभ दोपहर!",
            17..=21 => "शुभ संध्या!",
            _ => "प्यारी रात!",
        };
        if self.child_name.is_empty() {
            format!(
                "हेलो दोस्तों, मैं हु रामलला, आपका प्यारा दोस्त। {time_wish} बताओ आज क्या खेलें — कहानी, भजन या मज़ेदार पहेली?"
            )
        } else {
            format!(
                "हेलो दोस्तों, मैं हु रामलला, आपका प्यारा दोस्त। {time_wish} {} बेटा, चलो आज कहानी, भजन या पहेली खेलते हैं!",
                self.child_name
            )
        }
    }

    pub fn start_next_quiz(&mut self) -> BrainOutcome {
        let idx = self.next_quiz_cursor % QUIZ_POOL.len();
        self.next_quiz_cursor += 1;
        self.active_quiz_idx = Some(idx);
        let q = &QUIZ_POOL[idx];
        BrainOutcome {
            reply_hindi: q.prompt_hindi.to_string(),
            mood_code: 2,
            awarded_star: false,
            trigger_dance: false,
            trigger_story: false,
            extracted_name: None,
            total_stars: self.stars_earned,
        }
    }

    pub fn cancel_active_quiz(&mut self) {
        self.active_quiz_idx = None;
    }

    pub fn record_story_started(&mut self) {
        self.stories_listened += 1;
        self.active_quiz_idx = None;
    }

    pub fn process_spoken_turn(&mut self, spoken: &str, intent: VoiceIntent) -> BrainOutcome {
        let text = spoken.trim();
        let lower = text.to_lowercase();

        // Check if child introduces their own name ("मेरा नाम आरव है")
        let learned_name = extract_child_name(&lower, text);
        if let Some(ref nm) = learned_name {
            self.child_name = nm.clone();
        }

        // If a quiz/riddle is active and user isn't explicitly switching mode, evaluate the answer!
        if let Some(q_idx) = self.active_quiz_idx {
            let switching_mode = matches!(
                intent,
                VoiceIntent::OpenAbout
                    | VoiceIntent::OpenSettings
                    | VoiceIntent::ClosePanel
                    | VoiceIntent::Dance
                    | VoiceIntent::PlayRandomStory
                    | VoiceIntent::OpenStories
            );
            if !switching_mode {
                return self.evaluate_active_quiz(q_idx, &lower);
            } else {
                self.active_quiz_idx = None;
            }
        }

        match intent {
            VoiceIntent::StartQuizOrRiddle => self.start_next_quiz(),
            VoiceIntent::ShowRewardStars => {
                let call = self.call_name();
                let msg = format!(
                    "वाह {call}! आपके पास अभी पूरे {} दिव्य तारे हैं और आज आपने {} अच्छी आदतें पूरी कीं! शाबाश!",
                    self.stars_earned, self.habits_today
                );
                self.outcome(msg, 3, false, false, false, learned_name)
            }
            VoiceIntent::GoodHabitCheck => {
                self.stars_earned += 1;
                self.habits_today += 1;
                let call = self.call_name();
                let msg = format!(
                    "शाबाश {call}! बहुत अच्छी आदत — समय पर यह काम करके आपने एक चमकीला दिव्य तारा जीत लिया! कुल तारे: {}!",
                    self.stars_earned
                );
                self.outcome(msg, 4, true, false, false, learned_name)
            }
            VoiceIntent::EncourageFood => {
                let call = self.call_name();
                let msg = format!(
                    "शाबाश {call}! खाना कभी मत टालना — अभी ताज़ी रोटी-सब्ज़ी, दाल-चावल और फल प्यार से खाओ, तभी तो खूब ताकत और मुस्कान आएगी!"
                );
                self.outcome(msg, 4, false, false, false, learned_name)
            }
            VoiceIntent::Dance => {
                self.active_quiz_idx = None;
                self.outcome(
                    "रघुपति राघव राजा राम, पतित पावन सीता राम! सियावर रामचंद्र की जय!".to_string(),
                    3,
                    false,
                    true,
                    false,
                    learned_name,
                )
            }
            VoiceIntent::PlayRandomStory => {
                self.record_story_started();
                self.outcome(
                    "चलो एक प्यारी रामायण कहानी सुनते हैं!".to_string(),
                    2,
                    false,
                    false,
                    true,
                    learned_name,
                )
            }
            VoiceIntent::Laugh => self.outcome(
                "हाहाहा! खिलखिलाकर हँसने से सारा घर खुशियों से चमक जाता है!".to_string(),
                3,
                false,
                false,
                false,
                learned_name,
            ),
            VoiceIntent::Blessing => self.outcome(
                "सदा खुश रहो, सच बोलो और सबका सम्मान करो — मेरा प्यार हमेशा तुम्हारे साथ है!".to_string(),
                4,
                false,
                false,
                false,
                learned_name,
            ),
            _ => {
                let reply = self.build_conversational_reply(&lower, learned_name.as_deref());
                self.outcome(reply, 2, false, false, false, learned_name)
            }
        }
    }

    fn evaluate_active_quiz(&mut self, idx: usize, lower: &str) -> BrainOutcome {
        let q = &QUIZ_POOL[idx % QUIZ_POOL.len()];
        let kw_match = q.accepted_keywords.iter().any(|k| lower.contains(k));
        let opt_match = classify_yes_no_or_choice(lower) == Some(q.correct_option);

        if kw_match || opt_match {
            self.active_quiz_idx = None;
            self.stars_earned += 1;
            self.quizzes_solved += 1;
            BrainOutcome {
                reply_hindi: format!("{} कुल तारे: {}!", q.praise_hindi, self.stars_earned),
                mood_code: 3,
                awarded_star: true,
                trigger_dance: false,
                trigger_story: false,
                extracted_name: None,
                total_stars: self.stars_earned,
            }
        } else {
            BrainOutcome {
                reply_hindi: format!("{} फिर से बताओ?", q.hint_hindi),
                mood_code: 2,
                awarded_star: false,
                trigger_dance: false,
                trigger_story: false,
                extracted_name: None,
                total_stars: self.stars_earned,
            }
        }
    }

    fn build_conversational_reply(&mut self, lower: &str, new_name: Option<&str>) -> String {
        let call = self.call_name();
        if let Some(nm) = new_name {
            return format!("अरे वाह! {nm} तो बहुत ही सुंदर नाम है! आज से आप मेरे सबसे प्यारे दोस्त हो, {nm}!");
        }
        if contains_any(lower, &["नमस्ते", "राम राम", "जय श्री राम", "हेलो", "hello", "hi", "प्रणाम"]) {
            return format!("जय श्री राम {call}! मैं रामलला — बताओ, आज कोई पहेली खेलें, कहानी सुनें या भजन पर नाचें?");
        }
        if contains_any(lower, &["कैसे हो", "क्या हाल", "how are you"]) {
            return format!("मैं तो बिल्कुल मस्त और खुश हूँ {call}! तुम बताओ, आज खूब खेले और मुस्कुराए ना?");
        }
        if contains_any(lower, &["तुम्हारा नाम", "कौन हो"]) {
            return "मैं हूँ रामलला, तुम्हारा प्यारा दोस्त! बोलो — 'पहेली सुनाओ', 'कहानी सुनाओ' या 'भजन सुनाओ'!".to_string();
        }
        if contains_any(lower, &["गिनती", "1 2 3", "एक दो तीन", "count"]) {
            return "चलो साथ बोलो — एक, दो, तीन, चार, पाँच, छह, सात, आठ, नौ, दस! शाबाश, बहुत बढ़िया!".to_string();
        }
        if contains_any(lower, &["मम्मी", "mom", "पापा", "मम्मा", "papa", "दादी", "नानी"]) {
            return format!("मम्मी-पापा और घर के बड़े सबसे प्यारे होते हैं {call}! उन्हें प्यार भरी झप्पी ज़रूर देना!");
        }
        if contains_any(lower, &["पढ़ाई", "स्कूल", "होमवर्क"]) {
            return format!("वाह {call}! रोज़ थोड़ी पढ़ाई और ढेर सारी मस्ती — यही चैंपियन बच्चों की निशानी है!");
        }
        if contains_any(lower, &["खिलौना", "खेल", "बैट", "गेंद", "गुड़िया"]) {
            return "मुझे भी खिलौने बहुत पसंद हैं! कैमरे के सामने दिखाओ ना, और खेल के बाद सही जगह रखना!".to_string();
        }

        let followups = [
            format!("अरे वाह {call}! यह सुनकर बड़ा मज़ा आया। अब बोलो — 'पहेली पूछो', 'कहानी सुनाओ' या 'भजन सुनाओ'?"),
            format!("कितनी प्यारी बात कही {call}! चलो साथ में 1 से 10 गिनती बोलें या कोई रामायण क्विज़ खेलें?"),
            format!("हा हा {call}, तुम तो बहुत समझदार हो! बताओ आज घर पर सबसे मज़ेदार काम क्या किया?"),
            format!("मुझे तुमसे बात करके बहुत अच्छा लग रहा है {call}! बोलो 'नाचो' तो मैं सुंदर भजन पर नाचूँगा!"),
        ];
        let idx = self.reply_cycle % followups.len();
        self.reply_cycle += 1;
        followups[idx].clone()
    }

    fn call_name(&self) -> String {
        if self.child_name.is_empty() {
            "दोस्त".to_string()
        } else {
            self.child_name.clone()
        }
    }

    fn outcome(
        &self,
        reply_hindi: String,
        mood_code: i32,
        awarded_star: bool,
        trigger_dance: bool,
        trigger_story: bool,
        extracted_name: Option<String>,
    ) -> BrainOutcome {
        BrainOutcome {
            reply_hindi,
            mood_code,
            awarded_star,
            trigger_dance,
            trigger_story,
            extracted_name,
            total_stars: self.stars_earned,
        }
    }

    pub fn stats_json(&self) -> String {
        format!(
            r#"{{"stars":{},"habits":{},"quizzes":{},"stories":{},"quizActive":{}}}"#,
            self.stars_earned,
            self.habits_today,
            self.quizzes_solved,
            self.stories_listened,
            self.active_quiz_idx.is_some()
        )
    }
}

fn contains_any(haystack: &str, needles: &[&str]) -> bool {
    needles.iter().any(|n| haystack.contains(n))
}

fn extract_child_name(lower: &str, original: &str) -> Option<String> {
    let patterns = ["मेरा नाम ", "mera naam ", "my name is ", "मैं "];
    for pat in patterns {
        if let Some(pos) = lower.find(pat) {
            let after = &original[pos + pat.len()..];
            let trimmed = after
                .trim()
                .trim_end_matches(&['.', '!', '।', ' '][..])
                .trim_end_matches(" है")
                .trim_end_matches(" हूँ")
                .trim_end_matches(" है")
                .trim();
            let first_word = trimmed.split_whitespace().next().unwrap_or("");
            if !first_word.is_empty()
                && first_word.chars().count() <= 18
                && !matches!(first_word, "क्या" | "कौन" | "बहुत" | "अच्छा" | "एक")
            {
                return Some(first_word.to_string());
            }
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn brain_remembers_name_plays_quiz_and_awards_stars() {
        let mut brain = CompanionBrain::default();
        let intro = brain.process_spoken_turn("मेरा नाम आरव है", VoiceIntent::UnknownChat);
        assert_eq!(intro.extracted_name.as_deref(), Some("आरव"));
        assert!(intro.reply_hindi.contains("आरव"));

        let quiz = brain.process_spoken_turn("पहेली सुनाओ", VoiceIntent::StartQuizOrRiddle);
        assert!(quiz.reply_hindi.contains("पतंग"));

        let solved = brain.process_spoken_turn("पहला पतंग है", VoiceIntent::UnknownChat);
        assert!(solved.awarded_star);
        assert_eq!(solved.total_stars, 1);

        let habit = brain.process_spoken_turn("मैंने ब्रश कर लिया", VoiceIntent::GoodHabitCheck);
        assert!(habit.awarded_star);
        assert_eq!(habit.total_stars, 2);
    }
}
