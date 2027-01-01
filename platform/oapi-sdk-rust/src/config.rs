use std::fmt;

use serde::Deserialize;
use url::Url;

use crate::error::BrainIDError;
use crate::protocol::ProtocolKind;

pub const DEFAULT_SCOPES: [&str; 4] = ["openid", "profile", "email", "phone"];
pub const API_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1";
pub const DEFAULT_SAML_NAME_ID_FORMAT: &str =
    "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified";

/// Configuration for the BrainID SDK.
///
/// All addresses and fields mirror the unified SDK contract (snake_case).
/// Call [`BrainIDConfig::validate`] or pass the config to [`crate::BrainIDAuth::new`]
/// to enforce required values and URL validity.
#[derive(Clone, Deserialize)]
#[serde(default)]
pub struct BrainIDConfig {
    #[serde(alias = "authBaseUrl")]
    pub auth_base_url: String,
    #[serde(alias = "authInternalBaseUrl")]
    pub auth_internal_base_url: String,
    #[serde(alias = "appCode")]
    pub app_code: String,
    #[serde(alias = "clientId")]
    pub client_id: String,
    #[serde(alias = "clientSecret")]
    pub client_secret: String,
    #[serde(alias = "redirectUri")]
    pub redirect_uri: String,
    #[serde(alias = "postLogoutRedirectUri")]
    pub post_logout_redirect_uri: String,
    pub scopes: Vec<String>,
    #[serde(alias = "appId")]
    pub app_id: String,
    pub protocol: String,
    #[serde(alias = "casServiceUrl")]
    pub cas_service_url: String,
    #[serde(alias = "samlSpEntityId")]
    pub saml_sp_entity_id: String,
    #[serde(alias = "samlAcsUrl")]
    pub saml_acs_url: String,
    #[serde(alias = "samlIdpEntityId")]
    pub saml_idp_entity_id: String,
    #[serde(alias = "samlIdpSsoUrl")]
    pub saml_idp_sso_url: String,
    #[serde(alias = "samlIdpMetadataUrl")]
    pub saml_idp_metadata_url: String,
    #[serde(alias = "samlIdpCertificate")]
    pub saml_idp_certificate: String,
    #[serde(alias = "samlSpPrivateKey")]
    pub saml_sp_private_key: String,
    #[serde(alias = "samlSpEncryptionPrivateKey")]
    pub saml_sp_encryption_private_key: String,
    #[serde(alias = "samlNameIdFormat")]
    pub saml_name_id_format: String,
    #[serde(alias = "samlRequireSignature")]
    pub saml_require_signature: bool,
    /// Accept SAML responses without `InResponseTo`/pending login (IdP-initiated).
    #[serde(alias = "samlAllowUnsolicited")]
    pub saml_allow_unsolicited: bool,
    #[serde(alias = "jwtPublicKey")]
    pub jwt_public_key: String,
    /// Accept JWT callbacks that do not match a pending login started by this SDK.
    #[serde(alias = "jwtAllowUnsolicited")]
    pub jwt_allow_unsolicited: bool,
    #[serde(alias = "formUsernameField")]
    pub form_username_field: String,
    #[serde(alias = "formPasswordField")]
    pub form_password_field: String,
    #[serde(alias = "formSubjectField")]
    pub form_subject_field: String,
    #[serde(alias = "loginPath")]
    pub login_path: String,
    #[serde(alias = "callbackPath")]
    pub callback_path: String,
    #[serde(alias = "logoutPath")]
    pub logout_path: String,
    #[serde(alias = "logoutNotificationPath")]
    pub logout_notification_path: String,
    #[serde(alias = "sessionCheckPath")]
    pub session_check_path: String,
    #[serde(alias = "sessionCookieName")]
    pub session_cookie_name: String,
    /// Cookie name used for the browser-bound pending login state cookie.
    #[serde(alias = "loginStateCookieName")]
    pub login_state_cookie_name: String,
    #[serde(alias = "sessionTtlSeconds")]
    pub session_ttl_seconds: u64,
    #[serde(alias = "pendingLoginTtlSeconds")]
    pub pending_login_ttl_seconds: u64,
    #[serde(alias = "clockSkewSeconds")]
    pub clock_skew_seconds: u64,
    #[serde(alias = "jwksCacheTtlSeconds")]
    pub jwks_cache_ttl_seconds: u64,
    #[serde(alias = "revocationTtlSeconds")]
    pub revocation_ttl_seconds: u64,
    #[serde(alias = "httpTimeoutSeconds")]
    pub http_timeout_seconds: u64,
    #[serde(alias = "cookieSecure")]
    pub cookie_secure: Option<bool>,
    #[serde(alias = "introspectionEnabled")]
    pub introspection_enabled: bool,
    #[serde(alias = "logoutJwksUri")]
    pub logout_jwks_uri: String,
    #[serde(alias = "openapiBaseUrl")]
    pub openapi_base_url: String,
    #[serde(alias = "rabbitmqUrl")]
    pub rabbitmq_url: String,
    #[serde(alias = "rabbitmqExchange")]
    pub rabbitmq_exchange: String,
    #[serde(alias = "rabbitmqRoutingKey")]
    pub rabbitmq_routing_key: String,
    #[serde(alias = "rabbitmqQueue")]
    pub rabbitmq_queue: String,
}

impl Default for BrainIDConfig {
    fn default() -> Self {
        Self {
            auth_base_url: String::new(),
            auth_internal_base_url: String::new(),
            app_code: String::new(),
            client_id: String::new(),
            client_secret: String::new(),
            redirect_uri: String::new(),
            post_logout_redirect_uri: String::new(),
            scopes: DEFAULT_SCOPES.iter().map(|s| (*s).to_string()).collect(),
            app_id: String::new(),
            protocol: "oidc".to_string(),
            cas_service_url: String::new(),
            saml_sp_entity_id: String::new(),
            saml_acs_url: String::new(),
            saml_idp_entity_id: String::new(),
            saml_idp_sso_url: String::new(),
            saml_idp_metadata_url: String::new(),
            saml_idp_certificate: String::new(),
            saml_sp_private_key: String::new(),
            saml_sp_encryption_private_key: String::new(),
            saml_name_id_format: DEFAULT_SAML_NAME_ID_FORMAT.to_string(),
            saml_require_signature: true,
            saml_allow_unsolicited: false,
            jwt_public_key: String::new(),
            jwt_allow_unsolicited: false,
            form_username_field: "username".to_string(),
            form_password_field: "password".to_string(),
            form_subject_field: String::new(),
            login_path: "/auth/login".to_string(),
            callback_path: "/auth/callback".to_string(),
            logout_path: "/logout".to_string(),
            logout_notification_path: String::new(),
            session_check_path: "/auth/session-check".to_string(),
            session_cookie_name: "brainid_session".to_string(),
            login_state_cookie_name: "brainid_login_state".to_string(),
            session_ttl_seconds: 18000,
            pending_login_ttl_seconds: 600,
            clock_skew_seconds: 60,
            jwks_cache_ttl_seconds: 300,
            revocation_ttl_seconds: 86400,
            http_timeout_seconds: 10,
            cookie_secure: None,
            introspection_enabled: false,
            logout_jwks_uri: String::new(),
            openapi_base_url: String::new(),
            rabbitmq_url: String::new(),
            rabbitmq_exchange: "brainid.events".to_string(),
            rabbitmq_routing_key: "brainid.logout.notification".to_string(),
            rabbitmq_queue: String::new(),
        }
    }
}

impl fmt::Debug for BrainIDConfig {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("BrainIDConfig")
            .field("auth_base_url", &self.auth_base_url)
            .field("auth_internal_base_url", &self.auth_internal_base_url)
            .field("app_code", &self.app_code)
            .field("client_id", &self.client_id)
            .field("client_secret", &"<redacted>")
            .field("redirect_uri", &self.redirect_uri)
            .field("post_logout_redirect_uri", &self.post_logout_redirect_uri)
            .field("scopes", &self.scopes)
            .field("app_id", &self.app_id)
            .field("protocol", &self.protocol)
            .field("cas_service_url", &self.cas_service_url)
            .field("saml_sp_entity_id", &self.saml_sp_entity_id)
            .field("saml_acs_url", &self.saml_acs_url)
            .field("saml_idp_entity_id", &self.saml_idp_entity_id)
            .field("saml_idp_sso_url", &self.saml_idp_sso_url)
            .field("saml_idp_metadata_url", &self.saml_idp_metadata_url)
            .field("saml_idp_certificate", &self.saml_idp_certificate)
            .field("saml_sp_private_key", &"<redacted>")
            .field("saml_sp_encryption_private_key", &"<redacted>")
            .field("saml_name_id_format", &self.saml_name_id_format)
            .field("saml_require_signature", &self.saml_require_signature)
            .field("saml_allow_unsolicited", &self.saml_allow_unsolicited)
            .field("jwt_public_key", &self.jwt_public_key)
            .field("jwt_allow_unsolicited", &self.jwt_allow_unsolicited)
            .field("form_username_field", &self.form_username_field)
            .field("form_password_field", &self.form_password_field)
            .field("form_subject_field", &self.form_subject_field)
            .field("login_path", &self.login_path)
            .field("callback_path", &self.callback_path)
            .field("logout_path", &self.logout_path)
            .field("logout_notification_path", &self.logout_notification_path)
            .field("session_check_path", &self.session_check_path)
            .field("session_cookie_name", &self.session_cookie_name)
            .field("login_state_cookie_name", &self.login_state_cookie_name)
            .field("session_ttl_seconds", &self.session_ttl_seconds)
            .field("pending_login_ttl_seconds", &self.pending_login_ttl_seconds)
            .field("clock_skew_seconds", &self.clock_skew_seconds)
            .field("jwks_cache_ttl_seconds", &self.jwks_cache_ttl_seconds)
            .field("revocation_ttl_seconds", &self.revocation_ttl_seconds)
            .field("http_timeout_seconds", &self.http_timeout_seconds)
            .field("cookie_secure", &self.cookie_secure)
            .field("introspection_enabled", &self.introspection_enabled)
            .field("logout_jwks_uri", &self.logout_jwks_uri)
            .field("openapi_base_url", &self.openapi_base_url)
            .field("rabbitmq_url", &"<redacted>")
            .field("rabbitmq_exchange", &self.rabbitmq_exchange)
            .field("rabbitmq_routing_key", &self.rabbitmq_routing_key)
            .field("rabbitmq_queue", &self.rabbitmq_queue)
            .finish()
    }
}

impl BrainIDConfig {
    /// Create a config with the six required fields populated and defaults elsewhere.
    pub fn new(
        auth_base_url: impl Into<String>,
        app_code: impl Into<String>,
        client_id: impl Into<String>,
        client_secret: impl Into<String>,
        redirect_uri: impl Into<String>,
        post_logout_redirect_uri: impl Into<String>,
    ) -> Self {
        Self {
            auth_base_url: auth_base_url.into(),
            app_code: app_code.into(),
            client_id: client_id.into(),
            client_secret: client_secret.into(),
            redirect_uri: redirect_uri.into(),
            post_logout_redirect_uri: post_logout_redirect_uri.into(),
            ..Self::default()
        }
    }

    /// Parse a JSON object into a config and validate it.
    pub fn from_json_str(input: &str) -> Result<Self, BrainIDError> {
        let config: Self = serde_json::from_str(input)
            .map_err(|error| BrainIDError::ConfigError(format!("invalid config JSON: {error}")))?;
        config.validated()
    }

    /// Validate and normalize all trailing slashes and derived defaults.
    pub fn validated(mut self) -> Result<Self, BrainIDError> {
        self.validate()?;
        self.normalize();
        Ok(self)
    }

    /// Normalize trailing slashes and fill non-URL derived defaults.
    pub fn normalize(&mut self) {
        trim_trailing_slashes(&mut self.auth_base_url);
        trim_trailing_slashes(&mut self.auth_internal_base_url);
        trim_trailing_slashes(&mut self.openapi_base_url);
        trim_trailing_slashes(&mut self.logout_jwks_uri);
        self.protocol = self.protocol.trim().to_ascii_lowercase();
        if self.protocol.is_empty() {
            self.protocol = "oidc".to_string();
        }
        if self.logout_notification_path.trim().is_empty() {
            self.logout_notification_path =
                format!("/logout/connect/back-channel/{}", self.app_code);
        }
        if self.rabbitmq_queue.trim().is_empty() {
            self.rabbitmq_queue = format!("brainid.logout.{}", self.app_code);
        }
        if self.form_username_field.trim().is_empty() {
            self.form_username_field = "username".to_string();
        }
        if self.form_password_field.trim().is_empty() {
            self.form_password_field = "password".to_string();
        }
        if self.login_state_cookie_name.trim().is_empty() {
            self.login_state_cookie_name = "brainid_login_state".to_string();
        }
        if self.saml_name_id_format.trim().is_empty() {
            self.saml_name_id_format = DEFAULT_SAML_NAME_ID_FORMAT.to_string();
        }
        if self.cas_service_url.trim().is_empty() {
            self.cas_service_url = self.redirect_uri.clone();
        }
        if self.saml_sp_entity_id.trim().is_empty() {
            self.saml_sp_entity_id = self.redirect_uri.clone();
        }
        if self.saml_acs_url.trim().is_empty() {
            self.saml_acs_url = self.redirect_uri.clone();
        }
        let public_base = self.auth_base_url.trim_end_matches('/').to_string();
        if self.saml_idp_entity_id.trim().is_empty() {
            self.saml_idp_entity_id =
                format!("{public_base}/connect/{}/saml", self.app_code);
        }
        if self.saml_idp_sso_url.trim().is_empty() {
            self.saml_idp_sso_url =
                format!("{public_base}/connect/{}/saml/sso", self.app_code);
        }
        if self.saml_idp_metadata_url.trim().is_empty() {
            let internal = self.effective_auth_internal_base_url().to_string();
            self.saml_idp_metadata_url = format!(
                "{internal}/connect/{}/saml/metadata",
                self.app_code
            );
        }
    }

    /// Validate required fields, protocol choice and URL syntax.
    pub fn validate(&self) -> Result<(), BrainIDError> {
        for (name, value) in [
            ("auth_base_url", self.auth_base_url.as_str()),
            ("app_code", self.app_code.as_str()),
            ("client_id", self.client_id.as_str()),
            ("client_secret", self.client_secret.as_str()),
            ("redirect_uri", self.redirect_uri.as_str()),
            ("post_logout_redirect_uri", self.post_logout_redirect_uri.as_str()),
        ] {
            if value.trim().is_empty() {
                return Err(BrainIDError::ConfigError(format!(
                    "{name} is required and must not be empty"
                )));
            }
        }

        require_http_url("auth_base_url", &self.auth_base_url)?;
        if !self.auth_internal_base_url.trim().is_empty() {
            require_http_url("auth_internal_base_url", &self.auth_internal_base_url)?;
        }
        if !self.openapi_base_url.trim().is_empty() {
            require_http_url("openapi_base_url", &self.openapi_base_url)?;
        }
        if !self.logout_jwks_uri.trim().is_empty() {
            require_http_url("logout_jwks_uri", &self.logout_jwks_uri)?;
        }
        require_absolute_url("redirect_uri", &self.redirect_uri)?;
        require_absolute_url("post_logout_redirect_uri", &self.post_logout_redirect_uri)?;
        if !self.cas_service_url.trim().is_empty() {
            require_absolute_url("cas_service_url", &self.cas_service_url)?;
        }
        if !self.saml_idp_sso_url.trim().is_empty() {
            require_http_url("saml_idp_sso_url", &self.saml_idp_sso_url)?;
        }
        if !self.saml_idp_metadata_url.trim().is_empty() {
            require_http_url("saml_idp_metadata_url", &self.saml_idp_metadata_url)?;
        }
        if !self.rabbitmq_url.trim().is_empty() {
            Url::parse(self.rabbitmq_url.trim()).map_err(|_| {
                BrainIDError::ConfigError("rabbitmq_url is not a valid URL".to_string())
            })?;
        }
        if self.scopes.iter().any(|scope| scope.trim().is_empty()) {
            return Err(BrainIDError::ConfigError(
                "scopes must not contain empty values".to_string(),
            ));
        }
        let protocol = if self.protocol.trim().is_empty() {
            ProtocolKind::Oidc
        } else {
            ProtocolKind::parse(&self.protocol).ok_or_else(|| {
                BrainIDError::ConfigError(format!(
                    "unsupported protocol: {}",
                    self.protocol.trim()
                ))
            })?
        };
        if protocol == ProtocolKind::Jwt {
            if self.jwt_public_key.trim().is_empty() {
                return Err(BrainIDError::ConfigError(
                    "jwt_public_key is required when protocol is jwt".to_string(),
                ));
            }
            crate::crypto::keys::load_public_key(&self.jwt_public_key).map_err(|error| {
                BrainIDError::ConfigError(format!("invalid jwt_public_key: {error}"))
            })?;
        }
        Ok(())
    }

    pub fn protocol_kind(&self) -> ProtocolKind {
        ProtocolKind::parse(&self.protocol).unwrap_or(ProtocolKind::Oidc)
    }

    /// Whether `logout_jwks_uri` was explicitly configured.
    pub fn logout_jwks_uri_explicit(&self) -> bool {
        !self.logout_jwks_uri.trim().is_empty()
    }

    /// Internal base URL, falling back to `auth_base_url`.
    pub fn effective_auth_internal_base_url(&self) -> &str {
        if self.auth_internal_base_url.trim().is_empty() {
            self.auth_base_url.trim_end_matches('/')
        } else {
            self.auth_internal_base_url.trim_end_matches('/')
        }
    }

    pub fn issuer(&self) -> String {
        format!(
            "{}/connect/{}",
            self.auth_base_url.trim_end_matches('/'),
            self.app_code
        )
    }

    pub fn authorization_endpoint(&self) -> String {
        format!("{}/authorize", self.issuer())
    }

    pub fn token_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/token",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }

    pub fn app_jwks_uri(&self) -> String {
        format!(
            "{}/connect/{}/jwks",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }

    pub fn userinfo_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/userinfo",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }

    pub fn introspection_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/introspect",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }

    pub fn revocation_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/revoke",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }

    pub fn end_session_endpoint(&self) -> String {
        format!(
            "{}/connect/logout",
            self.auth_base_url.trim_end_matches('/')
        )
    }

    /// Explicit logout JWKS URI or the default `{auth_internal_base_url}/connect/jwks`.
    pub fn logout_jwks_uri(&self) -> String {
        if self.logout_jwks_uri_explicit() {
            self.logout_jwks_uri.trim().trim_end_matches('/').to_string()
        } else {
            format!("{}/connect/jwks", self.effective_auth_internal_base_url())
        }
    }

    /// Open API base URL, defaulting to `{auth_base_url}/apis/brainid.tolim.cn/v1`.
    pub fn openapi_base_url(&self) -> String {
        if self.openapi_base_url.trim().is_empty() {
            format!(
                "{}{}",
                self.auth_base_url.trim_end_matches('/'),
                API_BASE_PATH
            )
        } else {
            self.openapi_base_url.trim().trim_end_matches('/').to_string()
        }
    }

    /// Logout notification path, defaulting to `/logout/connect/back-channel/{app_code}`.
    pub fn logout_notification_path(&self) -> String {
        if self.logout_notification_path.trim().is_empty() {
            format!("/logout/connect/back-channel/{}", self.app_code)
        } else {
            self.logout_notification_path.clone()
        }
    }

    /// RabbitMQ queue name, defaulting to `brainid.logout.{app_code}`.
    pub fn rabbitmq_queue(&self) -> String {
        if self.rabbitmq_queue.trim().is_empty() {
            format!("brainid.logout.{}", self.app_code)
        } else {
            self.rabbitmq_queue.clone()
        }
    }

    /// Whether the session cookie should carry `Secure`.
    pub fn cookie_secure(&self) -> bool {
        self.cookie_secure
            .unwrap_or_else(|| self.auth_base_url.trim().starts_with("https://"))
    }

    pub fn scopes_string(&self) -> String {
        self.scopes.join(" ")
    }

    // ---- CAS / SAML / JWT / Form protocol derived values ----

    pub fn cas_service_url(&self) -> String {
        if self.cas_service_url.trim().is_empty() {
            self.redirect_uri.clone()
        } else {
            self.cas_service_url.trim().to_string()
        }
    }

    pub fn saml_sp_entity_id(&self) -> String {
        if self.saml_sp_entity_id.trim().is_empty() {
            self.redirect_uri.clone()
        } else {
            self.saml_sp_entity_id.trim().to_string()
        }
    }

    pub fn saml_acs_url(&self) -> String {
        if self.saml_acs_url.trim().is_empty() {
            self.redirect_uri.clone()
        } else {
            self.saml_acs_url.trim().to_string()
        }
    }

    /// Expected SAML IdP EntityID, defaulting to `{auth_base_url}/connect/{app_code}/saml`.
    pub fn saml_idp_entity_id(&self) -> String {
        if self.saml_idp_entity_id.trim().is_empty() {
            format!(
                "{}/connect/{}/saml",
                self.auth_base_url.trim_end_matches('/'),
                self.app_code
            )
        } else {
            self.saml_idp_entity_id.trim().to_string()
        }
    }

    pub fn saml_idp_sso_url(&self) -> String {
        if self.saml_idp_sso_url.trim().is_empty() {
            format!(
                "{}/connect/{}/saml/sso",
                self.auth_base_url.trim_end_matches('/'),
                self.app_code
            )
        } else {
            self.saml_idp_sso_url.trim().to_string()
        }
    }

    pub fn saml_idp_metadata_url(&self) -> String {
        if self.saml_idp_metadata_url.trim().is_empty() {
            format!(
                "{}/connect/{}/saml/metadata",
                self.effective_auth_internal_base_url(),
                self.app_code
            )
        } else {
            self.saml_idp_metadata_url.trim().to_string()
        }
    }

    pub fn saml_name_id_format(&self) -> String {
        if self.saml_name_id_format.trim().is_empty() {
            DEFAULT_SAML_NAME_ID_FORMAT.to_string()
        } else {
            self.saml_name_id_format.trim().to_string()
        }
    }

    pub fn saml_require_signature(&self) -> bool {
        self.saml_require_signature
    }

    /// Whether unsolicited (IdP-initiated) SAML responses are accepted.
    pub fn saml_allow_unsolicited(&self) -> bool {
        self.saml_allow_unsolicited
    }

    /// Whether JWT callbacks without a matching pending login are accepted.
    pub fn jwt_allow_unsolicited(&self) -> bool {
        self.jwt_allow_unsolicited
    }

    /// Cookie name for the browser-bound pending login state cookie.
    pub fn login_state_cookie_name(&self) -> String {
        if self.login_state_cookie_name.trim().is_empty() {
            "brainid_login_state".to_string()
        } else {
            self.login_state_cookie_name.trim().to_string()
        }
    }

    pub fn form_username_field(&self) -> String {
        if self.form_username_field.trim().is_empty() {
            "username".to_string()
        } else {
            self.form_username_field.trim().to_string()
        }
    }

    pub fn form_password_field(&self) -> String {
        if self.form_password_field.trim().is_empty() {
            "password".to_string()
        } else {
            self.form_password_field.trim().to_string()
        }
    }

    pub fn form_subject_field(&self) -> String {
        self.form_subject_field.trim().to_string()
    }

    pub fn jwt_issuer(&self) -> String {
        format!(
            "{}/connect/{}/jwt/sso",
            self.auth_base_url.trim_end_matches('/'),
            self.app_code
        )
    }

    pub fn saml_sso_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/saml/sso",
            self.auth_base_url.trim_end_matches('/'),
            self.app_code
        )
    }

    pub fn cas_service_validate_endpoint(&self) -> String {
        format!(
            "{}/connect/{}/cas/p3/serviceValidate",
            self.effective_auth_internal_base_url(),
            self.app_code
        )
    }
}

fn trim_trailing_slashes(value: &mut String) {
    let trimmed = value.trim().trim_end_matches('/').to_string();
    *value = trimmed;
}

fn require_http_url(name: &str, value: &str) -> Result<(), BrainIDError> {
    let parsed = Url::parse(value.trim())
        .map_err(|_| BrainIDError::ConfigError(format!("{name} is not a valid URL")))?;
    if !matches!(parsed.scheme(), "http" | "https") || parsed.host_str().is_none() {
        return Err(BrainIDError::ConfigError(format!(
            "{name} must be an http or https URL"
        )));
    }
    Ok(())
}

fn require_absolute_url(name: &str, value: &str) -> Result<(), BrainIDError> {
    let parsed = Url::parse(value.trim())
        .map_err(|_| BrainIDError::ConfigError(format!("{name} is not a valid URL")))?;
    if parsed.scheme().is_empty() {
        return Err(BrainIDError::ConfigError(format!(
            "{name} must be an absolute URL"
        )));
    }
    Ok(())
}
