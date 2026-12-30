use std::time::{SystemTime, UNIX_EPOCH};

pub const MAX_MATH_GATE_ATTEMPTS: i32 = 3;
pub const MATH_GATE_LOCKOUT_SECONDS: i32 = 30;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct MathChallenge {
    pub a: i32,
    pub b: i32,
}

impl MathChallenge {
    pub fn expected_answer(self) -> i32 {
        self.a * self.b
    }
}

pub fn generate_challenge_from_seed(seed: u64) -> MathChallenge {
    // Strictly <= 10 multiplication tables (2..=10 x 2..=5) so parents solve mentally with ease.
    let mixed = seed
        .wrapping_mul(6364136223846793005)
        .wrapping_add(1442695040888963407);
    let a = 2 + ((mixed >> 16) % 9) as i32; // 2..=10
    let b = 2 + ((mixed >> 32) % 4) as i32; // 2..=5
    MathChallenge { a, b }
}

pub fn generate_challenge_now() -> MathChallenge {
    let nanos = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_nanos() as u64)
        .unwrap_or(1234567);
    generate_challenge_from_seed(nanos)
}

pub fn verify_multiplication_answer(a: i32, b: i32, user_answer: &str) -> bool {
    match user_answer.trim().parse::<i32>() {
        Ok(ans) => a > 0 && b > 0 && ans == a * b,
        Err(_) => false,
    }
}

pub fn compute_next_lockout(wrong_count: i32, now_ms: i64) -> (i32, i64, i32) {
    let next_wrong = wrong_count + 1;
    if next_wrong >= MAX_MATH_GATE_ATTEMPTS {
        let until_ms = now_ms + (MATH_GATE_LOCKOUT_SECONDS as i64) * 1000;
        (0, until_ms, MATH_GATE_LOCKOUT_SECONDS)
    } else {
        (next_wrong, 0, 0)
    }
}

pub fn lockout_remaining_seconds(lockout_until_ms: i64, now_ms: i64) -> i32 {
    if lockout_until_ms <= now_ms {
        0
    } else {
        ((lockout_until_ms - now_ms + 999) / 1000) as i32
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn math_gate_stays_within_table_of_10_and_locks_out_after_3_misses() {
        for s in 0..50u64 {
            let ch = generate_challenge_from_seed(s * 97 + 13);
            assert!((2..=10).contains(&ch.a));
            assert!((2..=5).contains(&ch.b));
            assert!(verify_multiplication_answer(
                ch.a,
                ch.b,
                &ch.expected_answer().to_string()
            ));
            assert!(!verify_multiplication_answer(ch.a, ch.b, "9999"));
        }
        let (w1, u1, s1) = compute_next_lockout(0, 1000);
        assert_eq!((w1, u1, s1), (1, 0, 0));
        let (w2, u2, s2) = compute_next_lockout(w1, 1000);
        assert_eq!((w2, u2, s2), (2, 0, 0));
        let (w3, u3, s3) = compute_next_lockout(w2, 1000);
        assert_eq!((w3, u3, s3), (0, 31_000, 30));
        assert_eq!(lockout_remaining_seconds(u3, 15_500), 16);
    }
}
