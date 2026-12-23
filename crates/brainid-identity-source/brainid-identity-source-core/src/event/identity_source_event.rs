use serde::{Deserialize, Serialize};

use crate::event::IdentitySourceEventType;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentitySourceEvent {
    pub id: Option<String>,
    pub identity_source_event_type: Option<IdentitySourceEventType>,
}

impl IdentitySourceEvent {
    pub fn new(id: impl Into<String>, identity_source_event_type: IdentitySourceEventType) -> Self {
        Self {
            id: Some(id.into()),
            identity_source_event_type: Some(identity_source_event_type),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_camel_case_event_payload() {
        let event = IdentitySourceEvent::new("source-1", IdentitySourceEventType::Register);
        let json = serde_json::to_value(&event).unwrap();
        assert_eq!(json["id"], "source-1");
        assert_eq!(json["identitySourceEventType"], "REGISTER");
        let decoded: IdentitySourceEvent = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, event);
    }

    #[test]
    fn tolerates_missing_event_type() {
        let decoded: IdentitySourceEvent = serde_json::from_str("{\"id\":\"source-1\"}").unwrap();
        assert_eq!(decoded.id.as_deref(), Some("source-1"));
        assert!(decoded.identity_source_event_type.is_none());
    }
}
