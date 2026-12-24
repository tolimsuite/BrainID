use std::fmt;

use brainid_support::i18n::Messages;

/// Error catalogue of the Open API application.
///
/// Codes and message keys form the Open API error contract.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum OpenApiStatus {
    Success,
    InvalidParameter,
    InternalServerError,
    InvalidClientIdOrSecret,
    ClientUnauthorized,
    InvalidAccessToken,
    InsufficientScope,
    OrganizationNotAllowed,
    UserNotAllowed,
    UserNotExist,
    DepartmentNotExist,
    DepartmentHasSubDepartment,
    DepartmentHasUser,
    MobileNotValid,
    NoMobileOrEmail,
    MobileAlreadyExist,
    EmailAlreadyExist,
    UsernameAlreadyExist,
    TooManyRequests,
}

impl OpenApiStatus {
    pub const ALL: [Self; 19] = [
        Self::Success,
        Self::InvalidParameter,
        Self::InternalServerError,
        Self::InvalidClientIdOrSecret,
        Self::ClientUnauthorized,
        Self::InvalidAccessToken,
        Self::InsufficientScope,
        Self::OrganizationNotAllowed,
        Self::UserNotAllowed,
        Self::UserNotExist,
        Self::DepartmentNotExist,
        Self::DepartmentHasSubDepartment,
        Self::DepartmentHasUser,
        Self::MobileNotValid,
        Self::NoMobileOrEmail,
        Self::MobileAlreadyExist,
        Self::EmailAlreadyExist,
        Self::UsernameAlreadyExist,
        Self::TooManyRequests,
    ];

    pub const fn code(self) -> &'static str {
        match self {
            Self::Success => "0",
            Self::InvalidParameter => "10001",
            Self::InternalServerError => "10002",
            Self::InvalidClientIdOrSecret => "10003",
            Self::ClientUnauthorized => "10004",
            Self::InvalidAccessToken => "10005",
            Self::InsufficientScope => "10006",
            Self::OrganizationNotAllowed => "10007",
            Self::UserNotAllowed => "10008",
            Self::UserNotExist => "20001",
            Self::DepartmentNotExist => "20002",
            Self::DepartmentHasSubDepartment => "20004",
            Self::DepartmentHasUser => "20005",
            Self::MobileNotValid => "20006",
            Self::NoMobileOrEmail => "20007",
            Self::MobileAlreadyExist => "20008",
            Self::EmailAlreadyExist => "20009",
            Self::UsernameAlreadyExist => "20010",
            Self::TooManyRequests => "10009",
        }
    }

    pub const fn message_key(self) -> &'static str {
        match self {
            Self::Success => "error.open_api.success",
            Self::InvalidParameter => "error.open_api.invalid_parameter",
            Self::InternalServerError => "error.open_api.internal_server_error",
            Self::InvalidClientIdOrSecret => "error.open_api.invalid_client_id_or_secret",
            Self::ClientUnauthorized => "error.open_api.client_unauthorized",
            Self::InvalidAccessToken => "error.open_api.invalid_access_token",
            Self::InsufficientScope => "error.open_api.insufficient_scope",
            Self::OrganizationNotAllowed => "error.open_api.organization_not_allowed",
            Self::UserNotAllowed => "error.open_api.user_not_allowed",
            Self::UserNotExist => "error.open_api.user_not_exist",
            Self::DepartmentNotExist => "error.open_api.department_not_exist",
            Self::DepartmentHasSubDepartment => "error.open_api.department_has_sub_department",
            Self::DepartmentHasUser => "error.open_api.department_has_user",
            Self::MobileNotValid => "error.open_api.mobile_not_valid",
            Self::NoMobileOrEmail => "error.open_api.no_mobile_or_email",
            Self::MobileAlreadyExist => "error.open_api.mobile_already_exist",
            Self::EmailAlreadyExist => "error.open_api.email_already_exist",
            Self::UsernameAlreadyExist => "error.open_api.username_already_exist",
            Self::TooManyRequests => "error.open_api.rate_limit_exceeded",
        }
    }

    pub fn desc(self) -> String {
        Messages::get0(self.message_key())
    }

    pub fn from_code(code: &str) -> Option<Self> {
        Self::ALL.into_iter().find(|status| status.code() == code)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct OpenApiException {
    status: OpenApiStatus,
}

impl OpenApiException {
    pub fn new(status: OpenApiStatus) -> Self {
        Self { status }
    }

    pub fn status(&self) -> OpenApiStatus {
        self.status
    }

    pub fn code(&self) -> &'static str {
        self.status.code()
    }

    pub fn message(&self) -> String {
        self.status.desc()
    }
}

impl From<OpenApiStatus> for OpenApiException {
    fn from(status: OpenApiStatus) -> Self {
        Self::new(status)
    }
}

impl fmt::Display for OpenApiException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(formatter, "{}: {}", self.status.code(), self.status.desc())
    }
}

impl std::error::Error for OpenApiException {}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, Messages};

    use super::*;

    #[test]
    fn catalogue_codes_and_message_keys_match_the_legacy_enum() {
        let expected = [
            (OpenApiStatus::Success, "0", "error.open_api.success"),
            (
                OpenApiStatus::InvalidParameter,
                "10001",
                "error.open_api.invalid_parameter",
            ),
            (
                OpenApiStatus::InternalServerError,
                "10002",
                "error.open_api.internal_server_error",
            ),
            (
                OpenApiStatus::InvalidClientIdOrSecret,
                "10003",
                "error.open_api.invalid_client_id_or_secret",
            ),
            (
                OpenApiStatus::ClientUnauthorized,
                "10004",
                "error.open_api.client_unauthorized",
            ),
            (
                OpenApiStatus::InvalidAccessToken,
                "10005",
                "error.open_api.invalid_access_token",
            ),
            (
                OpenApiStatus::InsufficientScope,
                "10006",
                "error.open_api.insufficient_scope",
            ),
            (
                OpenApiStatus::OrganizationNotAllowed,
                "10007",
                "error.open_api.organization_not_allowed",
            ),
            (
                OpenApiStatus::UserNotAllowed,
                "10008",
                "error.open_api.user_not_allowed",
            ),
            (
                OpenApiStatus::UserNotExist,
                "20001",
                "error.open_api.user_not_exist",
            ),
            (
                OpenApiStatus::DepartmentNotExist,
                "20002",
                "error.open_api.department_not_exist",
            ),
            (
                OpenApiStatus::DepartmentHasSubDepartment,
                "20004",
                "error.open_api.department_has_sub_department",
            ),
            (
                OpenApiStatus::DepartmentHasUser,
                "20005",
                "error.open_api.department_has_user",
            ),
            (
                OpenApiStatus::MobileNotValid,
                "20006",
                "error.open_api.mobile_not_valid",
            ),
            (
                OpenApiStatus::NoMobileOrEmail,
                "20007",
                "error.open_api.no_mobile_or_email",
            ),
            (
                OpenApiStatus::MobileAlreadyExist,
                "20008",
                "error.open_api.mobile_already_exist",
            ),
            (
                OpenApiStatus::EmailAlreadyExist,
                "20009",
                "error.open_api.email_already_exist",
            ),
            (
                OpenApiStatus::UsernameAlreadyExist,
                "20010",
                "error.open_api.username_already_exist",
            ),
            (
                OpenApiStatus::TooManyRequests,
                "10009",
                "error.open_api.rate_limit_exceeded",
            ),
        ];
        assert_eq!(expected.len(), OpenApiStatus::ALL.len());
        for (status, code, key) in expected {
            assert_eq!(status.code(), code);
            assert_eq!(status.message_key(), key);
            assert_eq!(OpenApiStatus::from_code(code), Some(status));
            assert!(Messages::find(Locale::ZhCn, key).is_some(), "missing {key}");
            assert!(Messages::find(Locale::EnUs, key).is_some(), "missing {key}");
        }
    }

    #[test]
    fn localised_descriptions_use_the_shared_bundles() {
        assert_eq!(OpenApiStatus::Success.desc(), "成功");
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "error.open_api.invalid_access_token", &[]),
            "Invalid access_token"
        );
        let exception = OpenApiException::new(OpenApiStatus::InsufficientScope);
        assert_eq!(exception.code(), "10006");
        assert_eq!(exception.message(), "当前应用缺少所需的 Open API 权限");
    }
}
