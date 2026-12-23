use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::entity::{GeoLocation, Target, UserAgent};
use crate::enums::EventStatus;
use crate::error::AuditError;
use crate::event::types::EventType;

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuditListQuery {
    pub username: Option<String>,
    pub event_type: Option<Vec<EventType>>,
    pub user_type: Option<String>,
    pub event_status: Option<EventStatus>,
    #[serde(with = "date_format")]
    pub start_event_time: Option<NaiveDateTime>,
    #[serde(with = "date_format")]
    pub end_event_time: Option<NaiveDateTime>,
}

impl AuditListQuery {
    pub fn validate(&self) -> Result<(), AuditError> {
        if self.user_type.is_none() {
            return Err(AuditError::RequiredUserType);
        }
        Ok(())
    }
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuditListResult {
    pub id: Option<String>,
    pub username: Option<String>,
    pub user_id: Option<String>,
    pub user_type: Option<String>,
    pub user_agent: Option<UserAgent>,
    pub geo_location: Option<GeoLocation>,
    pub event_type: Option<String>,
    #[serde(with = "date_format")]
    pub event_time: Option<NaiveDateTime>,
    pub event_status: Option<EventStatus>,
    pub targets: Option<Vec<Target>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct DictResult {
    pub name: String,
    pub code: String,
    pub types: Vec<AuditType>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AuditType {
    pub name: String,
    pub code: String,
}

mod date_format {
    use chrono::NaiveDateTime;
    use serde::de::Error as _;
    use serde::{Deserialize, Deserializer, Serializer};

    pub fn serialize<S: Serializer>(
        value: &Option<NaiveDateTime>,
        serializer: S,
    ) -> Result<S::Ok, S::Error> {
        match value {
            Some(value) => {
                serializer.serialize_some(&value.format("%Y-%m-%d %H:%M:%S").to_string())
            }
            None => serializer.serialize_none(),
        }
    }

    pub fn deserialize<'de, D: Deserializer<'de>>(
        deserializer: D,
    ) -> Result<Option<NaiveDateTime>, D::Error> {
        let value = Option::<String>::deserialize(deserializer)?;
        match value {
            Some(value) => parse(&value).map(Some).map_err(D::Error::custom),
            None => Ok(None),
        }
    }

    fn parse(value: &str) -> Result<NaiveDateTime, chrono::ParseError> {
        NaiveDateTime::parse_from_str(value, "%Y-%m-%d %H:%M:%S")
            .or_else(|_| NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S"))
            .or_else(|_| NaiveDateTime::parse_from_str(value, "%Y-%m-%dT%H:%M:%S%.f"))
    }
}

#[cfg(test)]
mod tests {
    use chrono::NaiveDate;

    use crate::endpoint::payload::{AuditListQuery, AuditListResult};
    use crate::enums::EventStatus;
    use crate::error::AuditError;
    use crate::event::types::EventType;

    #[test]
    fn deserializes_query_and_validates_required_user_type() {
        let query: AuditListQuery = serde_json::from_str(
            r#"{"username":"alice","eventType":["brainid:event:login:uc"],"userType":"user","eventStatus":"success","startEventTime":"2026-12-01 00:00:00","endEventTime":"2026-12-09T23:59:00"}"#,
        )
        .unwrap();
        assert_eq!(query.username.as_deref(), Some("alice"));
        assert_eq!(query.event_type, Some(vec![EventType::LoginUc]));
        assert_eq!(query.event_status, Some(EventStatus::Success));
        assert_eq!(
            query.start_event_time,
            NaiveDate::from_ymd_opt(2026, 12, 1)
                .unwrap()
                .and_hms_opt(0, 0, 0)
        );
        assert!(query.validate().is_ok());
        let missing = AuditListQuery::default();
        assert_eq!(
            missing.validate().unwrap_err(),
            AuditError::RequiredUserType
        );
    }

    #[test]
    fn serializes_audit_result_with_formatted_event_time() {
        let result = AuditListResult {
            id: Some("audit-1".to_string()),
            event_type: Some("登录用户中心".to_string()),
            event_time: Some(
                NaiveDate::from_ymd_opt(2026, 12, 9)
                    .unwrap()
                    .and_hms_opt(14, 30, 15)
                    .unwrap(),
            ),
            event_status: Some(EventStatus::Success),
            ..AuditListResult::default()
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["eventTime"], "2026-12-09 14:30:15");
        assert_eq!(value["eventStatus"], "success");
        let decoded: AuditListResult = serde_json::from_value(value).unwrap();
        assert_eq!(decoded, result);
    }
}
