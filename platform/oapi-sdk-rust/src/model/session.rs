use std::fmt;

use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

/// Local session established after a successful login callback.
///
/// Token material (`id_token`, `access_token`, `refresh_token`) is never printed
/// by the `Debug` implementation.
#[derive(Clone, Serialize, Deserialize, PartialEq)]
pub struct Session {
    pub session_id: String,
    pub subject: String,
    pub sid: Option<String>,
    pub id_token: String,
    pub access_token: String,
    pub refresh_token: Option<String>,
    pub claims: Map<String, Value>,
    pub created_at: u64,
    pub last_accessed_at: u64,
    pub expires_at: u64,
}

impl fmt::Debug for Session {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("Session")
            .field("session_id", &self.session_id)
            .field("subject", &self.subject)
            .field("sid", &self.sid)
            .field("id_token", &"<redacted>")
            .field("access_token", &"<redacted>")
            .field(
                "refresh_token",
                &self.refresh_token.as_ref().map(|_| "<redacted>"),
            )
            .field("claims", &self.claims)
            .field("created_at", &self.created_at)
            .field("last_accessed_at", &self.last_accessed_at)
            .field("expires_at", &self.expires_at)
            .finish()
    }
}

/// Pending login state saved between `start_login` and `handle_callback`.
#[derive(Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct PendingLogin {
    pub state: String,
    pub nonce: String,
    pub code_verifier: String,
    pub redirect_after: String,
    pub created_at: u64,
    /// SAML AuthnRequest ID (empty for non-SAML protocols).
    #[serde(default, skip_serializing_if = "String::is_empty")]
    pub request_id: String,
    /// SHA-256 hex hash of the browser-bound login state cookie value.
    #[serde(default, skip_serializing_if = "String::is_empty")]
    pub state_cookie_hash: String,
}

impl PendingLogin {
    /// Hash of the browser state cookie this pending login is bound to.
    /// Pending logins created by `start_login` always store the hash explicitly;
    /// manually seeded records fall back to the hash of their state value.
    pub(crate) fn expected_state_cookie_hash(&self) -> String {
        if self.state_cookie_hash.is_empty() {
            crate::crypto::sha256_hex(&self.state)
        } else {
            self.state_cookie_hash.clone()
        }
    }
}

impl fmt::Debug for PendingLogin {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("PendingLogin")
            .field("state", &self.state)
            .field("nonce", &self.nonce)
            .field("code_verifier", &"<redacted>")
            .field("redirect_after", &self.redirect_after)
            .field("created_at", &self.created_at)
            .field("request_id", &self.request_id)
            .field("state_cookie_hash", &"<redacted>")
            .finish()
    }
}

/// Result of `start_login`.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct LoginStart {
    pub url: String,
    pub state: String,
}

/// Result of `handle_callback`.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct CallbackResult {
    pub session: Session,
    pub redirect_after: String,
}

/// How an HTTP request authenticated.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AuthVia {
    Session,
    Bearer,
}

/// Authenticated principal resolved from a session cookie or a bearer token.
#[derive(Debug, Clone, PartialEq)]
pub struct AuthResult {
    pub subject: String,
    pub sid: Option<String>,
    pub session_id: Option<String>,
    pub claims: Map<String, Value>,
    pub session: Option<Session>,
    pub via: AuthVia,
}

impl AuthResult {
    pub fn from_session(session: Session) -> Self {
        let subject = session.subject.clone();
        let sid = session.sid.clone();
        let session_id = Some(session.session_id.clone());
        let claims = session.claims.clone();
        Self {
            subject,
            sid,
            session_id,
            claims,
            session: Some(session),
            via: AuthVia::Session,
        }
    }

    pub fn from_bearer_claims(claims: Map<String, Value>) -> Self {
        let subject = claim_subject(&claims);
        let sid = claims
            .get("sid")
            .and_then(Value::as_str)
            .filter(|sid| !sid.is_empty())
            .map(str::to_string);
        Self {
            subject,
            sid,
            session_id: None,
            claims,
            session: None,
            via: AuthVia::Bearer,
        }
    }
}

fn claim_subject(claims: &Map<String, Value>) -> String {
    for key in ["sub", "subject", "clientId"] {
        if let Some(subject) = claims.get(key).and_then(Value::as_str) {
            if !subject.is_empty() {
                return subject.to_string();
            }
        }
    }
    String::new()
}

/// Subjects a logout token `sub` may match for this session: the session subject
/// plus identity aliases from the protocol claims (`sub`, `userId`, `username`).
pub(crate) fn subject_aliases(session: &Session) -> Vec<String> {
    let mut keys = Vec::new();
    if !session.subject.is_empty() {
        keys.push(session.subject.clone());
    }
    for name in ["sub", "userId", "username"] {
        if let Some(value) = session.claims.get(name).and_then(Value::as_str) {
            let value = value.trim();
            if !value.is_empty() && !keys.iter().any(|existing| existing == value) {
                keys.push(value.to_string());
            }
        }
    }
    keys
}
