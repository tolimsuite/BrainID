use chrono::{DateTime, FixedOffset, NaiveDate, NaiveDateTime, TimeZone, Utc};

const SHANGHAI_OFFSET_SECONDS: i32 = 8 * 60 * 60;

fn shanghai_offset() -> FixedOffset {
    FixedOffset::east_opt(SHANGHAI_OFFSET_SECONDS).expect("UTC+8 is a valid fixed offset")
}

pub(crate) fn utc_to_shanghai_naive(moment: DateTime<Utc>) -> NaiveDateTime {
    moment.with_timezone(&shanghai_offset()).naive_local()
}

pub(crate) fn naive_shanghai_to_utc(value: NaiveDateTime) -> DateTime<Utc> {
    shanghai_offset()
        .from_local_datetime(&value)
        .single()
        .expect("a fixed offset has exactly one local time")
        .with_timezone(&Utc)
}

pub(crate) fn date_shanghai_to_utc(value: NaiveDate) -> DateTime<Utc> {
    naive_shanghai_to_utc(value.and_hms_opt(0, 0, 0).expect("midnight is valid"))
}

pub(crate) fn parse_rule_time(raw: &str) -> Option<DateTime<Utc>> {
    let raw = raw.trim();
    if let Ok(value) = DateTime::parse_from_rfc3339(raw) {
        return Some(value.with_timezone(&Utc));
    }
    for format in ["%Y-%m-%dT%H:%M:%S%.f%:z", "%Y-%m-%d %H:%M:%S%.f%:z"] {
        if let Ok(value) = DateTime::parse_from_str(raw, format) {
            return Some(value.with_timezone(&Utc));
        }
    }
    for format in ["%Y-%m-%dT%H:%M:%S%.f", "%Y-%m-%d %H:%M:%S%.f"] {
        if let Ok(value) = NaiveDateTime::parse_from_str(raw, format) {
            return Some(naive_shanghai_to_utc(value));
        }
    }
    NaiveDate::parse_from_str(raw, "%Y-%m-%d")
        .ok()
        .map(date_shanghai_to_utc)
}
