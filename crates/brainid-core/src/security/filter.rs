use std::sync::Arc;

use crate::error::CoreError;
use crate::security::configurer::resolve_content_security_policy;
use crate::setting::SettingRepository;

const SKIPPED_PATH_PREFIXES: &[&str] = &[
    "/apis/",
    "/oauth2/",
    "/login/oauth2/",
    "/connect/",
    "/userinfo",
    "/logout/connect/back-channel/",
    "/actuator/",
];

pub fn should_apply_content_security_policy(path: &str, accept: Option<&str>) -> bool {
    if SKIPPED_PATH_PREFIXES
        .iter()
        .any(|prefix| path.starts_with(prefix))
    {
        return false;
    }
    accept.is_some_and(|accept| accept.contains("text/html"))
}

pub struct ContentSecurityPolicyFilter {
    setting_repository: Arc<dyn SettingRepository>,
}

impl ContentSecurityPolicyFilter {
    pub fn new(setting_repository: Arc<dyn SettingRepository>) -> Self {
        Self { setting_repository }
    }

    pub fn header_value(
        &self,
        path: &str,
        accept: Option<&str>,
    ) -> Result<Option<String>, CoreError> {
        if !should_apply_content_security_policy(path, accept) {
            return Ok(None);
        }
        Ok(Some(resolve_content_security_policy(
            self.setting_repository.as_ref(),
        )?))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    struct EmptySettings;

    impl SettingRepository for EmptySettings {
        fn find_by_name(&self, _name: &str) -> Result<Option<String>, CoreError> {
            Ok(None)
        }

        fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
            Ok(())
        }
    }

    #[test]
    fn adds_configured_policy_to_html_documents() {
        let filter = ContentSecurityPolicyFilter::new(Arc::new(EmptySettings));
        let header = filter
            .header_value(
                "/account",
                Some("text/html,application/xhtml+xml,*/*;q=0.8"),
            )
            .unwrap()
            .unwrap();
        assert!(header.contains("img-src 'self'"));
        let script_src = header
            .split(';')
            .find(|directive| directive.trim().starts_with("script-src"))
            .unwrap();
        assert_eq!(script_src.trim(), "script-src 'self'");
        assert!(!header.contains("unsafe-eval"));
        assert!(header.contains("style-src 'self' 'unsafe-inline';"));
        assert!(header.contains("object-src 'none'"));
        assert!(header.contains("base-uri 'self'"));
        assert!(header.contains("form-action 'self'"));
        assert!(!header.contains("storage.googleapis.com"));
        assert!(!header.contains("feishucdn.com"));
    }

    #[test]
    fn leaves_api_responses_to_the_security_filter_chain() {
        let filter = ContentSecurityPolicyFilter::new(Arc::new(EmptySettings));
        assert_eq!(
            filter
                .header_value(
                    "/apis/brainid.tolim.cn/v1/session/current_user",
                    Some("text/html")
                )
                .unwrap(),
            None
        );
    }

    #[test]
    fn skips_static_assets_that_are_not_html_documents() {
        let filter = ContentSecurityPolicyFilter::new(Arc::new(EmptySettings));
        assert_eq!(
            filter
                .header_value("/umi.js", Some("text/javascript,*/*;q=0.1"))
                .unwrap(),
            None
        );
        assert_eq!(filter.header_value("/account", None).unwrap(), None);
    }

    #[test]
    fn skips_protocol_actuator_and_back_channel_paths() {
        for path in [
            "/oauth2/authorize",
            "/login/oauth2/code/demo",
            "/connect/logout",
            "/userinfo",
            "/logout/connect/back-channel/auth",
            "/actuator/health",
        ] {
            assert!(!should_apply_content_security_policy(
                path,
                Some("text/html")
            ));
        }
        assert!(should_apply_content_security_policy("/", Some("text/html")));
    }
}
