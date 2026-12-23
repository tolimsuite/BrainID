use std::sync::OnceLock;

use crate::exception::BrainIdException;
use crate::i18n::Messages;
use crate::security::password::PasswordValidator;
use crate::security::password::exception::password_invalid;

const SEQUENCE_LENGTH: usize = 5;

type CharacterSequence = Vec<Vec<char>>;
type SequenceSet = Vec<CharacterSequence>;

fn rows(forms: &[&str]) -> CharacterSequence {
    forms.iter().map(|form| form.chars().collect()).collect()
}

fn sequence_sets() -> &'static [SequenceSet] {
    static SETS: OnceLock<Vec<SequenceSet>> = OnceLock::new();
    SETS.get_or_init(|| {
        let alphabetical = vec![rows(&[
            "abcdefghijklmnopqrstuvwxyz",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
        ])];
        let numerical = vec![rows(&["0123456789"])];
        let qwerty = vec![
            rows(&[
                "`1234567890-=",
                "~!@#$%^&*()_+",
                "\u{0}\u{a1}\u{2122}\u{a3}\u{a2}\u{221e}\u{a7}\u{b6}\u{2022}\u{aa}\u{ba}\u{2013}\u{2260}",
                "\u{60}\u{2044}\u{20ac}\u{2039}\u{203a}\u{fb01}\u{fb02}\u{2021}\u{b0}\u{b7}\u{201a}\u{2014}\u{b1}",
            ]),
            rows(&[
                "qwertyuiop[]\\",
                "QWERTYUIOP{}|",
                "\u{153}\u{2211}\u{0}\u{ae}\u{2020}\u{a5}\u{0}\u{0}\u{f8}\u{3c0}\u{201c}\u{2018}\u{ab}",
                "\u{152}\u{201e}\u{b4}\u{2030}\u{2c7}\u{c1}\u{a8}\u{2c6}\u{d8}\u{220f}\u{201d}\u{2019}\u{bb}",
            ]),
            rows(&[
                "asdfghjkl;'",
                "ASDFGHJKL:\"",
                "\u{e5}\u{df}\u{2202}\u{192}\u{a9}\u{2d9}\u{2206}\u{2da}\u{ac}\u{2026}\u{e6}",
                "\u{c5}\u{cd}\u{ce}\u{cf}\u{2dd}\u{d3}\u{d4}\u{f8ff}\u{d2}\u{da}\u{c6}",
            ]),
            rows(&[
                "zxcvbnm,./",
                "ZXCVBNM<>?",
                "\u{3a9}\u{2248}\u{e7}\u{221a}\u{222b}\u{0}\u{b5}\u{2264}\u{2265}\u{f7}",
                "\u{b8}\u{2db}\u{c7}\u{25ca}\u{131}\u{2dc}\u{c2}\u{af}\u{2d8}\u{bf}",
            ]),
        ];
        vec![alphabetical, numerical, qwerty]
    })
}

fn position_of(sequence: &CharacterSequence, character: char) -> i32 {
    if sequence.is_empty() {
        return -1;
    }
    for index in 0..sequence[0].len() {
        if sequence
            .iter()
            .any(|form| form.get(index) == Some(&character))
        {
            return index as i32;
        }
    }
    -1
}

fn contains_illegal_sequence(password: &str) -> bool {
    let mut characters: Vec<char> = password.chars().collect();
    characters.push('\u{ffff}');
    for set in sequence_sets() {
        for sequence in set {
            let mut direction = 0i32;
            let mut previous_position = -1i32;
            let mut matched: Vec<char> = Vec::new();
            for character in &characters {
                let position = position_of(sequence, *character);
                let difference = if position < 0 || previous_position < 0 {
                    0
                } else {
                    position - previous_position
                };
                if difference != direction && matched.len() >= SEQUENCE_LENGTH {
                    return true;
                }
                if difference == 1 || difference == -1 {
                    if difference != direction {
                        let last = matched.last().copied();
                        matched.clear();
                        if let Some(character) = last {
                            matched.push(character);
                        }
                        direction = difference;
                    }
                } else {
                    matched.clear();
                    direction = 0;
                }
                matched.push(*character);
                previous_position = position;
            }
        }
    }
    false
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub struct PasswordIllegalSequenceValidator {
    enabled: bool,
}

impl PasswordIllegalSequenceValidator {
    pub fn new(enabled: bool) -> Self {
        Self { enabled }
    }

    pub fn enabled(&self) -> bool {
        self.enabled
    }
}

impl PasswordValidator for PasswordIllegalSequenceValidator {
    fn validate(&self, password: &str) -> Result<(), BrainIdException> {
        if !self.enabled {
            return Ok(());
        }
        if contains_illegal_sequence(password) {
            return Err(password_invalid(Messages::get0(
                "error.support.password.illegal_sequence",
            )));
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_alphabetical_numerical_and_keyboard_sequences() {
        let validator = PasswordIllegalSequenceValidator::new(true);
        assert!(validator.validate("abcde").is_err());
        for password in [
            "abcdef", "abcde", "edcba", "ABCDE", "12345", "54321", "qwert", "QWERT", "asdfg",
            "zxcvb",
        ] {
            assert!(
                validator.validate(password).is_err(),
                "expected {password} to fail"
            );
        }
        assert!(validator.validate("abcd").is_ok());
        assert!(validator.validate("1q2w3").is_ok());
        assert!(validator.validate("Abc123!").is_ok());
    }

    #[test]
    fn skips_when_disabled() {
        let validator = PasswordIllegalSequenceValidator::new(false);
        assert!(validator.validate("abcdef").is_ok());
    }

    #[test]
    fn sequence_forms_have_equal_lengths() {
        for set in sequence_sets() {
            for sequence in set {
                let expected = sequence[0].len();
                assert!(sequence.iter().all(|form| form.len() == expected));
            }
        }
    }
}
