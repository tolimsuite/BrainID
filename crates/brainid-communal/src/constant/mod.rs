pub mod account_constants;
pub mod analysis_constants;
pub mod app_constants;
pub mod authn_constants;
pub mod config_bean_name_constants;
pub mod protocol_constants;
pub mod session_constants;
pub mod setting_constants;
pub mod synchronizer_constants;
pub mod user_constants;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn account_constants_match_legacy_values() {
        assert_eq!(
            account_constants::USER_PATH,
            "/apis/brainid.tolim.cn/v1/user"
        );
        assert_eq!(
            account_constants::ORGANIZATION_PATH,
            "/apis/brainid.tolim.cn/v1/organization"
        );
        assert_eq!(
            account_constants::USER_GROUP_PATH,
            "/apis/brainid.tolim.cn/v1/user_group"
        );
        assert_eq!(
            account_constants::IDENTITY_SOURCE_PATH,
            "/apis/brainid.tolim.cn/v1/identity_source"
        );
        assert_eq!(account_constants::IDS_CACHE_NAME, "ids");
        assert_eq!(account_constants::USER_CACHE_NAME, "user");
        assert_eq!(account_constants::ORG_CACHE_NAME, "organization");
        assert_eq!(account_constants::ROOT_DEPT_ID, "root");
    }

    #[test]
    fn analysis_constants_match_legacy_values() {
        assert_eq!(
            analysis_constants::ANALYSIS_PATH,
            "/apis/brainid.tolim.cn/v1/analysis"
        );
    }

    #[test]
    fn app_constants_match_legacy_values() {
        assert_eq!(app_constants::APP_PATH, "/apis/brainid.tolim.cn/v1/app");
        assert_eq!(app_constants::APP_CACHE_NAME_PREFIX, "app:");
        assert_eq!(app_constants::APP_GROUP_CACHE_NAME_PREFIX, "app_group:");
        assert_eq!(app_constants::APP_CACHE_NAME, "app:basic");
        assert_eq!(app_constants::APP_ACCOUNT_CACHE_NAME, "app:account");
        assert_eq!(app_constants::OIDC_CONFIG_CACHE_NAME, "app:oidc");
        assert_eq!(app_constants::APP_CERT_CACHE_NAME, "app:cert");
        assert_eq!(app_constants::FORM_CONFIG_CACHE_NAME, "app:form");
        assert_eq!(app_constants::JWT_CONFIG_CACHE_NAME, "app:jwt");
        assert_eq!(app_constants::CAS_CONFIG_CACHE_NAME, "app:cas");
        assert_eq!(app_constants::SAML_CONFIG_CACHE_NAME, "app:saml");
    }

    #[test]
    fn authn_constants_match_legacy_values() {
        assert_eq!(
            authn_constants::AUTHN_PATH,
            "/apis/brainid.tolim.cn/v1/authn"
        );
        assert_eq!(
            authn_constants::LOGIN_CONFIG,
            "/apis/brainid.tolim.cn/v1/login/config"
        );
        assert_eq!(authn_constants::FE_LOGIN, "/login");
    }

    #[test]
    fn config_bean_name_constants_match_legacy_values() {
        assert_eq!(config_bean_name_constants::TASK_EXECUTOR, "taskExecutor");
        assert_eq!(
            config_bean_name_constants::DEFAULT_SECURITY_FILTER_CHAIN,
            "defaultSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::IDP_SECURITY_FILTER_CHAIN,
            "idpSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::OIDC_PROTOCOL_SECURITY_FILTER_CHAIN,
            "oidcProtocolSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::FORM_PROTOCOL_SECURITY_FILTER_CHAIN,
            "formProtocolSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::JWT_PROTOCOL_SECURITY_FILTER_CHAIN,
            "jwtProtocolSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::CAS_PROTOCOL_SECURITY_FILTER_CHAIN,
            "casProtocolSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::SAML_PROTOCOL_SECURITY_FILTER_CHAIN,
            "samlProtocolSecurityFilterChain"
        );
        assert_eq!(
            config_bean_name_constants::DEFAULT_PASSWORD_POLICY_MANAGER,
            "defaultPasswordPolicyManager"
        );
        assert_eq!(config_bean_name_constants::GEO_LOCATION, "geoLocation");
        assert_eq!(
            config_bean_name_constants::SMS_PROVIDER_SEND,
            "smsProviderSend"
        );
        assert_eq!(
            config_bean_name_constants::MAIL_PROVIDER_SEND,
            "mailProviderSend"
        );
    }

    #[test]
    fn protocol_constants_match_legacy_values() {
        assert_eq!(protocol_constants::APP_CODE, "appCode");
        assert_eq!(protocol_constants::APP_CODE_VARIABLE, "{appCode}");
        assert_eq!(protocol_constants::AUTHORIZE_PATH, "/connect");

        use protocol_constants::cas_endpoint_constants as cas;
        assert_eq!(cas::CAS_AUTHORIZE_BASE_PATH, "/connect/{appCode}/cas");
        assert_eq!(cas::CAS_LOGIN_PATH, "/connect/{appCode}/cas/login");
        assert_eq!(cas::CAS_LOGOUT_PATH, "/connect/{appCode}/cas/logout");
        assert_eq!(
            cas::CAS_SERVICE_VALIDATE_PATH,
            "/connect/{appCode}/cas/serviceValidate"
        );
        assert_eq!(
            cas::CAS_P3_SERVICE_VALIDATE_PATH,
            "/connect/{appCode}/cas/p3/serviceValidate"
        );
        assert_eq!(cas::CAS_VALIDATE_PATH, "/connect/{appCode}/cas/validate");
        assert_eq!(cas::CAS_PROXY_PATH, "/connect/{appCode}/cas/proxy");
        assert_eq!(
            cas::CAS_PROXY_VALIDATE_PATH,
            "/connect/{appCode}/cas/proxyValidate"
        );
        assert_eq!(
            cas::CAS_P3_PROXY_VALIDATE_PATH,
            "/connect/{appCode}/cas/p3/proxyValidate"
        );

        use protocol_constants::form_endpoint_constants as form;
        assert_eq!(form::FORM_AUTHORIZE_BASE_PATH, "/connect/{appCode}/form");
        assert_eq!(form::FORM_SSO_PATH, "/connect/{appCode}/form/sso");
        assert_eq!(
            form::IDP_FORM_SSO_INITIATOR,
            "/connect/{appCode}/form/initiator"
        );

        use protocol_constants::jwt_endpoint_constants as jwt;
        assert_eq!(jwt::JWT_AUTHORIZE_BASE_PATH, "/connect/{appCode}/jwt");
        assert_eq!(jwt::JWT_SSO_PATH, "/connect/{appCode}/jwt/sso");
        assert_eq!(jwt::JWT_SLO_PATH, "/connect/{appCode}/jwt/slo");
        assert_eq!(
            jwt::IDP_JWT_SSO_INITIATOR,
            "/connect/{appCode}/jwt/initiator"
        );

        use protocol_constants::oidc_endpoint_constants as oidc;
        assert_eq!(oidc::OIDC_AUTHORIZE_BASE_PATH, "/connect/{appCode}");
        assert_eq!(oidc::OIDC_AUTHORIZE_PATH, "/connect/{appCode}");
        assert_eq!(oidc::OAUTH2_AUTHORIZE_PATH, "/connect/{appCode}");
        assert_eq!(
            oidc::WELL_KNOWN_OPENID_CONFIGURATION,
            "/connect/{appCode}/.well-known/openid-configuration"
        );
        assert_eq!(oidc::JWK_SET_ENDPOINT, "/connect/{appCode}/jwks");
        assert_eq!(
            oidc::OIDC_CLIENT_REGISTRATION_ENDPOINT,
            "/connect/{appCode}/register"
        );
        assert_eq!(oidc::OIDC_LOGOUT_ENDPOINT, "/connect/logout");
        assert_eq!(oidc::AUTHORIZATION_ENDPOINT, "/connect/{appCode}/authorize");
        assert_eq!(
            oidc::AUTHORIZATION_CONSENT_ENDPOINT,
            "/connect/{appCode}/authorize/consent"
        );
        assert_eq!(oidc::TOKEN_ENDPOINT, "/connect/{appCode}/token");
        assert_eq!(oidc::TOKEN_REVOCATION_ENDPOINT, "/connect/{appCode}/revoke");
        assert_eq!(
            oidc::TOKEN_INTROSPECTION_ENDPOINT,
            "/connect/{appCode}/introspect"
        );
        assert_eq!(oidc::OIDC_USER_INFO_ENDPOINT, "/connect/{appCode}/userinfo");
        assert_eq!(
            oidc::DEVICE_AUTHORIZATION_ENDPOINT,
            "/connect/{appCode}/device_authorization"
        );
        assert_eq!(
            oidc::DEVICE_VERIFICATION_ENDPOINT,
            "/connect/{appCode}/device_verification"
        );

        use protocol_constants::saml_endpoint_constants as saml;
        assert_eq!(saml::SAML_AUTHORIZE_BASE_PATH, "/connect/{appCode}/saml");
        assert_eq!(saml::SAML_METADATA_PATH, "/connect/{appCode}/saml/metadata");
        assert_eq!(saml::SAML_SSO_PATH, "/connect/{appCode}/saml/sso");
        assert_eq!(saml::SAML_SLO_PATH, "/connect/{appCode}/saml/slo");
        assert_eq!(saml::SAML_SLO_INIT_PATH, "/connect/{appCode}/saml/slo/init");
    }

    #[test]
    fn session_constants_match_legacy_values() {
        assert_eq!(
            session_constants::SESSION_PATH,
            "/apis/brainid.tolim.cn/v1/session"
        );
        assert_eq!(
            session_constants::CURRENT_USER,
            "/apis/brainid.tolim.cn/v1/session/current_user"
        );
        assert_eq!(
            session_constants::CURRENT_STATUS,
            "/apis/brainid.tolim.cn/v1/session/current_status"
        );
    }

    #[test]
    fn setting_constants_match_legacy_values() {
        assert_eq!(
            setting_constants::SETTING_PATH,
            "/apis/brainid.tolim.cn/v1/setting"
        );
        assert_eq!(
            setting_constants::SECURITY_PATH,
            "/apis/brainid.tolim.cn/v1/setting/security"
        );
        assert_eq!(setting_constants::SETTING_CACHE_NAME, "setting");
        assert_eq!(setting_constants::ADMIN_CACHE_NAME, "admin");
        assert_eq!(setting_constants::AES_SECRET, "security.aes_secret");
    }

    #[test]
    fn synchronizer_constants_match_legacy_values() {
        assert_eq!(
            synchronizer_constants::SYNCHRONIZER_PATH,
            "/apis/brainid.tolim.cn/v1/synchronizer"
        );
        assert_eq!(
            synchronizer_constants::EVENT_RECEIVE_PATH,
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive"
        );
    }

    #[test]
    fn user_constants_match_legacy_values() {
        assert_eq!(
            user_constants::PREPARE_FORGET_PASSWORD,
            "/prepare_forget_password"
        );
        assert_eq!(user_constants::FORGET_PASSWORD, "/forget_password");
        assert_eq!(
            user_constants::FORGET_PASSWORD_CODE,
            "/forget_password_code"
        );
    }
}
