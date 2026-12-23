# Khilkhil

> *"This egg only cracks when you laugh!"*

An on-device Android game built with Kotlin, Jetpack Compose, and Material 3 where your genuine laugh hatches a unique procedural creature—and two people can mix their creatures into a deterministic baby.

## Privacy & Hard Constraints
- **100% On-Device:** No servers, Firebase, accounts, analytics, or ads.
- **Zero `INTERNET` Permission:** Explicitly blocked via `tools:node="remove"` in `AndroidManifest.xml`.
- **Minimal Runtime Permissions:** Only `RECORD_AUDIO` (for laugh capture) and `CAMERA` (for live QR scanning), requested only when needed.
- **No Manual Crack:** The egg strictly requires a real laugh detected by the bundled YAMNet model (`yamnet.tflite` via LiteRT) and acoustic burst analysis.

## Features
- **Launch & Laugh Capture:** Wobbling egg with 0.5 s noise-floor calibration and 4.0 s 16 kHz mono recording; live loudness shaking; noisy room detection.
- **Acoustic DNA & Renderer:** Deterministic `CreatureRenderer.draw(canvas, dna, timeMs, energy)` shared by both the Compose UI and MP4 export (`medianPitchHz` -> color, `burstsPerSec` -> antennae, `zcr` -> fur/spikes, 16-point contour -> body silhouette, 5% rare golden variant).
- **Laugh Types:** Firecracker, Earthquake, Birdie, Whistle, Secret Giggle, and Rocket.
- **Pentatonic Song:** Deterministic `AudioTrack` synthesis following the DNA contour and burst rate.
- **Baby Mixing:** Show QR (`KK1:` + Base64 + CRC32, < 300 chars), scan via CameraX + ZXing, import via Photo Picker, or share directly from WhatsApp (`ACTION_SEND` `image/*`). `mix(A, B)` is deterministic and order-independent.
- **Sharing:** 720×1280 ~8 s MP4 (`MediaCodec` + `MediaMuxer`) with real-voice or song-only toggle, plus a still `"Mix yours with mine"` QR card via `FileProvider`.
- **Zoo (Room):** Replay laugh + song, inspect Family Tree, share, or delete (which also deletes private audio).
- **Languages:** `en`, `hi`, `es`, `pt-BR`, `id`.

## Updating Version & Release Signing
Update `version.properties` (or pass `-PversionCode=... -PversionName=...`):
```properties
VERSION_CODE=1
VERSION_NAME=1.0.0
```
To sign a release bundle, create a git-ignored `keystore.properties` in the project root:
```properties
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```
Then run:
```bash
./gradlew testDebugUnitTest bundleRelease
```

## Developer
- **Name:** Nithin Rajput
- **Email:** nitinindore99@gmail.com
- **GitHub:** github-nitinindore99
- **Privacy Policy:** [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md)
- **Play Store Listing:** [docs/PLAY_STORE_LISTING.md](docs/PLAY_STORE_LISTING.md)
