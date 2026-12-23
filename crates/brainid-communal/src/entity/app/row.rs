use brainid_support::security::userdetails::ApplicationGroup;
use serde::{Deserialize, Serialize};

use crate::enums::app::{AppProtocol, AppType, AuthorizationType};

use super::{
    AppAccessPolicyEntity, AppAccountEntity, AppCasConfigEntity, AppEntity, AppFormConfigEntity,
    AppGroupEntity, AppJwtConfigEntity, AppOidcConfigEntity, AppSamlConfigEntity,
};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccessPolicyRow {
    #[serde(flatten)]
    pub entity: AppAccessPolicyEntity,
    pub app_name: Option<String>,
    pub app_icon: Option<String>,
    pub app_template: Option<String>,
    pub app_protocol: Option<AppProtocol>,
    pub app_type: Option<AppType>,
    pub subject_name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppAccountRow {
    #[serde(flatten)]
    pub entity: AppAccountEntity,
    pub username: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub app_protocol: Option<AppProtocol>,
    pub app_type: Option<AppType>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppCasConfigRow {
    #[serde(flatten)]
    pub entity: AppCasConfigEntity,
    pub app_code: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppFormConfigRow {
    #[serde(flatten)]
    pub entity: AppFormConfigEntity,
    pub app_code: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupRow {
    #[serde(flatten)]
    pub entity: AppGroupEntity,
    pub app_count: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppJwtConfigRow {
    #[serde(flatten)]
    pub entity: AppJwtConfigEntity,
    pub app_code: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppOidcConfigRow {
    #[serde(flatten)]
    pub entity: AppOidcConfigEntity,
    pub app_code: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppRow {
    #[serde(flatten)]
    pub entity: AppEntity,
    pub group: Vec<ApplicationGroup>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppSamlConfigRow {
    #[serde(flatten)]
    pub entity: AppSamlConfigEntity,
    pub app_code: Option<String>,
    pub app_name: Option<String>,
    pub app_template: Option<String>,
    pub client_id: Option<String>,
    pub client_secret: Option<String>,
    pub init_login_url: Option<String>,
    pub authorization_type: Option<AuthorizationType>,
    pub enabled: Option<bool>,
    pub configured: Option<bool>,
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::enums::app::AppPolicySubjectType;

    #[test]
    fn app_access_policy_po_flattens_entity_fields_with_camel_case() {
        let po = AppAccessPolicyRow {
            entity: AppAccessPolicyEntity {
                app_id: Some("app-1".to_string()),
                subject_type: Some(AppPolicySubjectType::Role),
                enabled: Some(true),
                ..AppAccessPolicyEntity::default()
            },
            app_name: Some("Console".to_string()),
            app_protocol: Some(AppProtocol::Oidc),
            app_type: Some(AppType::Standard),
            subject_name: Some("Administrators".to_string()),
            ..AppAccessPolicyRow::default()
        };
        let json = serde_json::to_value(&po).expect("policy po serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["subjectType"], "ROLE");
        assert_eq!(json["appName"], "Console");
        assert_eq!(json["appProtocol"], "OIDC");
        assert_eq!(json["appType"], "standard");
        assert_eq!(json["subjectName"], "Administrators");
        assert!(json.get("entity").is_none());
        let decoded: AppAccessPolicyRow =
            serde_json::from_value(json).expect("policy po deserializes");
        assert_eq!(decoded, po);
    }

    #[test]
    fn app_account_po_flattens_entity_fields_with_camel_case() {
        let po = AppAccountRow {
            entity: AppAccountEntity {
                user_id: Some("user-1".to_string()),
                account: Some("alice".to_string()),
                defaulted: Some(true),
                ..AppAccountEntity::default()
            },
            username: Some("Alice".to_string()),
            app_name: Some("Console".to_string()),
            app_protocol: Some(AppProtocol::Form),
            app_type: Some(AppType::Standard),
            ..AppAccountRow::default()
        };
        let json = serde_json::to_value(&po).expect("account po serializes");
        assert_eq!(json["userId"], "user-1");
        assert_eq!(json["account"], "alice");
        assert_eq!(json["defaulted"], true);
        assert_eq!(json["username"], "Alice");
        assert_eq!(json["appName"], "Console");
        assert_eq!(json["appProtocol"], "FORM");
    }

    #[test]
    fn app_po_serializes_groups_and_inherited_fields() {
        let po = AppRow {
            entity: AppEntity {
                name: Some("Console".to_string()),
                ..AppEntity::default()
            },
            group: vec![ApplicationGroup::new("group-1", "default", "Default")],
        };
        let json = serde_json::to_value(&po).expect("app po serializes");
        assert_eq!(json["name"], "Console");
        assert_eq!(json["group"][0]["id"], "group-1");
        assert_eq!(json["group"][0]["code"], "default");
        assert!(json.get("entity").is_none());
    }

    #[test]
    fn config_pos_serialize_flattened_and_presentation_fields() {
        let oidc = AppOidcConfigRow {
            entity: AppOidcConfigEntity {
                app_id: Some("app-1".to_string()),
                require_auth_consent: Some(true),
                ..AppOidcConfigEntity::default()
            },
            app_code: Some("console".to_string()),
            app_name: Some("Console".to_string()),
            authorization_type: Some(AuthorizationType::Authorization),
            enabled: Some(true),
            configured: Some(true),
            ..AppOidcConfigRow::default()
        };
        let json = serde_json::to_value(&oidc).expect("oidc config po serializes");
        assert_eq!(json["appId"], "app-1");
        assert_eq!(json["requireAuthConsent"], true);
        assert_eq!(json["appCode"], "console");
        assert_eq!(json["appName"], "Console");
        assert_eq!(json["authorizationType"], "authorization");
        assert_eq!(json["enabled"], true);
        assert_eq!(json["configured"], true);
        assert!(json.get("entity").is_none());

        let form = AppFormConfigRow {
            entity: AppFormConfigEntity {
                login_url: Some("https://example.test/login".to_string()),
                ..AppFormConfigEntity::default()
            },
            app_name: Some("Form app".to_string()),
            ..AppFormConfigRow::default()
        };
        let json = serde_json::to_value(&form).expect("form config po serializes");
        assert_eq!(json["loginUrl"], "https://example.test/login");
        assert_eq!(json["appName"], "Form app");

        let group = AppGroupRow {
            entity: AppGroupEntity {
                name: Some("Default".to_string()),
                ..AppGroupEntity::default()
            },
            app_count: Some("3".to_string()),
        };
        let json = serde_json::to_value(&group).expect("group po serializes");
        assert_eq!(json["name"], "Default");
        assert_eq!(json["appCount"], "3");

        let cas = AppCasConfigRow {
            entity: AppCasConfigEntity {
                app_id: Some("app-cas".to_string()),
                ..AppCasConfigEntity::default()
            },
            app_code: Some("cas-app".to_string()),
            ..AppCasConfigRow::default()
        };
        assert_eq!(
            serde_json::to_value(&cas).expect("cas po serializes")["appCode"],
            "cas-app"
        );

        let jwt = AppJwtConfigRow {
            entity: AppJwtConfigEntity {
                redirect_url: Some("https://example.test/cb".to_string()),
                ..AppJwtConfigEntity::default()
            },
            app_name: Some("JWT app".to_string()),
            ..AppJwtConfigRow::default()
        };
        let json = serde_json::to_value(&jwt).expect("jwt config po serializes");
        assert_eq!(json["redirectUrl"], "https://example.test/cb");
        assert_eq!(json["appName"], "JWT app");

        let saml = AppSamlConfigRow {
            entity: AppSamlConfigEntity {
                sp_entity_id: Some("brainid-sp".to_string()),
                ..AppSamlConfigEntity::default()
            },
            app_name: Some("SAML app".to_string()),
            ..AppSamlConfigRow::default()
        };
        let json = serde_json::to_value(&saml).expect("saml config po serializes");
        assert_eq!(json["spEntityId"], "brainid-sp");
        assert_eq!(json["appName"], "SAML app");
    }
}
