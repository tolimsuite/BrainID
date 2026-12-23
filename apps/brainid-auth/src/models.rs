use brainid_communal::enums::authn::MfaMethod;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};

use crate::error::validation_exception;

/// `PrepareForgetPasswordRequest` from the legacy auth module.
#[derive(Debug, Clone, Default, Deserialize, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct PrepareForgetPasswordRequest {
    pub recipient: String,
    pub code: String,
}

impl PrepareForgetPasswordRequest {
    pub fn validate(&self) -> Result<(), BrainIdException> {
        if self.recipient.is_empty() {
            return Err(validation_exception("validation.uc.recipient.required"));
        }
        if self.code.is_empty() {
            return Err(validation_exception(
                "validation.uc.verification_code.required",
            ));
        }
        Ok(())
    }
}

/// `ForgetPasswordRequest` from the legacy auth module.
#[derive(Debug, Clone, Default, Deserialize, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ForgetPasswordRequest {
    pub new_password: String,
}

impl ForgetPasswordRequest {
    pub fn validate(&self) -> Result<(), BrainIdException> {
        if self.new_password.is_empty() {
            return Err(validation_exception("validation.uc.new_password.required"));
        }
        Ok(())
    }
}

/// `ResetPasswordRequest` from the legacy auth module.
#[derive(Debug, Clone, Default, Deserialize, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ResetPasswordRequest {
    pub new_password: String,
    pub old_password: String,
}

impl ResetPasswordRequest {
    pub fn validate(&self) -> Result<(), BrainIdException> {
        if self.new_password.is_empty() {
            return Err(validation_exception("validation.uc.new_password.required"));
        }
        if self.old_password.is_empty() {
            return Err(validation_exception("validation.uc.old_password.required"));
        }
        Ok(())
    }
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct IdentityProviderResult {
    pub code: String,
    pub name: String,
    #[serde(rename = "type")]
    pub provider_type: String,
    pub category: String,
    pub authorization_uri: String,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct LoginConfigResult {
    pub idps: Vec<IdentityProviderResult>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct CurrentStatusResult {
    pub authenticated: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub status: Option<SessionStatus>,
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
pub enum SessionStatus {
    #[serde(rename = "require_bind_idp")]
    RequireBindIdp,
    #[serde(rename = "require_reset_password")]
    RequireResetPassword,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct MfaChallengeResult {
    pub methods: Vec<MfaMethod>,
    pub totp_bound: bool,
    pub expires_at: DateTime<Utc>,
    pub bind_redirect: bool,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct MfaTotpSetupResult {
    pub bound: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub secret: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub otpauth_uri: Option<String>,
}

/// Response used when an MFA challenge is required by a matched policy.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct LoginStatusResult {
    pub authenticated: bool,
    pub status: String,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn request_models_use_camel_case_and_validate_required_fields() {
        let prepare: PrepareForgetPasswordRequest =
            serde_json::from_str(r#"{"recipient":"a@b.com","code":"123456"}"#).unwrap();
        assert_eq!(prepare.recipient, "a@b.com");
        assert!(prepare.validate().is_ok());
        assert!(PrepareForgetPasswordRequest::default().validate().is_err());

        let reset: ResetPasswordRequest =
            serde_json::from_str(r#"{"newPassword":"new","oldPassword":"old"}"#).unwrap();
        assert_eq!(reset.new_password, "new");
        assert_eq!(reset.old_password, "old");
        assert!(reset.validate().is_ok());

        let forget: ForgetPasswordRequest =
            serde_json::from_str(r#"{"newPassword":"new"}"#).unwrap();
        assert_eq!(forget.new_password, "new");
        assert!(ForgetPasswordRequest::default().validate().is_err());
    }

    #[test]
    fn current_status_omits_absent_status_and_uses_snake_case_statuses() {
        let value = serde_json::to_value(CurrentStatusResult {
            authenticated: true,
            status: Some(SessionStatus::RequireResetPassword),
        })
        .unwrap();
        assert_eq!(value["authenticated"], true);
        assert_eq!(value["status"], "require_reset_password");
        let none = serde_json::to_value(CurrentStatusResult {
            authenticated: false,
            status: None,
        })
        .unwrap();
        assert!(none.get("status").is_none());
    }

    #[test]
    fn mfa_config_result_serializes_with_expected_camel_case_fields() {
        let result = MfaChallengeResult {
            methods: vec![MfaMethod::Sms, MfaMethod::Otp],
            totp_bound: false,
            expires_at: DateTime::parse_from_rfc3339("2026-01-01T00:05:00Z")
                .unwrap()
                .with_timezone(&Utc),
            bind_redirect: true,
        };
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["methods"], serde_json::json!(["SMS", "OTP"]));
        assert_eq!(value["totpBound"], false);
        assert_eq!(value["bindRedirect"], true);
        assert!(
            value["expiresAt"]
                .as_str()
                .unwrap()
                .starts_with("2026-01-01T00:05:00")
        );
    }
}
