use brainid_communal::constant::authn_constants::AUTHN_PATH;
use brainid_communal::entity::account::row::UserIdpBindRow;
use brainid_communal::entity::account::{UserDetailEntity, UserEntity};
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_communal::enums::MessageNoticeChannel;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Serialize};

use crate::error::{ApiError, finish, require_not_blank, require_not_empty, require_present};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UpdateUserInfoRequest {
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub avatar: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PrepareChangePasswordRequest {
    pub channel: Option<MessageNoticeChannel>,
}

impl PrepareChangePasswordRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_present(
            &mut violations,
            "channel",
            "validation.uc.channel.required",
            self.channel.as_ref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ChangePasswordRequest {
    pub new_password: Option<String>,
    pub verify_code: Option<String>,
    pub channel: Option<MessageNoticeChannel>,
}

impl ChangePasswordRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "newPassword",
            "validation.uc.new_password.required",
            self.new_password.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "verifyCode",
            "validation.uc.verification_code.required",
            self.verify_code.as_deref(),
        );
        require_present(
            &mut violations,
            "channel",
            "validation.uc.channel.required",
            self.channel.as_ref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ResetPasswordRequest {
    pub new_password: Option<String>,
    pub old_password: Option<String>,
}

impl ResetPasswordRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "newPassword",
            "validation.uc.new_password.required",
            self.new_password.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "oldPassword",
            "validation.uc.old_password.required",
            self.old_password.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PrepareChangePhoneRequest {
    pub phone: Option<String>,
    pub phone_region: Option<String>,
    pub password: Option<String>,
}

impl PrepareChangePhoneRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "phone",
            "validation.uc.phone.required",
            self.phone.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "phoneRegion",
            "validation.uc.phone_region.required",
            self.phone_region.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "password",
            "validation.uc.password.required",
            self.password.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ChangePhoneRequest {
    pub otp: Option<String>,
    pub phone: Option<String>,
}

impl ChangePhoneRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "otp",
            "validation.uc.otp.required",
            self.otp.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "phone",
            "validation.uc.phone.required",
            self.phone.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PrepareChangeEmailRequest {
    pub email: Option<String>,
    pub password: Option<String>,
}

impl PrepareChangeEmailRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "email",
            "validation.uc.email.required",
            self.email.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "password",
            "validation.uc.password.required",
            self.password.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ChangeEmailRequest {
    pub otp: Option<String>,
    pub email: Option<String>,
}

impl ChangeEmailRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_empty(
            &mut violations,
            "otp",
            "validation.uc.otp.required",
            self.otp.as_deref(),
        );
        require_not_empty(
            &mut violations,
            "email",
            "validation.uc.email.required",
            self.email.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AccountBindIdpRequest {
    pub username: Option<String>,
    pub password: Option<String>,
}

impl AccountBindIdpRequest {
    pub fn validate(&self) -> Result<(), ApiError> {
        let mut violations = Vec::new();
        require_not_blank(
            &mut violations,
            "username",
            "validation.uc.username.required",
            self.username.as_deref(),
        );
        require_not_blank(
            &mut violations,
            "password",
            "validation.uc.password.required",
            self.password.as_deref(),
        );
        finish(violations)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    #[serde(rename = "type", skip_serializing_if = "Option::is_none")]
    pub provider_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub category: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub authorization_uri: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct BoundIdpListResult {
    #[serde(flatten)]
    pub provider: IdentityProviderResult,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub idp_id: Option<String>,
    pub bound: bool,
}

pub fn to_user_entity(request: &UpdateUserInfoRequest) -> UserEntity {
    UserEntity {
        full_name: request.full_name.clone(),
        nick_name: request.nick_name.clone(),
        avatar: request.avatar.clone(),
        ..UserEntity::default()
    }
}

pub fn to_user_detail_entity() -> UserDetailEntity {
    UserDetailEntity::default()
}

pub fn identity_provider_authorization_path(
    provider_type: &str,
) -> Result<String, BrainIdException> {
    let known = matches!(
        provider_type,
        "feishu_oauth" | "dingtalk_oauth" | "sms" | "mail" | "username_password" | "form" | "jwt"
    );
    if !known {
        return Err(BrainIdException::new(Messages::get0(
            "error.authentication.idp.unknown_type",
        )));
    }
    Ok(format!("{AUTHN_PATH}/{provider_type}"))
}

pub fn to_bound_idp_list(
    providers: &[IdentityProviderEntity],
    bindings: &[UserIdpBindRow],
    auth_public_base_url: &str,
) -> Result<Vec<BoundIdpListResult>, BrainIdException> {
    let base_url = auth_public_base_url.trim_end_matches('/');
    let mut results = Vec::with_capacity(providers.len());
    for provider in providers {
        let idp_id = provider.base.id.clone().unwrap_or_default();
        let provider_type = provider.r#type.clone().unwrap_or_default();
        let path = identity_provider_authorization_path(&provider_type)?;
        let code = provider.code.clone().unwrap_or_default();
        let mut result = BoundIdpListResult {
            provider: IdentityProviderResult {
                code: provider.code.clone(),
                name: provider.name.clone(),
                provider_type: provider.r#type.clone(),
                category: provider.category.clone(),
                authorization_uri: Some(format!("{base_url}{path}/{code}")),
            },
            id: None,
            idp_id: Some(idp_id.clone()),
            bound: false,
        };
        for binding in bindings {
            if binding.idp_id.as_deref() == Some(idp_id.as_str()) {
                result.bound = true;
                result.id = binding.id.clone();
            }
        }
        results.push(result);
    }
    Ok(results)
}

#[cfg(test)]
mod tests {
    use brainid_communal::entity::authn::IdentityProviderEntity;
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    #[test]
    fn maps_editable_user_fields() {
        let request = UpdateUserInfoRequest {
            full_name: Some("Alice Doe".to_string()),
            nick_name: Some("alice".to_string()),
            avatar: Some("https://example.com/avatar.png".to_string()),
        };
        let entity = to_user_entity(&request);
        assert_eq!(entity.full_name.as_deref(), Some("Alice Doe"));
        assert_eq!(entity.nick_name.as_deref(), Some("alice"));
        assert_eq!(
            entity.avatar.as_deref(),
            Some("https://example.com/avatar.png")
        );
        assert!(entity.base.id.is_none());
        assert!(to_user_detail_entity().base.id.is_none());
    }

    fn provider() -> IdentityProviderEntity {
        IdentityProviderEntity {
            base: BaseEntity {
                id: Some("idp-1".to_string()),
                ..BaseEntity::default()
            },
            code: Some("feishu".to_string()),
            name: Some("Feishu".to_string()),
            r#type: Some("feishu_oauth".to_string()),
            category: Some("enterprise".to_string()),
            ..IdentityProviderEntity::default()
        }
    }

    #[test]
    fn maps_bound_identity_providers() {
        let bind = UserIdpBindRow {
            id: Some("bind-1".to_string()),
            user_id: Some("user-1".to_string()),
            idp_id: Some("idp-1".to_string()),
            open_id: Some("open-id".to_string()),
            ..UserIdpBindRow::default()
        };
        let results =
            to_bound_idp_list(&[provider()], &[bind], "https://sso.example.com/").unwrap();
        assert_eq!(results.len(), 1);
        let result = &results[0];
        assert_eq!(result.provider.code.as_deref(), Some("feishu"));
        assert!(result.bound);
        assert_eq!(result.id.as_deref(), Some("bind-1"));
        assert_eq!(
            result.provider.authorization_uri.as_deref(),
            Some("https://sso.example.com/apis/brainid.tolim.cn/v1/authn/feishu_oauth/feishu")
        );
        let json = serde_json::to_value(result).unwrap();
        assert_eq!(json["code"], "feishu");
        assert_eq!(json["type"], "feishu_oauth");
        assert_eq!(json["idpId"], "idp-1");
        assert_eq!(json["bound"], true);
        assert!(json.get("provider").is_none());
    }

    #[test]
    fn unbound_provider_omits_binding_id() {
        let results = to_bound_idp_list(&[provider()], &[], "https://sso.example.com").unwrap();
        assert!(!results[0].bound);
        assert!(results[0].id.is_none());
        let json = serde_json::to_value(&results[0]).unwrap();
        assert!(json.get("id").is_none());
        assert_eq!(json["idpId"], "idp-1");
    }

    #[test]
    fn unknown_provider_type_is_rejected() {
        let mut provider = provider();
        provider.r#type = Some("unknown".to_string());
        let error = to_bound_idp_list(&[provider], &[], "https://sso.example.com").unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.authentication.idp.unknown_type")
        );
    }

    #[test]
    fn validates_change_password_required_fields() {
        let violations = ChangePasswordRequest::default().validate().unwrap_err();
        match violations {
            ApiError::Validation(items) => {
                let fields: Vec<&'static str> = items.iter().map(|item| item.field).collect();
                assert_eq!(fields, ["newPassword", "verifyCode", "channel"]);
            }
            other => panic!("unexpected error: {other:?}"),
        }
        assert!(
            ChangePasswordRequest {
                new_password: Some(" ".to_string()),
                verify_code: Some("123456".to_string()),
                channel: Some(MessageNoticeChannel::Sms),
            }
            .validate()
            .is_ok()
        );
    }

    #[test]
    fn blank_username_binding_request_is_rejected() {
        let violations = AccountBindIdpRequest {
            username: Some(" ".to_string()),
            password: Some("secret".to_string()),
        }
        .validate()
        .unwrap_err();
        match violations {
            ApiError::Validation(items) => {
                assert_eq!(items.len(), 1);
                assert_eq!(items[0].message_key, "validation.uc.username.required");
            }
            other => panic!("unexpected error: {other:?}"),
        }
    }
}
