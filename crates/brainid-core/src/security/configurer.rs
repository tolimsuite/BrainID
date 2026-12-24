use brainid_support::i18n::Messages;

use crate::context::ServerProperties;
use crate::error::CoreError;
use crate::setting::security_setting_constants::{
    SECURITY_BASIC_DEFAULT_SETTINGS, SECURITY_BASIC_REMEMBER_ME_VALID_TIME,
    SECURITY_BASIC_SESSION_VALID_TIME, SECURITY_BASIC_SESSION_VALID_TIME_MAX,
    SECURITY_BASIC_SESSION_VALID_TIME_MIN, SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
    SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT, SECURITY_DEFENSE_POLICY_KEY, SECURITY_SESSION_MAXIMUM,
};
use crate::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use crate::setting::{SettingRepository, has_text, parse_i64_setting};

pub const CORS_ALLOWED_METHODS: &[&str] =
    &["GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"];

fn default_setting(defaults: &[(&str, &str)], name: &str) -> Result<String, CoreError> {
    defaults
        .iter()
        .find(|(key, _)| *key == name)
        .map(|(_, value)| (*value).to_string())
        .ok_or_else(|| CoreError::MissingDefault {
            name: name.to_string(),
        })
}

pub fn resolve_session_valid_time(repository: &dyn SettingRepository) -> Result<i64, CoreError> {
    let default_text = default_setting(
        SECURITY_BASIC_DEFAULT_SETTINGS,
        SECURITY_BASIC_SESSION_VALID_TIME,
    )?;
    let default = parse_i64_setting(SECURITY_BASIC_SESSION_VALID_TIME, &default_text)?;
    let Some(value) = repository.find_by_name(SECURITY_BASIC_SESSION_VALID_TIME)? else {
        return Ok(default);
    };
    match value.parse::<i64>() {
        Ok(seconds)
            if (SECURITY_BASIC_SESSION_VALID_TIME_MIN..=SECURITY_BASIC_SESSION_VALID_TIME_MAX)
                .contains(&seconds) =>
        {
            Ok(seconds)
        }
        _ => Ok(default),
    }
}

pub fn resolve_session_maximum(repository: &dyn SettingRepository) -> Result<i64, CoreError> {
    let default_text = default_setting(SECURITY_BASIC_DEFAULT_SETTINGS, SECURITY_SESSION_MAXIMUM)?;
    let default = parse_i64_setting(SECURITY_SESSION_MAXIMUM, &default_text)?;
    let Some(value) = repository.find_by_name(SECURITY_SESSION_MAXIMUM)? else {
        return Ok(default);
    };
    if value == "0" {
        return Ok(default);
    }
    parse_i64_setting(SECURITY_SESSION_MAXIMUM, &value)
}

pub fn resolve_remember_me_valid_seconds(
    repository: &dyn SettingRepository,
) -> Result<i64, CoreError> {
    let default_text = default_setting(
        SECURITY_BASIC_DEFAULT_SETTINGS,
        SECURITY_BASIC_REMEMBER_ME_VALID_TIME,
    )?;
    let default = parse_i64_setting(SECURITY_BASIC_REMEMBER_ME_VALID_TIME, &default_text)?;
    match repository.find_by_name(SECURITY_BASIC_REMEMBER_ME_VALID_TIME)? {
        Some(value) => parse_i64_setting(SECURITY_BASIC_REMEMBER_ME_VALID_TIME, &value),
        None => Ok(default),
    }
}

pub fn is_valid_csp_host(host: &str) -> bool {
    !host.is_empty()
        && !host
            .chars()
            .any(|character| character.is_whitespace() || character == ';' || character == ',')
}

pub fn has_img_src_directive(policy: &str) -> bool {
    policy.split(';').any(|segment| {
        let mut tokens = segment.split_whitespace();
        tokens
            .next()
            .is_some_and(|directive| directive.eq_ignore_ascii_case("img-src"))
    })
}

pub fn add_img_src_host(policy: &str, host: &str) -> Result<String, CoreError> {
    if !is_valid_csp_host(host) {
        return Err(CoreError::InvalidCspHost(host.to_string()));
    }
    let mut segments: Vec<String> = policy.split(';').map(str::to_string).collect();
    let mut found = false;
    for segment in &mut segments {
        let trimmed = segment.trim_start();
        if trimmed.is_empty() {
            continue;
        }
        let leading_length = segment.len() - trimmed.len();
        let leading = &segment[..leading_length];
        let mut tokens = trimmed.split_whitespace();
        let Some(directive) = tokens.next() else {
            continue;
        };
        if !directive.eq_ignore_ascii_case("img-src") {
            continue;
        }
        let mut sources: Vec<&str> = tokens.collect();
        sources.retain(|source| *source != host);
        sources.push(host);
        *segment = format!("{leading}{directive} {}", sources.join(" "));
        found = true;
        break;
    }
    if !found {
        return Err(CoreError::MissingImgSrcDirective);
    }
    Ok(segments.join(";"))
}

fn with_storage_image_host(
    repository: &dyn SettingRepository,
    content_security_policy: &str,
) -> Result<String, CoreError> {
    let Some(storage) = repository.find_by_name(STORAGE_PROVIDER_KEY)? else {
        return Ok(content_security_policy.to_string());
    };
    if !has_text(&storage) {
        return Ok(content_security_policy.to_string());
    }
    let parsed = match serde_json::from_str::<serde_json::Value>(&storage) {
        Ok(value) => value,
        Err(error) => {
            tracing::warn!(
                "{}",
                Messages::get("log.core.csp.add_img_src_host_failed", &[error.to_string()])
            );
            return Ok(content_security_policy.to_string());
        }
    };
    let Some(domain) = parsed
        .get("config")
        .and_then(|config| config.get("domain"))
        .and_then(serde_json::Value::as_str)
        .map(str::trim)
    else {
        return Ok(content_security_policy.to_string());
    };
    if !has_text(domain)
        || !is_valid_csp_host(domain)
        || !has_img_src_directive(content_security_policy)
    {
        return Ok(content_security_policy.to_string());
    }
    match add_img_src_host(content_security_policy, domain) {
        Ok(updated) => Ok(updated),
        Err(error) => {
            tracing::warn!(
                "{}",
                Messages::get("log.core.csp.add_img_src_host_failed", &[error.to_string()])
            );
            Ok(content_security_policy.to_string())
        }
    }
}

pub fn resolve_content_security_policy(
    repository: &dyn SettingRepository,
) -> Result<String, CoreError> {
    let entries = repository.find_by_name_in(SECURITY_DEFENSE_POLICY_KEY)?;
    let mut configured = None;
    for (name, value) in entries {
        if name == SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY {
            configured = Some(value);
        }
    }
    let policy = match configured {
        Some(value) => value.replace('\n', "").replace("\r\n", ""),
        None => SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT.to_string(),
    };
    with_storage_image_host(repository, &policy)
}

pub fn first_party_origins(server: &ServerProperties) -> Vec<String> {
    let candidates = [
        &server.auth_public_base_url,
        &server.uc_public_base_url,
        &server.mgt_public_base_url,
        &server.open_api_public_base_url,
    ];
    let mut origins: Vec<String> = Vec::new();
    for candidate in candidates {
        if !has_text(candidate) {
            continue;
        }
        let origin = candidate.trim_end_matches('/').to_string();
        if !origins.contains(&origin) {
            origins.push(origin);
        }
    }
    origins
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CorsPolicy {
    allowed_origins: Vec<String>,
    allowed_methods: Vec<&'static str>,
    allow_credentials: bool,
}

impl CorsPolicy {
    pub fn new(allowed_origins: Vec<String>) -> Self {
        Self {
            allowed_origins,
            allowed_methods: CORS_ALLOWED_METHODS.to_vec(),
            allow_credentials: true,
        }
    }

    pub fn check_origin<'a>(&self, origin: &'a str) -> Option<&'a str> {
        self.allowed_origins
            .iter()
            .any(|allowed| allowed == origin)
            .then_some(origin)
    }

    pub fn check_method(&self, method: &str) -> Option<&'static str> {
        self.allowed_methods
            .iter()
            .copied()
            .find(|allowed| *allowed == method)
    }

    pub fn allow_credentials(&self) -> bool {
        self.allow_credentials
    }

    pub fn allowed_origins(&self) -> &[String] {
        &self.allowed_origins
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use super::*;
    use crate::setting::security_setting_constants::{
        SECURITY_BASIC_SESSION_VALID_TIME, SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
        SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS, SECURITY_SESSION_MAXIMUM,
    };

    struct MemorySettings {
        values: Mutex<HashMap<String, String>>,
    }

    impl MemorySettings {
        fn new() -> Self {
            Self {
                values: Mutex::new(HashMap::new()),
            }
        }

        fn set(&self, name: &str, value: &str) {
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.values.lock().unwrap().get(name).cloned())
        }

        fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
            self.set(name, value);
            Ok(())
        }
    }

    #[test]
    fn cors_policy_allows_first_party_origins_to_use_write_methods() {
        let policy = CorsPolicy::new(vec!["http://sso.localhost:8080".to_string()]);
        assert_eq!(
            policy.check_origin("http://sso.localhost:8080"),
            Some("http://sso.localhost:8080")
        );
        assert_eq!(policy.check_origin("http://evil.example.com"), None);
        assert_eq!(policy.check_method("PUT"), Some("PUT"));
        assert_eq!(policy.check_method("PATCH"), Some("PATCH"));
        assert_eq!(policy.check_method("DELETE"), Some("DELETE"));
        assert_eq!(policy.check_method("TRACE"), None);
        assert!(policy.allow_credentials());
    }

    #[test]
    fn resolves_session_valid_time_with_default_and_fallback() {
        let repository = MemorySettings::new();
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 18000);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "3600");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 3600);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "invalid");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 18000);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "100");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 18000);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "300");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 300);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "604800");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 604800);
        repository.set(SECURITY_BASIC_SESSION_VALID_TIME, "604801");
        assert_eq!(resolve_session_valid_time(&repository).unwrap(), 18000);
    }

    #[test]
    fn resolves_session_maximum_with_zero_falling_back_to_the_default() {
        let repository = MemorySettings::new();
        assert_eq!(resolve_session_maximum(&repository).unwrap(), -1);
        repository.set(SECURITY_SESSION_MAXIMUM, "5");
        assert_eq!(resolve_session_maximum(&repository).unwrap(), 5);
        repository.set(SECURITY_SESSION_MAXIMUM, "0");
        assert_eq!(resolve_session_maximum(&repository).unwrap(), -1);
        repository.set(SECURITY_SESSION_MAXIMUM, "not-a-number");
        assert!(matches!(
            resolve_session_maximum(&repository).unwrap_err(),
            CoreError::InvalidSetting { .. }
        ));
    }

    #[test]
    fn adds_configured_storage_domain_to_image_sources() {
        let repository = MemorySettings::new();
        repository.set(
            STORAGE_PROVIDER_KEY,
            r#"{"config":{"domain":"https://brainid-cos-1470912044.cos.ap-shanghai.myqcloud.com"}}"#,
        );
        let policy =
            with_storage_image_host(&repository, SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT).unwrap();
        assert!(policy.contains("https://brainid-cos-1470912044.cos.ap-shanghai.myqcloud.com"));
        assert!(policy.contains("https://img.alicdn.com"));
    }

    #[test]
    fn ignores_malformed_storage_config_when_adding_image_host() {
        let repository = MemorySettings::new();
        repository.set(STORAGE_PROVIDER_KEY, "not-json");
        let policy =
            with_storage_image_host(&repository, SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT).unwrap();
        assert_eq!(policy, SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT);
    }

    #[test]
    fn resolves_configured_policy_without_newlines_and_applies_storage_host() {
        let repository = MemorySettings::new();
        repository.set(
            SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
            "default-src 'self';\nimg-src 'self';\nscript-src 'self'",
        );
        repository.set(
            STORAGE_PROVIDER_KEY,
            r#"{"config":{"domain":"https://cdn.example.com"}}"#,
        );
        let policy = resolve_content_security_policy(&repository).unwrap();
        assert!(!policy.contains('\n'));
        assert!(policy.contains("img-src 'self' https://cdn.example.com"));
        assert!(policy.contains("script-src 'self'"));
    }

    #[test]
    fn first_party_origins_trim_trailing_slashes_and_deduplicate() {
        let server = ServerProperties {
            auth_public_base_url: "https://sso.example.com/".to_string(),
            auth_internal_base_url: "http://127.0.0.1:1990".to_string(),
            mgt_public_base_url: "https://sso.example.com".to_string(),
            uc_public_base_url: " ".to_string(),
            open_api_public_base_url: "https://openapi.example.com/".to_string(),
        };
        assert_eq!(
            first_party_origins(&server),
            vec!["https://sso.example.com", "https://openapi.example.com"]
        );
    }

    #[test]
    fn add_img_src_host_deduplicates_and_rejects_missing_directive() {
        let updated = add_img_src_host(
            "default-src 'self'; img-src 'self' https://a.test",
            "https://b.test",
        )
        .unwrap();
        assert_eq!(
            updated,
            "default-src 'self'; img-src 'self' https://a.test https://b.test"
        );
        let deduplicated = add_img_src_host(&updated, "https://b.test").unwrap();
        assert_eq!(deduplicated.matches("https://b.test").count(), 1);
        assert!(matches!(
            add_img_src_host("default-src 'self'", "https://b.test").unwrap_err(),
            CoreError::MissingImgSrcDirective
        ));
    }

    #[test]
    fn default_policy_constant_is_used_when_no_setting_exists() {
        let repository = MemorySettings::new();
        let policy = resolve_content_security_policy(&repository).unwrap();
        assert_eq!(policy, SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT);
        assert!(
            SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS
                .iter()
                .any(
                    |(key, value)| *key == SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY
                        && *value == SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT
                )
        );
    }
}
