use std::sync::Arc;

use brainid_communal::constant::authn_constants::FE_LOGIN;

use crate::error::CoreError;
use crate::security::configurer::add_img_src_host;
use crate::setting::security_setting_constants::{
    SECURITY_BASIC_DEFAULT_SETTINGS, SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
    SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY, SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT,
    SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS, SECURITY_DEFENSE_POLICY_FAILURE_COUNT,
    SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION, VERIFY_CODE_VALID_TIME,
};
use crate::setting::{SettingRepository, parse_i64_setting, value_or_default};

const AUTH_BASE_URL_PROPERTY: &str = "brainid.server.auth-public-base-url";
const AUTH_INTERNAL_BASE_URL_PROPERTY: &str = "brainid.server.auth-internal-base-url";
const MGT_BASE_URL_PROPERTY: &str = "brainid.server.mgt-public-base-url";
const UC_BASE_URL_PROPERTY: &str = "brainid.server.uc-public-base-url";
const OPEN_API_BASE_URL_PROPERTY: &str = "brainid.server.openapi-public-base-url";
const OPEN_API_ALT_BASE_URL_PROPERTY: &str = "brainid.server.open-api-public-base-url";

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ServerProperties {
    pub auth_public_base_url: String,
    pub auth_internal_base_url: String,
    pub mgt_public_base_url: String,
    pub uc_public_base_url: String,
    pub open_api_public_base_url: String,
}

impl ServerProperties {
    pub fn from_env() -> Self {
        Self::from_lookup(|key| brainid_support::config::var(key).ok())
    }

    pub fn from_lookup<F>(lookup: F) -> Self
    where
        F: Fn(&str) -> Option<String>,
    {
        Self {
            auth_public_base_url: lookup_first(
                &lookup,
                &[
                    AUTH_BASE_URL_PROPERTY,
                    "BRAINID_SERVER_AUTHPUBLICBASEURL",
                    "BRAINID_SERVER_AUTH_PUBLIC_BASE_URL",
                ],
            ),
            auth_internal_base_url: lookup_first(
                &lookup,
                &[
                    AUTH_INTERNAL_BASE_URL_PROPERTY,
                    "BRAINID_SERVER_AUTHINTERNALBASEURL",
                    "BRAINID_SERVER_AUTH_INTERNAL_BASE_URL",
                ],
            ),
            mgt_public_base_url: lookup_first(
                &lookup,
                &[
                    MGT_BASE_URL_PROPERTY,
                    "BRAINID_SERVER_MGTPUBLICBASEURL",
                    "BRAINID_SERVER_MGT_PUBLIC_BASE_URL",
                ],
            ),
            uc_public_base_url: lookup_first(
                &lookup,
                &[
                    UC_BASE_URL_PROPERTY,
                    "BRAINID_SERVER_UCPUBLICBASEURL",
                    "BRAINID_SERVER_UC_PUBLIC_BASE_URL",
                ],
            ),
            open_api_public_base_url: lookup_first(
                &lookup,
                &[
                    OPEN_API_BASE_URL_PROPERTY,
                    OPEN_API_ALT_BASE_URL_PROPERTY,
                    "BRAINID_SERVER_OPENAPIPUBLICBASEURL",
                    "BRAINID_SERVER_OPENAPI_PUBLIC_BASE_URL",
                ],
            ),
        }
    }
}

fn lookup_first<F>(lookup: &F, names: &[&str]) -> String
where
    F: Fn(&str) -> Option<String>,
{
    names
        .iter()
        .find_map(|name| lookup(name))
        .unwrap_or_default()
}

fn setting_i64(
    settings: &dyn SettingRepository,
    name: &str,
    defaults: &[(&str, &str)],
) -> Result<i64, CoreError> {
    let value = value_or_default(settings, name, defaults)?;
    parse_i64_setting(name, &value)
}

pub fn login_failure_duration(settings: &dyn SettingRepository) -> Result<i64, CoreError> {
    setting_i64(
        settings,
        SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION,
        SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
    )
}

pub fn login_failure_count(settings: &dyn SettingRepository) -> Result<i64, CoreError> {
    setting_i64(
        settings,
        SECURITY_DEFENSE_POLICY_FAILURE_COUNT,
        SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
    )
}

pub fn code_valid_time(settings: &dyn SettingRepository) -> Result<i64, CoreError> {
    setting_i64(
        settings,
        VERIFY_CODE_VALID_TIME,
        SECURITY_BASIC_DEFAULT_SETTINGS,
    )
}

pub fn auto_unlock_time(settings: &dyn SettingRepository) -> Result<i64, CoreError> {
    setting_i64(
        settings,
        SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
        SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
    )
}

#[derive(Clone)]
pub struct ContextService {
    server: ServerProperties,
    settings: Arc<dyn SettingRepository>,
}

impl ContextService {
    pub fn new(server: ServerProperties, settings: Arc<dyn SettingRepository>) -> Self {
        Self { server, settings }
    }

    pub fn from_env(settings: Arc<dyn SettingRepository>) -> Self {
        Self::new(ServerProperties::from_env(), settings)
    }

    pub fn server(&self) -> &ServerProperties {
        &self.server
    }

    pub fn settings(&self) -> &Arc<dyn SettingRepository> {
        &self.settings
    }

    pub fn mgt_public_base_url(&self) -> &str {
        &self.server.mgt_public_base_url
    }

    pub fn auth_public_base_url(&self) -> &str {
        &self.server.auth_public_base_url
    }

    pub fn oidc_public_base_url(&self) -> &str {
        self.auth_public_base_url()
    }

    pub fn auth_login_url(&self) -> String {
        format!("{}{FE_LOGIN}", self.auth_public_base_url())
    }

    pub fn uc_public_base_url(&self) -> &str {
        &self.server.uc_public_base_url
    }

    pub fn open_api_public_base_url(&self) -> &str {
        &self.server.open_api_public_base_url
    }

    pub fn uc_login_url(&self) -> String {
        format!("{}{FE_LOGIN}", self.uc_public_base_url())
    }

    pub fn login_failure_duration(&self) -> Result<i64, CoreError> {
        login_failure_duration(self.settings.as_ref())
    }

    pub fn login_failure_count(&self) -> Result<i64, CoreError> {
        login_failure_count(self.settings.as_ref())
    }

    pub fn code_valid_time(&self) -> Result<i64, CoreError> {
        code_valid_time(self.settings.as_ref())
    }

    pub fn auto_unlock_time(&self) -> Result<i64, CoreError> {
        auto_unlock_time(self.settings.as_ref())
    }

    pub fn add_img_src_host_content_security_policy(&self, host: &str) -> Result<(), CoreError> {
        let current = match self
            .settings
            .find_by_name(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY)?
        {
            Some(value) => value,
            None => SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT.to_string(),
        };
        let updated = add_img_src_host(&current, host)?;
        self.settings
            .save(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY, &updated)
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use super::*;
    use crate::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY;

    #[derive(Default)]
    struct MemorySettings {
        values: Mutex<HashMap<String, String>>,
        saved: Mutex<Vec<(String, String)>>,
    }

    impl MemorySettings {
        fn with(entries: &[(&str, &str)]) -> Self {
            let values = entries
                .iter()
                .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
                .collect();
            Self {
                values: Mutex::new(values),
                saved: Mutex::new(Vec::new()),
            }
        }

        fn saved(&self) -> Vec<(String, String)> {
            self.saved.lock().unwrap().clone()
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.values.lock().unwrap().get(name).cloned())
        }

        fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
            self.saved
                .lock()
                .unwrap()
                .push((name.to_string(), value.to_string()));
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
            Ok(())
        }
    }

    fn service(server: ServerProperties, settings: Arc<MemorySettings>) -> ContextService {
        ContextService::new(server, settings)
    }

    #[test]
    fn builds_relative_login_url_when_uc_base_url_is_unset() {
        let context = service(
            ServerProperties::default(),
            Arc::new(MemorySettings::default()),
        );
        assert_eq!(context.uc_login_url(), "/login");
    }

    #[test]
    fn builds_absolute_login_url_when_uc_base_url_is_configured() {
        let server = ServerProperties {
            uc_public_base_url: "https://id.example.com".to_string(),
            ..ServerProperties::default()
        };
        let context = service(server, Arc::new(MemorySettings::default()));
        assert_eq!(context.uc_login_url(), "https://id.example.com/login");
    }

    #[test]
    fn oidc_public_base_url_uses_the_auth_public_base_url() {
        let server = ServerProperties {
            auth_public_base_url: "https://sso.example.com".to_string(),
            mgt_public_base_url: "https://console.example.com".to_string(),
            open_api_public_base_url: "https://openapi.example.com".to_string(),
            ..ServerProperties::default()
        };
        let context = service(server, Arc::new(MemorySettings::default()));
        assert_eq!(context.oidc_public_base_url(), "https://sso.example.com");
        assert_eq!(context.auth_login_url(), "https://sso.example.com/login");
        assert_eq!(context.mgt_public_base_url(), "https://console.example.com");
        assert_eq!(
            context.open_api_public_base_url(),
            "https://openapi.example.com"
        );
    }

    #[test]
    fn reads_public_base_urls_from_property_names_and_relaxed_environment_names() {
        let properties = [
            (AUTH_BASE_URL_PROPERTY, "https://sso.example.com"),
            (AUTH_INTERNAL_BASE_URL_PROPERTY, "http://127.0.0.1:1990"),
            (MGT_BASE_URL_PROPERTY, "https://console.example.com"),
            (UC_BASE_URL_PROPERTY, "https://id.example.com"),
            (OPEN_API_BASE_URL_PROPERTY, "https://openapi.example.com"),
        ];
        let from_properties = ServerProperties::from_lookup(|key| {
            properties
                .iter()
                .find(|(name, _)| *name == key)
                .map(|(_, value)| (*value).to_string())
        });
        assert_eq!(
            from_properties.auth_public_base_url,
            "https://sso.example.com"
        );
        assert_eq!(
            from_properties.auth_internal_base_url,
            "http://127.0.0.1:1990"
        );
        assert_eq!(
            from_properties.mgt_public_base_url,
            "https://console.example.com"
        );
        assert_eq!(from_properties.uc_public_base_url, "https://id.example.com");
        assert_eq!(
            from_properties.open_api_public_base_url,
            "https://openapi.example.com"
        );

        let environment = [
            ("BRAINID_SERVER_AUTHPUBLICBASEURL", "https://sso.env"),
            (
                "BRAINID_SERVER_AUTHINTERNALBASEURL",
                "http://127.0.0.1:1990",
            ),
            ("BRAINID_SERVER_MGTPUBLICBASEURL", "https://console.env"),
            ("BRAINID_SERVER_UCPUBLICBASEURL", "https://id.env"),
            ("BRAINID_SERVER_OPENAPIPUBLICBASEURL", "https://openapi.env"),
        ];
        let from_environment = ServerProperties::from_lookup(|key| {
            environment
                .iter()
                .find(|(name, _)| *name == key)
                .map(|(_, value)| (*value).to_string())
        });
        assert_eq!(from_environment.auth_public_base_url, "https://sso.env");
        assert_eq!(
            from_environment.auth_internal_base_url,
            "http://127.0.0.1:1990"
        );
        assert_eq!(from_environment.mgt_public_base_url, "https://console.env");
        assert_eq!(from_environment.uc_public_base_url, "https://id.env");
        assert_eq!(
            from_environment.open_api_public_base_url,
            "https://openapi.env"
        );
    }

    #[test]
    fn settings_getters_fall_back_to_security_defaults() {
        let settings = Arc::new(MemorySettings::default());
        let context = service(ServerProperties::default(), settings);
        assert_eq!(context.login_failure_duration().unwrap(), 5);
        assert_eq!(context.login_failure_count().unwrap(), 3);
        assert_eq!(context.code_valid_time().unwrap(), 5);
        assert_eq!(context.auto_unlock_time().unwrap(), 3);
    }

    #[test]
    fn settings_getters_read_stored_values() {
        let settings = Arc::new(MemorySettings::with(&[
            (SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION, "15"),
            (SECURITY_DEFENSE_POLICY_FAILURE_COUNT, "7"),
            (VERIFY_CODE_VALID_TIME, "10"),
            (SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME, "20"),
        ]));
        let context = service(ServerProperties::default(), settings);
        assert_eq!(context.login_failure_duration().unwrap(), 15);
        assert_eq!(context.login_failure_count().unwrap(), 7);
        assert_eq!(context.code_valid_time().unwrap(), 10);
        assert_eq!(context.auto_unlock_time().unwrap(), 20);
    }

    #[test]
    fn adding_an_img_src_host_persists_the_updated_default_policy() {
        let settings = Arc::new(MemorySettings::default());
        let context = service(ServerProperties::default(), settings.clone());
        context
            .add_img_src_host_content_security_policy("https://cdn.example.com")
            .unwrap();
        let saved = settings.saved();
        assert_eq!(saved.len(), 1);
        assert_eq!(saved[0].0, SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
        assert!(saved[0].1.contains("https://cdn.example.com"));
        assert!(saved[0].1.contains("https://img.alicdn.com"));
    }

    #[test]
    fn adding_an_invalid_img_src_host_fails_without_saving() {
        let settings = Arc::new(MemorySettings::default());
        let context = service(ServerProperties::default(), settings.clone());
        let error = context
            .add_img_src_host_content_security_policy("https://bad host")
            .unwrap_err();
        assert!(matches!(error, CoreError::InvalidCspHost(_)));
        assert!(settings.saved().is_empty());
    }

    #[test]
    fn invalid_stored_numeric_setting_is_reported() {
        let settings = Arc::new(MemorySettings::with(&[(VERIFY_CODE_VALID_TIME, "abc")]));
        let context = service(ServerProperties::default(), settings);
        assert!(matches!(
            context.code_valid_time().unwrap_err(),
            CoreError::InvalidSetting { .. }
        ));
    }
}
