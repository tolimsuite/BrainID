use brainid_communal::enums::account::{CustomFieldScope, CustomFieldType};
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CustomFieldResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    pub scope: Option<CustomFieldScope>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub key: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub label: Option<String>,
    pub field_type: Option<CustomFieldType>,
    pub required: bool,
    pub options: Vec<String>,
    pub enabled: bool,
    pub sort: i32,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub remark: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub create_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub update_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CustomFieldCreateParam {
    pub scope: Option<CustomFieldScope>,
    pub key: Option<String>,
    pub label: Option<String>,
    pub field_type: Option<CustomFieldType>,
    pub required: Option<bool>,
    pub options: Option<Vec<String>>,
    pub enabled: Option<bool>,
    pub sort: Option<i32>,
    pub remark: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct CustomFieldUpdateParam {
    pub id: Option<String>,
    pub label: Option<String>,
    pub field_type: Option<CustomFieldType>,
    pub required: Option<bool>,
    pub options: Option<Vec<String>>,
    pub enabled: Option<bool>,
    pub sort: Option<i32>,
    pub remark: Option<String>,
}
