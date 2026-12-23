use chrono::{Datelike, NaiveDate, NaiveDateTime};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OverviewResult {
    pub today_authn_count: Option<String>,
    pub idp_count: Option<String>,
    pub user_count: Option<String>,
    pub app_count: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppVisitRankResult {
    pub name: Option<String>,
    pub count: Option<i64>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthnHotProviderResult {
    pub name: Option<String>,
    pub count: Option<i64>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum Interval {
    Hour,
    Day,
    Month,
}

impl Interval {
    pub const fn r#type(self) -> &'static str {
        match self {
            Self::Hour => "hour",
            Self::Day => "day",
            Self::Month => "month",
        }
    }

    pub const fn format(self) -> &'static str {
        match self {
            Self::Hour => "%H:00",
            Self::Day => "%d",
            Self::Month => "%m",
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AnalysisQuery {
    #[serde(default, with = "crate::models::datetime_space::option")]
    pub start_time: Option<NaiveDateTime>,
    #[serde(default, with = "crate::models::datetime_space::option")]
    pub end_time: Option<NaiveDateTime>,
}

fn add_months_clamped(date: NaiveDate, months: i32) -> NaiveDate {
    let total = date.month0() as i32 + months;
    let year = date.year() + total.div_euclid(12);
    let month = (total.rem_euclid(12) + 1) as u32;
    let last_day = last_day_of_month(year, month);
    NaiveDate::from_ymd_opt(year, month, date.day().min(last_day)).unwrap_or(date)
}

fn last_day_of_month(year: i32, month: u32) -> u32 {
    let (next_year, next_month) = if month == 12 {
        (year + 1, 1)
    } else {
        (year, month + 1)
    };
    NaiveDate::from_ymd_opt(next_year, next_month, 1)
        .and_then(|date| date.pred_opt())
        .map_or(28, |date| date.day())
}

impl AnalysisQuery {
    pub fn time_interval(&self) -> Option<Interval> {
        let (Some(start), Some(end)) = (self.start_time, self.end_time) else {
            return None;
        };
        let start_date = start.date();
        let end_date = end.date();
        let mut total_months = (end_date.year() - start_date.year()) * 12 + end_date.month() as i32
            - start_date.month() as i32;
        if end_date.day() < start_date.day() {
            total_months -= 1;
        }
        let mut temp = add_months_clamped(start_date, total_months);
        let mut days = (end_date - temp).num_days();
        if total_months < 0 && days > 0 {
            total_months += 1;
            temp = add_months_clamped(start_date, total_months);
            days = (end_date - temp).num_days();
        }
        let months_component = total_months.rem_euclid(12);
        let today = days < 1;
        let is_day = months_component < 1;
        Some(if today {
            Interval::Hour
        } else if is_day {
            Interval::Day
        } else {
            Interval::Month
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn dt(year: i32, month: u32, day: u32, hour: u32) -> NaiveDateTime {
        NaiveDate::from_ymd_opt(year, month, day)
            .unwrap()
            .and_hms_opt(hour, 0, 0)
            .unwrap()
    }

    #[test]
    fn same_day_uses_hour_interval() {
        let query = AnalysisQuery {
            start_time: Some(dt(2026, 12, 22, 0)),
            end_time: Some(dt(2026, 12, 22, 10)),
        };
        assert_eq!(query.time_interval(), Some(Interval::Hour));
    }

    #[test]
    fn same_month_uses_day_interval() {
        let query = AnalysisQuery {
            start_time: Some(dt(2026, 12, 1, 0)),
            end_time: Some(dt(2026, 12, 22, 0)),
        };
        assert_eq!(query.time_interval(), Some(Interval::Day));
    }

    #[test]
    fn multiple_months_use_month_interval() {
        let query = AnalysisQuery {
            start_time: Some(dt(2026, 10, 1, 0)),
            end_time: Some(dt(2026, 12, 22, 0)),
        };
        assert_eq!(query.time_interval(), Some(Interval::Month));
    }

    #[test]
    fn interval_requires_both_bounds() {
        assert_eq!(AnalysisQuery::default().time_interval(), None);
    }

    #[test]
    fn interval_format_and_type_match_legacy() {
        assert_eq!(Interval::Hour.r#type(), "hour");
        assert_eq!(Interval::Hour.format(), "%H:00");
        assert_eq!(Interval::Day.format(), "%d");
        assert_eq!(Interval::Month.r#type(), "month");
    }
}
