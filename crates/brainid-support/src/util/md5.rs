use crate::crypto::md5_hex;

pub fn md5_16(plain_text: &str) -> String {
    md5_hex(plain_text.as_bytes())[8..24].to_string()
}

pub fn md5_32(plain_text: &str) -> String {
    md5_hex(plain_text.as_bytes())
}

pub fn get_md5_code(value: &str) -> String {
    md5_hex(value.as_bytes())
}

pub fn encode(text: &str) -> String {
    md5_hex(text.as_bytes()).to_uppercase()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn produces_expected_md5_variants() {
        assert_eq!(md5_32("abc"), "900150983cd24fb0d6963f7d28e17f72");
        assert_eq!(md5_16("abc"), "3cd24fb0d6963f7d");
        assert_eq!(get_md5_code("abc"), md5_32("abc"));
        assert_eq!(encode("abc"), "900150983CD24FB0D6963F7D28E17F72");
    }
}
