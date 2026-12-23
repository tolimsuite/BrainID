use chrono::{DateTime, Local, LocalResult, NaiveDate, NaiveDateTime, NaiveTime, TimeZone, Utc};

#[derive(Debug, Clone, Copy, PartialEq, Eq, thiserror::Error)]
pub enum LocalTimeError {
    #[error("local time does not exist")]
    NonExistent,
}

pub fn date_time_to_local_date_time(value: DateTime<Utc>) -> NaiveDateTime {
    value.with_timezone(&Local).naive_local()
}

pub fn date_time_to_local_date(value: DateTime<Utc>) -> NaiveDate {
    date_time_to_local_date_time(value).date()
}

pub fn date_time_to_local_time(value: DateTime<Utc>) -> NaiveTime {
    date_time_to_local_date_time(value).time()
}

pub fn local_date_time_to_utc(value: NaiveDateTime) -> Result<DateTime<Utc>, LocalTimeError> {
    match Local.from_local_datetime(&value) {
        LocalResult::Single(local) => Ok(local.with_timezone(&Utc)),
        LocalResult::Ambiguous(earliest, _) => Ok(earliest.with_timezone(&Utc)),
        LocalResult::None => Err(LocalTimeError::NonExistent),
    }
}

pub fn local_date_to_utc(value: NaiveDate) -> Result<DateTime<Utc>, LocalTimeError> {
    local_date_time_to_utc(value.and_time(NaiveTime::MIN))
}

pub fn local_time_to_utc(
    time: NaiveTime,
    date: NaiveDate,
) -> Result<DateTime<Utc>, LocalTimeError> {
    local_date_time_to_utc(date.and_time(time))
}

pub fn string_to_local_date_time(value: &str) -> Result<NaiveDateTime, chrono::ParseError> {
    NaiveDateTime::parse_from_str(value, "%a %b %d %Y %H:%M:%S")
}

#[cfg(test)]
mod tests {
    use super::*;
    use chrono::TimeZone;

    #[test]
    fn round_trips_local_date_times() {
        let value = NaiveDate::from_ymd_opt(2024, 5, 6)
            .unwrap()
            .and_hms_opt(12, 30, 0)
            .unwrap();
        let utc = local_date_time_to_utc(value).unwrap();
        assert_eq!(date_time_to_local_date_time(utc), value);
        assert_eq!(date_time_to_local_date(utc), value.date());
        assert_eq!(date_time_to_local_time(utc), value.time());
    }

    #[test]
    fn converts_to_utc() {
        let date = NaiveDate::from_ymd_opt(2020, 1, 2).unwrap();
        let utc = local_date_to_utc(date).unwrap();
        assert_eq!(date_time_to_local_date(utc), date);
        let utc = local_time_to_utc(NaiveTime::from_hms_opt(8, 0, 0).unwrap(), date).unwrap();
        assert_eq!(
            date_time_to_local_time(utc),
            NaiveTime::from_hms_opt(8, 0, 0).unwrap()
        );
    }

    #[test]
    fn parses_legacy_gmt_pattern() {
        let parsed = string_to_local_date_time("Mon Jan 02 2023 03:04:05").unwrap();
        let expected = NaiveDate::from_ymd_opt(2023, 1, 2)
            .unwrap()
            .and_hms_opt(3, 4, 5)
            .unwrap();
        assert_eq!(parsed, expected);
        assert!(Utc.with_ymd_and_hms(2023, 1, 2, 3, 4, 5).single().is_some());
    }
}
