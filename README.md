# Ramji (रामजी — Pure Voice Interactive 3D Companion)

An interactive, clean, full-screen 3D kid-focused Android companion built with **Kotlin, Jetpack Compose, CameraX**, and **Google Gemini Live API**.

> *"Zero buttons and zero captions on the Main Screen — just living 3D Ramji listening & seeing via always-on Voice + Front Camera, talking in today's Hindi, asking playful questions, and opening stories, Settings, and About completely by voice!"*

## Key Features

- **Living Full-Screen 3D Ramji (`RamjiIdolStage`)**: Warm Pixar-3D Ramji artwork (`ramji_3d_idol`) brought alive with real-time 3D perspective sway & drag-to-turn physics, synchronized eye blinking, live voice lip-sync, glowing golden tilak & halo, and floating petals.
- **Zero Buttons & Zero Captions Main Screen**: Uncluttered full-screen 3D character with a clean floating front camera feed (`CameraPreviewBox`), keeping all attention on interacting naturally with Ramji.
- **Always-On Voice + Front Camera (`models/gemini-live-1`)**: Automatically starts live mic & front camera on the Main Screen once permissions and Gemini key are present, with `slidingWindow` context compression and auto-reconnect.
- **100% Voice-Accessible Navigation & Tabs**: Speak *"कहानी सुनाओ"*, *"सभी कहानियाँ दिखाओ"*, *"सेटिंग खोलो"*, *"अबाउट खोलो"* / *"डेवलपर कौन है"*, *"हँसो"*, *"कैमरा बंद करो"*, *"नया सवाल पूछो"*, or *"बंद करो"* — handled via Gemini Live Function Calling (`tools`) plus offline Hindi `SpeechRecognizer` (`VoiceCommandRouter`).
- **Today's Spoken Hindi + Playful Random Questions (`RamjiQuestionEngine`)**: All 11 kid questions (*बेटा आपका नाम क्या है?*, *क्या आपने खाना खाया?*, *Mom ने आपको कहानी सुनाई?*, *अपना खिलौना दिखाओ*, *1-2-3 सुनाओ!*, etc.) asked naturally with proactive listening.
- **Inbuilt Kids Stories (`HindiStories` + `StoryNarrator`)**: 8 kid-optimized Hindi stories told in rich Gemini AI voice (when connected) or neural-quality offline Hindi TTS.

## Build & Run

- **App Name**: `Ramji` / `रामजी`
- **Package / Application ID**: `com.nitinindore99.balram`
- **Min / Target SDK**: 26 / 35

```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleDebug --no-daemon
./gradlew assembleRelease bundleRelease --no-daemon
```

## Developer & Credit

- **Developer**: Nithin Rajput
- **Email**: `nitinindore99@gmail.com`
- **GitHub**: `nitinindore99`
