# Privacy Policy — Bal Ram (बाल राम)

**Package:** `com.nitinindore99.balram`  
**Effective Date:** December 24, 2026

## 1. Overview
**Bal Ram** is an interactive, kid-friendly storytelling and voice companion app. We prioritize children's safety and privacy:

- **No Accounts or Ads:** Bal Ram does not require sign-in or user accounts, and contains zero third-party advertisements or behavioral analytics SDKs.
- **Offline Play & Stories:** Touch interactions, animations, gentle sound chimes, and all inbuilt Hindi stories work locally on the device using Android's Text-to-Speech engine without sending data off the phone.

## 2. Permissions Used
Bal Ram only requests sensitive permissions at runtime when a user actively chooses the corresponding live feature:

- **`android.permission.RECORD_AUDIO` (Microphone):** Requested only when opening **Voice Mode** or **Camera Mode**, solely to stream live voice audio to the Gemini Live session and respond in real time. Audio is never saved to permanent files or uploaded to any developer-owned server.
- **`android.permission.CAMERA` (Camera):** Requested only when opening **Camera Mode**, solely to let Bal Ram see objects or drawings shown during an active session. Camera frames are not recorded or stored.
- **`android.permission.INTERNET` (Network):** Used solely for encrypted WebSocket communication (`wss://generativelanguage.googleapis.com`) when live **Voice Mode** or **Camera Mode** is started with a parent-configured Gemini API key.

## 3. Parent Gate & API Key Storage
- The **Parent Settings** screen is protected by an arithmetic gate intended for parents/guardians.
- Any parent-supplied Gemini API key and voice preference are stored locally on the device in private Android `SharedPreferences` and can be cleared anytime inside Parent Settings.
- When live AI modes are used, voice audio and optional camera frames are processed directly by Google's Gemini API under Google's applicable API privacy terms. The app developer (`Nithin Rajput`) does not operate any backend servers or collect user data.

## 4. Children's Privacy
Because Bal Ram has no accounts, profiles, analytics, ads, or developer servers, we do not collect personal information from children. Parents can revoke microphone or camera permissions anytime through Android System Settings.

## 5. Contact
- **Developer:** Nithin Rajput  
- **Email:** `nitinindore99@gmail.com`  
- **GitHub:** `github-nitinindore99`
