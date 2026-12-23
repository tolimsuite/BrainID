pub const OIDC_PROTOCOL_CACHE_PREFIX: &str = "protocol:oidc:";

pub const ID_TOKEN_TOKEN_TYPE: &str = "id_token";

pub const OIDC_ERROR_URI: &str = "https://brainid.tolim.cn/docs/application/oidc/faq";

pub const AUTHORIZATION_REQUEST_ERROR_URI: &str =
    "https://datatracker.ietf.org/doc/html/rfc6749#section-4.1.2.1";

pub const TOKEN_REQUEST_ERROR_URI: &str =
    "https://datatracker.ietf.org/doc/html/rfc6749#section-5.2";

pub const PKCE_ERROR_URI: &str = "https://datatracker.ietf.org/doc/html/rfc7636#section-4.4.1";

pub const LOGOUT_VALIDATION_ERROR_URI: &str =
    "https://openid.net/specs/openid-connect-rpinitiated-1_0.html#ValidationAndErrorHandling";

pub const SUBJECT_TYPE_PUBLIC: &str = "public";

pub const ID_TOKEN_SIGNING_ALGORITHM: &str = "RS256";

pub const ACCESS_TOKEN_FORMAT_SELF_CONTAINED: &str = "self-contained";

pub const ACCESS_TOKEN_FORMAT_REFERENCE: &str = "reference";

pub const TOKEN_TYPE_BEARER: &str = "Bearer";

pub mod configuration_setting_names {
    pub const SETTINGS_NAMESPACE: &str = "settings.";
    pub const BACK_CHANNEL_LOGOUT_URI: &str = "settings.oidc.back-channel-logout-uri";
    pub const ID_TOKEN_CUSTOM_CLAIMS: &str = "settings.token.id-token-custom-claims";
}

pub mod parameter_names {
    pub const GRANT_TYPE: &str = "grant_type";
    pub const RESPONSE_TYPE: &str = "response_type";
    pub const CLIENT_ID: &str = "client_id";
    pub const CLIENT_SECRET: &str = "client_secret";
    pub const CLIENT_ASSERTION_TYPE: &str = "client_assertion_type";
    pub const CLIENT_ASSERTION: &str = "client_assertion";
    pub const ASSERTION: &str = "assertion";
    pub const REDIRECT_URI: &str = "redirect_uri";
    pub const SCOPE: &str = "scope";
    pub const STATE: &str = "state";
    pub const CODE: &str = "code";
    pub const ACCESS_TOKEN: &str = "access_token";
    pub const TOKEN_TYPE: &str = "token_type";
    pub const EXPIRES_IN: &str = "expires_in";
    pub const REFRESH_TOKEN: &str = "refresh_token";
    pub const USERNAME: &str = "username";
    pub const PASSWORD: &str = "password";
    pub const ERROR: &str = "error";
    pub const ERROR_DESCRIPTION: &str = "error_description";
    pub const ERROR_URI: &str = "error_uri";
    pub const REGISTRATION_ID: &str = "registration_id";
    pub const TOKEN: &str = "token";
    pub const ID_TOKEN: &str = "id_token";
    pub const TOKEN_TYPE_HINT: &str = "token_type_hint";
    pub const DEVICE_CODE: &str = "device_code";
    pub const USER_CODE: &str = "user_code";
    pub const VERIFICATION_URI: &str = "verification_uri";
    pub const VERIFICATION_URI_COMPLETE: &str = "verification_uri_complete";
    pub const INTERVAL: &str = "interval";
    pub const RESPONSE_MODE: &str = "response_mode";
    pub const FRAGMENT: &str = "fragment";
    pub const QUERY: &str = "query";
    pub const CODE_VERIFIER: &str = "code_verifier";
    pub const CODE_CHALLENGE: &str = "code_challenge";
    pub const CODE_CHALLENGE_METHOD: &str = "code_challenge_method";
    pub const NONCE: &str = "nonce";
    pub const ID_TOKEN_HINT: &str = "id_token_hint";
    pub const POST_LOGOUT_REDIRECT_URI: &str = "post_logout_redirect_uri";
    pub const PROMPT: &str = "prompt";
}

pub mod scopes {
    pub const OPENID: &str = "openid";
    pub const EMAIL: &str = "email";
    pub const PHONE: &str = "phone";
    pub const PROFILE: &str = "profile";
}

pub mod grant_types {
    pub const AUTHORIZATION_CODE: &str = "authorization_code";
    pub const REFRESH_TOKEN: &str = "refresh_token";
    pub const PASSWORD: &str = "password";
    pub const IMPLICIT: &str = "implicit";
    pub const CLIENT_CREDENTIALS: &str = "client_credentials";
}

pub mod client_authentication_methods {
    pub const CLIENT_SECRET_BASIC: &str = "client_secret_basic";
    pub const CLIENT_SECRET_POST: &str = "client_secret_post";
    pub const CLIENT_SECRET_JWT: &str = "client_secret_jwt";
    pub const PRIVATE_KEY_JWT: &str = "private_key_jwt";
    pub const NONE: &str = "none";
}

pub mod response_types {
    pub const CODE: &str = "code";
    pub const TOKEN: &str = "token";
    pub const ID_TOKEN: &str = "id_token";
}

pub mod pkce {
    pub const S256: &str = "S256";
    pub const PLAIN: &str = "plain";
}

pub mod token_types {
    pub const ACCESS_TOKEN: &str = "access_token";
    pub const REFRESH_TOKEN: &str = "refresh_token";
    pub const ID_TOKEN: &str = "id_token";
    pub const CODE: &str = "code";
    pub const STATE: &str = "state";
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_protocol_core::constant::PROTOCOL_CACHE_PREFIX;
    use brainid_support::constant::COLON;

    #[test]
    fn cache_prefix_matches_protocol_namespace() {
        assert_eq!(
            OIDC_PROTOCOL_CACHE_PREFIX,
            format!("{PROTOCOL_CACHE_PREFIX}oidc{COLON}")
        );
    }

    #[test]
    fn configuration_setting_names_match_legacy_conventions() {
        assert_eq!(
            configuration_setting_names::BACK_CHANNEL_LOGOUT_URI,
            "settings.oidc.back-channel-logout-uri"
        );
        assert_eq!(
            configuration_setting_names::ID_TOKEN_CUSTOM_CLAIMS,
            "settings.token.id-token-custom-claims"
        );
    }
}
