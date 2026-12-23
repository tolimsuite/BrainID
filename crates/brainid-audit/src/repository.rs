use serde::{Deserialize, Serialize};

use crate::entity::AuditEntity;
use crate::error::AuditError;

pub trait AuditRepository {
    fn save(&self, entity: &mut AuditEntity) -> Result<(), AuditError>;
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AuditStatisticsResult {
    pub key: Option<String>,
    pub count: i64,
}

impl AuditStatisticsResult {
    pub fn new(key: Option<String>, count: i64) -> Self {
        Self { key, count }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AuthnQuantityResult {
    pub name: String,
    pub count: i64,
    pub status: String,
}

impl AuthnQuantityResult {
    pub fn new(name: impl Into<String>, count: i64, status: impl Into<String>) -> Self {
        Self {
            name: name.into(),
            count,
            status: status.into(),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct AuthnZoneResult {
    pub name: String,
    pub count: i64,
}

impl AuthnZoneResult {
    pub fn new(name: impl Into<String>, count: i64) -> Self {
        Self {
            name: name.into(),
            count,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuditUserProfile {
    pub full_name: Option<String>,
    pub username: Option<String>,
}

pub trait AuditUserRepository {
    fn find_by_id(&self, id: &str) -> Option<AuditUserProfile>;
}

#[cfg(test)]
mod tests {
    use super::{AuditStatisticsResult, AuthnQuantityResult, AuthnZoneResult};

    #[test]
    fn serializes_statistics_result_shapes() {
        let statistics = AuditStatisticsResult::new(Some("app-1".to_string()), 3);
        assert_eq!(
            serde_json::to_string(&statistics).unwrap(),
            r#"{"key":"app-1","count":3}"#
        );
        let quantity = AuthnQuantityResult::new("14:00", 5, "success");
        assert_eq!(
            serde_json::to_string(&quantity).unwrap(),
            r#"{"name":"14:00","count":5,"status":"success"}"#
        );
        let zone = AuthnZoneResult::new("11", 2);
        assert_eq!(
            serde_json::to_string(&zone).unwrap(),
            r#"{"name":"11","count":2}"#
        );
    }
}
