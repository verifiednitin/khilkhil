# Privacy Policy — Ramji (रामजी)

**App Name:** Ramji (रामजी)  
**Package:** `com.nitinindore99.balram`  
**Effective Date:** December 24, 2026

## 1. Overview
**Ramji** is an interactive 3D kids storytelling and voice companion app. We prioritize children's safety and privacy:

- **No Accounts or Ads:** Ramji does not require sign-in or accounts and contains zero third-party advertisements or analytics SDKs.
- **Offline Play & Stories:** 3D animations, playful touch chimes, and inbuilt Hindi stories work locally on the device.

## 2. Permissions Used
Ramji requests runtime permissions only when needed for live voice/camera features:

- **`android.permission.RECORD_AUDIO` (Microphone):** Used to capture live voice speech and voice commands (streamed to the configured Gemini Live session or processed via Android's SpeechRecognizer). Audio is never saved permanently or uploaded to developer servers.
- **`android.permission.CAMERA` (Front Camera):** Used when Camera Mode is active on the main screen so Ramji can react to drawings, toys, or smiles in real time. Camera frames are never saved or recorded.
- **`android.permission.INTERNET` (Network):** Used for encrypted WebSocket communication (`wss://generativelanguage.googleapis.com`) when live Gemini AI Voice/Camera mode is active with a parent-configured Gemini API key.

## 3. Parent Gate & Storage
- **Parent Settings** is protected by an arithmetic puzzle for parents/guardians.
- Any parent-entered Gemini API key and voice choice stay locally on the phone in private Android `SharedPreferences` and can be cleared anytime.
- The developer (`Nithin Rajput`) does not operate any backend servers or collect user data.

## 4. Contact
- **Developer:** Nithin Rajput  
- **Email:** `nitinindore99@gmail.com`  
- **GitHub:** `nitinindore99`
