use std::collections::HashMap;

pub const SPLIT_DEFAULT: &str = ",";

pub fn byte_to_hex_string(bytes: &[u8]) -> String {
    let mut result = String::with_capacity(bytes.len() * 2);
    for byte in bytes {
        result.push_str(&format!("{byte:02X}"));
    }
    result
}

pub fn hex_string_to_bytes(hex_string: &str) -> Option<Vec<u8>> {
    if hex_string.is_empty() || !hex_string.len().is_multiple_of(2) {
        return None;
    }
    let bytes = hex_string.as_bytes();
    let mut result = Vec::with_capacity(bytes.len() / 2);
    for pair in bytes.chunks(2) {
        let high = hex_value(pair[0])?;
        let low = hex_value(pair[1])?;
        result.push((high << 4) | low);
    }
    Some(result)
}

fn hex_value(byte: u8) -> Option<u8> {
    match byte {
        b'0'..=b'9' => Some(byte - b'0'),
        b'a'..=b'f' => Some(byte - b'a' + 10),
        b'A'..=b'F' => Some(byte - b'A' + 10),
        _ => None,
    }
}

pub fn replace_blank(value: &str) -> String {
    value
        .chars()
        .filter(|character| {
            !matches!(
                character,
                ' ' | '\t' | '\n' | '\u{000B}' | '\u{000C}' | '\r'
            )
        })
        .collect()
}

pub fn statistics_char_count(value: &str) -> HashMap<char, usize> {
    let mut counts = HashMap::new();
    for character in value.chars() {
        *counts.entry(character).or_insert(0) += 1;
    }
    counts
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_bytes_to_hex_and_back() {
        let bytes = [0u8, 0x1f, 0xff];
        assert_eq!(byte_to_hex_string(&bytes), "001FFF");
        assert_eq!(hex_string_to_bytes("001fff").unwrap(), bytes);
        assert!(hex_string_to_bytes("").is_none());
        assert!(hex_string_to_bytes("0").is_none());
        assert!(hex_string_to_bytes("zz").is_none());
    }

    #[test]
    fn removes_whitespace_and_counts_characters() {
        assert_eq!(replace_blank(" a b\tc\n"), "abc");
        let counts = statistics_char_count("aab");
        assert_eq!(counts.get(&'a'), Some(&2));
        assert_eq!(counts.get(&'b'), Some(&1));
    }
}
