use std::fmt;

use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;

enum_with_code! {
    pub enum AppCertUsingType {
        OidcJwk => "oidc_jwk",
        JwtEncrypt => "jwt_encrypt",
        SamlSigning => "saml_signing",
    }
}

impl BaseEnum for AppCertUsingType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::OidcJwk => "OIDC JWK",
            Self::JwtEncrypt => "JWT encryption",
            Self::SamlSigning => "SAML signing",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppDefaultGroup {
        Development => "development",
        Ops => "ops",
        Office => "office",
    }
}

impl BaseEnum for AppDefaultGroup {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Development => "Development",
            Self::Ops => "Operations",
            Self::Office => "Office",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppGroupType {
        Default => "default",
        Custom => "custom",
    }
}

impl BaseEnum for AppGroupType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Default => "Default group",
            Self::Custom => "Custom group",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppPolicyEffect {
        Allow => "ALLOW",
        Deny => "DENY",
    }
}

impl BaseEnum for AppPolicyEffect {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Allow => "Allow",
            Self::Deny => "Deny",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppPolicyObjectType {
        Role => "ROLE",
        Permission => "PERMISSION",
        Resource => "RESOURCE",
    }
}

impl BaseEnum for AppPolicyObjectType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Role => "Role",
            Self::Permission => "Permission",
            Self::Resource => "Resource",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppPolicySubjectType {
        Role => "ROLE",
        User => "USER",
        Organization => "ORGANIZATION",
        UserGroup => "USER_GROUP",
        Client => "CLIENT",
        Position => "POSITION",
    }
}

impl BaseEnum for AppPolicySubjectType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Role => "Role",
            Self::User => "User",
            Self::Organization => "Organization",
            Self::UserGroup => "Group",
            Self::Client => "Client",
            Self::Position => "Position",
        }
        .to_string()
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum AppProtocol {
    Oidc,
    Jwt,
    Form,
    Cas,
    Saml,
}

impl AppProtocol {
    const VALUES: [Self; 5] = [Self::Oidc, Self::Jwt, Self::Form, Self::Cas, Self::Saml];

    pub const fn code_str(self) -> &'static str {
        match self {
            Self::Oidc => "OIDC",
            Self::Jwt => "JWT",
            Self::Form => "FORM",
            Self::Cas => "CAS",
            Self::Saml => "SAML",
        }
    }

    pub fn from_code(code: &str) -> Option<Self> {
        Self::VALUES
            .into_iter()
            .find(|value| value.code_str().eq_ignore_ascii_case(code))
    }
}

impl BaseEnum for AppProtocol {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        Messages::get0(&format!(
            "display.app_protocol.{}",
            self.code_str().to_ascii_lowercase()
        ))
    }
}

impl fmt::Display for AppProtocol {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(self.code_str())
    }
}

impl std::str::FromStr for AppProtocol {
    type Err = crate::enums::EnumParseError;

    fn from_str(value: &str) -> Result<Self, Self::Err> {
        Self::from_code(value)
            .ok_or_else(|| crate::enums::EnumParseError::new("AppProtocol", value))
    }
}

impl serde::Serialize for AppProtocol {
    fn serialize<S>(&self, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: serde::Serializer,
    {
        serializer.serialize_str(self.code_str())
    }
}

impl<'de> serde::Deserialize<'de> for AppProtocol {
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: serde::Deserializer<'de>,
    {
        let code = <String as serde::Deserialize>::deserialize(deserializer)?;
        Self::from_code(&code).ok_or_else(|| {
            <D::Error as serde::de::Error>::custom(crate::enums::EnumParseError::new(
                "AppProtocol",
                &code,
            ))
        })
    }
}

enum_with_code! {
    pub enum AppType {
        Standard => "standard",
    }
}

impl AppType {
    pub fn from_name(name: &str) -> Option<Self> {
        match name {
            "STANDARD" => Some(Self::Standard),
            _ => None,
        }
    }
}

impl BaseEnum for AppType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        "Standard application".to_string()
    }
}

enum_with_code! {
    pub enum AuthorizationType {
        Authorization => "authorization",
        AllAccess => "all_access",
        Approval => "approval",
    }
}

impl BaseEnum for AuthorizationType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Authorization => "Manual authorization",
            Self::AllAccess => "Accessible to everyone",
            Self::Approval => "Approval authorization",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum AppAccessRequestStatus {
        Pending => "PENDING",
        Approved => "APPROVED",
        Rejected => "REJECTED",
        Cancelled => "CANCELLED",
    }
}

impl BaseEnum for AppAccessRequestStatus {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Pending => "Pending",
            Self::Approved => "Approved",
            Self::Rejected => "Rejected",
            Self::Cancelled => "Cancelled",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum FormEncryptType {
        Aes => "aes",
        Md5 => "md5",
        Base64 => "base64",
    }
}

impl BaseEnum for FormEncryptType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Aes => "AES encryption",
            Self::Md5 => "MD5 digest",
            Self::Base64 => "Base64 encoding",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum FormSubmitType {
        Post => "post",
        Get => "get",
    }
}

impl BaseEnum for FormSubmitType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Post => "POST",
            Self::Get => "GET",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum JwtBindingType {
        Redirect => "get",
        Post => "post",
    }
}

impl JwtBindingType {
    pub const fn http_method(self) -> &'static str {
        match self {
            Self::Redirect => "GET",
            Self::Post => "POST",
        }
    }
}

impl BaseEnum for JwtBindingType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Redirect => "Redirect",
            Self::Post => "Page request redirect",
        }
        .to_string()
    }
}

enum_with_code! {
    pub enum JwtIdTokenSubjectType {
        UserId => "user_id",
        AppUser => "app_user",
    }
}

impl BaseEnum for JwtIdTokenSubjectType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        String::new()
    }
}

enum_with_code! {
    pub enum OpenApiScope {
        UserRead => "user:read",
        UserWrite => "user:write",
        OrganizationRead => "organization:read",
        OrganizationWrite => "organization:write",
        AppAccountRead => "app_account:read",
        AppAccountWrite => "app_account:write",
        DirectoryRead => "directory:read",
        DirectoryWrite => "directory:write",
        ApplicationRead => "application:read",
        ApplicationWrite => "application:write",
        AuthnRead => "authn:read",
        AuthnWrite => "authn:write",
        IdentitySourceRead => "identity_source:read",
        IdentitySourceWrite => "identity_source:write",
        SessionRead => "session:read",
        SessionWrite => "session:write",
        AuditRead => "audit:read",
        StatisticsRead => "statistics:read",
        SettingRead => "setting:read",
        SettingWrite => "setting:write",
        SystemRead => "system:read",
        SystemWrite => "system:write",
        StorageRead => "storage:read",
        StorageWrite => "storage:write",
        AccountRead => "account:read",
        AccountWrite => "account:write",
        IntegrationRead => "integration:read",
        IntegrationWrite => "integration:write",
    }
}

impl OpenApiScope {
    pub fn is_valid_code(code: &str) -> bool {
        Self::from_code(code).is_some()
    }
}

impl BaseEnum for OpenApiScope {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        self.code_str().to_string()
    }
}

enum_with_code! {
    pub enum SamlNameIdFormat {
        Unspecified => "unspecified",
        Email => "email",
        Persistent => "persistent",
    }
}

impl SamlNameIdFormat {
    pub const fn uri(self) -> &'static str {
        match self {
            Self::Unspecified => "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified",
            Self::Email => "urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress",
            Self::Persistent => "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
        }
    }
}

impl BaseEnum for SamlNameIdFormat {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        self.uri().to_string()
    }
}

enum_with_code! {
    pub enum SamlNameIdValueType {
        Username => "username",
        Email => "email",
        UserId => "user_id",
    }
}

impl BaseEnum for SamlNameIdValueType {
    fn code(&self) -> String {
        self.code_str().to_string()
    }

    fn desc(&self) -> String {
        match self {
            Self::Username => "Username",
            Self::Email => "Email",
            Self::UserId => "User ID",
        }
        .to_string()
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::enums::BaseEnum;
    use brainid_support::i18n::{Locale, Messages};

    use crate::enums::test_support::{assert_code_round_trip, assert_message_key};

    use super::*;

    #[test]
    fn app_cert_using_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppCertUsingType::OidcJwk,
                AppCertUsingType::JwtEncrypt,
                AppCertUsingType::SamlSigning,
            ],
            |value| value.code_str(),
            AppCertUsingType::from_code,
        );
        assert_eq!(AppCertUsingType::OidcJwk.desc(), "OIDC JWK");
    }

    #[test]
    fn app_default_group_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppDefaultGroup::Development,
                AppDefaultGroup::Ops,
                AppDefaultGroup::Office,
            ],
            |value| value.code_str(),
            AppDefaultGroup::from_code,
        );
        assert_eq!(AppDefaultGroup::Ops.desc(), "Operations");
    }

    #[test]
    fn app_group_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[AppGroupType::Default, AppGroupType::Custom],
            |value| value.code_str(),
            AppGroupType::from_code,
        );
        assert_eq!(AppGroupType::Default.desc(), "Default group");
    }

    #[test]
    fn app_policy_effect_round_trips_through_its_code() {
        assert_code_round_trip(
            &[AppPolicyEffect::Allow, AppPolicyEffect::Deny],
            |value| value.code_str(),
            AppPolicyEffect::from_code,
        );
        assert_eq!(AppPolicyEffect::Allow.code(), "ALLOW");
        assert_eq!(AppPolicyEffect::Deny.desc(), "Deny");
    }

    #[test]
    fn app_policy_object_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppPolicyObjectType::Role,
                AppPolicyObjectType::Permission,
                AppPolicyObjectType::Resource,
            ],
            |value| value.code_str(),
            AppPolicyObjectType::from_code,
        );
        assert_eq!(AppPolicyObjectType::Permission.desc(), "Permission");
    }

    #[test]
    fn app_policy_subject_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppPolicySubjectType::Role,
                AppPolicySubjectType::User,
                AppPolicySubjectType::Organization,
                AppPolicySubjectType::UserGroup,
                AppPolicySubjectType::Client,
                AppPolicySubjectType::Position,
            ],
            |value| value.code_str(),
            AppPolicySubjectType::from_code,
        );
        assert_eq!(AppPolicySubjectType::UserGroup.desc(), "Group");
        assert_eq!(AppPolicySubjectType::Position.desc(), "Position");
    }

    #[test]
    fn app_protocol_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppProtocol::Oidc,
                AppProtocol::Jwt,
                AppProtocol::Form,
                AppProtocol::Cas,
                AppProtocol::Saml,
            ],
            |value| value.code_str(),
            AppProtocol::from_code,
        );
    }

    #[test]
    fn app_protocol_resolves_code_ignoring_case() {
        assert_eq!(AppProtocol::from_code("oidc"), Some(AppProtocol::Oidc));
        assert_eq!(AppProtocol::from_code("OIDC"), Some(AppProtocol::Oidc));
        assert_eq!(AppProtocol::from_code("JwT"), Some(AppProtocol::Jwt));
        assert_eq!("form".parse::<AppProtocol>().ok(), Some(AppProtocol::Form));
        assert_eq!(
            serde_json::from_str::<AppProtocol>("\"saml\"").ok(),
            Some(AppProtocol::Saml)
        );
        assert_eq!(AppProtocol::from_code("ldap"), None);
    }

    #[test]
    fn app_type_round_trips_and_resolves_named_constants() {
        assert_code_round_trip(
            &[AppType::Standard],
            |value| value.code_str(),
            AppType::from_code,
        );
        assert_eq!(AppType::from_name("STANDARD"), Some(AppType::Standard));
        assert_eq!(AppType::from_name("Standard"), None);
        assert_eq!(AppType::Standard.desc(), "Standard application");
    }

    #[test]
    fn authorization_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AuthorizationType::Authorization,
                AuthorizationType::AllAccess,
                AuthorizationType::Approval,
            ],
            |value| value.code_str(),
            AuthorizationType::from_code,
        );
        assert_eq!(
            AuthorizationType::AllAccess.desc(),
            "Accessible to everyone"
        );
        assert_eq!(AuthorizationType::Approval.desc(), "Approval authorization");
    }

    #[test]
    fn app_access_request_status_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                AppAccessRequestStatus::Pending,
                AppAccessRequestStatus::Approved,
                AppAccessRequestStatus::Rejected,
                AppAccessRequestStatus::Cancelled,
            ],
            |value| value.code_str(),
            AppAccessRequestStatus::from_code,
        );
    }

    #[test]
    fn form_encrypt_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                FormEncryptType::Aes,
                FormEncryptType::Md5,
                FormEncryptType::Base64,
            ],
            |value| value.code_str(),
            FormEncryptType::from_code,
        );
        assert_eq!(FormEncryptType::Base64.desc(), "Base64 encoding");
    }

    #[test]
    fn form_submit_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[FormSubmitType::Post, FormSubmitType::Get],
            |value| value.code_str(),
            FormSubmitType::from_code,
        );
        assert_eq!(FormSubmitType::Post.desc(), "POST");
    }

    #[test]
    fn jwt_binding_type_round_trips_and_exposes_http_method() {
        assert_code_round_trip(
            &[JwtBindingType::Redirect, JwtBindingType::Post],
            |value| value.code_str(),
            JwtBindingType::from_code,
        );
        assert_eq!(JwtBindingType::Redirect.http_method(), "GET");
        assert_eq!(JwtBindingType::Post.http_method(), "POST");
        assert_eq!(JwtBindingType::Redirect.desc(), "Redirect");
    }

    #[test]
    fn jwt_id_token_subject_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                JwtIdTokenSubjectType::UserId,
                JwtIdTokenSubjectType::AppUser,
            ],
            |value| value.code_str(),
            JwtIdTokenSubjectType::from_code,
        );
        assert_eq!(JwtIdTokenSubjectType::UserId.desc(), "");
    }

    #[test]
    fn open_api_scope_round_trips_and_validates_codes() {
        let values = [
            OpenApiScope::UserRead,
            OpenApiScope::UserWrite,
            OpenApiScope::OrganizationRead,
            OpenApiScope::OrganizationWrite,
            OpenApiScope::AppAccountRead,
            OpenApiScope::AppAccountWrite,
        ];
        assert_code_round_trip(&values, |value| value.code_str(), OpenApiScope::from_code);
        for value in values {
            assert!(OpenApiScope::is_valid_code(value.code_str()));
            assert_eq!(value.desc(), value.code_str());
        }
        assert!(!OpenApiScope::is_valid_code("user:delete"));
    }

    #[test]
    fn saml_name_id_format_round_trips_and_exposes_uri() {
        assert_code_round_trip(
            &[
                SamlNameIdFormat::Unspecified,
                SamlNameIdFormat::Email,
                SamlNameIdFormat::Persistent,
            ],
            |value| value.code_str(),
            SamlNameIdFormat::from_code,
        );
        assert_eq!(
            SamlNameIdFormat::Email.uri(),
            "urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress"
        );
        assert_eq!(
            SamlNameIdFormat::Email.desc(),
            SamlNameIdFormat::Email.uri()
        );
    }

    #[test]
    fn saml_name_id_value_type_round_trips_through_its_code() {
        assert_code_round_trip(
            &[
                SamlNameIdValueType::Username,
                SamlNameIdValueType::Email,
                SamlNameIdValueType::UserId,
            ],
            |value| value.code_str(),
            SamlNameIdValueType::from_code,
        );
        assert_eq!(SamlNameIdValueType::UserId.desc(), "User ID");
    }

    #[test]
    fn app_protocol_localizes_descriptions() {
        for value in [
            AppProtocol::Oidc,
            AppProtocol::Jwt,
            AppProtocol::Form,
            AppProtocol::Cas,
            AppProtocol::Saml,
        ] {
            assert_message_key(&format!(
                "display.app_protocol.{}",
                value.code_str().to_ascii_lowercase()
            ));
        }
        assert_eq!(AppProtocol::Form.desc(), "表单代填");
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "display.app_protocol.form", &[]),
            "Form fill"
        );
    }
}
