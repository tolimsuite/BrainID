use brainid_support::repository::base::BaseEntity;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdminRoleEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub description: Option<String>,
    pub builtin: Option<bool>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdminRolePermissionEntity {
    pub id: Option<String>,
    pub role_id: Option<String>,
    pub permission_code: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AdminUserRoleEntity {
    pub id: Option<String>,
    pub user_id: Option<String>,
    pub role_id: Option<String>,
}
