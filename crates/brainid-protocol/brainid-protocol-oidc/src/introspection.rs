use std::collections::BTreeMap;

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::client::RegisteredClientRepository;
use crate::error::{OAuth2Error, OidcError, error_codes};
use crate::services::AuthorizationService;
use crate::token::{TokenKind, TokenType};

const AUTHORITY_PREFIX: &str = "SCOPE_";

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct OAuth2IntrospectedPrincipal {
    pub claims: BTreeMap<String, Value>,
    pub authorities: Vec<String>,
}

pub fn introspect_opaque_token(
    authorization_service: &dyn AuthorizationService,
    token: &str,
    now: DateTime<Utc>,
) -> Result<Option<OAuth2IntrospectedPrincipal>, OidcError> {
    let authorization = authorization_service.find_by_token(token, Some(TokenType::AccessToken))?;
    let Some(authorization) = authorization else {
        return Err(token_inactive_error());
    };
    let Some(authorized_token) = authorization.access_token() else {
        return Err(token_inactive_error());
    };
    if !authorized_token.is_active(now) {
        return Err(token_inactive_error());
    }
    match authorized_token.claims() {
        Some(claims) if !claims.is_empty() => Ok(Some(convert_claims_set(claims.clone()))),
        _ => Ok(None),
    }
}

fn token_inactive_error() -> OidcError {
    OAuth2Error::described(
        error_codes::INVALID_TOKEN,
        brainid_support::i18n::Messages::get0("error.protocol.oidc.token_inactive"),
    )
    .into()
}

pub fn convert_claims_set(mut claims: BTreeMap<String, Value>) -> OAuth2IntrospectedPrincipal {
    if let Some(aud) = claims.get_mut("aud")
        && let Value::String(value) = aud
    {
        *aud = Value::Array(vec![Value::String(value.clone())]);
    }
    if let Some(client_id) = claims.get_mut("client_id") {
        *client_id = Value::String(value_to_string(client_id));
    }
    for claim in ["exp", "iat", "nbf"] {
        if let Some(value) = claims.get_mut(claim)
            && let Some(instant) = value_to_instant(value)
        {
            *value = Value::String(instant.to_rfc3339());
        }
    }
    if let Some(iss) = claims.get_mut("iss") {
        *iss = Value::String(value_to_string(iss));
    }
    let mut authorities = Vec::new();
    if let Some(scope) = claims.get_mut("scope")
        && let Value::String(value) = scope
    {
        let scopes: Vec<Value> = value
            .split(' ')
            .map(|item| Value::String(item.to_string()))
            .collect();
        for item in &scopes {
            if let Value::String(scope) = item {
                authorities.push(format!("{AUTHORITY_PREFIX}{scope}"));
            }
        }
        *scope = Value::Array(scopes);
    }
    OAuth2IntrospectedPrincipal {
        claims,
        authorities,
    }
}

fn value_to_string(value: &Value) -> String {
    match value {
        Value::String(text) => text.clone(),
        other => other.to_string(),
    }
}

fn value_to_instant(value: &Value) -> Option<DateTime<Utc>> {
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

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct TokenIntrospection {
    pub active: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub scope: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub client_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub token_type: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub exp: Option<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub iat: Option<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub nbf: Option<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub sub: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub aud: Option<Vec<String>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub iss: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub jti: Option<String>,
    #[serde(flatten)]
    pub extra: BTreeMap<String, Value>,
}

impl TokenIntrospection {
    pub fn inactive() -> Self {
        Self::default()
    }

    pub fn active() -> Self {
        Self {
            active: true,
            ..Default::default()
        }
    }
}

pub fn introspect_token(
    authorization_service: &dyn AuthorizationService,
    client_repository: &dyn RegisteredClientRepository,
    token: &str,
    now: DateTime<Utc>,
) -> Result<TokenIntrospection, OidcError> {
    let Some(authorization) = authorization_service.find_by_token(token, None)? else {
        return Ok(TokenIntrospection::inactive());
    };
    let Some(kind) = authorization.token_kind_by_value(token) else {
        return Ok(TokenIntrospection::inactive());
    };
    if kind == TokenKind::RefreshToken && authorization.matches_retired_refresh_token(token) {
        return Ok(TokenIntrospection::inactive());
    }
    let active = match kind {
        TokenKind::AuthorizationCode => authorization
            .authorization_code()
            .is_some_and(|stored| stored.is_active(now)),
        TokenKind::AccessToken => authorization
            .access_token()
            .is_some_and(|stored| stored.is_active(now)),
        TokenKind::RefreshToken => authorization
            .refresh_token()
            .is_some_and(|stored| stored.is_active(now)),
        TokenKind::IdToken => authorization
            .id_token()
            .is_some_and(|stored| stored.is_active(now)),
    };
    if !active {
        return Ok(TokenIntrospection::inactive());
    }
    let Some(client) = client_repository.find_by_id(&authorization.registered_client_id)? else {
        return Err(OidcError::internal(format!(
            "registered client not found: {}",
            authorization.registered_client_id
        )));
    };
    let claims = stored_token_claims(&authorization, kind);
    let mut introspection = TokenIntrospection::active();
    introspection.client_id = Some(client.client_id.clone());
    if let Some(claims) = claims {
        if let Some(scope) = claims.get("scope") {
            introspection.scope = Some(scope_to_string(scope));
        }
        introspection.sub = claims.get("sub").map(value_to_string);
        introspection.username = claims.get("username").map(value_to_string);
        introspection.iss = claims.get("iss").map(value_to_string);
        introspection.jti = claims.get("jti").map(value_to_string);
        introspection.aud = claims.get("aud").map(audience_to_vec);
        introspection.exp = claims.get("exp").and_then(value_to_epoch_seconds);
        introspection.iat = claims.get("iat").and_then(value_to_epoch_seconds);
        introspection.nbf = claims.get("nbf").and_then(value_to_epoch_seconds);
        for (key, value) in claims {
            if !matches!(
                key.as_str(),
                "scope" | "sub" | "username" | "iss" | "jti" | "aud" | "exp" | "iat" | "nbf"
            ) {
                introspection.extra.insert(key, value);
            }
        }
    }
    let token_times = match kind {
        TokenKind::AuthorizationCode => authorization
            .authorization_code()
            .map(|stored| (stored.token.issued_at, stored.token.expires_at)),
        TokenKind::AccessToken => authorization
            .access_token()
            .map(|stored| (stored.token.issued_at, stored.token.expires_at)),
        TokenKind::RefreshToken => authorization
            .refresh_token()
            .map(|stored| (stored.token.issued_at, stored.token.expires_at)),
        TokenKind::IdToken => authorization
            .id_token()
            .map(|stored| (stored.token.issued_at, stored.token.expires_at)),
    };
    if let Some((issued_at, expires_at)) = token_times {
        if let Some(issued_at) = issued_at {
            introspection.iat = Some(issued_at.timestamp());
        }
        if let Some(expires_at) = expires_at {
            introspection.exp = Some(expires_at.timestamp());
        }
    }
    if kind == TokenKind::AccessToken {
        introspection.token_type = authorization
            .access_token()
            .map(|stored| stored.token.token_type.clone());
        if introspection.scope.is_none() {
            let scopes = authorization
                .access_token()
                .map(|stored| {
                    stored
                        .token
                        .scopes
                        .iter()
                        .cloned()
                        .collect::<Vec<_>>()
                        .join(" ")
                })
                .unwrap_or_default();
            if !scopes.is_empty() {
                introspection.scope = Some(scopes);
            }
        }
        if introspection.token_type.is_none() {
            introspection.token_type = Some(crate::constants::TOKEN_TYPE_BEARER.to_string());
        }
    }
    Ok(introspection)
}

fn stored_token_claims(
    authorization: &crate::authorization::OAuth2Authorization,
    kind: TokenKind,
) -> Option<BTreeMap<String, Value>> {
    match kind {
        TokenKind::AuthorizationCode => authorization
            .authorization_code()
            .and_then(|stored| stored.claims().cloned()),
        TokenKind::AccessToken => authorization
            .access_token()
            .and_then(|stored| stored.claims().cloned()),
        TokenKind::RefreshToken => authorization
            .refresh_token()
            .and_then(|stored| stored.claims().cloned()),
        TokenKind::IdToken => authorization.id_token().map(|stored| {
            stored
                .claims()
                .cloned()
                .unwrap_or_else(|| stored.token.claims.clone())
        }),
    }
}

fn scope_to_string(value: &Value) -> String {
    match value {
        Value::String(text) => text.clone(),
        Value::Array(values) => values
            .iter()
            .filter_map(Value::as_str)
            .collect::<Vec<_>>()
            .join(" "),
        _ => value_to_string(value),
    }
}

fn audience_to_vec(value: &Value) -> Vec<String> {
    match value {
        Value::String(text) => vec![text.clone()],
        Value::Array(values) => values
            .iter()
            .filter_map(Value::as_str)
            .map(str::to_string)
            .collect(),
        _ => Vec::new(),
    }
}

fn value_to_epoch_seconds(value: &Value) -> Option<i64> {
    match value {
        Value::Number(number) => number.as_i64(),
        Value::String(text) => DateTime::parse_from_rfc3339(text)
            .ok()
            .map(|parsed| parsed.timestamp()),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::authorization::OAuth2Authorization;
    use crate::client::{
        InMemoryRegisteredClientRepository, OidcClientConfig, registered_client_from_config,
    };
    use crate::services::InMemoryAuthorizationService;
    use crate::token::{AuthorizationToken, OAuth2AccessToken, OAuth2RefreshToken};
    use std::collections::BTreeSet;
    use std::sync::Arc;

    fn instant(text: &str) -> DateTime<Utc> {
        DateTime::parse_from_rfc3339(text)
            .unwrap()
            .with_timezone(&Utc)
    }

    fn fixture() -> (
        Arc<InMemoryAuthorizationService>,
        Arc<InMemoryRegisteredClientRepository>,
        OAuth2Authorization,
    ) {
        let config = OidcClientConfig {
            app_id: "client-app".into(),
            app_name: "App".into(),
            client_id: "client-id".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec!["client_secret_basic".into()],
            auth_grant_types: vec!["authorization_code".into()],
            grant_scopes: vec!["openid".into()],
            ..Default::default()
        };
        let clients = Arc::new(InMemoryRegisteredClientRepository::with_clients([
            registered_client_from_config(&config),
        ]));
        let issued_at = instant("2026-01-01T00:00:00Z");
        let claims = BTreeMap::from([
            ("scope".to_string(), Value::String("openid profile".into())),
            ("client_id".to_string(), Value::String("client-id".into())),
            ("aud".to_string(), Value::String("client-id".into())),
            ("sub".to_string(), Value::String("alice".into())),
            ("jti".to_string(), Value::String("token-id".into())),
            (
                "iat".to_string(),
                Value::Number(issued_at.timestamp().into()),
            ),
            (
                "exp".to_string(),
                Value::Number(
                    (issued_at + chrono::Duration::seconds(300))
                        .timestamp()
                        .into(),
                ),
            ),
        ]);
        let authorization = OAuth2Authorization::new(
            "client-app",
            "alice",
            "authorization_code",
            BTreeSet::from(["openid".to_string()]),
        )
        .with_id("authorization-id");
        let access = AuthorizationToken::with_claims(
            OAuth2AccessToken::bearer(
                "access-token",
                Some(issued_at),
                Some(issued_at + chrono::Duration::seconds(300)),
                BTreeSet::from(["openid".to_string(), "profile".to_string()]),
            ),
            claims,
        );
        let mut authorization = authorization;
        authorization.tokens.access_token = Some(access);
        let service = Arc::new(InMemoryAuthorizationService::new());
        service.save(&authorization).unwrap();
        (service, clients, authorization)
    }

    #[test]
    fn introspecting_missing_or_invalidated_tokens_is_inactive() {
        let (service, clients, authorization) = fixture();
        let now = instant("2026-01-01T00:00:10Z");
        let missing = introspect_token(service.as_ref(), clients.as_ref(), "missing", now).unwrap();
        assert!(!missing.active);
        assert!(missing.client_id.is_none());
        let active =
            introspect_token(service.as_ref(), clients.as_ref(), "access-token", now).unwrap();
        assert!(active.active);
        assert_eq!(active.client_id.as_deref(), Some("client-id"));
        assert_eq!(active.token_type.as_deref(), Some("Bearer"));
        assert_eq!(active.scope.as_deref(), Some("openid profile"));
        assert_eq!(active.sub.as_deref(), Some("alice"));
        assert_eq!(active.aud, Some(vec!["client-id".to_string()]));
        let mut invalidated = authorization.clone();
        invalidated
            .tokens
            .access_token
            .as_mut()
            .unwrap()
            .invalidate();
        service.save(&invalidated).unwrap();
        let inactive =
            introspect_token(service.as_ref(), clients.as_ref(), "access-token", now).unwrap();
        assert!(!inactive.active);
    }

    #[test]
    fn opaque_introspection_converts_claims_and_authorities() {
        let (service, _clients, authorization) = fixture();
        let now = instant("2026-01-01T00:00:10Z");
        let principal = introspect_opaque_token(service.as_ref(), "access-token", now)
            .unwrap()
            .unwrap();
        assert_eq!(principal.claims["aud"], serde_json::json!(["client-id"]));
        assert_eq!(principal.claims["client_id"], "client-id");
        assert_eq!(
            principal.claims["scope"],
            serde_json::json!(["openid", "profile"])
        );
        assert_eq!(principal.claims["exp"], "2026-01-01T00:05:00+00:00");
        assert_eq!(
            principal.authorities,
            vec!["SCOPE_openid".to_string(), "SCOPE_profile".to_string()]
        );
        let error = introspect_opaque_token(service.as_ref(), "missing", now).unwrap_err();
        assert_eq!(error.error_code(), Some("invalid_token"));
        let mut invalidated = authorization;
        invalidated
            .tokens
            .access_token
            .as_mut()
            .unwrap()
            .invalidate();
        service.save(&invalidated).unwrap();
        assert!(introspect_opaque_token(service.as_ref(), "access-token", now).is_err());
    }

    #[test]
    fn retired_refresh_tokens_introspect_as_inactive() {
        let (service, clients, mut authorization) = fixture();
        authorization.tokens.refresh_token = Some(AuthorizationToken::new(
            OAuth2RefreshToken::new("refresh-token", None, None),
        ));
        authorization
            .tokens
            .previous_refresh_tokens
            .push(OAuth2RefreshToken::new("retired-refresh-token", None, None));
        service.save(&authorization).unwrap();
        let now = instant("2026-01-01T00:00:10Z");
        let retired = introspect_token(
            service.as_ref(),
            clients.as_ref(),
            "retired-refresh-token",
            now,
        )
        .unwrap();
        assert!(!retired.active);
        let current =
            introspect_token(service.as_ref(), clients.as_ref(), "refresh-token", now).unwrap();
        assert!(current.active);
    }
}
