use brainid_communal::enums::identitysource::IdentitySourceProvider;
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};

use crate::domain::{Dept, User};
use crate::enums::IdentitySourceEventReceiveType;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum IdentitySourceEventPayload {
    Users(Vec<User>),
    Depts(Vec<Dept>),
    Ids(Vec<String>),
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct IdentitySourceEventProcessData {
    pub id: String,
    pub data: IdentitySourceEventPayload,
    pub provider: IdentitySourceProvider,
    pub event_time: DateTime<Utc>,
    pub event_type: IdentitySourceEventReceiveType,
}
