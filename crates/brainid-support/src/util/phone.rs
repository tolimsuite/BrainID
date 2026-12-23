use phonenumber::PhoneNumber;
use phonenumber::country::Id;

use crate::exception::BrainIdException;
use crate::i18n::Messages;

pub const PLUS_SIGN: &str = "+";

pub fn parse_phone(phone: &str) -> Result<PhoneNumber, BrainIdException> {
    phonenumber::parse(Some(Id::CN), phone)
        .map_err(|_| BrainIdException::new(Messages::get0("error.support.phone.parse_failed")))
}

pub fn get_phone_area_code(phone: &str) -> Result<String, BrainIdException> {
    let number = parse_phone(phone)?;
    Ok(number.country().code().to_string())
}

pub fn get_phone_number(phone: &str) -> Result<String, BrainIdException> {
    let number = parse_phone(phone)?;
    Ok(number.national().to_string())
}

pub fn is_phone_validate(phone: &str) -> bool {
    if phone.trim().is_empty() {
        return false;
    }
    match parse_phone(phone) {
        Ok(number) => number.is_valid(),
        Err(_) => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_mainland_mobile_number() {
        assert!(is_phone_validate("13800138000"));
        assert_eq!(get_phone_area_code("13800138000").unwrap(), "86");
        assert_eq!(get_phone_number("13800138000").unwrap(), "13800138000");
    }

    #[test]
    fn rejects_invalid_phone_number() {
        assert!(!is_phone_validate("12345"));
    }

    #[test]
    fn rejects_blank_phone_number() {
        assert!(!is_phone_validate(" "));
        assert!(!is_phone_validate(""));
        assert!(parse_phone("12345").is_err());
    }
}
