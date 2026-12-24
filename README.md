# Bal Ram (बाल राम — Shri Ram Sakha)

An interactive, kid-friendly Talking-companion Android app built with **Kotlin, Jetpack Compose, Material 3, Android Canvas**, and **Google Gemini Live API**.

> *"Interactive Bal Ram talks kindly with kids, laughs together, listens & sees via Gemini Live Voice/Camera Mode, and reads illustrated Hindi stories aloud!"*

## Key Features

- **Talking-Companion Stage (`LordRamRenderer`)**: Animated Lord Ram rendered smoothly on `android.graphics.Canvas` with breathing, blinking, golden halo, sparkles, lip-sync animation, and touch zones (Crown blessing, playful Face giggle, Bow wisdom, Heart greeting).
- **Gemini Live Voice & Camera Modes (`models/gemini-live-1`)**: Real-time bidirectional Hindi/English conversation (`BidiGenerateContent`) and CameraX live vision so Bal Ram can chat, laugh, answer curious questions, and see drawings or toys shown by children.
- **Inbuilt Illustrated Hindi Stories (`HindiStories` + `StoryNarrator`)**: 6 kid-friendly offline stories (*चंदा मामा और बाल राम*, *नन्ही गिलहरी की सेवा*, *गुरुकुल का मीठा नियम*, *शबरी माँ के मीठे बेर*, *फुलवारी और धनुष का चमत्कार*, *पत्थरों पर लिखा 'राम' नाम*) with animated procedural storybook illustrations and Hindi Text-to-Speech read-aloud.
- **Parent-Gated API Settings**: Parent math gate protecting optional local `GEMINI_API_KEY` and voice selection (`Fola`, `Kore`, `Puck`, `Aoede`), with full offline play & Hindi storytelling even without a key.
- **Clean Kid-Focused Experience**: No ads, no analytics, no social sharing/QR bloat, no login wall, and runtime permissions (`RECORD_AUDIO`, `CAMERA`) requested only when entering Voice or Camera Mode.

## Setup & Build

- **Package / Application ID**: `com.nitinindore99.balram`
- **Min / Target SDK**: 26 / 35
- **Optional Build-Time Gemini Key**: Add `GEMINI_API_KEY=...` in git-ignored `local.properties` (or enter it in-app via **Parent Settings**).
- **Version Management**: Update `VERSION_CODE` and `VERSION_NAME` in `version.properties`.

```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleDebug --no-daemon
./gradlew bundleRelease --no-daemon
```

## Developer

- **Name**: Nithin Rajput
- **Email**: `nitinindore99@gmail.com`
- **GitHub**: `github-nitinindore99` ([verifiednitin/khilkhil](https://github.com/verifiednitin/khilkhil))
