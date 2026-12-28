use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

/// Local session established after a successful login callback.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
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

/// Pending login state saved between `start_login` and `handle_callback`.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct PendingLogin {
    pub state: String,
    pub nonce: String,
    pub code_verifier: String,
    pub redirect_after: String,
    pub created_at: u64,
    /// SAML AuthnRequest ID (empty for non-SAML protocols).
    #[serde(default, skip_serializing_if = "String::is_empty")]
    pub request_id: String,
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
