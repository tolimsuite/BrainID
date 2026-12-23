use brainid_communal::entity::app::AppAccountEntity;
use serde::{Deserialize, Serialize};

use crate::error::{ApiError, finish, require_not_blank, require_present};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountRequest {
    pub app_id: Option<String>,
    pub account: Option<String>,
    pub password: Option<String>,
    pub defaulted: Option<bool>,
}

impl AppAccountRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "appId",
            "validation.uc.app_id.required",
            self.app_id.as_ref(),
        );
        require_not_blank(
            &mut violations,
            "account",
            "validation.uc.app_account_name.required",
            self.account.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountResponse {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub app_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub user_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub account: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub password: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub defaulted: Option<bool>,
}

pub fn to_entity(request: &AppAccountRequest) -> AppAccountEntity {
    AppAccountEntity {
        app_id: request.app_id.clone(),
        account: request.account.clone(),
        password: request.password.clone(),
        defaulted: request.defaulted,
        ..AppAccountEntity::default()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn violation_fields(error: ApiError) -> Vec<&'static str> {
        match error {
            ApiError::Validation(items) => items.iter().map(|item| item.field).collect(),
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[test]
    fn requires_app_id_and_non_blank_account() {
        let error = AppAccountRequest::default().validate().unwrap_err();
        assert_eq!(violation_fields(error), ["appId", "account"]);
        let error = AppAccountRequest {
            app_id: Some("app-1".to_string()),
            account: Some("   ".to_string()),
            ..AppAccountRequest::default()
        }
        .validate()
        .unwrap_err();
        assert_eq!(violation_fields(error), ["account"]);
        assert!(
            AppAccountRequest {
                app_id: Some("app-1".to_string()),
                account: Some("alice".to_string()),
                password: None,
                defaulted: None,
            }
            .validate()
            .is_ok()
        );
    }

    #[test]
    fn converter_copies_request_fields() {
        let request = AppAccountRequest {
            app_id: Some("app-1".to_string()),
            account: Some("alice".to_string()),
            password: Some("raw".to_string()),
            defaulted: Some(true),
        };
        let entity = to_entity(&request);
        assert_eq!(entity.app_id.as_deref(), Some("app-1"));
        assert_eq!(entity.account.as_deref(), Some("alice"));
        assert_eq!(entity.password.as_deref(), Some("raw"));
        assert_eq!(entity.defaulted, Some(true));
        assert!(entity.base.id.is_none());
    }
}
