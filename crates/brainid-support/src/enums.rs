pub trait BaseEnum {
    fn code(&self) -> String;
    fn desc(&self) -> String;
}
use crate::constant::{BRAINID_ENCRYPT_SECRET, BRAINID_LOGIN_SECRET};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum SecretType {
    Login,
    Encrypt,
}

impl SecretType {
    pub fn from_code(code: &str) -> Option<Self> {
        match code {
            "login" => Some(Self::Login),
            "encrypt" => Some(Self::Encrypt),
            _ => None,
        }
    }

    pub fn key(&self) -> &'static str {
        match self {
            Self::Login => BRAINID_LOGIN_SECRET,
            Self::Encrypt => BRAINID_ENCRYPT_SECRET,
        }
    }
}

impl BaseEnum for SecretType {
    fn code(&self) -> String {
        match self {
            Self::Login => "login".to_string(),
            Self::Encrypt => "encrypt".to_string(),
        }
    }

    fn desc(&self) -> String {
        match self {
            Self::Login => "Login secret".to_string(),
            Self::Encrypt => "Encryption secret".to_string(),
        }
    }
}

impl std::fmt::Display for SecretType {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter.write_str(match self {
            Self::Login => "login",
            Self::Encrypt => "encrypt",
        })
    }
}

impl serde::Serialize for SecretType {
    fn serialize<S: serde::Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(&self.code())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolves_secret_types() {
        assert_eq!(SecretType::from_code("login"), Some(SecretType::Login));
        assert_eq!(SecretType::from_code("encrypt"), Some(SecretType::Encrypt));
        assert_eq!(SecretType::from_code("other"), None);
        assert_eq!(SecretType::Login.key(), "BRAINID_LOGIN_SECRET");
        assert_eq!(SecretType::Encrypt.to_string(), "encrypt");
        assert_eq!(
            serde_json::to_string(&SecretType::Login).unwrap(),
            "\"login\""
        );
    }
}
