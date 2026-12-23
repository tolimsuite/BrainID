use std::collections::{BTreeMap, BTreeSet};

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::constants::TOKEN_TYPE_BEARER;

pub trait OAuth2Token {
    fn token_value(&self) -> &str;
    fn issued_at(&self) -> Option<DateTime<Utc>>;
    fn expires_at(&self) -> Option<DateTime<Utc>>;
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OAuth2AuthorizationCode {
    pub token_value: String,
    pub issued_at: Option<DateTime<Utc>>,
    pub expires_at: Option<DateTime<Utc>>,
}

impl OAuth2AuthorizationCode {
    pub fn new(
        token_value: impl Into<String>,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
    ) -> Self {
        Self {
            token_value: token_value.into(),
            issued_at,
            expires_at,
        }
    }
}

impl OAuth2Token for OAuth2AuthorizationCode {
    fn token_value(&self) -> &str {
        &self.token_value
    }

    fn issued_at(&self) -> Option<DateTime<Utc>> {
        self.issued_at
    }

    fn expires_at(&self) -> Option<DateTime<Utc>> {
        self.expires_at
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OAuth2AccessToken {
    pub token_type: String,
    pub token_value: String,
    pub issued_at: Option<DateTime<Utc>>,
    pub expires_at: Option<DateTime<Utc>>,
    pub scopes: BTreeSet<String>,
}

impl Default for OAuth2AccessToken {
    fn default() -> Self {
        Self {
            token_type: TOKEN_TYPE_BEARER.to_string(),
            token_value: String::new(),
            issued_at: None,
            expires_at: None,
            scopes: BTreeSet::new(),
        }
    }
}

impl OAuth2AccessToken {
    pub fn bearer(
        token_value: impl Into<String>,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
        scopes: BTreeSet<String>,
    ) -> Self {
        Self {
            token_type: TOKEN_TYPE_BEARER.to_string(),
            token_value: token_value.into(),
            issued_at,
            expires_at,
            scopes,
        }
    }

    pub fn expires_in_seconds(&self) -> Option<i64> {
        match (self.issued_at, self.expires_at) {
            (Some(issued_at), Some(expires_at)) => Some((expires_at - issued_at).num_seconds()),
            _ => None,
        }
    }
}

impl OAuth2Token for OAuth2AccessToken {
    fn token_value(&self) -> &str {
        &self.token_value
    }

    fn issued_at(&self) -> Option<DateTime<Utc>> {
        self.issued_at
    }

    fn expires_at(&self) -> Option<DateTime<Utc>> {
        self.expires_at
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OAuth2RefreshToken {
    pub token_value: String,
    pub issued_at: Option<DateTime<Utc>>,
    pub expires_at: Option<DateTime<Utc>>,
}

impl OAuth2RefreshToken {
    pub fn new(
        token_value: impl Into<String>,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
    ) -> Self {
        Self {
            token_value: token_value.into(),
            issued_at,
            expires_at,
        }
    }
}

impl OAuth2Token for OAuth2RefreshToken {
    fn token_value(&self) -> &str {
        &self.token_value
    }

    fn issued_at(&self) -> Option<DateTime<Utc>> {
        self.issued_at
    }

    fn expires_at(&self) -> Option<DateTime<Utc>> {
        self.expires_at
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OidcIdToken {
    pub token_value: String,
    pub issued_at: Option<DateTime<Utc>>,
    pub expires_at: Option<DateTime<Utc>>,
    pub claims: BTreeMap<String, Value>,
}

impl OidcIdToken {
    pub fn new(
        token_value: impl Into<String>,
        issued_at: Option<DateTime<Utc>>,
        expires_at: Option<DateTime<Utc>>,
        claims: BTreeMap<String, Value>,
    ) -> Self {
        Self {
            token_value: token_value.into(),
            issued_at,
            expires_at,
            claims,
        }
    }

    pub fn claim(&self, name: &str) -> Option<&Value> {
        self.claims.get(name)
    }

    pub fn claim_str(&self, name: &str) -> Option<&str> {
        self.claims.get(name).and_then(Value::as_str)
    }

    pub fn audience(&self) -> Vec<String> {
        match self.claims.get("aud") {
            Some(Value::String(value)) => vec![value.clone()],
            Some(Value::Array(values)) => values
                .iter()
                .filter_map(Value::as_str)
                .map(str::to_string)
                .collect(),
            _ => Vec::new(),
        }
    }
}

impl OAuth2Token for OidcIdToken {
    fn token_value(&self) -> &str {
        &self.token_value
    }

    fn issued_at(&self) -> Option<DateTime<Utc>> {
        self.issued_at
    }

    fn expires_at(&self) -> Option<DateTime<Utc>> {
        self.expires_at
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum TokenKind {
    AuthorizationCode,
    AccessToken,
    RefreshToken,
    IdToken,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum TokenType {
    State,
    Code,
    AccessToken,
    RefreshToken,
    IdToken,
}

impl TokenType {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::State => crate::constants::token_types::STATE,
            Self::Code => crate::constants::token_types::CODE,
            Self::AccessToken => crate::constants::token_types::ACCESS_TOKEN,
            Self::RefreshToken => crate::constants::token_types::REFRESH_TOKEN,
            Self::IdToken => crate::constants::token_types::ID_TOKEN,
        }
    }

    pub fn from_value(value: &str) -> Option<Self> {
        match value {
            crate::constants::token_types::STATE => Some(Self::State),
            crate::constants::token_types::CODE => Some(Self::Code),
            crate::constants::token_types::ACCESS_TOKEN => Some(Self::AccessToken),
            crate::constants::token_types::REFRESH_TOKEN => Some(Self::RefreshToken),
            crate::constants::token_types::ID_TOKEN => Some(Self::IdToken),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthorizationToken<T> {
    pub token: T,
    #[serde(default)]
    pub invalidated: bool,
    #[serde(default)]
    pub claims: Option<BTreeMap<String, Value>>,
}

impl<T> Default for AuthorizationToken<T>
where
    T: Default,
{
    fn default() -> Self {
        Self {
            token: T::default(),
            invalidated: false,
            claims: None,
        }
    }
}

impl<T> AuthorizationToken<T> {
    pub fn new(token: T) -> Self {
        Self {
            token,
            invalidated: false,
            claims: None,
        }
    }

    pub fn with_claims(token: T, claims: BTreeMap<String, Value>) -> Self {
        Self {
            token,
            invalidated: false,
            claims: Some(claims),
        }
    }

    pub fn invalidate(&mut self) {
        self.invalidated = true;
    }

    pub fn is_invalidated(&self) -> bool {
        self.invalidated
    }

    pub fn claims(&self) -> Option<&BTreeMap<String, Value>> {
        self.claims.as_ref()
    }
}

impl<T: OAuth2Token> AuthorizationToken<T> {
    pub fn is_expired(&self, now: DateTime<Utc>) -> bool {
        self.token
            .expires_at()
            .is_some_and(|expires_at| now > expires_at)
    }

    pub fn is_before_use(&self, now: DateTime<Utc>) -> bool {
        self.claims
            .as_ref()
            .and_then(|claims| claims.get("nbf"))
            .and_then(claim_instant)
            .is_some_and(|not_before| now < not_before)
    }

    pub fn is_active(&self, now: DateTime<Utc>) -> bool {
        !self.invalidated && !self.is_expired(now) && !self.is_before_use(now)
    }
}

pub fn claim_instant(value: &Value) -> Option<DateTime<Utc>> {
    match value {
        Value::Number(number) => number
            .as_i64()
            .and_then(|seconds| DateTime::from_timestamp(seconds, 0)),
        Value::String(text) => DateTime::parse_from_rfc3339(text)
            .ok()
            .map(|parsed| parsed.with_timezone(&Utc)),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn tokens_round_trip_through_json() {
        let issued_at = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let token = AuthorizationToken::with_claims(
            OAuth2AccessToken::bearer(
                "access-token",
                Some(issued_at),
                Some(issued_at + chrono::Duration::seconds(300)),
                BTreeSet::from(["openid".to_string()]),
            ),
            BTreeMap::from([("scope".to_string(), Value::String("openid".to_string()))]),
        );
        let json = serde_json::to_string(&token).unwrap();
        let restored: AuthorizationToken<OAuth2AccessToken> = serde_json::from_str(&json).unwrap();
        assert_eq!(restored, token);
        assert_eq!(restored.token.token_type, "Bearer");
        assert_eq!(restored.claims().unwrap()["scope"], "openid");
    }

    #[test]
    fn token_activity_checks_invalidation_expiry_and_not_before() {
        let now = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let active = AuthorizationToken::new(OAuth2AccessToken::bearer(
            "token",
            Some(now),
            Some(now + chrono::Duration::seconds(30)),
            BTreeSet::new(),
        ));
        assert!(active.is_active(now));
        assert!(!active.is_active(now + chrono::Duration::seconds(31)));
        let mut invalidated = active.clone();
        invalidated.invalidate();
        assert!(!invalidated.is_active(now));
        let claims = BTreeMap::from([(
            "nbf".to_string(),
            Value::Number((now + chrono::Duration::seconds(10)).timestamp().into()),
        )]);
        let before_use = AuthorizationToken::with_claims(active.token.clone(), claims);
        assert!(before_use.is_before_use(now));
        assert!(!before_use.is_active(now));
        assert!(before_use.is_active(now + chrono::Duration::seconds(10)));
    }

    #[test]
    fn id_token_reads_string_and_array_audiences() {
        let token = OidcIdToken::new(
            "id-token",
            None,
            None,
            BTreeMap::from([("aud".to_string(), Value::String("client".to_string()))]),
        );
        assert_eq!(token.audience(), vec!["client".to_string()]);
        assert_eq!(token.claim_str("aud"), Some("client"));
        let array = OidcIdToken::new(
            "id-token",
            None,
            None,
            BTreeMap::from([(
                "aud".to_string(),
                Value::Array(vec![Value::String("a".into()), Value::String("b".into())]),
            )]),
        );
        assert_eq!(array.audience(), vec!["a".to_string(), "b".to_string()]);
    }
}
