use crate::entity::{Actor, Event, GeoLocation, Target, UserAgent};

#[derive(Debug, Clone, PartialEq)]
pub struct AuditEvent {
    pub request_id: Option<String>,
    pub session_id: Option<String>,
    pub actor: Option<Actor>,
    pub event: Event,
    pub user_agent: Option<UserAgent>,
    pub geo_location: Option<GeoLocation>,
    pub targets: Option<Vec<Target>>,
}

impl AuditEvent {
    pub fn new(
        request_id: Option<String>,
        session_id: Option<String>,
        actor: Option<Actor>,
        event: Event,
        user_agent: Option<UserAgent>,
        geo_location: Option<GeoLocation>,
        targets: Option<Vec<Target>>,
    ) -> Self {
        Self {
            request_id,
            session_id,
            actor,
            event,
            user_agent,
            geo_location,
            targets,
        }
    }
}
