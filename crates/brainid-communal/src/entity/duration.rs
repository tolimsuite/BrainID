use std::fmt;

use chrono::Duration;
use serde::de::{self, Visitor};
use serde::{Deserializer, Serializer};

pub(crate) fn serialize<S>(value: &Option<Duration>, serializer: S) -> Result<S::Ok, S::Error>
where
    S: Serializer,
{
    match value {
        Some(duration) => serializer.serialize_str(&format_duration(*duration)),
        None => serializer.serialize_none(),
    }
}

pub(crate) fn deserialize<'de, D>(deserializer: D) -> Result<Option<Duration>, D::Error>
where
    D: Deserializer<'de>,
{
    deserializer.deserialize_option(OptionalDurationVisitor)
}

struct OptionalDurationVisitor;

impl<'de> Visitor<'de> for OptionalDurationVisitor {
    type Value = Option<Duration>;

    fn expecting(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str("an ISO-8601 duration string or null")
    }

    fn visit_none<E>(self) -> Result<Self::Value, E>
    where
        E: de::Error,
    {
        Ok(None)
    }

    fn visit_unit<E>(self) -> Result<Self::Value, E>
    where
        E: de::Error,
    {
        Ok(None)
    }

    fn visit_some<D>(self, deserializer: D) -> Result<Self::Value, D::Error>
    where
        D: Deserializer<'de>,
    {
        deserializer.deserialize_str(DurationVisitor).map(Some)
    }
}

struct DurationVisitor;

impl Visitor<'_> for DurationVisitor {
    type Value = Duration;

    fn expecting(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str("an ISO-8601 duration string")
    }

    fn visit_str<E>(self, value: &str) -> Result<Self::Value, E>
    where
        E: de::Error,
    {
        parse_duration(value)
            .ok_or_else(|| E::custom(format!("invalid ISO-8601 duration: {value}")))
    }
}

pub(crate) fn format_duration(value: Duration) -> String {
    if value.is_zero() {
        return "PT0S".to_string();
    }
    let negative = value < Duration::zero();
    let seconds = value.num_seconds().unsigned_abs();
    let nanos = value.subsec_nanos().unsigned_abs();
    let hours = seconds / 3600;
    let minutes = (seconds % 3600) / 60;
    let seconds = seconds % 60;
    let mut output = String::from("PT");
    let push_sign = |output: &mut String| {
        if negative {
            output.push('-');
        }
    };
    if hours != 0 {
        push_sign(&mut output);
        output.push_str(&hours.to_string());
        output.push('H');
    }
    if minutes != 0 {
        push_sign(&mut output);
        output.push_str(&minutes.to_string());
        output.push('M');
    }
    if seconds != 0 || nanos != 0 || (hours == 0 && minutes == 0) {
        push_sign(&mut output);
        output.push_str(&seconds.to_string());
        if nanos != 0 {
            let fraction = format!("{nanos:09}");
            output.push('.');
            output.push_str(fraction.trim_end_matches('0'));
        }
        output.push('S');
    }
    output
}

pub(crate) fn parse_duration(input: &str) -> Option<Duration> {
    let bytes = input.as_bytes();
    let mut index = 0;
    let mut default_negative = false;
    match bytes.first()? {
        b'-' => {
            default_negative = true;
            index += 1;
        }
        b'+' => index += 1,
        _ => {}
    }
    if !matches!(bytes.get(index)?, b'P' | b'p') {
        return None;
    }
    index += 1;
    let mut in_time = false;
    let mut saw_component = false;
    let mut saw_time_component = false;
    let mut total = Duration::zero();
    while index < bytes.len() {
        if matches!(bytes[index], b'T' | b't') {
            if in_time {
                return None;
            }
            in_time = true;
            index += 1;
            if index >= bytes.len() {
                return None;
            }
            continue;
        }
        let mut negative = default_negative;
        if bytes[index] == b'-' {
            negative = !negative;
            index += 1;
        } else if bytes[index] == b'+' {
            index += 1;
        }
        let digits_start = index;
        while index < bytes.len() && bytes[index].is_ascii_digit() {
            index += 1;
        }
        if digits_start == index {
            return None;
        }
        let whole: u64 = input[digits_start..index].parse().ok()?;
        let mut fraction_nanos: Option<u32> = None;
        if index < bytes.len() && matches!(bytes[index], b'.' | b',') {
            index += 1;
            let fraction_start = index;
            while index < bytes.len() && bytes[index].is_ascii_digit() {
                index += 1;
            }
            let digits = index - fraction_start;
            if digits == 0 || digits > 9 {
                return None;
            }
            let mut value: u32 = input[fraction_start..index].parse().ok()?;
            for _ in digits..9 {
                value = value.checked_mul(10)?;
            }
            fraction_nanos = Some(value);
        }
        let unit = *bytes.get(index)?;
        index += 1;
        let (whole_seconds, nanos): (i64, u32) = match unit.to_ascii_uppercase() {
            b'D' if !in_time && fraction_nanos.is_none() => {
                (i64::try_from(whole.checked_mul(86_400)?).ok()?, 0)
            }
            b'H' if in_time && fraction_nanos.is_none() => {
                saw_time_component = true;
                (i64::try_from(whole.checked_mul(3_600)?).ok()?, 0)
            }
            b'M' if in_time && fraction_nanos.is_none() => {
                saw_time_component = true;
                (i64::try_from(whole.checked_mul(60)?).ok()?, 0)
            }
            b'S' if in_time => {
                saw_time_component = true;
                (i64::try_from(whole).ok()?, fraction_nanos.unwrap_or(0))
            }
            _ => return None,
        };
        let part = Duration::try_seconds(whole_seconds)?
            .checked_add(&Duration::nanoseconds(i64::from(nanos)))?;
        let part = if negative {
            Duration::zero().checked_sub(&part)?
        } else {
            part
        };
        total = total.checked_add(&part)?;
        saw_component = true;
    }
    if !saw_component || (in_time && !saw_time_component) {
        return None;
    }
    Some(total)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats_durations_like_legacy() {
        assert_eq!(format_duration(Duration::zero()), "PT0S");
        assert_eq!(format_duration(Duration::minutes(10)), "PT10M");
        assert_eq!(
            format_duration(Duration::days(1) + Duration::milliseconds(1_500)),
            "PT24H1.5S"
        );
        assert_eq!(format_duration(Duration::seconds(-90)), "PT-1M-30S");
        assert_eq!(format_duration(Duration::milliseconds(-1_500)), "PT-1.5S");
        assert_eq!(
            format_duration(Duration::nanoseconds(-1_500)),
            "PT-0.0000015S"
        );
        assert_eq!(
            format_duration(Duration::seconds(-3_661) - Duration::milliseconds(500)),
            "PT-1H-1M-1.5S"
        );
    }

    #[test]
    fn parses_iso_durations_including_legacy_negative_components() {
        assert_eq!(parse_duration("PT10M"), Some(Duration::minutes(10)));
        assert_eq!(parse_duration("P2D"), Some(Duration::days(2)));
        assert_eq!(
            parse_duration("pt1,5s"),
            Some(Duration::milliseconds(1_500))
        );
        assert_eq!(parse_duration("-PT1M30S"), Some(Duration::seconds(-90)));
        assert_eq!(parse_duration("PT-1M-30S"), Some(Duration::seconds(-90)));
        assert_eq!(
            parse_duration("PT-0.0000015S"),
            Some(Duration::nanoseconds(-1_500))
        );
        assert_eq!(parse_duration("P2DT3H"), Some(Duration::hours(51)));
        assert_eq!(parse_duration("+PT5S"), Some(Duration::seconds(5)));
        for invalid in ["P", "PT", "PT1H30", "PT1.5H", "P2DT", "--PT5S"] {
            assert_eq!(parse_duration(invalid), None, "{invalid} must be rejected");
        }
    }

    #[test]
    fn durations_round_trip_through_serde() {
        #[derive(Debug, PartialEq, serde::Serialize, serde::Deserialize)]
        struct Wrapper {
            #[serde(with = "crate::entity::duration")]
            value: Option<Duration>,
        }

        let duration = Duration::seconds(90) + Duration::milliseconds(250);
        let wrapper = Wrapper {
            value: Some(duration),
        };
        let json = serde_json::to_value(&wrapper).expect("duration serializes");
        assert_eq!(json["value"], "PT1M30.25S");
        let decoded: Wrapper = serde_json::from_value(json).expect("duration deserializes");
        assert_eq!(decoded.value, Some(duration));

        let absent: Wrapper = serde_json::from_str(r#"{"value":null}"#).expect("null deserializes");
        assert_eq!(absent.value, None);
    }
}
