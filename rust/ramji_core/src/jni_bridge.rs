use std::ffi::{c_char, c_void, CStr, CString};
use std::ptr;
use std::sync::Mutex;

use crate::audio_dsp::{
    compute_pcm16_rms_le, condition_mic_pcm16_le, enhance_playback_pcm24k_le,
    synthesize_bhajan_pcm, synthesize_chime_pcm, PlaybackEchoWindow,
};
use crate::game_engine::CompanionBrain;
use crate::guardrails::{is_disallowed_topic, sanitize_spoken_prompt, POLITE_HINDI_REFUSAL};
use crate::intent_nlu::{classify_hindi_command, classify_yes_no_or_choice};
use crate::parent_gate::{
    compute_next_lockout, generate_challenge_now, lockout_remaining_seconds,
    verify_multiplication_answer,
};
use crate::stage_solver::{StageMood, StageSolver};

// C-compatible JNI primitive types
type Jint = i32;
type Jlong = i64;
type Jfloat = f32;
type Jboolean = u8;
type Jbyte = i8;
type Jshort = i16;
type Jsize = i32;
type Jobject = *mut c_void;
type Jstring = *mut c_void;
type JbyteArray = *mut c_void;
type JshortArray = *mut c_void;
type JfloatArray = *mut c_void;
type JintArray = *mut c_void;
type JniEnvPtr = *mut *const *const c_void;

// Verified indices from JDK 21 jni.h (struct JNINativeInterface_):
const IDX_NEW_STRING_UTF: usize = 167;
const IDX_GET_STRING_UTF_CHARS: usize = 169;
const IDX_RELEASE_STRING_UTF_CHARS: usize = 170;
const IDX_GET_ARRAY_LENGTH: usize = 171;
const IDX_NEW_BYTE_ARRAY: usize = 176;
const IDX_NEW_SHORT_ARRAY: usize = 178;
const IDX_NEW_INT_ARRAY: usize = 179;
const IDX_NEW_FLOAT_ARRAY: usize = 181;
const IDX_GET_BYTE_ARRAY_REGION: usize = 200;
const IDX_SET_BYTE_ARRAY_REGION: usize = 208;
const IDX_SET_SHORT_ARRAY_REGION: usize = 210;
const IDX_SET_INT_ARRAY_REGION: usize = 211;
const IDX_SET_FLOAT_ARRAY_REGION: usize = 213;

static ECHO_WINDOW: Mutex<Option<PlaybackEchoWindow>> = Mutex::new(None);
static BRAIN: Mutex<Option<CompanionBrain>> = Mutex::new(None);

fn with_echo<R>(f: impl FnOnce(&mut PlaybackEchoWindow) -> R) -> R {
    let mut guard = ECHO_WINDOW.lock().unwrap_or_else(|e| e.into_inner());
    let win = guard.get_or_insert_with(PlaybackEchoWindow::default);
    f(win)
}

fn with_brain<R>(f: impl FnOnce(&mut CompanionBrain) -> R) -> R {
    let mut guard = BRAIN.lock().unwrap_or_else(|e| e.into_inner());
    let brain = guard.get_or_insert_with(CompanionBrain::default);
    f(brain)
}

/// Converts standard Rust UTF-8 string into JNI Modified UTF-8 (MUTF-8) CString,
/// handling supplementary characters (emojis U+10000+) as UTF-16 surrogate pairs.
pub fn encode_mutf8(input: &str) -> CString {
    let mut bytes = Vec::with_capacity(input.len() + 8);
    for ch in input.chars() {
        let cp = ch as u32;
        if cp == 0 {
            bytes.push(0xC0);
            bytes.push(0x80);
        } else if cp <= 0x7F {
            bytes.push(cp as u8);
        } else if cp <= 0x7FF {
            bytes.push((0xC0 | ((cp >> 6) & 0x1F)) as u8);
            bytes.push((0x80 | (cp & 0x3F)) as u8);
        } else if cp <= 0xFFFF {
            bytes.push((0xE0 | ((cp >> 12) & 0x0F)) as u8);
            bytes.push((0x80 | ((cp >> 6) & 0x3F)) as u8);
            bytes.push((0x80 | (cp & 0x3F)) as u8);
        } else {
            let adjusted = cp - 0x10000;
            let high_surr = 0xD800 + ((adjusted >> 10) & 0x3FF);
            let low_surr = 0xDC00 + (adjusted & 0x3FF);
            for s in [high_surr, low_surr] {
                bytes.push((0xE0 | ((s >> 12) & 0x0F)) as u8);
                bytes.push((0x80 | ((s >> 6) & 0x3F)) as u8);
                bytes.push((0x80 | (s & 0x3F)) as u8);
            }
        }
    }
    // No interior 0x00 bytes exist in valid MUTF-8
    CString::new(bytes).unwrap_or_else(|_| CString::new("").unwrap())
}

/// Decodes JNI MUTF-8 raw bytes (handles 6-byte surrogate pairs & Devanagari UTF-8 cleanly).
pub fn decode_mutf8(raw: &[u8]) -> String {
    let mut u16_units = Vec::with_capacity(raw.len());
    let mut i = 0;
    while i < raw.len() {
        let b0 = raw[i];
        if b0 < 0x80 {
            u16_units.push(b0 as u16);
            i += 1;
        } else if (b0 & 0xE0) == 0xC0 && i + 1 < raw.len() {
            let b1 = raw[i + 1];
            let unit = (((b0 & 0x1F) as u16) << 6) | ((b1 & 0x3F) as u16);
            u16_units.push(unit);
            i += 2;
        } else if (b0 & 0xF0) == 0xE0 && i + 2 < raw.len() {
            let b1 = raw[i + 1];
            let b2 = raw[i + 2];
            let unit = (((b0 & 0x0F) as u16) << 12)
                | (((b1 & 0x3F) as u16) << 6)
                | ((b2 & 0x3F) as u16);
            u16_units.push(unit);
            i += 3;
        } else if (b0 & 0xF8) == 0xF0 && i + 3 < raw.len() {
            let b1 = raw[i + 1];
            let b2 = raw[i + 2];
            let b3 = raw[i + 3];
            let cp = (((b0 & 0x07) as u32) << 18)
                | (((b1 & 0x3F) as u32) << 12)
                | (((b2 & 0x3F) as u32) << 6)
                | ((b3 & 0x3F) as u32);
            if let Some(ch) = char::from_u32(cp) {
                let mut tmp = [0u16; 2];
                for u in ch.encode_utf16(&mut tmp) {
                    u16_units.push(*u);
                }
            }
            i += 4;
        } else {
            i += 1;
        }
    }
    String::from_utf16_lossy(&u16_units)
}

#[inline]
unsafe fn jni_fn(env: JniEnvPtr, index: usize) -> *const c_void {
    *(*env).add(index)
}

unsafe fn jstring_to_rust(env: JniEnvPtr, jstr: Jstring) -> String {
    if env.is_null() || jstr.is_null() {
        return String::new();
    }
    let get_chars: unsafe extern "C" fn(JniEnvPtr, Jstring, *mut Jboolean) -> *const c_char =
        std::mem::transmute(jni_fn(env, IDX_GET_STRING_UTF_CHARS));
    let rel_chars: unsafe extern "C" fn(JniEnvPtr, Jstring, *const c_char) =
        std::mem::transmute(jni_fn(env, IDX_RELEASE_STRING_UTF_CHARS));

    let ptr = get_chars(env, jstr, ptr::null_mut());
    if ptr.is_null() {
        return String::new();
    }
    let bytes = CStr::from_ptr(ptr).to_bytes();
    let decoded = decode_mutf8(bytes);
    rel_chars(env, jstr, ptr);
    decoded
}

unsafe fn rust_to_jstring(env: JniEnvPtr, s: &str) -> Jstring {
    if env.is_null() {
        return ptr::null_mut();
    }
    let new_str: unsafe extern "C" fn(JniEnvPtr, *const c_char) -> Jstring =
        std::mem::transmute(jni_fn(env, IDX_NEW_STRING_UTF));
    let cstr = encode_mutf8(s);
    new_str(env, cstr.as_ptr())
}

unsafe fn jbyte_array_to_vec(env: JniEnvPtr, arr: JbyteArray) -> Vec<u8> {
    if env.is_null() || arr.is_null() {
        return Vec::new();
    }
    let get_len: unsafe extern "C" fn(JniEnvPtr, JbyteArray) -> Jsize =
        std::mem::transmute(jni_fn(env, IDX_GET_ARRAY_LENGTH));
    let get_reg: unsafe extern "C" fn(JniEnvPtr, JbyteArray, Jsize, Jsize, *mut Jbyte) =
        std::mem::transmute(jni_fn(env, IDX_GET_BYTE_ARRAY_REGION));

    let len = get_len(env, arr);
    if len <= 0 {
        return Vec::new();
    }
    let mut buf = vec![0u8; len as usize];
    get_reg(env, arr, 0, len, buf.as_mut_ptr() as *mut Jbyte);
    buf
}

unsafe fn vec_to_jbyte_array(env: JniEnvPtr, data: &[u8]) -> JbyteArray {
    if env.is_null() {
        return ptr::null_mut();
    }
    let new_arr: unsafe extern "C" fn(JniEnvPtr, Jsize) -> JbyteArray =
        std::mem::transmute(jni_fn(env, IDX_NEW_BYTE_ARRAY));
    let set_reg: unsafe extern "C" fn(JniEnvPtr, JbyteArray, Jsize, Jsize, *const Jbyte) =
        std::mem::transmute(jni_fn(env, IDX_SET_BYTE_ARRAY_REGION));
    let len = data.len() as Jsize;
    let arr = new_arr(env, len);
    if !arr.is_null() && len > 0 {
        set_reg(env, arr, 0, len, data.as_ptr() as *const Jbyte);
    }
    arr
}

unsafe fn slice_to_jshort_array(env: JniEnvPtr, data: &[i16]) -> JshortArray {
    if env.is_null() {
        return ptr::null_mut();
    }
    let new_arr: unsafe extern "C" fn(JniEnvPtr, Jsize) -> JshortArray =
        std::mem::transmute(jni_fn(env, IDX_NEW_SHORT_ARRAY));
    let set_reg: unsafe extern "C" fn(JniEnvPtr, JshortArray, Jsize, Jsize, *const Jshort) =
        std::mem::transmute(jni_fn(env, IDX_SET_SHORT_ARRAY_REGION));
    let len = data.len() as Jsize;
    let arr = new_arr(env, len);
    if !arr.is_null() && len > 0 {
        set_reg(env, arr, 0, len, data.as_ptr());
    }
    arr
}

unsafe fn slice_to_jfloat_array(env: JniEnvPtr, data: &[f32]) -> JfloatArray {
    if env.is_null() {
        return ptr::null_mut();
    }
    let new_arr: unsafe extern "C" fn(JniEnvPtr, Jsize) -> JfloatArray =
        std::mem::transmute(jni_fn(env, IDX_NEW_FLOAT_ARRAY));
    let set_reg: unsafe extern "C" fn(JniEnvPtr, JfloatArray, Jsize, Jsize, *const Jfloat) =
        std::mem::transmute(jni_fn(env, IDX_SET_FLOAT_ARRAY_REGION));
    let len = data.len() as Jsize;
    let arr = new_arr(env, len);
    if !arr.is_null() && len > 0 {
        set_reg(env, arr, 0, len, data.as_ptr());
    }
    arr
}

unsafe fn slice_to_jint_array(env: JniEnvPtr, data: &[i32]) -> JintArray {
    if env.is_null() {
        return ptr::null_mut();
    }
    let new_arr: unsafe extern "C" fn(JniEnvPtr, Jsize) -> JintArray =
        std::mem::transmute(jni_fn(env, IDX_NEW_INT_ARRAY));
    let set_reg: unsafe extern "C" fn(JniEnvPtr, JintArray, Jsize, Jsize, *const Jint) =
        std::mem::transmute(jni_fn(env, IDX_SET_INT_ARRAY_REGION));
    let len = data.len() as Jsize;
    let arr = new_arr(env, len);
    if !arr.is_null() && len > 0 {
        set_reg(env, arr, 0, len, data.as_ptr());
    }
    arr
}

// ============================================================================
// JNI Exported Entrypoints for com.nitinindore99.balram.rust.RustCoreBridge
// ============================================================================

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEngineVersion(
    env: JniEnvPtr,
    _cls: Jobject,
) -> Jstring {
    rust_to_jstring(env, "ramji_core v3.0.0 (Rust Native DSP + Brain + NLU + 3D Solver)")
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeComputePcm16Rms(
    env: JniEnvPtr,
    _cls: Jobject,
    pcm_bytes: JbyteArray,
) -> Jfloat {
    let buf = jbyte_array_to_vec(env, pcm_bytes);
    compute_pcm16_rms_le(&buf)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEnhancePlaybackPcm24k(
    env: JniEnvPtr,
    _cls: Jobject,
    pcm_bytes: JbyteArray,
    boost: Jfloat,
) -> JbyteArray {
    let mut buf = jbyte_array_to_vec(env, pcm_bytes);
    enhance_playback_pcm24k_le(&mut buf, boost);
    vec_to_jbyte_array(env, &buf)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeConditionMicPcm16(
    env: JniEnvPtr,
    _cls: Jobject,
    pcm_bytes: JbyteArray,
    noise_gate: Jfloat,
) -> JbyteArray {
    let buf = jbyte_array_to_vec(env, pcm_bytes);
    let (cleaned, _rms) = condition_mic_pcm16_le(&buf, noise_gate);
    vec_to_jbyte_array(env, &cleaned)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeSynthesizeBhajan(
    env: JniEnvPtr,
    _cls: Jobject,
    sample_rate: Jint,
    duration_ms: Jint,
    bhajan_id: Jint,
    duck_for_vocals: Jboolean,
) -> JshortArray {
    let samples = synthesize_bhajan_pcm(sample_rate, duration_ms, bhajan_id, duck_for_vocals != 0);
    slice_to_jshort_array(env, &samples)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeSynthesizeChime(
    env: JniEnvPtr,
    _cls: Jobject,
    sample_rate: Jint,
    kind: Jint,
) -> JshortArray {
    let samples = synthesize_chime_pcm(sample_rate, kind);
    slice_to_jshort_array(env, &samples)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEchoRecordChunk(
    _env: JniEnvPtr,
    _cls: Jobject,
    duration_ms: Jlong,
    tail_guard_ms: Jlong,
    now_ms: Jlong,
) {
    with_echo(|w| w.record_audio_chunk(duration_ms, tail_guard_ms, now_ms));
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEchoMarkExternal(
    _env: JniEnvPtr,
    _cls: Jobject,
    duration_ms: Jlong,
    now_ms: Jlong,
) {
    with_echo(|w| w.mark_external_playback(duration_ms, now_ms));
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEchoIsPlaying(
    _env: JniEnvPtr,
    _cls: Jobject,
    now_ms: Jlong,
) -> Jboolean {
    if with_echo(|w| w.is_audio_playing(now_ms)) {
        1
    } else {
        0
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEchoIsBusy(
    _env: JniEnvPtr,
    _cls: Jobject,
    now_ms: Jlong,
) -> Jboolean {
    if with_echo(|w| w.is_busy(now_ms)) {
        1
    } else {
        0
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeEchoReset(
    _env: JniEnvPtr,
    _cls: Jobject,
) {
    with_echo(|w| w.reset());
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeClassifyIntent(
    env: JniEnvPtr,
    _cls: Jobject,
    spoken: Jstring,
) -> Jint {
    let s = jstring_to_rust(env, spoken);
    classify_hindi_command(&s) as Jint
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeClassifyChoice(
    env: JniEnvPtr,
    _cls: Jobject,
    spoken: Jstring,
) -> Jint {
    let s = jstring_to_rust(env, spoken);
    classify_yes_no_or_choice(&s).unwrap_or(-1)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeIsDisallowedTopic(
    env: JniEnvPtr,
    _cls: Jobject,
    spoken: Jstring,
) -> Jboolean {
    let s = jstring_to_rust(env, spoken);
    if is_disallowed_topic(&s) {
        1
    } else {
        0
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeSanitizePrompt(
    env: JniEnvPtr,
    _cls: Jobject,
    spoken: Jstring,
) -> Jstring {
    let s = jstring_to_rust(env, spoken);
    rust_to_jstring(env, &sanitize_spoken_prompt(&s))
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativePoliteRefusalHindi(
    env: JniEnvPtr,
    _cls: Jobject,
) -> Jstring {
    rust_to_jstring(env, POLITE_HINDI_REFUSAL)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainSetChildName(
    env: JniEnvPtr,
    _cls: Jobject,
    name: Jstring,
) {
    let s = jstring_to_rust(env, name);
    with_brain(|b| b.set_child_name(&s));
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainGetWelcomeLine(
    env: JniEnvPtr,
    _cls: Jobject,
    hour_24: Jint,
) -> Jstring {
    let line = with_brain(|b| b.build_welcome_greeting(hour_24));
    rust_to_jstring(env, &line)
}

/// Returns a delimiter-separated response packet:
/// "<moodCode>|<awardedStar:0/1>|<triggerDance:0/1>|<triggerStory:0/1>|<totalStars>|<extractedName>|<replyHindi>"
#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainProcessTurn(
    env: JniEnvPtr,
    _cls: Jobject,
    spoken: Jstring,
) -> Jstring {
    let text = jstring_to_rust(env, spoken);
    let intent = classify_hindi_command(&text);
    let out = with_brain(|b| b.process_spoken_turn(&text, intent));
    let packet = format!(
        "{}|{}|{}|{}|{}|{}|{}",
        out.mood_code,
        if out.awarded_star { 1 } else { 0 },
        if out.trigger_dance { 1 } else { 0 },
        if out.trigger_story { 1 } else { 0 },
        out.total_stars,
        out.extracted_name.unwrap_or_default().replace('|', " "),
        out.reply_hindi.replace('|', " "),
    );
    rust_to_jstring(env, &packet)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainStartQuiz(
    env: JniEnvPtr,
    _cls: Jobject,
) -> Jstring {
    let out = with_brain(|b| b.start_next_quiz());
    rust_to_jstring(env, &out.reply_hindi)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainRecordStory(
    _env: JniEnvPtr,
    _cls: Jobject,
) {
    with_brain(|b| b.record_story_started());
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeBrainStatsJson(
    env: JniEnvPtr,
    _cls: Jobject,
) -> Jstring {
    let json = with_brain(|b| b.stats_json());
    rust_to_jstring(env, &json)
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeGenerateMathChallenge(
    env: JniEnvPtr,
    _cls: Jobject,
) -> JintArray {
    let ch = generate_challenge_now();
    slice_to_jint_array(env, &[ch.a, ch.b])
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeVerifyMathChallenge(
    env: JniEnvPtr,
    _cls: Jobject,
    a: Jint,
    b: Jint,
    answer: Jstring,
) -> Jboolean {
    let ans = jstring_to_rust(env, answer);
    if verify_multiplication_answer(a, b, &ans) {
        1
    } else {
        0
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeComputeLockoutStep(
    env: JniEnvPtr,
    _cls: Jobject,
    wrong_count: Jint,
    now_ms: Jlong,
) -> JintArray {
    let (next_wrong, until_ms, lockout_sec) = compute_next_lockout(wrong_count, now_ms);
    let rem = lockout_remaining_seconds(until_ms, now_ms);
    slice_to_jint_array(env, &[next_wrong, lockout_sec, rem])
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageCreate(
    _env: JniEnvPtr,
    _cls: Jobject,
) -> Jlong {
    Box::into_raw(Box::new(StageSolver::default())) as Jlong
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageDestroy(
    _env: JniEnvPtr,
    _cls: Jobject,
    handle: Jlong,
) {
    if handle != 0 {
        drop(Box::from_raw(handle as *mut StageSolver));
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageSetMood(
    _env: JniEnvPtr,
    _cls: Jobject,
    handle: Jlong,
    mood_code: Jint,
) {
    if handle != 0 {
        let solver = &mut *(handle as *mut StageSolver);
        solver.set_mood(StageMood::from_code(mood_code));
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageSetDancing(
    _env: JniEnvPtr,
    _cls: Jobject,
    handle: Jlong,
    dancing: Jboolean,
) {
    if handle != 0 {
        let solver = &mut *(handle as *mut StageSolver);
        solver.set_dancing(dancing != 0);
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageTriggerWave(
    _env: JniEnvPtr,
    _cls: Jobject,
    handle: Jlong,
) {
    if handle != 0 {
        let solver = &mut *(handle as *mut StageSolver);
        solver.trigger_celebration_wave();
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_com_nitinindore99_balram_rust_RustCoreBridge_nativeStageStep(
    env: JniEnvPtr,
    _cls: Jobject,
    handle: Jlong,
    dt_sec: Jfloat,
    raw_energy: Jfloat,
    clip_duration_sec: Jfloat,
) -> JfloatArray {
    let packet = if handle != 0 {
        let solver = &mut *(handle as *mut StageSolver);
        solver.step(dt_sec, raw_energy, clip_duration_sec).to_array()
    } else {
        StageSolver::default()
            .step(dt_sec, raw_energy, clip_duration_sec)
            .to_array()
    };
    slice_to_jfloat_array(env, &packet)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mutf8_roundtrips_hindi_and_emojis() {
        let original = "जय श्री राम 🙏✨ आरव!";
        let encoded = encode_mutf8(original);
        let decoded = decode_mutf8(encoded.as_bytes());
        assert_eq!(decoded, original);
    }
}
