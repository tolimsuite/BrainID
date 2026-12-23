use brainid_support::repository::base::BaseEntity;
use brainid_support::security::userdetails::UserType;
use chrono::NaiveDateTime;
use serde::ser::SerializeStruct;
use serde::{Deserialize, Serialize, Serializer};

use crate::enums::{EventStatus, TargetType};
use crate::event::types::EventType;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Actor {
    pub id: String,
    #[serde(rename = "type")]
    pub r#type: UserType,
    #[serde(default)]
    pub auth_type: Option<String>,
}

impl Actor {
    pub const ACTOR_ID: &'static str = "actor.id.keyword";
    pub const ACTOR_TYPE: &'static str = "actor.type.keyword";
    pub const ACTOR_AUTH_TYPE: &'static str = "actor.auth_type.keyword";

    pub fn new(id: impl Into<String>, r#type: UserType, auth_type: Option<String>) -> Self {
        Self {
            id: id.into(),
            r#type,
            auth_type,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuditEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub request_id: Option<String>,
    pub session_id: Option<String>,
    pub targets: Option<Vec<Target>>,
    pub user_agent: Option<UserAgent>,
    pub geo_location: Option<GeoLocation>,
    pub event_type: Option<EventType>,
    pub event_param: Option<String>,
    pub event_content: Option<String>,
    pub event_result: Option<String>,
    pub event_time: Option<NaiveDateTime>,
    pub event_status: Option<EventStatus>,
    pub actor_id: Option<String>,
    pub actor_type: Option<UserType>,
    pub actor_auth_type: Option<String>,
}

impl AuditEntity {
    pub const EVENT_TYPE_FIELD_NAME: &'static str = "eventType";
    pub const ACTOR_ID_FIELD_NAME: &'static str = "actorId";
    pub const EVENT_TIME_FIELD_NAME: &'static str = "eventTime";

    pub fn id(&self) -> Option<&str> {
        self.base.id.as_deref()
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Event {
    #[serde(rename = "type")]
    pub event_type: EventType,
    #[serde(default)]
    pub param: Option<String>,
    #[serde(default)]
    pub content: Option<String>,
    #[serde(default)]
    pub result: Option<String>,
    pub time: NaiveDateTime,
    pub status: EventStatus,
}

impl Event {
    pub const EVENT_TYPE: &'static str = "event.type.keyword";
    pub const EVENT_TIME: &'static str = "event.time";
    pub const EVENT_STATUS: &'static str = "event.status.keyword";

    pub fn new(event_type: EventType, time: NaiveDateTime, status: EventStatus) -> Self {
        Self {
            event_type,
            param: None,
            content: None,
            result: None,
            time,
            status,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct GeoLocation {
    #[serde(default)]
    pub ip: Option<String>,
    #[serde(default)]
    pub continent_code: Option<String>,
    #[serde(default)]
    pub continent_name: Option<String>,
    #[serde(default)]
    pub country_code: Option<String>,
    #[serde(default)]
    pub country_name: Option<String>,
    #[serde(default)]
    pub province_code: Option<String>,
    #[serde(default)]
    pub province_name: Option<String>,
    #[serde(default)]
    pub city_code: Option<String>,
    #[serde(default)]
    pub city_name: Option<String>,
    #[serde(default)]
    pub point: Option<GeoPoint>,
    #[serde(default)]
    pub provider: Option<GeoLocationProvider>,
}

impl GeoLocation {
    pub const GEO_LOCATION_PROVINCE_CODE: &'static str = "geo_location.province_code.keyword";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GeoLocationProvider {
    pub provider: Option<String>,
    pub name: Option<String>,
}

impl GeoLocationProvider {
    pub fn new(provider: impl Into<String>, name: impl Into<String>) -> Self {
        Self {
            provider: Some(provider.into()),
            name: Some(name.into()),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
pub struct GeoPoint {
    pub lat: f64,
    pub lon: f64,
}

impl GeoPoint {
    pub const fn new(lat: f64, lon: f64) -> Self {
        Self { lat, lon }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Target {
    pub id: String,
    #[serde(default)]
    pub name: Option<String>,
    #[serde(rename = "type")]
    pub r#type: TargetType,
}

impl Target {
    pub const TARGET_ID_KEYWORD: &'static str = "target.id.keyword";

    pub fn new(id: impl Into<String>, name: impl Into<String>, r#type: TargetType) -> Self {
        Self {
            id: id.into(),
            name: Some(name.into()),
            r#type,
        }
    }

    /// A target legacy builds without `name` (Lombok leaves it null).
    pub fn without_name(id: impl Into<String>, r#type: TargetType) -> Self {
        Self {
            id: id.into(),
            name: None,
            r#type,
        }
    }

    pub fn type_name(&self) -> String {
        self.r#type.desc()
    }
}

impl Serialize for Target {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut state = serializer.serialize_struct("Target", 4)?;
        state.serialize_field("id", &self.id)?;
        state.serialize_field("name", &self.name)?;
        state.serialize_field("type", &self.r#type)?;
        state.serialize_field("typeName", &self.type_name())?;
        state.end()
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserAgent {
    pub device_type: Option<String>,
    pub platform: Option<String>,
    pub platform_version: Option<String>,
    pub browser: Option<String>,
    pub browser_type: Option<String>,
    pub browser_major_version: Option<String>,
}

impl UserAgent {
    pub const USER_AGENT_BROWSER: &'static str = "user_agent.browser.keyword";
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn target_serializes_its_computed_type_name() {
        let target = Target::new("app-1", "Application", TargetType::Application);
        let value = serde_json::to_value(&target).unwrap();
        assert_eq!(value["id"], "app-1");
        assert_eq!(value["name"], "Application");
        assert_eq!(value["type"], "application");
        assert_eq!(value["typeName"], "应用");
        let decoded: Target = serde_json::from_value(value).unwrap();
        assert_eq!(decoded, target);
    }

    #[test]
    fn audit_entity_camel_case_serialization_keeps_base_fields() {
        let entity = AuditEntity {
            base: BaseEntity {
                id: Some("audit-1".to_string()),
                ..BaseEntity::default()
            },
            request_id: Some("request-1".to_string()),
            event_type: Some(EventType::LoginUc),
            event_status: Some(EventStatus::Success),
            ..AuditEntity::default()
        };
        let value = serde_json::to_value(&entity).unwrap();
        assert_eq!(value["id"], "audit-1");
        assert_eq!(value["requestId"], "request-1");
        assert_eq!(value["eventType"], "brainid:event:login:uc");
        assert_eq!(value["eventStatus"], "success");
        assert_eq!(entity.id(), Some("audit-1"));
    }

    #[test]
    fn user_agent_and_geo_location_default_to_empty_fields() {
        let user_agent = UserAgent::default();
        let value = serde_json::to_value(&user_agent).unwrap();
        assert!(value["deviceType"].is_null());
        let geo = GeoLocation {
            ip: Some("10.0.0.1".to_string()),
            province_code: Some("11".to_string()),
            point: Some(GeoPoint::new(39.9, 116.4)),
            provider: Some(GeoLocationProvider::new("maxmind", "MaxMind")),
            ..GeoLocation::default()
        };
        let value = serde_json::to_value(&geo).unwrap();
        assert_eq!(value["provinceCode"], "11");
        assert_eq!(value["point"]["lat"], 39.9);
        assert_eq!(value["provider"]["name"], "MaxMind");
    }
}
