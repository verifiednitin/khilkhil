use std::f64::consts::PI;

/// Tracks cumulative audio playback end timestamp WITHOUT compounding tail guards across chunks.
#[derive(Debug, Default, Clone)]
pub struct PlaybackEchoWindow {
    playback_ends_at_ms: i64,
    tail_guard_until_ms: i64,
}

impl PlaybackEchoWindow {
    pub fn record_audio_chunk(&mut self, duration_ms: i64, tail_guard_ms: i64, now_ms: i64) {
        let dur = duration_ms.max(0);
        let guard = tail_guard_ms.max(0);
        let stream_start = self.playback_ends_at_ms.max(now_ms);
        self.playback_ends_at_ms = stream_start + dur;
        self.tail_guard_until_ms = self.playback_ends_at_ms + guard;
    }

    pub fn mark_external_playback(&mut self, duration_ms: i64, now_ms: i64) {
        let until = now_ms + duration_ms.max(0);
        if until > self.playback_ends_at_ms {
            self.playback_ends_at_ms = until;
        }
        if until > self.tail_guard_until_ms {
            self.tail_guard_until_ms = until;
        }
    }

    pub fn is_audio_playing(&self, now_ms: i64) -> bool {
        now_ms < self.playback_ends_at_ms
    }

    pub fn is_busy(&self, now_ms: i64) -> bool {
        now_ms < self.tail_guard_until_ms
    }

    pub fn reset(&mut self) {
        self.playback_ends_at_ms = 0;
        self.tail_guard_until_ms = 0;
    }
}

/// Computes normalized RMS energy [0.0, 1.0] from 16-bit little-endian signed PCM bytes.
pub fn compute_pcm16_rms_le(pcm_le: &[u8]) -> f32 {
    let sample_count = pcm_le.len() / 2;
    if sample_count == 0 {
        return 0.0;
    }
    let mut sum_sq: f64 = 0.0;
    for chunk in pcm_le.chunks_exact(2) {
        let s = i16::from_le_bytes([chunk[0], chunk[1]]) as f64 / 32768.0;
        sum_sq += s * s;
    }
    let rms = (sum_sq / sample_count as f64).sqrt();
    (rms * 3.4).min(1.0) as f32
}

/// Softly enhances loudspeaker playback clarity with clean gentle gain + peak soft-clipper.
pub fn enhance_playback_pcm24k_le(pcm_le: &mut [u8], boost: f32) {
    let safe_boost = boost.clamp(0.5, 2.2) as f64;
    for chunk in pcm_le.chunks_exact_mut(2) {
        let raw = i16::from_le_bytes([chunk[0], chunk[1]]) as f64 / 32768.0;
        let amplified = raw * safe_boost;
        let soft_limited = (amplified * 1.1).tanh() / 1.1_f64.tanh();
        let out = (soft_limited * 32767.0).round().clamp(-32767.0, 32767.0) as i16;
        let bytes = out.to_le_bytes();
        chunk[0] = bytes[0];
        chunk[1] = bytes[1];
    }
}

/// Applies gentle noise gate + DC offset removal to captured 16kHz mic PCM before uploading.
pub fn condition_mic_pcm16_le(pcm_le: &[u8], noise_gate: f32) -> (Vec<u8>, f32) {
    let sample_count = pcm_le.len() / 2;
    if sample_count == 0 {
        return (Vec::new(), 0.0);
    }
    let rms = compute_pcm16_rms_le(pcm_le);
    let mut out = Vec::with_capacity(pcm_le.len());
    let gate_atten = if rms < noise_gate { 0.20 } else { 1.0 };

    let mut mean: f64 = 0.0;
    for c in pcm_le.chunks_exact(2) {
        mean += i16::from_le_bytes([c[0], c[1]]) as f64;
    }
    mean /= sample_count as f64;

    for c in pcm_le.chunks_exact(2) {
        let centered = (i16::from_le_bytes([c[0], c[1]]) as f64 - mean) * gate_atten;
        let clamped = centered.round().clamp(-32767.0, 32767.0) as i16;
        out.extend_from_slice(&clamped.to_le_bytes());
    }
    (out, rms)
}

/// Generates soft devotional bansuri + tanpura drone + wooden taal accompaniment for Bhajan dance.
/// `bhajan_id`: 0 = Raghupati Raghav, 1 = Achyutam Keshavam, 2 = Mangal Bhavan.
pub fn synthesize_bhajan_pcm(
    sample_rate: i32,
    duration_ms: i32,
    bhajan_id: i32,
    duck_for_vocals: bool,
) -> Vec<i16> {
    let sr = sample_rate.clamp(8_000, 48_000) as usize;
    let total_samples = ((sr as u64 * duration_ms.clamp(1000, 30_000) as u64) / 1000) as usize;
    let mut pcm = vec![0i16; total_samples];

    // Rag Pahadi / Bilawal warm devotional frequencies (Sa = 261.63 Hz C4)
    let raghupati: &[f64] = &[
        261.63, 293.66, 329.63, 392.00, 392.00, 329.63, 293.66, 261.63,
        349.23, 329.63, 293.66, 261.63, 293.66, 329.63, 293.66, 261.63,
    ];
    let achyutam: &[f64] = &[
        261.63, 261.63, 329.63, 392.00, 440.00, 392.00, 329.63, 293.66,
        293.66, 329.63, 349.23, 329.63, 293.66, 261.63, 261.63, 246.94,
    ];
    let mangal: &[f64] = &[
        261.63, 293.66, 329.63, 349.23, 392.00, 440.00, 392.00, 349.23,
        329.63, 293.66, 329.63, 392.00, 329.63, 293.66, 261.63, 261.63,
    ];

    let melody = match bhajan_id.rem_euclid(3) {
        1 => achyutam,
        2 => mangal,
        _ => raghupati,
    };

    let beat_sec = 0.50;
    let total_sec = total_samples as f64 / sr as f64;
    let master_gain = if duck_for_vocals { 0.22 } else { 0.44 };

    let mut phase_flute = 0.0_f64;
    let mut phase_tanpura_sa = 0.0_f64;
    let mut phase_tanpura_pa = 0.0_f64;

    for (i, sample_slot) in pcm.iter_mut().enumerate() {
        let t = i as f64 / sr as f64;
        let beat_idx = (t / beat_sec) as usize;
        let beat_pos = (t % beat_sec) / beat_sec;
        let f_note = melody[beat_idx % melody.len()];

        // Smooth glide-friendly flute synthesis
        phase_flute += 2.0 * PI * f_note / sr as f64;
        phase_tanpura_sa += 2.0 * PI * 130.81 / sr as f64;
        phase_tanpura_pa += 2.0 * PI * 196.00 / sr as f64;

        let vibrato = 1.0 + 0.006 * (2.0 * PI * 4.5 * t).sin();
        let note_env = (beat_pos * 10.0).min(1.0) * ((-beat_pos * 1.4).exp());
        let flute = ((phase_flute * vibrato).sin() * 0.78 + (phase_flute * 2.0).sin() * 0.14)
            * note_env
            * 0.56;

        let tanpura =
            (phase_tanpura_sa.sin() * 0.65 + phase_tanpura_pa.sin() * 0.35) * 0.18;

        // Warm soft wooden dholak pulse (low bass thump, never shrill spikes!)
        let dholak = if beat_idx % 2 == 0 {
            (2.0 * PI * 98.0 * beat_pos * beat_sec).sin() * (-beat_pos * 18.0).exp() * 0.22
        } else {
            (2.0 * PI * 147.0 * beat_pos * beat_sec).sin() * (-beat_pos * 22.0).exp() * 0.14
        };

        let fade_in = (t / 0.35).min(1.0);
        let fade_out = ((total_sec - t) / 0.55).clamp(0.0, 1.0);
        let mixed = (flute + tanpura + dholak) * fade_in * fade_out * master_gain;
        *sample_slot = (mixed * 32767.0).round().clamp(-32767.0, 32767.0) as i16;
    }

    pcm
}

/// Generates soft warm chimes (0 = joyful bell, 1 = golden star chime, 2 = calm intro chord).
pub fn synthesize_chime_pcm(sample_rate: i32, kind: i32) -> Vec<i16> {
    let sr = sample_rate.clamp(8_000, 48_000) as usize;
    let duration_sec = match kind {
        1 => 0.75,
        2 => 0.52,
        _ => 0.45,
    };
    let n = (sr as f64 * duration_sec) as usize;
    let mut pcm = vec![0i16; n];

    let notes: &[f64] = match kind {
        1 => &[523.25, 659.25, 783.99, 1046.50],
        2 => &[392.00, 493.88, 587.33],
        _ => &[523.25, 659.25, 783.99],
    };

    for (i, slot) in pcm.iter_mut().enumerate() {
        let t = i as f64 / sr as f64;
        let mut mix = 0.0;
        for (idx, &freq) in notes.iter().enumerate() {
            let offset = idx as f64 * 0.065;
            if t >= offset {
                let dt = t - offset;
                let env = (-dt * 7.2).exp() * (1.0 - (-dt * 140.0).exp());
                mix += (2.0 * PI * freq * dt).sin() * env * 0.22;
            }
        }
        *slot = (mix * 32767.0).round().clamp(-32767.0, 32767.0) as i16;
    }
    pcm
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn echo_window_does_not_stack_tail_guards() {
        let mut win = PlaybackEchoWindow::default();
        let t0 = 5_000;
        for _ in 0..40 {
            win.record_audio_chunk(60, 220, t0);
        }
        assert!(win.is_audio_playing(t0 + 2_300));
        assert!(!win.is_audio_playing(t0 + 2_410));
        assert!(win.is_busy(t0 + 2_550));
        assert!(!win.is_busy(t0 + 2_650));
    }

    #[test]
    fn bhajan_and_chime_synthesis_produce_bounded_audio() {
        let ducked = synthesize_bhajan_pcm(24_000, 2000, 0, true);
        let full = synthesize_bhajan_pcm(24_000, 2000, 0, false);
        assert_eq!(ducked.len(), 48_000);
        let peak_ducked = ducked.iter().map(|s| s.unsigned_abs()).max().unwrap_or(0);
        let peak_full = full.iter().map(|s| s.unsigned_abs()).max().unwrap_or(0);
        assert!(peak_ducked > 500 && peak_ducked < peak_full);

        let chime = synthesize_chime_pcm(24_000, 1);
        assert!(!chime.is_empty());
        assert!(chime.iter().any(|&s| s.abs() > 1000));
    }
}
