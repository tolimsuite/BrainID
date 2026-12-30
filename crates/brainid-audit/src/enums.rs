use std::fmt;

use brainid_communal::enums::EnumParseError;
use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Local, Utc};
use serde::de::Error as _;
use serde::{Deserialize, Deserializer, Serialize, Serializer};

use crate::error::AuditError;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum EventStatus {
    Success,
    Fail,
}

impl EventStatus {
    pub const ALL: &'static [EventStatus] = &[EventStatus::Success, EventStatus::Fail];

    pub const fn code_str(self) -> &'static str {
        match self {
            Self::Success => "success",
            Self::Fail => "fail",
        }
    }

    pub fn desc(self) -> String {
        Messages::get0(&format!("display.audit.event_status.{}", self.code_str()))
    }

    pub fn from_code(code: &str) -> Option<Self> {
        match code {
            "success" => Some(Self::Success),
            "fail" => Some(Self::Fail),
            _ => None,
        }
    }

    pub fn parse(code: &str) -> Result<Self, AuditError> {
        Self::from_code(code).ok_or_else(|| AuditError::UnknownEventStatus(code.to_string()))
    }
}

impl BaseEnum for EventStatus {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        EventStatus::desc(*self)
    }
}

impl fmt::Display for EventStatus {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl Serialize for EventStatus {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> Deserialize<'de> for EventStatus {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        let code = String::deserialize(deserializer)?;
        Self::from_code(&code)
            .ok_or_else(|| D::Error::custom(EnumParseError::new("EventStatus", &code)))
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum TargetType {
    User,
    UserDetail,
    UserGroup,
    UserGroupMember,
    IdentitySource,
    Organization,
    Application,
    ApplicationAccount,
    Session,
    AppPermissionResource,
    AppPermissionPolicy,
    AppPermissionRole,
    AppGroup,
    Role,
    Administrator,
    PasswordPolicy,
    AuthenticationPolicy,
    MailTemplate,
    IdentityProvider,
    Mgt,
    Uc,
    UserIdp,
    SystemConfig,
    Position,
    CustomField,
}

impl TargetType {
    pub const ALL: &'static [TargetType] = &[
        TargetType::User,
        TargetType::UserDetail,
        TargetType::UserGroup,
        TargetType::UserGroupMember,
        TargetType::IdentitySource,
        TargetType::Organization,
        TargetType::Application,
        TargetType::ApplicationAccount,
        TargetType::Session,
        TargetType::AppPermissionResource,
        TargetType::AppPermissionPolicy,
        TargetType::AppPermissionRole,
        TargetType::AppGroup,
        TargetType::Role,
        TargetType::Administrator,
        TargetType::PasswordPolicy,
        TargetType::AuthenticationPolicy,
        TargetType::MailTemplate,
        TargetType::IdentityProvider,
        TargetType::Mgt,
        TargetType::Uc,
        TargetType::UserIdp,
        TargetType::SystemConfig,
        TargetType::Position,
        TargetType::CustomField,
    ];

    pub const fn code_str(self) -> &'static str {
        match self {
            Self::User => "user",
            Self::UserDetail => "user_detail",
            Self::UserGroup => "user_group",
            Self::UserGroupMember => "user_group_member",
            Self::IdentitySource => "identity_source",
            Self::Organization => "organization",
            Self::Application => "application",
            Self::ApplicationAccount => "application_account",
            Self::Session => "session",
            Self::AppPermissionResource => "app_permission_resource",
            Self::AppPermissionPolicy => "app_permission_policy",
            Self::AppPermissionRole => "app_permission_role",
            Self::AppGroup => "app_group",
            Self::Role => "role",
            Self::Administrator => "administrator",
            Self::PasswordPolicy => "password_policy",
            Self::AuthenticationPolicy => "authentication_policy",
            Self::MailTemplate => "mail_template",
            Self::IdentityProvider => "identity_provider",
            Self::Mgt => "mgt",
            Self::Uc => "uc",
            Self::UserIdp => "user_idp",
            Self::SystemConfig => "system_config",
            Self::Position => "position",
            Self::CustomField => "custom_field",
        }
    }

    pub fn desc(self) -> String {
        Messages::get0(&format!("display.audit.target_type.{}", self.code_str()))
    }

    pub fn from_code(code: &str) -> Option<Self> {
        if code == "portal" {
            return Some(Self::Uc);
        }
        Self::ALL
            .iter()
            .copied()
            .find(|target_type| target_type.code_str() == code)
    }

    pub fn parse(code: &str) -> Result<Self, AuditError> {
        Self::from_code(code).ok_or_else(|| AuditError::InvalidTargetType(code.to_string()))
    }
}

impl BaseEnum for TargetType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        TargetType::desc(*self)
    }
}

impl fmt::Display for TargetType {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl Serialize for TargetType {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> Deserialize<'de> for TargetType {
    fn deserialize<D: Deserializer<'de>>(deserializer: D) -> Result<Self, D::Error> {
        let code = String::deserialize(deserializer)?;
        Self::from_code(&code)
            .ok_or_else(|| D::Error::custom(EnumParseError::new("TargetType", &code)))
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum CalendarInterval {
    Hour,
    Day,
    Month,
}

impl CalendarInterval {
    pub const fn code(self) -> &'static str {
        match self {
            Self::Hour => "hour",
            Self::Day => "day",
            Self::Month => "month",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum AuditTimeInterval {
    Hour,
    Day,
    Month,
}

impl AuditTimeInterval {
    pub const fn calendar_interval(self) -> CalendarInterval {
        match self {
            Self::Hour => CalendarInterval::Hour,
            Self::Day => CalendarInterval::Day,
            Self::Month => CalendarInterval::Month,
        }
    }

    pub fn format(self, epoch_millis: i64) -> Option<String> {
        let utc = DateTime::<Utc>::from_timestamp_millis(epoch_millis)?;
        let local = utc.with_timezone(&Local);
        let pattern = match self {
            Self::Hour => "%H:00",
            Self::Day => "%d",
            Self::Month => "%m",
        };
        Some(local.format(pattern).to_string())
    }
}

#[cfg(test)]
mod tests {
    use chrono::{Local, TimeZone};

    use super::*;

    #[test]
    fn formats_bucket_labels_for_each_interval() {
        let local = Local
            .with_ymd_and_hms(2026, 12, 9, 14, 5, 0)
            .single()
            .unwrap();
        let epoch_millis = local.timestamp_millis();
        assert_eq!(
            AuditTimeInterval::Hour.format(epoch_millis).as_deref(),
            Some("14:00")
        );
        assert_eq!(
            AuditTimeInterval::Day.format(epoch_millis).as_deref(),
            Some("09")
        );
        assert_eq!(
            AuditTimeInterval::Month.format(epoch_millis).as_deref(),
            Some("12")
        );
        assert!(AuditTimeInterval::Hour.format(i64::MIN).is_none());
    }

    #[test]
    fn event_status_round_trips_through_its_code() {
        for status in EventStatus::ALL {
            let json = serde_json::to_string(status).unwrap();
            assert_eq!(json, format!("\"{}\"", status.code_str()));
            let parsed: EventStatus = serde_json::from_str(&json).unwrap();
            assert_eq!(parsed, *status);
        }
        assert_eq!(
            EventStatus::from_code("success"),
            Some(EventStatus::Success)
        );
        assert_eq!(EventStatus::from_code("fail"), Some(EventStatus::Fail));
        assert_eq!(EventStatus::from_code("bogus"), None);
        assert_eq!(
            EventStatus::parse("bogus").unwrap_err(),
            AuditError::UnknownEventStatus("bogus".to_string())
        );
        assert!(serde_json::from_str::<EventStatus>("\"bogus\"").is_err());
    }

    #[test]
    fn target_type_round_trips_through_its_code() {
        assert_eq!(TargetType::ALL.len(), 25);
        for target_type in TargetType::ALL {
            assert_eq!(
                TargetType::from_code(target_type.code_str()),
                Some(*target_type)
            );
            let json = serde_json::to_string(target_type).unwrap();
            let parsed: TargetType = serde_json::from_str(&json).unwrap();
            assert_eq!(parsed, *target_type);
        }
        assert_eq!(TargetType::from_code("bogus"), None);
        assert_eq!(TargetType::from_code("portal"), Some(TargetType::Uc));
        assert_eq!(
            serde_json::from_str::<TargetType>("\"portal\"").unwrap(),
            TargetType::Uc
        );
        assert_eq!(serde_json::to_string(&TargetType::Uc).unwrap(), "\"uc\"");
        assert_eq!(
            TargetType::parse("bogus").unwrap_err(),
            AuditError::InvalidTargetType("bogus".to_string())
        );
        assert!(serde_json::from_str::<TargetType>("\"bogus\"").is_err());
    }

    #[test]
    fn localized_descriptions_cover_both_bundles() {
        using_locale(brainid_support::i18n::Locale::ZhCn, || {
            assert_eq!(EventStatus::Success.desc(), "成功");
            assert_eq!(EventStatus::Fail.desc(), "失败");
            assert_eq!(TargetType::MailTemplate.desc(), "邮件模板");
            assert_eq!(TargetType::AuthenticationPolicy.desc(), "认证策略");
            for status in EventStatus::ALL {
                assert!(!status.desc().starts_with("display."));
            }
            for target_type in TargetType::ALL {
                assert!(!target_type.desc().starts_with("display."));
            }
        });
        using_locale(brainid_support::i18n::Locale::EnUs, || {
            assert_eq!(EventStatus::Success.desc(), "Success");
            assert_eq!(TargetType::MailTemplate.desc(), "Mail template");
        });
    }

    fn using_locale(locale: brainid_support::i18n::Locale, run: impl FnOnce()) {
        let runtime = tokio::runtime::Builder::new_current_thread()
            .build()
            .unwrap();
        runtime.block_on(brainid_support::i18n::with_locale(locale, async { run() }));
    }
}
