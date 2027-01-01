use std::collections::HashMap;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use serde_json::{Map, Value};

use crate::auth::BrainIDAuth;
use crate::crypto::constant_time_equals;
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart, PendingLogin};
use crate::protocol::{self, ProtocolKind};

/// Build a pending login record bound to the browser state cookie whose value is `state`.
pub(crate) fn new_pending_login(
    state: String,
    nonce: String,
    code_verifier: String,
    redirect_after: String,
    created_at: u64,
    request_id: String,
) -> PendingLogin {
    let state_cookie_hash = crate::crypto::sha256_hex(&state);
    PendingLogin {
        state,
        nonce,
        code_verifier,
        redirect_after,
        created_at,
        request_id,
        state_cookie_hash,
    }
}

/// SHA-256 hex hash of a login state cookie value.
pub(crate) fn pending_cookie_hash(cookie_value: Option<&str>) -> Option<String> {
    let value = cookie_value.map(str::trim).filter(|value| !value.is_empty())?;
    Some(crate::crypto::sha256_hex(value))
}

/// Require the browser to present the state cookie the pending login was bound to.
pub(crate) fn verify_pending_state_cookie(
    pending: &PendingLogin,
    cookie_value: Option<&str>,
) -> Result<(), BrainIDError> {
    let Some(actual_hash) = pending_cookie_hash(cookie_value) else {
        return Err(BrainIDError::InvalidRequest(
            "missing login state cookie".to_string(),
        ));
    };
    let expected_hash = pending.expected_state_cookie_hash();
    if !constant_time_equals(actual_hash.as_bytes(), expected_hash.as_bytes()) {
        return Err(BrainIDError::InvalidRequest(
            "login state cookie mismatch".to_string(),
        ));
    }
    Ok(())
}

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
    ///
    /// The browser-bound login state cookie is required to match the pending login
    /// (see [`BrainIDAuth::handle_callback_with_state`]).
    pub async fn handle_callback(
        &self,
        params: &HashMap<String, String>,
    ) -> Result<CallbackResult, BrainIDError> {
        self.handle_callback_with_state(params, None).await
    }

    /// Handle a login callback using the configured protocol and the raw value of the
    /// browser-bound login state cookie (`login_state_cookie_name`).
    pub async fn handle_callback_with_state(
        &self,
        params: &HashMap<String, String>,
        login_state_cookie: Option<&str>,
    ) -> Result<CallbackResult, BrainIDError> {
        match self.config.protocol_kind() {
            ProtocolKind::Oidc => {
                protocol::oidc::handle_callback(self, params, login_state_cookie).await
            }
            ProtocolKind::Saml => {
                protocol::saml::handle_callback(self, params, login_state_cookie).await
            }
            ProtocolKind::Cas => {
                protocol::cas::handle_callback(self, params, login_state_cookie).await
            }
            ProtocolKind::Jwt => {
                protocol::jwt::handle_callback(self, params, login_state_cookie).await
            }
            ProtocolKind::Form => {
                protocol::form::handle_callback(self, params, login_state_cookie).await
            }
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
