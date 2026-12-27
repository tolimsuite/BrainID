use thiserror::Error;

pub type BdTokenResult<T> = Result<T, BdTokenError>;

#[derive(Debug, Error)]
pub enum BdTokenError {
    #[error("Token not found or expired")]
    TokenNotFound,

    #[error("Token is invalid: {0}")]
    InvalidToken(String),

    #[error("Token has expired")]
    TokenExpired,

    #[error("User not logged in")]
    NotLogin,

    #[error("Token is inactive")]
    TokenInactive,

    #[error("Permission denied")]
    PermissionDenied,

    #[error("Permission denied: missing permission '{0}'")]
    PermissionDeniedDetail(String),

    #[error("Role denied: missing role '{0}'")]
    RoleDenied(String),

    #[error("Account is banned until {0}")]
    AccountBanned(String),

    #[error("Account is kicked out")]
    AccountKickedOut,

    #[error("Account login has been replaced on another device")]
    AccountReplaced,

    #[error("Secondary authentication required for service '{0}'")]
    NotSafe(String),

    #[error("Account is disabled for service '{service}' at level {level}")]
    DisableService { service: String, level: i32 },

    #[error("Session not found")]
    SessionNotFound,

    #[error("Nonce has been used, possible replay attack detected")]
    NonceAlreadyUsed,

    #[error("Invalid nonce format")]
    InvalidNonceFormat,

    #[error("Nonce timestamp is invalid or expired")]
    InvalidNonceTimestamp,

    #[error("Refresh token not found or expired")]
    RefreshTokenNotFound,

    #[error("Invalid refresh token data")]
    RefreshTokenInvalidData,

    #[error("Missing login_id in refresh token")]
    RefreshTokenMissingLoginId,

    #[error("Invalid expire time format in refresh token")]
    RefreshTokenInvalidExpireTime,

    #[error("Token is empty")]
    TokenEmpty,

    #[error("Token is too short")]
    TokenTooShort,

    #[error("Login ID is not a valid number")]
    LoginIdNotNumber,

    #[error("OAuth2 client not found")]
    OAuth2ClientNotFound,

    #[error("Invalid client credentials")]
    OAuth2InvalidCredentials,

    #[error("Client ID mismatch")]
    OAuth2ClientIdMismatch,

    #[error("Redirect URI mismatch")]
    OAuth2RedirectUriMismatch,

    #[error("Authorization code not found or expired")]
    OAuth2CodeNotFound,

    #[error("Access token not found or expired")]
    OAuth2AccessTokenNotFound,

    #[error("Client token not found or expired")]
    OAuth2ClientTokenNotFound,

    #[error("Refresh token not found or expired")]
    OAuth2RefreshTokenNotFound,

    #[error("Invalid refresh token data")]
    OAuth2InvalidRefreshToken,

    #[error("Invalid scope data")]
    OAuth2InvalidScope,

    #[error("OAuth2 PKCE code_verifier required")]
    OAuth2PkceRequired,

    #[error("OAuth2 PKCE verification failed")]
    OAuth2PkceMismatch,

    #[error("OAuth2 token revoke failed: {0}")]
    OAuth2TokenRevokeFailed(String),

    #[error("OAuth2 unsupported grant type")]
    OAuth2UnsupportedGrant,

    #[error("OAuth2 public client must use PKCE S256")]
    OAuth2PkceRequiredForPublicClient,

    #[error("SSO ticket not found or invalid")]
    InvalidTicket,

    #[error("SSO ticket has expired")]
    TicketExpired,

    #[error("Service URL mismatch")]
    ServiceMismatch,

    #[error("SSO session not found")]
    SsoSessionNotFound,

    #[error("SSO request signature invalid")]
    SsoSignInvalid,

    #[error("Terminal denied: expected '{expected}', actual '{actual}'")]
    TerminalDenied { expected: String, actual: String },

    #[error("Invalid same-token")]
    SameTokenInvalid,

    #[error("HTTP Basic authentication failed")]
    BasicAuthFailed { realm: String },

    #[error("Invalid request signature")]
    SignInvalid,

    #[error("Request signature timestamp is invalid or expired")]
    SignTimestampExpired,

    #[error("Temp token not found")]
    TempTokenNotFound,

    #[error("Temp token has expired")]
    TempTokenExpired,

    #[error("Bd-Token manager is not initialized; call StpUtil::try_init_manager() first")]
    NotInitialized,

    #[error("Bd-Token manager is already initialized")]
    AlreadyInitialized,

    #[error("Storage error: {0}")]
    StorageError(String),

    #[error("Configuration error: {0}")]
    ConfigError(String),

    #[error("Serialization error: {0}")]
    SerializationError(String),

    #[error("Internal error: {0}")]
    InternalError(String),
}

impl From<serde_json::Error> for BdTokenError {
    fn from(value: serde_json::Error) -> Self {
        Self::SerializationError(value.to_string())
    }
}

impl From<bd_token_adapter::serializer::SerializerError> for BdTokenError {
    fn from(value: bd_token_adapter::serializer::SerializerError) -> Self {
        Self::SerializationError(value.to_string())
    }
}

impl BdTokenError {
    pub fn message(&self) -> String {
        self.to_string()
    }

    pub fn is_auth_error(&self) -> bool {
        matches!(
            self,
            Self::NotLogin
                | Self::TokenNotFound
                | Self::TokenExpired
                | Self::TokenInactive
                | Self::InvalidToken(_)
                | Self::AccountKickedOut
                | Self::AccountReplaced
        )
    }

    pub fn is_authz_error(&self) -> bool {
        matches!(
            self,
            Self::PermissionDenied | Self::PermissionDeniedDetail(_) | Self::RoleDenied(_)
        )
    }

    pub fn is_storage_error(&self) -> bool {
        matches!(self, Self::StorageError(_))
    }
}

pub mod messages {

    pub const INVALID_CREDENTIALS: &str = "Invalid username or password";

    pub const LOGIN_FAILED: &str = "Login failed";

    pub const AUTH_ERROR: &str = "Authentication error";

    pub const SERVICE_UNAVAILABLE: &str = "Service temporarily unavailable";

    pub const PERMISSION_REQUIRED: &str = "Permission required";

    pub const ROLE_REQUIRED: &str = "Role required";

    pub const BASIC_AUTH_FAILED: &str = "HTTP Basic authentication failed";
}
