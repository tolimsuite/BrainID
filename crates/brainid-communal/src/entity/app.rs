use brainid_support::repository::base::BaseEntity;
use chrono::{Duration, NaiveDateTime};
use num_bigint::BigInt;
use serde::{Deserialize, Serialize};

use crate::enums::app::{
    AppCertUsingType, AppGroupType, AppPolicySubjectType, AppProtocol, AppType, AuthorizationType,
    FormEncryptType, FormSubmitType, JwtBindingType, JwtIdTokenSubjectType, SamlNameIdFormat,
    SamlNameIdValueType,
};

pub mod query;
pub mod row;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessPolicyEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub subject_id: Option<String>,
    pub subject_type: Option<AppPolicySubjectType>,
    pub enabled: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub user_id: Option<String>,
    pub account: Option<String>,
    pub password: Option<String>,
    pub defaulted: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCasConfigEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub service_urls: Vec<String>,
    #[serde(with = "crate::entity::duration")]
    pub ticket_time_to_live: Option<Duration>,
    #[serde(with = "crate::entity::duration")]
    pub pgt_time_to_live: Option<Duration>,
}

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCertEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    #[serde(with = "crate::entity::big_integer")]
    pub serial: Option<BigInt>,
    pub subject: Option<String>,
    pub issuer: Option<String>,
    pub begin_date: Option<NaiveDateTime>,
    pub end_date: Option<NaiveDateTime>,
    pub validity: Option<i32>,
    pub sign_algo: Option<String>,
    pub key_long: Option<i32>,
    pub private_key: Option<String>,
    pub public_key: Option<String>,
    pub cert: Option<String>,
    pub using_type: Option<AppCertUsingType>,
}

impl std::fmt::Debug for AppCertEntity {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("AppCertEntity")
            .field("id", &self.base.id)
            .field("app_id", &self.app_id)
            .field("using_type", &self.using_type)
            .field(
                "private_key",
                &self.private_key.as_ref().map(|_| "[redacted]"),
            )
            .field("cert", &self.cert.as_ref().map(|_| "[present]"))
            .finish_non_exhaustive()
    }
}

impl AppCertEntity {
    pub const APP_ID_FIELD_NAME: &'static str = "appId";
    pub const USING_TYPE_FIELD_NAME: &'static str = "usingType";
}

#[derive(Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub template: Option<String>,
    pub protocol: Option<AppProtocol>,
    pub r#type: Option<AppType>,
    pub icon: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub require_auth_consent: Option<bool>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
    pub open_api_scopes: Vec<String>,
    pub open_api_organization_ids: Vec<String>,
    pub groups: Vec<AppGroupAssociationEntity>,
}

impl std::fmt::Debug for AppEntity {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("AppEntity")
            .field("id", &self.base.id)
            .field("name", &self.name)
            .field("code", &self.code)
            .field("client_id", &self.client_id)
            .field(
                "client_secret",
                &self.client_secret.as_ref().map(|_| "[redacted]"),
            )
            .field("protocol", &self.protocol)
            .field("template", &self.template)
            .field("enabled", &self.enabled)
            .finish_non_exhaustive()
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppFormConfigEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub login_url: Option<String>,
    pub username_field: Option<String>,
    pub password_field: Option<String>,
    pub password_encrypt_type: Option<FormEncryptType>,
    pub password_encrypt_key: Option<String>,
    pub username_encrypt_type: Option<FormEncryptType>,
    pub username_encrypt_key: Option<String>,
    pub submit_type: Option<FormSubmitType>,
    pub other_field: Vec<OtherField>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OtherField {
    pub field_name: Option<String>,
    pub field_value: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupAssociationEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub group_id: Option<String>,
    pub app: Option<AppEntity>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub name: Option<String>,
    pub code: Option<String>,
    pub r#type: Option<AppGroupType>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppJwtConfigEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub redirect_url: Option<String>,
    pub target_link_url: Option<String>,
    pub binding_type: Option<JwtBindingType>,
    pub id_token_subject_type: Option<JwtIdTokenSubjectType>,
    #[serde(with = "crate::entity::duration")]
    pub id_token_time_to_live: Option<Duration>,
    pub post_logout_redirect_uri: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppOidcConfigEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub client_auth_methods: Vec<String>,
    pub auth_grant_types: Vec<String>,
    pub response_types: Vec<String>,
    pub redirect_uris: Vec<String>,
    pub post_logout_redirect_uris: Vec<String>,
    pub grant_scopes: Vec<String>,
    pub require_auth_consent: Option<bool>,
    pub require_proof_key: Option<bool>,
    pub token_endpoint_auth_signing_algorithm: Option<String>,
    #[serde(with = "crate::entity::duration")]
    pub refresh_token_time_to_live: Option<Duration>,
    #[serde(with = "crate::entity::duration")]
    pub authorization_code_time_to_live: Option<Duration>,
    #[serde(with = "crate::entity::duration")]
    pub device_code_time_to_live: Option<Duration>,
    #[serde(with = "crate::entity::duration")]
    pub id_token_time_to_live: Option<Duration>,
    #[serde(with = "crate::entity::duration")]
    pub access_token_time_to_live: Option<Duration>,
    pub id_token_signature_algorithm: Option<String>,
    pub access_token_format: Option<String>,
    pub reuse_refresh_token: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppSamlConfigEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub app_id: Option<String>,
    pub sp_entity_id: Option<String>,
    pub acs_url: Option<String>,
    pub name_id_format: Option<SamlNameIdFormat>,
    pub name_id_value_type: Option<SamlNameIdValueType>,
    #[serde(with = "crate::entity::duration")]
    pub assertion_time_to_live: Option<Duration>,
    pub sign_assertion: Option<bool>,
    pub slo_url: Option<String>,
    pub sp_signing_certificate: Option<String>,
    pub require_signed_requests: Option<bool>,
    pub encrypt_assertion: Option<bool>,
    pub sp_encryption_certificate: Option<String>,
}

#[cfg(test)]
mod tests {
    use num_bigint::BigInt;
    use std::str::FromStr;

    use super::*;

    #[test]
    fn app_oidc_config_serializes_camel_case_and_iso_durations() {
        let entity = AppOidcConfigEntity {
            app_id: Some("app-1".to_string()),
            client_auth_methods: vec!["client_secret_basic".to_string()],
            redirect_uris: vec!["https://example.test/callback".to_string()],
            require_auth_consent: Some(true),
            require_proof_key: Some(false),
            token_endpoint_auth_signing_algorithm: Some("RS256".to_string()),
            refresh_token_time_to_live: Some(Duration::minutes(10)),
            access_token_time_to_live: Some(Duration::hours(1)),
            reuse_refresh_token: Some(true),
            ..AppOidcConfigEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("oidc config serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["clientAuthMethods"][0], "client_secret_basic");
        assert_eq!(json["redirectUris"][0], "https://example.test/callback");
        assert_eq!(json["requireAuthConsent"], true);
        assert_eq!(json["requireProofKey"], false);
        assert_eq!(json["tokenEndpointAuthSigningAlgorithm"], "RS256");
        assert_eq!(json["refreshTokenTimeToLive"], "PT10M");
        assert_eq!(json["accessTokenTimeToLive"], "PT1H");
        assert_eq!(json["reuseRefreshToken"], true);
        let decoded: AppOidcConfigEntity =
            serde_json::from_value(json).expect("oidc config deserializes");
        assert_eq!(decoded, entity);
    }

    #[test]
    fn app_entity_serializes_protocol_type_and_collection_fields() {
        let entity = AppEntity {
            name: Some("Console".to_string()),
            protocol: Some(AppProtocol::Oidc),
            r#type: Some(AppType::Standard),
            authorization_type: Some(AuthorizationType::AllAccess),
            open_api_scopes: vec!["user:read".to_string()],
            open_api_organization_ids: vec!["org-1".to_string()],
            ..AppEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("app serializes");
        assert_eq!(json["protocol"], "OIDC");
        assert_eq!(json["type"], "standard");
        assert_eq!(json["authorizationType"], "all_access");
        assert_eq!(json["openApiScopes"][0], "user:read");
        assert_eq!(json["openApiOrganizationIds"][0], "org-1");
        assert_eq!(json["groups"], serde_json::json!([]));
        let decoded: AppEntity = serde_json::from_value(json).expect("app deserializes");
        assert_eq!(decoded, entity);
    }

    #[test]
    fn app_cert_entity_serializes_big_serial_and_dates() {
        let serial = BigInt::from_str("987654321098765432109876543210").expect("valid serial");
        let entity = AppCertEntity {
            app_id: Some("app-1".to_string()),
            serial: Some(serial),
            validity: Some(365),
            key_long: Some(2048),
            using_type: Some(AppCertUsingType::OidcJwk),
            begin_date: Some(NaiveDateTime::new(
                chrono::NaiveDate::from_ymd_opt(2026, 1, 1).expect("valid date"),
                chrono::NaiveTime::from_hms_opt(0, 0, 0).expect("valid time"),
            )),
            ..AppCertEntity::default()
        };
        let json = serde_json::to_string(&entity).expect("cert serializes");
        assert!(json.contains(r#""usingType":"oidc_jwk""#));
        assert!(json.contains(r#""keyLong":2048"#));
        assert!(json.contains(r#""beginDate":"2026-01-01T00:00:00""#));
        assert!(json.contains(r#""serial":987654321098765432109876543210"#));
        let decoded: AppCertEntity = serde_json::from_str(&json).expect("cert deserializes");
        assert_eq!(decoded, entity);
        assert_eq!(AppCertEntity::APP_ID_FIELD_NAME, "appId");
        assert_eq!(AppCertEntity::USING_TYPE_FIELD_NAME, "usingType");
    }

    #[test]
    fn app_form_config_entity_serializes_other_fields_as_camel_case_array() {
        let entity = AppFormConfigEntity {
            login_url: Some("https://example.test/login".to_string()),
            password_encrypt_type: Some(FormEncryptType::Aes),
            username_encrypt_type: Some(FormEncryptType::Md5),
            submit_type: Some(FormSubmitType::Post),
            other_field: vec![OtherField {
                field_name: Some("tenant".to_string()),
                field_value: Some("acme".to_string()),
            }],
            ..AppFormConfigEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("form config serializes");
        assert_eq!(json["loginUrl"], "https://example.test/login");
        assert_eq!(json["passwordEncryptType"], "aes");
        assert_eq!(json["usernameEncryptType"], "md5");
        assert_eq!(json["submitType"], "post");
        assert_eq!(json["otherField"][0]["fieldName"], "tenant");
        assert_eq!(json["otherField"][0]["fieldValue"], "acme");
    }

    #[test]
    fn app_cas_and_jwt_config_entities_serialize_ttl_as_iso_durations() {
        let cas = AppCasConfigEntity {
            service_urls: vec!["https://example.test".to_string()],
            ticket_time_to_live: Some(Duration::minutes(5)),
            pgt_time_to_live: Some(Duration::hours(8)),
            ..AppCasConfigEntity::default()
        };
        let json = serde_json::to_value(&cas).expect("cas config serializes");
        assert_eq!(json["serviceUrls"][0], "https://example.test");
        assert_eq!(json["ticketTimeToLive"], "PT5M");
        assert_eq!(json["pgtTimeToLive"], "PT8H");
        let decoded: AppCasConfigEntity =
            serde_json::from_value(json).expect("cas config deserializes");
        assert_eq!(decoded, cas);

        let jwt = AppJwtConfigEntity {
            binding_type: Some(JwtBindingType::Post),
            id_token_subject_type: Some(JwtIdTokenSubjectType::UserId),
            id_token_time_to_live: Some(Duration::seconds(90)),
            ..AppJwtConfigEntity::default()
        };
        let json = serde_json::to_value(&jwt).expect("jwt config serializes");
        assert_eq!(json["idTokenSubjectType"], "user_id");
        assert_eq!(json["bindingType"], "post");
        assert_eq!(json["idTokenTimeToLive"], "PT1M30S");
    }

    #[test]
    fn app_saml_config_entity_serializes_enum_and_boolean_fields() {
        let entity = AppSamlConfigEntity {
            sp_entity_id: Some("brainid-sp".to_string()),
            name_id_format: Some(SamlNameIdFormat::Persistent),
            name_id_value_type: Some(SamlNameIdValueType::Username),
            assertion_time_to_live: Some(Duration::minutes(2)),
            sign_assertion: Some(true),
            require_signed_requests: Some(false),
            ..AppSamlConfigEntity::default()
        };
        let json = serde_json::to_value(&entity).expect("saml config serializes");
        assert_eq!(json["spEntityId"], "brainid-sp");
        assert_eq!(json["nameIdFormat"], "persistent");
        assert_eq!(json["nameIdValueType"], "username");
        assert_eq!(json["assertionTimeToLive"], "PT2M");
        assert_eq!(json["signAssertion"], true);
    }

    #[test]
    fn app_group_and_policy_entities_serialize_enum_fields() {
        let group = AppGroupEntity {
            r#type: Some(AppGroupType::Custom),
            ..AppGroupEntity::default()
        };
        let json = serde_json::to_value(&group).expect("group serializes");
        assert_eq!(json["type"], "custom");

        let policy = AppAccessPolicyEntity {
            subject_type: Some(AppPolicySubjectType::Organization),
            enabled: Some(true),
            ..AppAccessPolicyEntity::default()
        };
        let json = serde_json::to_value(&policy).expect("policy serializes");
        assert_eq!(json["subjectType"], "ORGANIZATION");
        assert_eq!(json["enabled"], true);
    }
}
