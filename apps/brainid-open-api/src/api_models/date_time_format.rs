use chrono::NaiveDateTime;
use serde::{Deserialize, Deserializer, Serializer};

pub const DATE_TIME_PATTERN: &str = "%Y-%m-%d %H:%M:%S";

pub fn serialize<S>(value: &NaiveDateTime, serializer: S) -> Result<S::Ok, S::Error>
where
    S: Serializer,
{
    serializer.serialize_str(&value.format(DATE_TIME_PATTERN).to_string())
}

pub fn deserialize<'de, D>(deserializer: D) -> Result<NaiveDateTime, D::Error>
where
    D: Deserializer<'de>,
{
    let raw = String::deserialize(deserializer)?;
    NaiveDateTime::parse_from_str(&raw, DATE_TIME_PATTERN)
        .or_else(|_| NaiveDateTime::parse_from_str(&raw, "%Y-%m-%dT%H:%M:%S"))
        .map_err(serde::de::Error::custom)
}

pub mod optional {
    use chrono::NaiveDateTime;
    use serde::{Deserialize, Deserializer, Serializer};

    pub fn serialize<S>(value: &Option<NaiveDateTime>, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        match value {
            Some(value) => super::serialize(value, serializer),
            None => serializer.serialize_none(),
        }
    }

    pub fn deserialize<'de, D>(deserializer: D) -> Result<Option<NaiveDateTime>, D::Error>
    where
        D: Deserializer<'de>,
    {
        let raw = Option::<String>::deserialize(deserializer)?;
        match raw {
            Some(raw) => {
                let value = NaiveDateTime::parse_from_str(&raw, super::DATE_TIME_PATTERN)
                    .or_else(|_| NaiveDateTime::parse_from_str(&raw, "%Y-%m-%dT%H:%M:%S"))
                    .map_err(serde::de::Error::custom)?;
                Ok(Some(value))
            }
            None => Ok(None),
        }
    }
}

#[cfg(test)]
mod tests {
    use chrono::NaiveDate;
    use serde::{Deserialize, Serialize};

    use super::*;

    #[derive(Serialize, Deserialize)]
    struct Holder {
        #[serde(with = "super::optional")]
        value: Option<NaiveDateTime>,
    }

    #[test]
    fn serialises_with_the_legacy_json_format_pattern() {
        let value = NaiveDate::from_ymd_opt(2026, 12, 22)
            .unwrap()
            .and_hms_opt(10, 30, 15)
            .unwrap();
        let holder = Holder { value: Some(value) };
        let json = serde_json::to_value(&holder).unwrap();
        assert_eq!(json["value"], "2026-12-22 10:30:15");
        let decoded: Holder = serde_json::from_value(json).unwrap();
        assert_eq!(decoded.value, Some(value));
    }
}
