use std::collections::{BTreeMap, BTreeSet};

use chrono::{DateTime, Duration, Utc};
use serde_json::Value;

use crate::authorization::OAuth2Authorization;
use crate::client::RegisteredClient;
use crate::error::OidcError;
use crate::principal::{PrincipalAuthentication, SessionInformation};
use crate::request::ImplicitRequestToken;

pub struct TokenGenerationContext<'a> {
    pub token_type: &'a str,
    pub registered_client: &'a RegisteredClient,
    pub authorization: Option<&'a OAuth2Authorization>,
    pub principal: Option<&'a PrincipalAuthentication>,
    pub authorized_scopes: &'a BTreeSet<String>,
    pub authorization_grant_type: &'a str,
    pub session_information: Option<&'a SessionInformation>,
    pub implicit_request: Option<&'a ImplicitRequestToken>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum GeneratedToken {
    Access {
        token_value: String,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
        claims: Option<BTreeMap<String, Value>>,
    },
    Refresh {
        token_value: String,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
    },
    IdToken {
        token_value: String,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
        claims: BTreeMap<String, Value>,
    },
}

impl GeneratedToken {
    pub fn token_value(&self) -> &str {
        match self {
            Self::Access { token_value, .. }
            | Self::Refresh { token_value, .. }
            | Self::IdToken { token_value, .. } => token_value,
        }
    }

    pub fn issued_at(&self) -> Option<DateTime<Utc>> {
        match self {
            Self::Access { issued_at, .. }
            | Self::Refresh { issued_at, .. }
            | Self::IdToken { issued_at, .. } => *issued_at,
        }
    }

    pub fn expires_at(&self) -> Option<DateTime<Utc>> {
        match self {
            Self::Access { expires_at, .. }
            | Self::Refresh { expires_at, .. }
            | Self::IdToken { expires_at, .. } => *expires_at,
        }
    }

    pub fn claims(&self) -> Option<&BTreeMap<String, Value>> {
        match self {
            Self::Access { claims, .. } => claims.as_ref(),
            Self::IdToken { claims, .. } => Some(claims),
            Self::Refresh { .. } => None,
        }
    }
}

pub trait TokenGenerator: Send + Sync {
    fn generate(
        &self,
        context: &TokenGenerationContext<'_>,
    ) -> Result<Option<GeneratedToken>, OidcError>;
}

pub trait ExchangeLock: Send + Sync {
    fn try_lock(&self, key: &str, ttl: Duration) -> Result<Option<String>, OidcError>;

    fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError>;
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum PasswordAuthenticationError {
    AccountStatus { description: String },
    BadCredentials { description: String },
    UsernameNotFound,
}

pub trait PasswordAuthenticator: Send + Sync {
    fn authenticate(
        &self,
        username: &str,
        password: &str,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError>;
}

pub fn constant_time_token_equals(presented: &str, stored: &str) -> bool {
    brainid_support::crypto::constant_time_equals(presented.as_bytes(), stored.as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generated_tokens_expose_values_and_claims() {
        let claims = BTreeMap::from([("sub".to_string(), Value::String("alice".into()))]);
        let token = GeneratedToken::IdToken {
            token_value: "id-token".into(),
            issued_at: None,
            expires_at: None,
            claims: claims.clone(),
        };
        assert_eq!(token.token_value(), "id-token");
        assert_eq!(token.claims(), Some(&claims));
        assert!(constant_time_token_equals("a", "a"));
        assert!(!constant_time_token_equals("a", "b"));
    }
}
