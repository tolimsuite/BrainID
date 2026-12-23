use std::str::FromStr;

use num_bigint::BigInt;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

pub(crate) fn serialize<S>(value: &Option<BigInt>, serializer: S) -> Result<S::Ok, S::Error>
where
    S: Serializer,
{
    match value {
        Some(value) => {
            let raw = serde_json::value::RawValue::from_string(value.to_string())
                .map_err(serde::ser::Error::custom)?;
            raw.serialize(serializer)
        }
        None => serializer.serialize_none(),
    }
}

pub(crate) fn deserialize<'de, D>(deserializer: D) -> Result<Option<BigInt>, D::Error>
where
    D: Deserializer<'de>,
{
    let raw = Option::<Box<serde_json::value::RawValue>>::deserialize(deserializer)?;
    let Some(raw) = raw else {
        return Ok(None);
    };
    let text = raw.get();
    let decimal = if text.starts_with('"') {
        serde_json::from_str::<String>(text).map_err(serde::de::Error::custom)?
    } else {
        text.to_string()
    };
    BigInt::from_str(&decimal)
        .map(Some)
        .map_err(serde::de::Error::custom)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[derive(Debug, PartialEq, Serialize, Deserialize)]
    struct Wrapper {
        #[serde(with = "crate::entity::big_integer")]
        serial: Option<BigInt>,
    }

    #[test]
    fn serializes_big_integers_as_json_numbers() {
        let serial = BigInt::from_str("123456789012345678901234567890").expect("valid integer");
        let wrapper = Wrapper {
            serial: Some(serial.clone()),
        };
        let json = serde_json::to_string(&wrapper).expect("big integer serializes");
        assert_eq!(json, r#"{"serial":123456789012345678901234567890}"#);
        let decoded: Wrapper = serde_json::from_str(&json).expect("big integer deserializes");
        assert_eq!(decoded, wrapper);
    }

    #[test]
    fn accepts_decimal_strings_and_null() {
        let decoded: Wrapper = serde_json::from_str(r#"{"serial":"-42"}"#).expect("string parses");
        assert_eq!(decoded.serial, Some(BigInt::from(-42)));
        let absent: Wrapper = serde_json::from_str(r#"{"serial":null}"#).expect("null parses");
        assert_eq!(absent.serial, None);
        assert!(serde_json::from_str::<Wrapper>(r#"{"serial":"abc"}"#).is_err());
    }
}
