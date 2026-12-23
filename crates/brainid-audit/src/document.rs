use brainid_support::util::date::local_date_time_to_utc;
use chrono::{DateTime, NaiveDateTime, Utc};
use serde::{Deserialize, Serialize};

use crate::entity::{Actor, Event, GeoLocation, GeoPoint, Target, UserAgent};
use crate::event::audit_event::AuditEvent;

pub struct AuditDocumentFields;

impl AuditDocumentFields {
    pub const ACTOR_ID: &'static str = "actor.id";
    pub const ACTOR_TYPE: &'static str = "actor.type";
    pub const ACTOR_AUTH_TYPE: &'static str = "actor.auth_type";
    pub const EVENT_TYPE: &'static str = "event.type";
    pub const EVENT_TIME: &'static str = "event.time";
    pub const EVENT_STATUS: &'static str = "event.status";
    pub const TARGET_ID: &'static str = "targets.id";
    pub const GEO_PROVINCE_CODE: &'static str = "geo_location.province_code";
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditActorDocument {
    pub id: Option<String>,
    #[serde(rename = "type")]
    pub actor_type: Option<String>,
    pub auth_type: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditDocument {
    pub id: Option<String>,
    pub request_id: Option<String>,
    pub session_id: Option<String>,
    pub actor: Option<AuditActorDocument>,
    pub event: Option<AuditEventDocument>,
    pub targets: Option<Vec<AuditTargetDocument>>,
    pub user_agent: Option<AuditUserAgentDocument>,
    pub geo_location: Option<AuditGeoLocationDocument>,
    #[serde(rename = "@timestamp")]
    pub timestamp: Option<DateTime<Utc>>,
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditEventDocument {
    #[serde(rename = "type")]
    pub event_type: Option<String>,
    pub param: Option<String>,
    pub content: Option<String>,
    pub result: Option<String>,
    pub time: Option<DateTime<Utc>>,
    pub status: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditGeoLocationDocument {
    pub ip: Option<String>,
    pub continent_code: Option<String>,
    pub continent_name: Option<String>,
    pub country_code: Option<String>,
    pub country_name: Option<String>,
    pub province_code: Option<String>,
    pub province_name: Option<String>,
    pub city_code: Option<String>,
    pub city_name: Option<String>,
    pub point: Option<GeoPoint>,
    pub provider: Option<String>,
    pub provider_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditTargetDocument {
    pub id: Option<String>,
    pub name: Option<String>,
    #[serde(rename = "type")]
    pub target_type: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, rename_all = "snake_case")]
pub struct AuditUserAgentDocument {
    pub device_type: Option<String>,
    pub platform: Option<String>,
    pub platform_version: Option<String>,
    pub browser: Option<String>,
    pub browser_type: Option<String>,
    pub browser_major_version: Option<String>,
}

pub struct AuditDocumentConverter;

impl AuditDocumentConverter {
    pub fn to_document(audit_event: &AuditEvent, id: Option<String>) -> AuditDocument {
        let event = &audit_event.event;
        AuditDocument {
            id,
            request_id: audit_event.request_id.clone(),
            session_id: audit_event.session_id.clone(),
            actor: to_actor(audit_event.actor.as_ref()),
            event: Some(to_event(event)),
            targets: to_targets(audit_event.targets.as_deref()),
            user_agent: to_user_agent(audit_event.user_agent.as_ref()),
            geo_location: to_geo_location(audit_event.geo_location.as_ref()),
            timestamp: to_instant(event.time),
        }
    }
}

fn to_actor(actor: Option<&Actor>) -> Option<AuditActorDocument> {
    actor.map(|actor| AuditActorDocument {
        id: Some(actor.id.clone()),
        actor_type: Some(actor.r#type.r#type.clone()),
        auth_type: actor.auth_type.clone(),
    })
}

fn to_event(event: &Event) -> AuditEventDocument {
    AuditEventDocument {
        event_type: Some(event.event_type.code_str().to_string()),
        param: event.param.clone(),
        content: event.content.clone(),
        result: event.result.clone(),
        time: to_instant(event.time),
        status: Some(event.status.code_str().to_string()),
    }
}

fn to_targets(targets: Option<&[Target]>) -> Option<Vec<AuditTargetDocument>> {
    targets.map(|targets| {
        targets
            .iter()
            .map(|target| AuditTargetDocument {
                id: Some(target.id.clone()),
                name: target.name.clone(),
                target_type: Some(target.r#type.code_str().to_string()),
            })
            .collect()
    })
}

fn to_user_agent(user_agent: Option<&UserAgent>) -> Option<AuditUserAgentDocument> {
    user_agent.map(|user_agent| AuditUserAgentDocument {
        device_type: user_agent.device_type.clone(),
        platform: user_agent.platform.clone(),
        platform_version: user_agent.platform_version.clone(),
        browser: user_agent.browser.clone(),
        browser_type: user_agent.browser_type.clone(),
        browser_major_version: user_agent.browser_major_version.clone(),
    })
}

fn to_geo_location(geo_location: Option<&GeoLocation>) -> Option<AuditGeoLocationDocument> {
    geo_location.map(|geo_location| AuditGeoLocationDocument {
        ip: geo_location.ip.clone(),
        continent_code: geo_location.continent_code.clone(),
        continent_name: geo_location.continent_name.clone(),
        country_code: geo_location.country_code.clone(),
        country_name: geo_location.country_name.clone(),
        province_code: geo_location.province_code.clone(),
        province_name: geo_location.province_name.clone(),
        city_code: geo_location.city_code.clone(),
        city_name: geo_location.city_name.clone(),
        point: geo_location.point,
        provider: geo_location
            .provider
            .as_ref()
            .and_then(|provider| provider.provider.clone()),
        provider_name: geo_location
            .provider
            .as_ref()
            .and_then(|provider| provider.name.clone()),
    })
}

fn to_instant(time: NaiveDateTime) -> Option<DateTime<Utc>> {
    local_date_time_to_utc(time).ok()
}

#[cfg(test)]
mod tests {
    use brainid_support::security::userdetails::UserType;
    use brainid_support::util::date::local_date_time_to_utc;
    use chrono::{NaiveDate, NaiveDateTime};

    use crate::entity::{
        Actor, Event, GeoLocation, GeoLocationProvider, GeoPoint, Target, UserAgent,
    };
    use crate::enums::{EventStatus, TargetType};
    use crate::event::audit_event::AuditEvent;
    use crate::event::types::EventType;

    use super::AuditDocumentConverter;

    #[test]
    fn converts_audit_event_to_document() {
        let event_time = NaiveDate::from_ymd_opt(2026, 12, 9)
            .unwrap()
            .and_hms_opt(14, 30, 15)
            .unwrap();
        let actor = Actor::new("user-1", UserType::user(), Some("password".to_string()));
        let mut event = Event::new(EventType::LoginUc, event_time, EventStatus::Success);
        event.param = Some("param".to_string());
        event.content = Some("content".to_string());
        event.result = Some("result".to_string());
        let target = Target::new("app-1", "Application", TargetType::Application);
        let user_agent = UserAgent {
            device_type: Some("desktop".to_string()),
            platform: Some("macOS".to_string()),
            platform_version: Some("15".to_string()),
            browser: Some("Chrome".to_string()),
            browser_type: Some("chrome".to_string()),
            browser_major_version: Some("120".to_string()),
        };
        let geo_location = GeoLocation {
            ip: Some("10.0.0.1".to_string()),
            province_code: Some("11".to_string()),
            city_name: Some("Beijing".to_string()),
            point: Some(GeoPoint::new(39.9, 116.4)),
            provider: Some(GeoLocationProvider::new("maxmind", "MaxMind")),
            ..GeoLocation::default()
        };
        let audit_event = AuditEvent::new(
            Some("request-1".to_string()),
            Some("session-1".to_string()),
            Some(actor),
            event,
            Some(user_agent),
            Some(geo_location),
            Some(vec![target]),
        );

        let document =
            AuditDocumentConverter::to_document(&audit_event, Some("audit-1".to_string()));

        assert_eq!(document.id.as_deref(), Some("audit-1"));
        assert_eq!(document.request_id.as_deref(), Some("request-1"));
        assert_eq!(document.session_id.as_deref(), Some("session-1"));
        let actor = document.actor.as_ref().unwrap();
        assert_eq!(actor.id.as_deref(), Some("user-1"));
        assert_eq!(actor.actor_type.as_deref(), Some("user"));
        assert_eq!(actor.auth_type.as_deref(), Some("password"));
        let event = document.event.as_ref().unwrap();
        assert_eq!(
            event.event_type.as_deref(),
            Some(EventType::LoginUc.code_str())
        );
        assert_eq!(
            event.status.as_deref(),
            Some(EventStatus::Success.code_str())
        );
        let expected_time: NaiveDateTime = event_time;
        let expected_instant = local_date_time_to_utc(expected_time).unwrap();
        assert_eq!(event.time, Some(expected_instant));
        assert_eq!(document.timestamp, Some(expected_instant));
        let target = &document.targets.as_ref().unwrap()[0];
        assert_eq!(target.id.as_deref(), Some("app-1"));
        assert_eq!(target.target_type.as_deref(), Some("application"));
        let user_agent = document.user_agent.as_ref().unwrap();
        assert_eq!(user_agent.browser.as_deref(), Some("Chrome"));
        let geo_location = document.geo_location.as_ref().unwrap();
        assert_eq!(geo_location.province_code.as_deref(), Some("11"));
        assert_eq!(geo_location.provider.as_deref(), Some("maxmind"));
        let point = geo_location.point.unwrap();
        assert_eq!(point.lat, 39.9);
        assert_eq!(point.lon, 116.4);
    }

    #[test]
    fn serializes_document_field_names_for_elasticsearch() {
        let empty = crate::document::AuditDocument::default();
        let value = serde_json::to_value(empty).unwrap();
        assert!(value.get("@timestamp").is_some());
        assert!(value.get("request_id").is_some());
        assert!(value.get("geo_location").is_some());
    }
}
