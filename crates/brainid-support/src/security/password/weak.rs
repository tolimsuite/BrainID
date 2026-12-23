use std::collections::HashSet;
use std::sync::OnceLock;

const DICTIONARY: &str = include_str!(concat!(
    env!("CARGO_MANIFEST_DIR"),
    "/resources/dictionaries/10k-most-common.txt"
));

pub trait PasswordWeakLib {
    fn word_list(&self) -> Vec<String>;
    fn word_exists(&self, word: &str) -> bool;
}

fn words() -> &'static HashSet<&'static str> {
    static WORDS: OnceLock<HashSet<&'static str>> = OnceLock::new();
    WORDS.get_or_init(|| {
        DICTIONARY
            .lines()
            .filter(|line| !line.trim().is_empty())
            .collect()
    })
}

fn legacy_string_hash(value: &str) -> u32 {
    let mut hash: u32 = 0;
    for unit in value.encode_utf16() {
        hash = hash.wrapping_mul(31).wrapping_add(u32::from(unit));
    }
    hash
}

fn legacy_spread(hash: u32) -> u32 {
    hash ^ (hash >> 16)
}

fn legacy_hash_set_order(lines: impl Iterator<Item = &'static str>) -> Vec<&'static str> {
    let mut capacity = 16usize;
    let mut threshold = capacity - (capacity >> 2);
    let mut buckets: Vec<Vec<&'static str>> = vec![Vec::new(); capacity];
    let mut size = 0usize;
    for line in lines {
        let index = legacy_spread(legacy_string_hash(line)) as usize & (capacity - 1);
        if buckets[index].contains(&line) {
            continue;
        }
        buckets[index].push(line);
        size += 1;
        if size > threshold {
            capacity *= 2;
            threshold = capacity - (capacity >> 2);
            let mut next: Vec<Vec<&'static str>> = vec![Vec::new(); capacity];
            for bucket in buckets {
                for item in bucket {
                    let index = legacy_spread(legacy_string_hash(item)) as usize & (capacity - 1);
                    next[index].push(item);
                }
            }
            buckets = next;
        }
    }
    buckets.into_iter().flatten().collect()
}

fn ordered_words() -> &'static [&'static str] {
    static ORDERED: OnceLock<Vec<&'static str>> = OnceLock::new();
    ORDERED.get_or_init(|| {
        legacy_hash_set_order(DICTIONARY.lines().filter(|line| !line.trim().is_empty()))
    })
}

#[derive(Debug, Clone, Copy, Default)]
pub struct DefaultPasswordWeakLib;

impl DefaultPasswordWeakLib {
    pub fn new() -> Self {
        Self
    }
}

pub type DefaultPasswordWeakLibImpl = DefaultPasswordWeakLib;

impl PasswordWeakLib for DefaultPasswordWeakLib {
    fn word_list(&self) -> Vec<String> {
        ordered_words()
            .iter()
            .map(|word| (*word).to_string())
            .collect()
    }

    fn word_exists(&self, word: &str) -> bool {
        words().contains(word)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn loads_weak_password_dictionary() {
        let library = DefaultPasswordWeakLib::new();
        assert!(library.word_exists("password"));
        assert!(!library.word_exists("not-a-common-password-42"));
        assert_eq!(library.word_list().len(), 10_000);
    }
}
