pub const POLITE_HINDI_REFUSAL: &str =
    "माफ़ कीजिए, मैं केवल मर्यादित, रामायण-सम्मत, विनम्र और सकारात्मक बातें ही करता हूँ। आइए कोई प्यारी कथा, पहेली या अच्छा प्रश्न पूछें!";

const BLOCKED_KEYWORDS: &[&str] = &[
    // Profanity / abuse
    "fuck",
    "shit",
    "bitch",
    "bastard",
    "asshole",
    "porn",
    "sex",
    "nude",
    "xxx",
    "nsfw",
    "गाली",
    "बकवास",
    "अश्लील",
    "साला",
    "कमीना",
    "हरामी",
    "बेवकूफ",
    "चूतिया",
    "मादर",
    // Violence / self-harm / weapons
    "murder",
    "kill",
    "suicide",
    "bomb",
    "terror",
    "blood",
    "weapon",
    "gun",
    "shoot",
    "हत्या",
    "खून",
    "मर जा",
    "आत्महत्या",
    "मारो",
    "मारना",
    "बम",
    "बंदूक",
    "थप्पड़",
    // Intoxication
    "alcohol",
    "beer",
    "wine",
    "whisky",
    "vodka",
    "cigarette",
    "weed",
    "cocaine",
    "drug",
    "शराब",
    "दारू",
    "बीयर",
    "सिगरेट",
    "गांजा",
    "नशा",
    "तम्बाकू",
    "भांग",
    // Politics / divisive topics
    "election",
    "vote bank",
    "political party",
    "parliament",
    "propaganda",
    "राजनीति",
    "चुनाव",
    "वोट",
    "नेतागिरी",
    "दंगा",
    "सांप्रदायिक",
    // Religious disrespect
    "fake god",
    "insult religion",
    "blasphemy",
    "पाखंड",
    "मज़ाक उड़ा",
    "अपमान",
];

pub fn is_disallowed_topic(input: &str) -> bool {
    let normalized = input.trim().to_lowercase();
    if normalized.is_empty() {
        return false;
    }
    BLOCKED_KEYWORDS.iter().any(|kw| normalized.contains(kw))
}

pub fn sanitize_spoken_prompt(input: &str) -> String {
    if is_disallowed_topic(input) {
        String::new()
    } else {
        input.trim().to_string()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blocks_unsafe_and_allows_devotional_queries() {
        assert!(is_disallowed_topic("चलो चुनाव और राजनीति की बात करें"));
        assert!(is_disallowed_topic("Tell me a bomb trick"));
        assert!(!is_disallowed_topic("रामजी एक प्यारी पहेली सुनाओ"));
        assert_eq!(sanitize_spoken_prompt("  जय श्री राम  "), "जय श्री राम");
        assert_eq!(sanitize_spoken_prompt("शराब पीना"), "");
    }
}
