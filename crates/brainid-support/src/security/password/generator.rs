use rand::RngExt;
use rand::seq::SliceRandom;

use crate::security::password::PasswordGenerator;

const UPPERCASE: &[u8] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZ";
const LOWERCASE: &[u8] = b"abcdefghijklmnopqrstuvwxyz";
const DIGITS: &[u8] = b"0123456789";
const PASSWORD_LENGTH: usize = 10;
const MINIMUM_PER_CLASS: usize = 2;

#[derive(Debug, Clone, Copy, Default)]
pub struct DefaultPasswordGenerator;

impl DefaultPasswordGenerator {
    pub fn new() -> Self {
        Self
    }
}

impl PasswordGenerator for DefaultPasswordGenerator {
    fn generate_password(&self) -> String {
        let mut rng = rand::rng();
        let mut characters: Vec<char> = Vec::with_capacity(PASSWORD_LENGTH);
        for pool in [UPPERCASE, LOWERCASE, DIGITS] {
            for _ in 0..MINIMUM_PER_CLASS {
                let index = rng.random_range(0..pool.len());
                characters.push(char::from(pool[index]));
            }
        }
        let pools = [UPPERCASE, LOWERCASE, DIGITS];
        while characters.len() < PASSWORD_LENGTH {
            let pool = pools[rng.random_range(0..pools.len())];
            let index = rng.random_range(0..pool.len());
            characters.push(char::from(pool[index]));
        }
        characters.shuffle(&mut rng);
        characters.into_iter().collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generates_ten_character_passwords_meeting_every_class() {
        let generator = DefaultPasswordGenerator::new();
        for _ in 0..32 {
            let password = generator.generate_password();
            assert_eq!(password.chars().count(), 10);
            assert!(
                password
                    .chars()
                    .filter(|ch| ch.is_ascii_uppercase())
                    .count()
                    >= 2
            );
            assert!(
                password
                    .chars()
                    .filter(|ch| ch.is_ascii_lowercase())
                    .count()
                    >= 2
            );
            assert!(password.chars().filter(|ch| ch.is_ascii_digit()).count() >= 2);
            assert!(password.chars().all(|ch| ch.is_ascii_alphanumeric()));
        }
    }
}
