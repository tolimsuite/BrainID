fn is_blank(value: &str) -> bool {
    value.chars().all(char::is_whitespace)
}

fn is_word(character: char) -> bool {
    character.is_ascii_alphanumeric() || character == '_'
}

fn left_pad(value: &str, length: usize) -> String {
    let count = value.chars().count();
    if count >= length {
        return value.to_string();
    }
    let mut padded = "*".repeat(length - count);
    padded.push_str(value);
    padded
}

pub fn left(full_name: &str, index: usize) -> String {
    if is_blank(full_name) {
        return String::new();
    }
    let characters: Vec<char> = full_name.chars().collect();
    let mut masked: String = characters.iter().take(index).collect();
    let taken = masked.chars().count();
    masked.push_str(&"*".repeat(characters.len() - taken));
    masked
}

pub fn around(name: &str, index: usize, end: usize) -> String {
    if is_blank(name) {
        return String::new();
    }
    let name_length = name.chars().count();
    let prefix: String = name.chars().take(index).collect();
    let suffix: String = right(name, end);
    let padded = left_pad(&suffix, name_length);
    let trimmed = padded.strip_prefix("***").unwrap_or(&padded);
    format!("{prefix}{trimmed}")
}

pub fn right(num: &str, end: usize) -> String {
    if is_blank(num) {
        return String::new();
    }
    let characters: Vec<char> = num.chars().collect();
    let start = characters.len().saturating_sub(end);
    let suffix: String = characters[start..].iter().collect();
    left_pad(&suffix, characters.len())
}

pub fn phone_encrypt(mobile: &str) -> String {
    if mobile.is_empty() || mobile.chars().count() != 11 {
        return mobile.to_string();
    }
    if !mobile.bytes().all(|byte| byte.is_ascii_digit()) {
        return mobile.to_string();
    }
    format!("{}****{}", &mobile[..3], &mobile[7..])
}

pub fn email_encrypt(email: &str) -> String {
    if is_blank(email) {
        return String::new();
    }
    let Some(separator) = email.find('@') else {
        return email.to_string();
    };
    let Some(first) = email.chars().next() else {
        return email.to_string();
    };
    if separator > 0 && is_word(first) {
        return format!("{first}****{}", &email[separator..]);
    }
    email.to_string()
}

pub fn id_encrypt(id: &str) -> String {
    if id.is_empty() || id.chars().count() < 8 {
        return id.to_string();
    }
    let characters: Vec<char> = id.chars().collect();
    let mut result = String::with_capacity(id.len());
    for (index, character) in characters.iter().enumerate() {
        let has_prefix = index >= 3 && characters[index - 3..index].iter().all(|ch| is_word(*ch));
        let has_suffix = index + 4 < characters.len()
            && characters[index + 1..=index + 4]
                .iter()
                .all(|ch| is_word(*ch));
        if is_word(*character) && has_prefix && has_suffix {
            result.push('*');
        } else {
            result.push(*character);
        }
    }
    result
}

pub fn id_passport(id: &str) -> String {
    if id.is_empty() || id.chars().count() < 8 {
        return id.to_string();
    }
    let characters: Vec<char> = id.chars().collect();
    let length = characters.len();
    let prefix: String = characters[..2].iter().collect();
    let suffix: String = characters[length - 3..].iter().collect();
    format!("{prefix}{}{suffix}", "*".repeat(length - 5))
}

pub fn id_passport_with_sensitive_size(id: &str, sensitive_size: usize) -> String {
    if is_blank(id) {
        return String::new();
    }
    let characters: Vec<char> = id.chars().collect();
    let length = characters.len();
    let keep = length.saturating_sub(sensitive_size);
    let mut result: String = characters.iter().take(keep).collect();
    result.push_str(&"*".repeat(length - result.chars().count()));
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn masks_names() {
        assert_eq!(left("张三四", 1), "张**");
        assert_eq!(right("13800138000", 4), "*******8000");
        assert_eq!(around("1234567890", 3, 4), "123***7890");
        assert_eq!(left("", 2), "");
        assert_eq!(around("   ", 1, 1), "");
    }

    #[test]
    fn masks_contact_fields() {
        assert_eq!(phone_encrypt("13800138000"), "138****8000");
        assert_eq!(phone_encrypt("123"), "123");
        assert_eq!(phone_encrypt("1234567890a"), "1234567890a");
        assert_eq!(email_encrypt("alice@example.com"), "a****@example.com");
        assert_eq!(email_encrypt(" "), "");
        assert_eq!(email_encrypt("no-at"), "no-at");
        assert_eq!(id_encrypt("110101199001011234"), "110***********1234");
        assert_eq!(id_encrypt("1234567"), "1234567");
        assert_eq!(id_passport("110101199001011234"), "11*************234");
        assert_eq!(
            id_passport_with_sensitive_size("110101199001011234", 6),
            "110101199001******"
        );
    }
}
