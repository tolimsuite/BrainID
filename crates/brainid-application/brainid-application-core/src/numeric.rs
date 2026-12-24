use serde::Deserialize;
use serde::de::{Deserializer, Error};
use serde_json::Value;

pub fn deserialize_optional_i64<'de, D>(deserializer: D) -> Result<Option<i64>, D::Error>
where
    D: Deserializer<'de>,
{
    match Option::<Value>::deserialize(deserializer)? {
        None | Some(Value::Null) => Ok(None),
        Some(Value::Number(number)) => number
            .as_i64()
            .map(Some)
            .ok_or_else(|| D::Error::custom("integer out of range")),
        Some(Value::String(text)) => {
            let text = text.trim();
            if text.is_empty() {
                return Ok(None);
            }
            text.parse::<i64>()
                .map(Some)
                .map_err(|_| D::Error::custom(format!("invalid integer: {text}")))
        }
        Some(_) => Err(D::Error::custom("expected an integer or numeric string")),
    }
}

pub fn deserialize_optional_i32<'de, D>(deserializer: D) -> Result<Option<i32>, D::Error>
where
    D: Deserializer<'de>,
{
    match deserialize_optional_i64(deserializer)? {
        None => Ok(None),
        Some(value) => i32::try_from(value)
            .map(Some)
            .map_err(|_| D::Error::custom("integer out of range")),
    }
}

#[cfg(test)]
mod tests {
    use serde::Deserialize;

    use super::*;

    #[derive(Debug, Default, Deserialize)]
    #[serde(default)]
    struct NumberFields {
        #[serde(deserialize_with = "deserialize_optional_i64")]
        wide: Option<i64>,
        #[serde(deserialize_with = "deserialize_optional_i32")]
        narrow: Option<i32>,
    }

    #[test]
    fn accepts_numbers_and_numeric_strings() {
        let from_numbers: NumberFields =
            serde_json::from_str(r#"{"wide":20,"narrow":600}"#).unwrap();
        assert_eq!(from_numbers.wide, Some(20));
        assert_eq!(from_numbers.narrow, Some(600));

        let from_strings: NumberFields =
            serde_json::from_str(r#"{"wide":"20","narrow":"600"}"#).unwrap();
        assert_eq!(from_strings.wide, Some(20));
        assert_eq!(from_strings.narrow, Some(600));

        let empty: NumberFields = serde_json::from_str(r#"{"wide":"", "narrow":null}"#).unwrap();
        assert_eq!(empty.wide, None);
        assert_eq!(empty.narrow, None);

        let omitted: NumberFields = serde_json::from_str("{}").unwrap();
        assert_eq!(omitted.wide, None);
        assert_eq!(omitted.narrow, None);

        assert!(serde_json::from_str::<NumberFields>(r#"{"wide":"x"}"#).is_err());
        assert!(serde_json::from_str::<NumberFields>(r#"{"narrow":999999999999}"#).is_err());
    }
}
