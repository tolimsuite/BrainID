use std::collections::HashMap;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use serde_json::{Map, Value};

use crate::auth::BrainIDAuth;
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::{self, ProtocolKind};

/// Whether a redirect target is a safe same-origin relative path.
pub(crate) fn is_safe_redirect_after(candidate: &str) -> bool {
    candidate.starts_with('/')
        && !candidate.starts_with("//")
        && !candidate.contains('\\')
        && !candidate.chars().any(char::is_control)
        && url::Url::parse(candidate).is_err()
}

/// Sanitize a post-login redirect target; only same-origin relative paths are accepted.
pub fn sanitize_redirect_after(redirect_after: Option<&str>) -> String {
    match redirect_after {
        Some(candidate) if is_safe_redirect_after(candidate) => candidate.to_string(),
        _ => "/".to_string(),
    }
}

pub(crate) fn basic_auth_header(client_id: &str, client_secret: &str) -> String {
    format!(
        "Basic {}",
        STANDARD.encode(format!("{client_id}:{client_secret}"))
    )
}

impl BrainIDAuth {
    /// Start a login flow using the configured protocol.
    pub async fn start_login(
        &self,
        redirect_after: Option<&str>,
    ) -> Result<LoginStart, BrainIDError> {
        match self.config.protocol_kind() {
            ProtocolKind::Oidc => protocol::oidc::start_login(self, redirect_after).await,
            ProtocolKind::Saml => protocol::saml::start_login(self, redirect_after).await,
            ProtocolKind::Cas => protocol::cas::start_login(self, redirect_after).await,
            ProtocolKind::Jwt => protocol::jwt::start_login(self, redirect_after).await,
            ProtocolKind::Form => protocol::form::start_login(self, redirect_after).await,
        }
    }

    /// Handle a login callback using the configured protocol.
    pub async fn handle_callback(
        &self,
        params: &HashMap<String, String>,
    ) -> Result<CallbackResult, BrainIDError> {
        match self.config.protocol_kind() {
            ProtocolKind::Oidc => protocol::oidc::handle_callback(self, params).await,
            ProtocolKind::Saml => protocol::saml::handle_callback(self, params).await,
            ProtocolKind::Cas => protocol::cas::handle_callback(self, params).await,
            ProtocolKind::Jwt => protocol::jwt::handle_callback(self, params).await,
            ProtocolKind::Form => protocol::form::handle_callback(self, params).await,
        }
    }

    /// Verify and validate an OIDC ID token against the application JWKS.
    pub async fn verify_id_token(
        &self,
        token: &str,
        expected_nonce: &str,
    ) -> Result<Map<String, Value>, BrainIDError> {
        protocol::oidc::verify_id_token(self, token, expected_nonce).await
    }
}
