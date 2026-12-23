use std::fmt;

use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Serialize};

use crate::validation::{
    ValidationViolation, finish, require_non_empty_slice, require_not_empty, require_present,
};

const MODE_REQUIRED: &str = "validation.communal.job_config.execution_mode.required";
const DAY_OF_WEEK_REQUIRED: &str = "validation.communal.job_config.execution_weekday.required";
const VALUE_REQUIRED: &str = "validation.communal.job_config.execution_value.required";
const STRATEGY_ORGANIZATION_REQUIRED: &str = "validation.communal.strategy.organization.required";
const STRATEGY_USER_REQUIRED: &str = "validation.communal.strategy.user.required";
const STRATEGY_TARGET_ID_REQUIRED: &str = "validation.communal.strategy.target_id.required";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct JobConfig {
    pub mode: Option<Mode>,
    pub day_of_week: Vec<DayOfWeek>,
    #[serde(alias = "time", alias = "interval")]
    pub value: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Mode {
    Period,
    Timed,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum DayOfWeek {
    Always,
    Monday,
    Tuesday,
    Wednesday,
    Thursday,
    Friday,
    Saturday,
    Sunday,
}

impl DayOfWeek {
    pub const fn cron_code(self) -> &'static str {
        match self {
            Self::Always => "1-7",
            Self::Monday => "1",
            Self::Tuesday => "2",
            Self::Wednesday => "3",
            Self::Thursday => "4",
            Self::Friday => "5",
            Self::Saturday => "6",
            Self::Sunday => "7",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CronType {
    Cron4j,
    Quartz,
    Unix,
    Extended,
    Extended53,
}

impl CronType {
    pub const fn name(self) -> &'static str {
        match self {
            Self::Cron4j => "CRON4J",
            Self::Quartz => "QUARTZ",
            Self::Unix => "UNIX",
            Self::Extended => "EXTENDED",
            Self::Extended53 => "EXTENDED53",
        }
    }
}

impl fmt::Display for CronType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.name())
    }
}

impl JobConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_present(&mut violations, "mode", MODE_REQUIRED, self.mode.as_ref());
        require_non_empty_slice(
            &mut violations,
            "dayOfWeek",
            DAY_OF_WEEK_REQUIRED,
            &self.day_of_week,
        );
        require_not_empty(
            &mut violations,
            "value",
            VALUE_REQUIRED,
            self.value.as_deref(),
        );
        finish(violations)
    }

    pub fn get_cron_expression(&self, cron_type: CronType) -> Result<String, BrainIdException> {
        if !matches!(cron_type, CronType::Extended | CronType::Quartz) {
            return Err(BrainIdException::new(Messages::get(
                "error.communal.job_config.unsupported_cron_type",
                &[cron_type.to_string()],
            )));
        }
        let mode = self.mode.ok_or_else(|| config_error(MODE_REQUIRED))?;
        if self.day_of_week.is_empty() {
            return Err(config_error(DAY_OF_WEEK_REQUIRED));
        }
        let value = self
            .value
            .as_deref()
            .filter(|value| !value.is_empty())
            .ok_or_else(|| config_error(VALUE_REQUIRED))?;
        let (second, minute, hour) = match mode {
            Mode::Timed => {
                let (hour, minute, second) =
                    parse_timed_value(value).ok_or_else(|| config_error(VALUE_REQUIRED))?;
                (second.to_string(), minute.to_string(), hour.to_string())
            }
            Mode::Period => {
                let period: i32 = value.parse().map_err(|_| config_error(VALUE_REQUIRED))?;
                if !(1..=23).contains(&period) {
                    return Err(config_error(VALUE_REQUIRED));
                }
                (String::from("0"), String::from("0"), format!("0/{period}"))
            }
        };
        let day_of_week = if self.day_of_week.contains(&DayOfWeek::Always) {
            String::from("1-7")
        } else {
            self.day_of_week
                .iter()
                .map(|day| day.cron_code())
                .collect::<Vec<_>>()
                .join(",")
        };
        let cron = format!("{second} {minute} {hour} ? * {day_of_week}");
        let message = Messages::get(
            "log.communal.job_config.cron_expression",
            std::slice::from_ref(&cron),
        );
        tracing::debug!("{message}");
        Ok(cron)
    }
}

fn config_error(message_key: &str) -> BrainIdException {
    BrainIdException::new(Messages::get0(message_key))
}

fn parse_timed_value(value: &str) -> Option<(u8, u8, u8)> {
    let mut parts = value.split(':');
    let hour = parts.next()?;
    let minute = parts.next()?;
    let second = parts.next()?;
    if parts.next().is_some() {
        return None;
    }
    if hour.is_empty() || !hour.bytes().all(|byte| byte.is_ascii_digit()) {
        return None;
    }
    if minute.len() != 2
        || second.len() != 2
        || !minute.bytes().all(|byte| byte.is_ascii_digit())
        || !second.bytes().all(|byte| byte.is_ascii_digit())
    {
        return None;
    }
    let hour: u32 = hour.parse().ok()?;
    let minute: u8 = minute.parse().ok()?;
    let second: u8 = second.parse().ok()?;
    if minute > 59 || second > 59 {
        return None;
    }
    let hour = match hour {
        0..=23 => hour as u8,
        24 if minute == 0 && second == 0 => 0,
        _ => return None,
    };
    Some((hour, minute, second))
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StrategyConfig {
    pub organization: Option<Organization>,
    pub user: Option<User>,
}

impl StrategyConfig {
    pub fn validate(&self) -> Result<(), Vec<ValidationViolation>> {
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "organization",
            STRATEGY_ORGANIZATION_REQUIRED,
            self.organization.as_ref(),
        );
        require_present(
            &mut violations,
            "user",
            STRATEGY_USER_REQUIRED,
            self.user.as_ref(),
        );
        if let Some(organization) = &self.organization {
            require_not_empty(
                &mut violations,
                "organization.targetId",
                STRATEGY_TARGET_ID_REQUIRED,
                organization.target_id.as_deref(),
            );
        }
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Organization {
    pub target_id: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct User {
    pub default_password: Option<String>,
    pub enabled: Option<bool>,
    pub email_notify: Option<bool>,
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::Locale;

    use super::*;

    fn job(mode: Mode, day_of_week: &[DayOfWeek], value: &str) -> JobConfig {
        JobConfig {
            mode: Some(mode),
            day_of_week: day_of_week.to_vec(),
            value: Some(value.to_string()),
        }
    }

    #[test]
    fn job_config_serializes_camel_case_and_accepts_alias_fields() {
        let config = job(
            Mode::Timed,
            &[DayOfWeek::Monday, DayOfWeek::Friday],
            "8:30:00",
        );
        let json = serde_json::to_value(&config).expect("job config serializes");
        assert_eq!(json["mode"], "timed");
        assert_eq!(json["dayOfWeek"][0], "monday");
        assert_eq!(json["dayOfWeek"][1], "friday");
        assert_eq!(json["value"], "8:30:00");
        assert!(json.get("day_of_week").is_none());

        for alias in ["time", "interval"] {
            let raw = format!(r#"{{"mode":"period","dayOfWeek":["always"],"{alias}":"3"}}"#);
            let decoded: JobConfig = serde_json::from_str(&raw).expect("alias deserializes");
            assert_eq!(decoded.value.as_deref(), Some("3"));
            assert_eq!(decoded.mode, Some(Mode::Period));
            assert_eq!(decoded.day_of_week, vec![DayOfWeek::Always]);
        }
    }

    #[test]
    fn job_config_and_strategy_config_validate_their_required_fields() {
        let violations = JobConfig::default()
            .validate()
            .expect_err("empty job config is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(fields, vec!["mode", "dayOfWeek", "value"]);
        assert_eq!(violations[0].message_key(), MODE_REQUIRED);
        assert_eq!(violations[1].message_key(), DAY_OF_WEEK_REQUIRED);
        assert_eq!(violations[2].message_key(), VALUE_REQUIRED);
        assert!(
            job(Mode::Period, &[DayOfWeek::Always], "3")
                .validate()
                .is_ok()
        );

        let empty = StrategyConfig::default();
        let violations = empty.validate().expect_err("empty strategy is rejected");
        let fields: Vec<_> = violations.iter().map(ValidationViolation::field).collect();
        assert_eq!(fields, vec!["organization", "user"]);
        let missing_target = StrategyConfig {
            organization: Some(Organization::default()),
            user: Some(User::default()),
        };
        let violations = missing_target
            .validate()
            .expect_err("missing target id is rejected");
        assert_eq!(violations[0].field(), "organization.targetId");
        assert_eq!(violations[0].message_key(), STRATEGY_TARGET_ID_REQUIRED);
        assert!(
            StrategyConfig {
                organization: Some(Organization {
                    target_id: Some("org-1".to_string()),
                }),
                user: Some(User {
                    default_password: Some("secret".to_string()),
                    enabled: Some(true),
                    email_notify: Some(false),
                }),
            }
            .validate()
            .is_ok()
        );
    }

    #[test]
    fn strategy_config_serializes_camel_case_nested_user_fields() {
        let config = StrategyConfig {
            organization: Some(Organization {
                target_id: Some("org-1".to_string()),
            }),
            user: Some(User {
                default_password: Some("welcome".to_string()),
                enabled: Some(true),
                email_notify: Some(true),
            }),
        };
        let json = serde_json::to_value(&config).expect("strategy config serializes");
        assert_eq!(json["organization"]["targetId"], "org-1");
        assert_eq!(json["user"]["defaultPassword"], "welcome");
        assert_eq!(json["user"]["emailNotify"], true);
        let decoded: StrategyConfig =
            serde_json::from_value(json).expect("strategy config deserializes");
        assert_eq!(decoded, config);
    }

    #[test]
    fn cron_expression_matches_timed_and_period_examples() {
        let timed = job(Mode::Timed, &[DayOfWeek::Monday], "8:30:00");
        assert_eq!(
            timed
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 30 8 ? * 1"
        );
        let padded = job(
            Mode::Timed,
            &[DayOfWeek::Monday, DayOfWeek::Friday],
            "08:05:09",
        );
        assert_eq!(
            padded
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "9 5 8 ? * 1,5"
        );
        let period = job(Mode::Period, &[DayOfWeek::Always], "3");
        assert_eq!(
            period
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 0/3 ? * 1-7"
        );
        assert_eq!(
            period
                .get_cron_expression(CronType::Quartz)
                .expect("cron expression"),
            "0 0 0/3 ? * 1-7"
        );
        let sunday = job(Mode::Period, &[DayOfWeek::Sunday], "1");
        assert_eq!(
            sunday
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 0/1 ? * 7"
        );
        let midnight = job(Mode::Timed, &[DayOfWeek::Always], "0:00:00");
        assert_eq!(
            midnight
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 0 ? * 1-7"
        );
        let ordered = job(
            Mode::Timed,
            &[DayOfWeek::Wednesday, DayOfWeek::Tuesday],
            "23:59:59",
        );
        assert_eq!(
            ordered
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "59 59 23 ? * 3,2"
        );
        let duplicated = job(
            Mode::Timed,
            &[DayOfWeek::Monday, DayOfWeek::Monday],
            "12:00:00",
        );
        assert_eq!(
            duplicated
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 12 ? * 1,1"
        );
        let always = job(
            Mode::Timed,
            &[DayOfWeek::Monday, DayOfWeek::Always],
            "12:00:00",
        );
        assert_eq!(
            always
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 12 ? * 1-7"
        );
        let end_of_day = job(Mode::Timed, &[DayOfWeek::Monday], "24:00:00");
        assert_eq!(
            end_of_day
                .get_cron_expression(CronType::Extended)
                .expect("cron expression"),
            "0 0 0 ? * 1"
        );
    }

    #[test]
    fn cron_expression_rejects_invalid_inputs_and_unsupported_types() {
        let valid = job(Mode::Period, &[DayOfWeek::Monday], "3");
        for cron_type in [CronType::Cron4j, CronType::Unix, CronType::Extended53] {
            let error = valid
                .get_cron_expression(cron_type)
                .expect_err("unsupported cron type fails");
            assert_eq!(error.error_code(), "unknown_exception");
            assert_eq!(error.http_status(), 500);
            assert_eq!(
                error.description(),
                Messages::get_locale(
                    Locale::ZhCn,
                    "error.communal.job_config.unsupported_cron_type",
                    &[cron_type.name().to_string()],
                )
            );
        }
        for invalid_period in ["0", "24", "-1", "abc", "", " 3", "3.0"] {
            let config = job(Mode::Period, &[DayOfWeek::Always], invalid_period);
            assert!(
                config.get_cron_expression(CronType::Extended).is_err(),
                "period {invalid_period:?} must be rejected"
            );
        }
        for invalid_time in [
            "8:5:00", "8:30:0", "0:0:0", "23:60:00", "23:59:60", "25:00:00",
        ] {
            let config = job(Mode::Timed, &[DayOfWeek::Always], invalid_time);
            assert!(
                config.get_cron_expression(CronType::Extended).is_err(),
                "time {invalid_time:?} must be rejected"
            );
        }
        let empty_days = JobConfig {
            mode: Some(Mode::Timed),
            day_of_week: Vec::new(),
            value: Some("8:30:00".to_string()),
        };
        assert!(empty_days.get_cron_expression(CronType::Extended).is_err());
        let missing_mode = JobConfig {
            mode: None,
            ..valid.clone()
        };
        assert!(
            missing_mode
                .get_cron_expression(CronType::Extended)
                .is_err()
        );
        let missing_value = JobConfig {
            value: None,
            ..valid
        };
        assert!(
            missing_value
                .get_cron_expression(CronType::Extended)
                .is_err()
        );
    }

    #[test]
    fn mode_weekday_and_cron_type_expose_their_codes() {
        assert_eq!(
            serde_json::to_value(Mode::Period).expect("serializes"),
            "period"
        );
        assert_eq!(
            serde_json::to_value(Mode::Timed).expect("serializes"),
            "timed"
        );
        let days = [
            (DayOfWeek::Always, "always", "1-7"),
            (DayOfWeek::Monday, "monday", "1"),
            (DayOfWeek::Tuesday, "tuesday", "2"),
            (DayOfWeek::Wednesday, "wednesday", "3"),
            (DayOfWeek::Thursday, "thursday", "4"),
            (DayOfWeek::Friday, "friday", "5"),
            (DayOfWeek::Saturday, "saturday", "6"),
            (DayOfWeek::Sunday, "sunday", "7"),
        ];
        for (day, json_name, cron_code) in days {
            assert_eq!(serde_json::to_value(day).expect("serializes"), json_name);
            assert_eq!(day.cron_code(), cron_code);
        }
        for (cron_type, name) in [
            (CronType::Cron4j, "CRON4J"),
            (CronType::Quartz, "QUARTZ"),
            (CronType::Unix, "UNIX"),
            (CronType::Extended, "EXTENDED"),
            (CronType::Extended53, "EXTENDED53"),
        ] {
            assert_eq!(cron_type.name(), name);
            assert_eq!(cron_type.to_string(), name);
        }
    }
}
