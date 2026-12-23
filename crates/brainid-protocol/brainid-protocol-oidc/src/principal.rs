use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};

use crate::error::OidcError;

pub const FACTOR_PASSWORD_AUTHORITY: &str = "FACTOR_PASSWORD";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserPrincipal {
    pub id: String,
    pub username: String,
    pub email: Option<String>,
    pub email_verified: Option<bool>,
    pub phone: Option<String>,
    pub phone_verified: Option<bool>,
    pub nick_name: Option<String>,
    pub avatar: Option<String>,
    pub update_time: Option<DateTime<Utc>>,
    pub user_type: Option<String>,
}

impl UserPrincipal {
    pub fn new(id: impl Into<String>, username: impl Into<String>) -> Self {
        Self {
            id: id.into(),
            username: username.into(),
            ..Default::default()
        }
    }

    pub fn user_type_claim(&self) -> &str {
        self.user_type.as_deref().unwrap_or("user")
    }

    pub fn merge_from(&mut self, other: &UserPrincipal) {
        if !other.id.is_empty() {
            self.id = other.id.clone();
        }
        if !other.username.is_empty() {
            self.username = other.username.clone();
        }
        if other.email.is_some() {
            self.email = other.email.clone();
        }
        if other.email_verified.is_some() {
            self.email_verified = other.email_verified;
        }
        if other.phone.is_some() {
            self.phone = other.phone.clone();
        }
        if other.phone_verified.is_some() {
            self.phone_verified = other.phone_verified;
        }
        if other.nick_name.is_some() {
            self.nick_name = other.nick_name.clone();
        }
        if other.avatar.is_some() {
            self.avatar = other.avatar.clone();
        }
        if other.update_time.is_some() {
            self.update_time = other.update_time;
        }
        if other.user_type.is_some() {
            self.user_type = other.user_type.clone();
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct FactorAuthority {
    pub authority: String,
    pub issued_at: Option<DateTime<Utc>>,
}

impl FactorAuthority {
    pub fn password(issued_at: Option<DateTime<Utc>>) -> Self {
        Self {
            authority: FACTOR_PASSWORD_AUTHORITY.to_string(),
            issued_at,
        }
    }

    pub fn from_authority(authority: impl Into<String>, issued_at: Option<DateTime<Utc>>) -> Self {
        Self {
            authority: authority.into(),
            issued_at,
        }
    }

    pub fn is_factor(&self) -> bool {
        self.authority.starts_with("FACTOR_")
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthenticationDetails {
    pub remote_address: Option<String>,
    pub session_id: Option<String>,
    pub authentication_time: Option<DateTime<Utc>>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PrincipalAuthentication {
    pub principal: UserPrincipal,
    pub authorities: Vec<FactorAuthority>,
    pub details: Option<AuthenticationDetails>,
    pub authenticated: bool,
    pub provider_type: Option<String>,
    pub provider_id: Option<String>,
}

impl PrincipalAuthentication {
    pub fn authenticated(principal: UserPrincipal) -> Self {
        Self {
            principal,
            authenticated: true,
            ..Default::default()
        }
    }

    pub fn with_username(username: impl Into<String>) -> Self {
        let username = username.into();
        Self::authenticated(UserPrincipal::new(username.clone(), username))
    }

    pub fn anonymous() -> Self {
        Self {
            principal: UserPrincipal::new("", "anonymousUser"),
            authenticated: false,
            ..Default::default()
        }
    }

    pub fn with_authorities(mut self, authorities: Vec<FactorAuthority>) -> Self {
        self.authorities = authorities;
        self
    }

    pub fn with_details(mut self, details: AuthenticationDetails) -> Self {
        self.details = Some(details);
        self
    }

    pub fn with_identity_provider(
        mut self,
        provider_type: impl Into<String>,
        provider_id: impl Into<String>,
        factor_authority: impl Into<String>,
    ) -> Self {
        self.provider_type = Some(provider_type.into());
        self.provider_id = Some(provider_id.into());
        let factor_authority = factor_authority.into();
        if !self
            .authorities
            .iter()
            .any(|authority| authority.authority == factor_authority)
        {
            self.authorities
                .push(FactorAuthority::from_authority(factor_authority, None));
        }
        self
    }

    pub fn name(&self) -> &str {
        self.principal.username.as_str()
    }

    pub fn has_authentication_factor(&self) -> bool {
        self.authorities.iter().any(FactorAuthority::is_factor)
    }

    pub fn latest_factor_issued_at(&self) -> Option<DateTime<Utc>> {
        self.authorities
            .iter()
            .filter_map(|authority| authority.issued_at)
            .max()
    }

    pub fn with_password_factor(&self) -> Self {
        if !self.authenticated || self.has_authentication_factor() {
            return self.clone();
        }
        let issued_at = self
            .details
            .as_ref()
            .and_then(|details| details.authentication_time);
        let mut enriched = self.clone();
        enriched
            .authorities
            .push(FactorAuthority::password(issued_at));
        enriched
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SessionInformation {
    pub principal: String,
    pub session_id: String,
    pub last_request: DateTime<Utc>,
}

impl Default for SessionInformation {
    fn default() -> Self {
        Self {
            principal: String::new(),
            session_id: String::new(),
            last_request: Utc::now(),
        }
    }
}

impl SessionInformation {
    pub fn new(
        principal: impl Into<String>,
        session_id: impl Into<String>,
        last_request: DateTime<Utc>,
    ) -> Self {
        Self {
            principal: principal.into(),
            session_id: session_id.into(),
            last_request,
        }
    }
}

pub trait SessionRegistry: Send + Sync {
    fn get_all_sessions(
        &self,
        principal: &str,
        include_expired: bool,
    ) -> Result<Vec<SessionInformation>, OidcError>;
}

pub fn latest_session(sessions: Vec<SessionInformation>) -> Option<SessionInformation> {
    sessions
        .into_iter()
        .max_by_key(|session| session.last_request)
}

pub fn ascii_bytes(value: &str) -> Vec<u8> {
    value
        .chars()
        .map(|character| {
            if character.is_ascii() {
                character as u8
            } else {
                b'?'
            }
        })
        .collect()
}

pub fn hash_session_id(session_id: &str) -> String {
    let digest = brainid_support::crypto::sha256(&ascii_bytes(session_id));
    URL_SAFE_NO_PAD.encode(digest)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hashes_session_ids_like_the_legacy_port() {
        let digest = hash_session_id("raw-session-id");
        let expected = URL_SAFE_NO_PAD.encode(brainid_support::crypto::sha256(b"raw-session-id"));
        assert_eq!(digest, expected);
        assert!(!digest.contains('='));
        assert_eq!(digest.len(), 43);
    }

    #[test]
    fn backfills_password_factor_for_legacy_authentication() {
        let authentication_time = DateTime::parse_from_rfc3339("2026-01-01T08:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let authentication =
            PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
                .with_details(AuthenticationDetails {
                    authentication_time: Some(authentication_time),
                    ..Default::default()
                });
        let enriched = authentication.with_password_factor();
        assert_eq!(enriched.authorities.len(), 1);
        assert_eq!(enriched.authorities[0].authority, FACTOR_PASSWORD_AUTHORITY);
        assert_eq!(enriched.authorities[0].issued_at, Some(authentication_time));
        assert_eq!(authentication.with_password_factor().authorities.len(), 1);
        let with_factor = enriched.with_password_factor();
        assert_eq!(with_factor.authorities.len(), 1);
    }

    #[test]
    fn picks_the_most_recent_session() {
        let base = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let sessions = vec![
            SessionInformation::new("alice", "old", base),
            SessionInformation::new("alice", "new", base + chrono::Duration::seconds(10)),
        ];
        assert_eq!(latest_session(sessions).unwrap().session_id, "new");
        assert!(latest_session(Vec::new()).is_none());
    }

    #[test]
    fn computes_latest_factor_authentication_time() {
        let base = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let later = base + chrono::Duration::seconds(60);
        let authentication =
            PrincipalAuthentication::with_username("alice").with_authorities(vec![
                FactorAuthority::password(Some(base)),
                FactorAuthority::from_authority("FACTOR_FEISHU_OAUTH", Some(later)),
            ]);
        assert_eq!(authentication.latest_factor_issued_at(), Some(later));
        assert_eq!(
            authentication
                .with_identity_provider("feishu_oauth", "feishu", "FACTOR_FEISHU_OAUTH")
                .authorities
                .len(),
            2
        );
    }
}
