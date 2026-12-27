# Ramji 3D Character Asset Specification (Version 2.0)

This specification defines the requirements for the hyper-realistic 3D **Bal Ram (age 5–7)** model to be placed at:

`app/src/main/assets/Character/baby_ram.glb`

> **Runtime Note:** The Android renderer (`com.nitinindore99.balram.renderer.RamjiIdolStage`) automatically checks `app/src/main/assets/Character/` for any non-placeholder `.glb` model (e.g. `6b8ae32d5c0868ca788f9e95b4ec7fe9.glb`) and falls back cleanly to the placeholder `Character/baby_ram.glb`.

---

## 1. Visual Design & Iconography Rules

- **Character:** Bal Ram, serene divine child (approx. 5–7 years old), warm gentle expression, lifelike eyes with glossy cornea layer, sculpted curly/wavy hair.
- **Attire & Ornaments (Required):**
  - Golden ornate crown (`Mukut`) with peacock-feather accent
  - Forehead `Tilak` (kumkum + chandan)
  - Gold `Kundal` (earrings) & floral/tulsi garland (`Mala`)
  - Silk yellow/golden `Pitambar` dhoti & waist ornament, anklets (`Payal`)
- **Strictly Forbidden:** **NO bow (`Dhanush`) and NO quiver (`Tarkash`).** Hands should remain open/unarmed for gestures (`Namaste`, clapping, waving, blessing).
- **Scale & Orientation:**
  - Real-world upright human-child scale: feet resting on `Y = 0.0`, crown tip around `Y = 1.6 – 2.3` meters, facing `+Z` (camera faces toward `-Z`), `A-pose` or neutral standing pose centered at `(0, 0, 0)`.

---

## 2. Mobile Performance & Polygon / Texture Budget (30+ FPS on 3 GB RAM)

- **Format:** Binary glTF 2.0 (`.glb`), Y-up, meters, right-handed coordinates.
- **Recommended File Size:** **<= 25 MB** compressed (if exported from Blender/TRELLIS.2 at ~100 MB, optimize textures with KTX2/WebP max `2048px` and mesh quantization via `gltfpack` before bundling inside the APK to prevent OOM on 3 GB RAM devices).
- **Triangle Count:** `25,000 – 45,000` triangles total (`LOD0`).
- **Textures (PBR Metallic-Roughness + Filament-compatible):**
  - `BaseColor` (sRGB): `1024x1024` or `2048x2048` (skin, garments, crown, eyes)
  - `MetallicRoughness` (Linear, `G=Roughness, B=Metallic`): `1024x1024` (`2048px` max)
  - `Normal` (Linear tangent space): `1024x1024`
  - `AmbientOcclusion` (`R` channel or packed `ORM`)
  - Skin subsurface warmth: soft warm `sheen` / subtle `subsurface` base-color gradient or `KHR_materials_clearcoat` for moist eyes (`roughness ~0.04`). Avoid heavy custom extensions unsupported by Filament gltfio.

---

## 3. Skeleton & Node Naming Hierarchy

Follow standard Humanoid naming so hit-zones and bone bindings work automatically:

```text
Root (BalRam)
└── Hips
    ├── Spine
    │   └── Chest
    │       ├── Neck
    │       │   └── Head
    │       │       ├── Crown          (or Mukut)
    │       │       ├── Eye_L / Eye_R
    │       │       └── Jaw / Mouth    (fallback Mouth Y-scale node if morphs absent)
    │       ├── Shoulder_L -> UpperArm_L -> LowerArm_L -> Hand_L
    │       └── Shoulder_R -> UpperArm_R -> LowerArm_R -> Hand_R
    ├── UpperLeg_L -> LowerLeg_L -> Foot_L
    └── UpperLeg_R -> LowerLeg_R -> Foot_R
```

### Hit-Zone Region Mapping
Android computes 3D zone hits mapped cleanly to 6 respectful interaction regions:
1. **`CROWN` (मुकुट):** Top head / crown area
2. **`HEAD` (सिर):** Upper head / temple area
3. **`CHEEKS` (गाल):** Side cheek facial areas (`Left` / `Right`)
4. **`HANDS` (हाथ):** Left & right palms/forearms
5. **`BELLY` (पेट):** Mid-torso / waist area
6. **`FEET` (पैर):** Lower legs & feet area

---

## 4. Required Face Blendshapes (52 ARKit + Hindi Visemes)

Place morph targets on the Head/Face mesh (exact names preferred; case-insensitive lookup is supported by the renderer):

### A. 52 Standard ARKit Blendshapes
1. `eyeBlinkLeft`, `eyeBlinkRight`
2. `eyeLookDownLeft`, `eyeLookDownRight`
3. `eyeLookInLeft`, `eyeLookInRight`
4. `eyeLookOutLeft`, `eyeLookOutRight`
5. `eyeLookUpLeft`, `eyeLookUpRight`
6. `eyeSquintLeft`, `eyeSquintRight`
7. `eyeWideLeft`, `eyeWideRight`
8. `jawForward`, `jawLeft`, `jawRight`, `jawOpen`
9. `mouthClose`, `mouthFunnel`, `mouthPucker`, `mouthLeft`, `mouthRight`
10. `mouthSmileLeft`, `mouthSmileRight`
11. `mouthFrownLeft`, `mouthFrownRight`
12. `mouthDimpleLeft`, `mouthDimpleRight`
13. `mouthStretchLeft`, `mouthStretchRight`
14. `mouthRollLower`, `mouthRollUpper`
15. `mouthShrugLower`, `mouthShrugUpper`
16. `mouthPressLeft`, `mouthPressRight`
17. `mouthLowerDownLeft`, `mouthLowerDownRight`
18. `mouthUpperUpLeft`, `mouthUpperUpRight`
19. `browDownLeft`, `browDownRight`, `browInnerUp`, `browOuterUpLeft`, `browOuterUpRight`
20. `cheekPuff`, `cheekSquintLeft`, `cheekSquintRight`
21. `noseSneerLeft`, `noseSneerRight`
22. `tongueOut`

### B. Hindi Lip-Sync Visemes (Oculus/OVR-compatible naming)
- `viseme_sil` (Silence / closed lips: म, ब, प rest)
- `viseme_aa` (Open vowel: अ, आ, ा)
- `viseme_ee` (Spread vowel: इ, ई, ए, ऐ)
- `viseme_uu` (Rounded vowel: उ, ऊ)
- `viseme_o` (Mid-round vowel: ओ, औ)
- `viseme_PP` (Bilabial: प, फ, ब, भ, म)
- `viseme_FF` (Labiodental: व, फ़)
- `viseme_TH` / `viseme_DD` (Dental / Alveolar: त, थ, द, ध, न, स, र, ल)
- `viseme_kk` (Velar / Retroflex: क, ख, ग, घ, ट, ठ, ड, ढ, ह)

> If a mesh lacks blendshapes, the renderer automatically falls back to driving the `"Mouth"` transform node's Y scale cleanly from real-time speech/TTS volume (`1.0x – 4.0x`).

---

## 5. Required Animation Clips (glTF Animation Names)

All transitions smoothly crossfade over `0.25s`.

| Clip Name | Loop? | Typical Duration | Trigger / Purpose |
| :--- | :--- | :--- | :--- |
| `Idle` | Yes | `3.0–5.0s` | Default gentle breathing, weight shift, blink-friendly stance |
| `IdleLook` / `Wave` | Once | `2.0–2.5s` | Idle variety look-around / greeting wave toward user |
| `Talk` | Yes | `2.0s` | Active speaking gesture while Gemini / Story TTS talks |
| `BellyTickle` / `Jump` | Once | `1.5–2.2s` | Playful belly tickle & giggle |
| `CrownAdjust` / `HeadTap` | Once | `1.5–2.0s` | Cute crown adjustment & shy smile |
| `HandClap` / `Spin` | Once | `1.6–2.4s` | Happy clap & playful wave on hand touch |
| `CheekBlush` | Once | `1.8s` | Gentle shy blush on cheek touch |
| `HeadBless` / `Namaste` | Once | `2.5–3.0s` | Serene blessing hand gesture & humble bow (`Feet`) |
| `Dance` | Yes (>=15s) | `4.0–16.0s` loop | Devotional joyful dance on double-tap or `"नाचो"` voice command |

All expressions must remain strictly respectful, gentle, and devotional (no hitting, falling, scolding, or mocking).
