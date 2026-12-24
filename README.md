# Ramji (रामजी — Interactive 3D Hindi Companion)

An interactive, 3D kid-focused Android companion built with **Kotlin, Jetpack Compose, OpenGL ES 2.0, CameraX**, and **Google Gemini Live API**.

> *"Interactive 3D Ramji talks in today's everyday Hindi, listens & sees via always-on Voice + Front Camera, asks cute kids' questions, and tells kid-optimized Hindi stories on command!"*

## Key Features

- **Real-Time 3D Ramji Idol (`Ram3dGlRenderer` + `Ram3dStageView`)**: Sculpted OpenGL ES 2.0 3D Ramji seated on a layered pink-gold lotus pedestal with Blinn-Phong + rim lighting, blinking eyelids, live lip-sync, drag-to-rotate spring physics, golden mukut with peacock plume, Kodanda bow, orbiting sparkles, and touch reactions.
- **Always-On Main-Screen Voice + Front Camera (`models/gemini-live-1`)**: Automatically activates live microphone audio + front camera preview on the main screen (once runtime permissions & Gemini API key are configured), using `slidingWindow` context compression for smooth ongoing sessions.
- **Natural Modern Spoken Hindi (`आज के समय की हिंदी`)**: Ramji talks naturally like warm modern family speech, asks playful everyday kids' questions (*बेटा आपका नाम क्या है?*, *क्या आपने खाना खाया?*, *Mom ने आपको कहानी सुनाई?*, *आपका खिलौना दिखाओ*, *1-2-3 सुनाओ!* etc.), and reacts to toys shown on the front camera.
- **Voice-Controlled App & Random Kids Stories (`"कहानी सुनाओ"`)**: Gemini Live function calling (`play_random_story`, `set_camera_mode`, `ask_random_question`, `trigger_reaction`, `open_parent_settings`, `pause_live_chat`) plus offline Hindi `SpeechRecognizer` fallback. Saying *"कहानी सुनाओ"* or tapping the button picks and narrates a random story from 8 kids-optimized Hindi stories!
- **Upgraded Expressive Hindi Voice**: Live Gemini AI studio audio when connected, plus enhanced offline `StoryNarrator` selecting the highest-quality local Hindi neural voice with natural pauses and warm acoustic chimes.
- **Parent-Gated Settings & Kid Safety**: Arithmetic parent gate protecting Gemini API key & voice choices, zero ads/analytics/login/social sharing.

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
