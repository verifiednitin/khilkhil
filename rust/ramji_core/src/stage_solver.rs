pub const CROSSFADE_DURATION_SEC: f32 = 0.42;
pub const MAX_FRAME_STEP_SEC: f32 = 0.05;
pub const DEFAULT_CLIP_DURATION_SEC: f32 = 1.5;
pub const MIN_CLIP_DURATION_SEC: f32 = 0.05;
pub const MOUTH_ATTACK_SPEED: f32 = 20.0;
pub const MOUTH_RELEASE_SPEED: f32 = 11.0;
pub const MOUTH_ACTIVE_THRESHOLD: f32 = 0.018;
pub const MOUTH_MAX_EXTRA_SCALE_Y: f32 = 3.0;

/// Mood indices matching Kotlin LordRamRenderer.Mood
/// 0 = IDLE, 1 = LISTENING, 2 = SPEAKING, 3 = LAUGHING, 4 = BLESSING
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum StageMood {
    Idle = 0,
    Listening = 1,
    Speaking = 2,
    Laughing = 3,
    Blessing = 4,
}

impl StageMood {
    pub fn from_code(code: i32) -> Self {
        match code {
            1 => Self::Listening,
            2 => Self::Speaking,
            3 => Self::Laughing,
            4 => Self::Blessing,
            _ => Self::Idle,
        }
    }
}

/// Clip IDs mapped consistently between Rust StageSolver and Kotlin/Filament clip lookup.
#[repr(i32)]
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum StageClip {
    Idle = 0,
    LookAround = 1,
    Wave = 2,
    Nod = 3,
    TalkingGesture = 4,
    Laugh = 5,
    Blessing = 6,
    Dance = 7,
    DanceBhajan = 8,
    DanceFolk = 9,
}

#[derive(Debug, Clone)]
pub struct StageSolver {
    pub current_clip: StageClip,
    pub current_time_sec: f32,
    pub current_looping: bool,
    pub is_one_shot: bool,
    pub prev_clip: Option<StageClip>,
    pub prev_time_sec: f32,
    pub prev_looping: bool,
    pub crossfade_elapsed_sec: f32,
    pub mood: StageMood,
    pub is_dance_locked: bool,
    pub smoothed_voice_energy: f32,
    dance_cycle_index: usize,
    idle_gesture_index: usize,
    active_dance_clip: StageClip,
    clock_sec: f32,
    next_blink_at_sec: f32,
    next_idle_wave_at_sec: f32,
}

impl Default for StageSolver {
    fn default() -> Self {
        Self {
            current_clip: StageClip::Idle,
            current_time_sec: 0.0,
            current_looping: true,
            is_one_shot: false,
            prev_clip: None,
            prev_time_sec: 0.0,
            prev_looping: true,
            crossfade_elapsed_sec: 0.0,
            mood: StageMood::Idle,
            is_dance_locked: false,
            smoothed_voice_energy: 0.0,
            dance_cycle_index: 0,
            idle_gesture_index: 0,
            active_dance_clip: StageClip::Dance,
            clock_sec: 0.0,
            next_blink_at_sec: 2.8,
            next_idle_wave_at_sec: 14.5,
        }
    }
}

#[derive(Debug, Clone, Copy)]
pub struct SolvedFrame {
    pub current_clip_id: i32,
    pub current_time_sec: f32,
    pub prev_clip_id: i32, // -1 if none
    pub prev_time_sec: f32,
    pub crossfade_alpha: f32,
    pub mouth_scale_y: f32, // <= 1.0005 means inactive (null in Kotlin)
    pub blink_weight: f32,
    pub smile_weight: f32,
    pub blush_weight: f32,
    pub jaw_open_weight: f32,
    pub offset_y: f32,
    pub rot_x_deg: f32,
    pub rot_y_deg: f32,
    pub rot_z_deg: f32,
    pub scale_x: f32,
    pub scale_y: f32,
    pub scale_z: f32,
}

impl SolvedFrame {
    pub fn to_array(self) -> [f32; 17] {
        [
            self.current_clip_id as f32,
            self.current_time_sec,
            self.prev_clip_id as f32,
            self.prev_time_sec,
            self.crossfade_alpha,
            self.mouth_scale_y,
            self.blink_weight,
            self.smile_weight,
            self.blush_weight,
            self.jaw_open_weight,
            self.offset_y,
            self.rot_x_deg,
            self.rot_y_deg,
            self.rot_z_deg,
            self.scale_x,
            self.scale_y,
            self.scale_z,
        ]
    }
}

impl StageSolver {
    pub fn set_dancing(&mut self, dancing: bool) {
        if self.is_dance_locked == dancing {
            return;
        }
        self.is_dance_locked = dancing;
        if dancing {
            let order = [StageClip::Dance, StageClip::DanceFolk, StageClip::DanceBhajan];
            self.active_dance_clip = order[self.dance_cycle_index % order.len()];
            self.dance_cycle_index += 1;
            self.start_crossfade(self.active_dance_clip, true, false);
        } else if !self.is_one_shot {
            let rest = self.resting_clip_for(self.mood);
            self.start_crossfade(rest, true, false);
        }
    }

    pub fn set_mood(&mut self, mood: StageMood) {
        if self.mood == mood {
            return;
        }
        self.mood = mood;
        if self.is_dance_locked || self.is_one_shot {
            return;
        }
        let target = self.resting_clip_for(mood);
        if self.current_clip != target {
            self.start_crossfade(target, true, false);
        }
    }

    pub fn trigger_celebration_wave(&mut self) {
        if self.is_dance_locked {
            return;
        }
        self.start_crossfade(StageClip::Wave, false, true);
    }

    pub fn step(&mut self, dt_sec: f32, raw_voice_energy: f32, clip_duration_sec: f32) -> SolvedFrame {
        let dt = dt_sec.clamp(0.0, MAX_FRAME_STEP_SEC);
        self.clock_sec += dt;
        let dur = clip_duration_sec.max(MIN_CLIP_DURATION_SEC);

        self.current_time_sec += dt;
        if self.current_looping {
            self.current_time_sec %= dur;
            if !self.is_dance_locked
                && !self.is_one_shot
                && self.current_clip == StageClip::Idle
                && matches!(self.mood, StageMood::Idle | StageMood::Listening)
                && self.clock_sec >= self.next_idle_wave_at_sec
            {
                self.next_idle_wave_at_sec = self.clock_sec + 14.5;
                let opts = [StageClip::LookAround, StageClip::Wave, StageClip::Nod];
                let pick = opts[self.idle_gesture_index % opts.len()];
                self.idle_gesture_index += 1;
                self.start_crossfade(pick, false, true);
            }
        } else if self.current_time_sec >= dur {
            let rest = if self.is_dance_locked {
                self.active_dance_clip
            } else {
                self.resting_clip_for(self.mood)
            };
            self.start_crossfade(rest, true, false);
        }

        let mut alpha = 1.0_f32;
        if let Some(prev) = self.prev_clip {
            let prev_dur = DEFAULT_CLIP_DURATION_SEC;
            self.prev_time_sec += dt;
            self.prev_time_sec = if self.prev_looping {
                self.prev_time_sec % prev_dur
            } else {
                self.prev_time_sec.min(prev_dur)
            };
            self.crossfade_elapsed_sec += dt;
            let linear = (self.crossfade_elapsed_sec / CROSSFADE_DURATION_SEC).clamp(0.0, 1.0);
            alpha = linear * linear * (3.0 - 2.0 * linear);
            if linear >= 1.0 {
                self.prev_clip = None;
            }
            let _ = prev;
        }

        let clamped_energy = raw_voice_energy.clamp(0.0, 1.0);
        let rate = if clamped_energy >= self.smoothed_voice_energy {
            MOUTH_ATTACK_SPEED
        } else {
            MOUTH_RELEASE_SPEED
        };
        let blend = (dt * rate).clamp(0.0, 1.0);
        self.smoothed_voice_energy += (clamped_energy - self.smoothed_voice_energy) * blend;

        let mouth_active = matches!(self.mood, StageMood::Speaking | StageMood::Laughing)
            || self.smoothed_voice_energy > MOUTH_ACTIVE_THRESHOLD;
        let mouth_scale_y = if mouth_active {
            1.0 + (self.smoothed_voice_energy * MOUTH_MAX_EXTRA_SCALE_Y)
                .clamp(0.0, MOUTH_MAX_EXTRA_SCALE_Y)
        } else {
            1.0
        };

        let blink_weight = self.compute_blink_weight();
        let smile_weight = match self.mood {
            StageMood::Laughing => 0.92,
            StageMood::Blessing => 0.52,
            _ => 0.72,
        };
        let blush_weight = if self.mood == StageMood::Laughing {
            0.55
        } else {
            0.15
        };
        let jaw_open_weight = if mouth_active {
            (0.12 + self.smoothed_voice_energy * 0.85).clamp(0.0, 1.0)
        } else {
            0.0
        };

        let (offset_y, rot_x_deg, rot_y_deg, rot_z_deg, scale_x, scale_y, scale_z) =
            if self.is_dance_locked {
                let beat = (self.clock_sec * 7.2).sin();
                let half = (self.clock_sec * 3.6).sin();
                (
                    0.09 * beat.abs(),
                    5.0 * beat,
                    22.0 * half,
                    8.5 * half,
                    1.0 - 0.03 * beat,
                    1.0 + 0.055 * beat,
                    1.0 - 0.03 * beat,
                )
            } else if mouth_active || self.mood == StageMood::Speaking {
                let voice = self.smoothed_voice_energy;
                let talk_wave = (self.clock_sec * 11.0).sin();
                let nod = (self.clock_sec * 6.5).sin();
                (
                    0.015 * (0.5 + 0.5 * talk_wave) + voice * 0.045,
                    -3.0 * voice + 3.8 * voice * nod,
                    4.5 * (self.clock_sec * 2.4).sin(),
                    2.5 * voice * (self.clock_sec * 4.2).sin(),
                    1.0 - voice * 0.022 * talk_wave,
                    1.0 + voice * (0.045 + 0.025 * talk_wave),
                    1.0 + voice * (0.02 - 0.015 * talk_wave),
                )
            } else if self.mood == StageMood::Blessing {
                let glow = (self.clock_sec * 2.8).sin();
                (
                    0.04 + 0.018 * glow,
                    3.0 + 1.5 * (self.clock_sec * 2.0).sin(),
                    3.5 * (self.clock_sec * 1.6).sin(),
                    0.0,
                    1.0 + 0.01 * glow,
                    1.0 + 0.015 * glow,
                    1.0 + 0.01 * glow,
                )
            } else {
                let breath = (self.clock_sec * 2.2).sin();
                let sway = (self.clock_sec * 1.15).sin();
                let tilt_x = if self.mood == StageMood::Listening {
                    -3.5 + 1.0 * (self.clock_sec * 2.6).sin()
                } else {
                    0.8 * (self.clock_sec * 1.4).sin()
                };
                (
                    0.012 * (0.5 + 0.5 * breath),
                    tilt_x,
                    2.8 * sway,
                    1.2 * (self.clock_sec * 0.9).sin(),
                    1.0 - 0.006 * breath,
                    1.0 + 0.014 * breath,
                    1.0 - 0.006 * breath,
                )
            };

        SolvedFrame {
            current_clip_id: self.current_clip as i32,
            current_time_sec: self.current_time_sec,
            prev_clip_id: self.prev_clip.map(|c| c as i32).unwrap_or(-1),
            prev_time_sec: self.prev_time_sec,
            crossfade_alpha: alpha,
            mouth_scale_y,
            blink_weight,
            smile_weight,
            blush_weight,
            jaw_open_weight,
            offset_y,
            rot_x_deg,
            rot_y_deg,
            rot_z_deg,
            scale_x,
            scale_y,
            scale_z,
        }
    }

    fn resting_clip_for(&self, mood: StageMood) -> StageClip {
        match mood {
            StageMood::Speaking => StageClip::TalkingGesture,
            StageMood::Laughing => StageClip::Laugh,
            StageMood::Blessing => StageClip::Blessing,
            StageMood::Idle | StageMood::Listening => StageClip::Idle,
        }
    }

    fn start_crossfade(&mut self, next_clip: StageClip, looping: bool, one_shot: bool) {
        if self.current_clip == next_clip && !one_shot {
            self.current_looping = looping;
            self.is_one_shot = false;
            return;
        }
        self.prev_clip = Some(self.current_clip);
        self.prev_time_sec = self.current_time_sec;
        self.prev_looping = self.current_looping;
        self.crossfade_elapsed_sec = 0.0;

        self.current_clip = next_clip;
        self.current_time_sec = 0.0;
        self.current_looping = looping;
        self.is_one_shot = one_shot;
    }

    fn compute_blink_weight(&mut self) -> f32 {
        if self.clock_sec >= self.next_blink_at_sec + 0.24 {
            self.next_blink_at_sec = self.clock_sec + 4.6;
            return 0.0;
        }
        let elapsed = self.clock_sec - self.next_blink_at_sec;
        if elapsed < 0.0 {
            return 0.0;
        }
        let half = 0.12;
        let linear = if elapsed <= half {
            (elapsed / half).clamp(0.0, 1.0)
        } else {
            (1.0 - (elapsed - half) / half).clamp(0.0, 1.0)
        };
        linear * linear * (3.0 - 2.0 * linear)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn solver_transitions_smoothly_and_never_spins_360() {
        let mut solver = StageSolver::default();
        solver.set_dancing(true);
        for _ in 0..40 {
            let frame = solver.step(0.03, 0.7, 4.0);
            assert!(frame.rot_y_deg.abs() <= 25.0);
            assert!((0.0..=1.0).contains(&frame.crossfade_alpha));
            assert!((0.0..=1.0).contains(&frame.blink_weight));
        }
    }
}
