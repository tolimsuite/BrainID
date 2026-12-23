use std::fmt;
use std::time::Duration as StdDuration;

use chrono::{DateTime, Utc};
use serde::ser::SerializeMap;
use serde::{Deserialize, Deserializer, Serialize, Serializer};
use serde_json::Value;
use uuid::Uuid;

use brainid_support::crypto::sha256_hex;

use crate::client::JwtRegisteredClient;
use crate::constant::JWT_PROTOCOL_CACHE_PREFIX;
use crate::principal::JwtPrincipal;

const CID_TO_AUTHORIZATIONS: &str = "cid_to_authorizations:";
const UID_TO_AUTHORIZATIONS: &str = "uid_to_authorizations:";
const ID_TO_AUTHORIZATION: &str = "id_to_authorization:";
const ID_TO_CORRELATIONS: &str = "id_to_correlations:";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtStoreError {
    message: String,
}

impl JwtStoreError {
    pub fn new(message: impl Into<String>) -> Self {
        Self {
            message: message.into(),
        }
    }

    pub fn message(&self) -> &str {
        &self.message
    }
}

impl fmt::Display for JwtStoreError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.message)
    }
}

impl std::error::Error for JwtStoreError {}

pub const JWT_AUTHENTICATION_CLASS: &str = "cn.tolim.brainid.protocol.jwt.JwtAuthentication";
pub const AUTHENTICATION_TOKEN_CLASS: &str =
    "org.springframework.security.authentication.UsernamePasswordAuthenticationToken";
pub const USER_DETAILS_CLASS: &str = "cn.tolim.brainid.support.security.userdetails.UserDetails";

#[derive(Debug, Clone)]
pub struct JwtAuthentication {
    pub id: String,
    pub token: String,
    pub issuer: String,
    pub subject: String,
    pub audience: String,
    pub client_id: String,
    pub principal: JwtPrincipal,
    pub issued_at: DateTime<Utc>,
    pub expires_at: DateTime<Utc>,
    java_principal: Option<Value>,
}

impl PartialEq for JwtAuthentication {
    fn eq(&self, other: &Self) -> bool {
        self.id == other.id
            && self.token == other.token
            && self.issuer == other.issuer
            && self.subject == other.subject
            && self.audience == other.audience
            && self.client_id == other.client_id
            && self.principal == other.principal
            && self.issued_at == other.issued_at
            && self.expires_at == other.expires_at
    }
}

impl JwtAuthentication {
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        token: impl Into<String>,
        issuer: impl Into<String>,
        subject: impl Into<String>,
        audience: impl Into<String>,
        client_id: impl Into<String>,
        principal: JwtPrincipal,
        issued_at: DateTime<Utc>,
        expires_at: DateTime<Utc>,
    ) -> Self {
        Self::with_id(
            String::new(),
            token,
            issuer,
            subject,
            audience,
            client_id,
            principal,
            issued_at,
            expires_at,
        )
    }

    #[allow(clippy::too_many_arguments)]
    pub fn with_id(
        id: impl Into<String>,
        token: impl Into<String>,
        issuer: impl Into<String>,
        subject: impl Into<String>,
        audience: impl Into<String>,
        client_id: impl Into<String>,
        principal: JwtPrincipal,
        issued_at: DateTime<Utc>,
        expires_at: DateTime<Utc>,
    ) -> Self {
        let id = id.into();
        let id = if id.trim().is_empty() {
            Uuid::new_v4().to_string()
        } else {
            id
        };
        Self {
            id,
            token: token.into(),
            issuer: issuer.into(),
            subject: subject.into(),
            audience: audience.into(),
            client_id: client_id.into(),
            principal,
            issued_at: truncate_to_microseconds(issued_at),
            expires_at: truncate_to_microseconds(expires_at),
            java_principal: None,
        }
    }

    pub fn with_java_principal(mut self, principal: Value) -> Self {
        self.java_principal = Some(principal);
        self
    }

    pub fn java_principal(&self) -> Value {
        self.java_principal
            .clone()
            .unwrap_or_else(|| default_java_principal(&self.principal))
    }
}

impl Serialize for JwtAuthentication {
    fn serialize<S>(&self, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        let mut map = serializer.serialize_map(Some(10))?;
        map.serialize_entry("@class", JWT_AUTHENTICATION_CLASS)?;
        map.serialize_entry("audience", &self.audience)?;
        map.serialize_entry("clientId", &self.client_id)?;
        map.serialize_entry("expiresAt", &java_instant(self.expires_at))?;
        map.serialize_entry("id", &self.id)?;
        map.serialize_entry("issuedAt", &java_instant(self.issued_at))?;
        map.serialize_entry("issuer", &self.issuer)?;
        map.serialize_entry("principal", &self.java_principal())?;
        map.serialize_entry("subject", &self.subject)?;
        map.serialize_entry("token", &self.token)?;
        map.end()
    }
}

impl<'de> Deserialize<'de> for JwtAuthentication {
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: Deserializer<'de>,
    {
        let value = Value::deserialize(deserializer)?;
        parse_jwt_authentication(value).map_err(serde::de::Error::custom)
    }
}

fn truncate_to_microseconds(value: DateTime<Utc>) -> DateTime<Utc> {
    DateTime::from_timestamp_micros(value.timestamp_micros()).unwrap_or(value)
}

fn java_instant(value: DateTime<Utc>) -> Value {
    let seconds =
        value.timestamp() as f64 + value.timestamp_subsec_nanos() as f64 / 1_000_000_000.0;
    serde_json::json!(seconds)
}

fn parse_instant(value: &Value) -> Result<DateTime<Utc>, String> {
    match value {
        Value::Number(number) => {
            if let Some(seconds) = number.as_i64() {
                return DateTime::from_timestamp(seconds, 0)
                    .ok_or_else(|| "issuedAt/expiresAt out of range".to_string());
            }
            if let Some(seconds) = number.as_u64() {
                return i64::try_from(seconds)
                    .ok()
                    .and_then(|seconds| DateTime::from_timestamp(seconds, 0))
                    .ok_or_else(|| "issuedAt/expiresAt out of range".to_string());
            }
            let seconds = number
                .as_f64()
                .ok_or_else(|| "issuedAt/expiresAt must be a number".to_string())?;
            let micros = (seconds * 1_000_000.0).round();
            if !micros.is_finite() {
                return Err("issuedAt/expiresAt must be finite".to_string());
            }
            DateTime::from_timestamp_micros(micros as i64)
                .ok_or_else(|| "issuedAt/expiresAt out of range".to_string())
        }
        Value::String(text) => DateTime::parse_from_rfc3339(text)
            .map(|parsed| parsed.with_timezone(&Utc))
            .map_err(|error| format!("invalid issuedAt/expiresAt: {error}")),
        _ => Err("issuedAt/expiresAt must be a number or timestamp string".to_string()),
    }
}

fn default_java_principal(principal: &JwtPrincipal) -> Value {
    serde_json::json!({
        "@class": AUTHENTICATION_TOKEN_CLASS,
        "authenticated": principal.authenticated,
        "authorities": ["java.util.Collections$UnmodifiableRandomAccessList", []],
        "credentials": null,
        "details": null,
        "principal": {
            "@class": USER_DETAILS_CLASS,
            "id": principal.id,
            "username": principal.username,
            "authorities": ["java.util.Collections$UnmodifiableSet", []],
        },
    })
}

fn java_authentication_principal(principal: &Value) -> Result<JwtPrincipal, String> {
    let object = principal
        .as_object()
        .ok_or_else(|| "principal must be a JSON object".to_string())?;
    let authenticated = object
        .get("authenticated")
        .and_then(Value::as_bool)
        .unwrap_or(true);
    match object.get("principal") {
        Some(Value::String(username)) => Ok(JwtPrincipal {
            id: String::new(),
            username: username.clone(),
            authenticated,
        }),
        Some(Value::Object(details)) => Ok(JwtPrincipal {
            id: details
                .get("id")
                .and_then(Value::as_str)
                .unwrap_or_default()
                .to_string(),
            username: details
                .get("username")
                .and_then(Value::as_str)
                .unwrap_or_default()
                .to_string(),
            authenticated,
        }),
        _ => Err("principal.principal must be a string or object".to_string()),
    }
}

fn parse_jwt_authentication(value: Value) -> Result<JwtAuthentication, String> {
    let object = value
        .as_object()
        .ok_or_else(|| "JwtAuthentication must be a JSON object".to_string())?;
    let required_text = |name: &str| -> Result<String, String> {
        object
            .get(name)
            .and_then(Value::as_str)
            .map(str::to_string)
            .ok_or_else(|| format!("missing string field {name}"))
    };
    let issued_at = parse_instant(
        object
            .get("issuedAt")
            .ok_or_else(|| "missing field issuedAt".to_string())?,
    )?;
    let expires_at = parse_instant(
        object
            .get("expiresAt")
            .ok_or_else(|| "missing field expiresAt".to_string())?,
    )?;
    let principal_value = object
        .get("principal")
        .ok_or_else(|| "missing field principal".to_string())?;
    let (principal, java_principal) = if object.contains_key("@class") {
        (
            java_authentication_principal(principal_value)?,
            Some(principal_value.clone()),
        )
    } else {
        (
            serde_json::from_value::<JwtPrincipal>(principal_value.clone())
                .map_err(|error| format!("invalid principal: {error}"))?,
            None,
        )
    };
    Ok(JwtAuthentication {
        id: required_text("id")?,
        token: required_text("token")?,
        issuer: required_text("issuer")?,
        subject: required_text("subject")?,
        audience: required_text("audience")?,
        client_id: required_text("clientId")?,
        principal,
        issued_at,
        expires_at,
        java_principal,
    })
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtLoginAccount {
    pub app_id: String,
    pub user_id: String,
    pub username: String,
    pub password: String,
    pub is_default: bool,
}

pub trait JwtAuthorizationService: Send + Sync {
    fn save(&self, token: &JwtAuthentication) -> Result<(), JwtStoreError>;

    fn remove(&self, authorization: &JwtAuthentication) -> Result<(), JwtStoreError>;

    fn find_by_id(&self, id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError>;

    fn find_by_token(&self, token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError>;

    fn has_login_permission(
        &self,
        _client: &JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<bool> {
        None
    }

    fn get_default_login_account(
        &self,
        _client: &JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<JwtLoginAccount> {
        None
    }
}

#[derive(Debug, Default, Clone, Copy)]
pub struct InMemoryJwtAuthorizationService;

impl JwtAuthorizationService for InMemoryJwtAuthorizationService {
    fn save(&self, _token: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn remove(&self, _authorization: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn find_by_id(&self, _id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }

    fn find_by_token(&self, _token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }
}

pub trait JwtRedisStore: Send + Sync {
    fn set(&self, key: &str, value: &str, ttl: StdDuration) -> Result<(), String>;
    fn get(&self, key: &str) -> Result<Option<String>, String>;
    fn delete(&self, key: &str) -> Result<(), String>;
    fn set_add(&self, key: &str, member: &str, ttl: StdDuration) -> Result<(), String>;
    fn set_remove(&self, key: &str, member: &str) -> Result<(), String>;
}

pub struct RedisJwtAuthorizationService<S> {
    store: S,
    prefix: String,
}

impl<S: JwtRedisStore> RedisJwtAuthorizationService<S> {
    pub fn new(store: S) -> Self {
        Self {
            store,
            prefix: JWT_PROTOCOL_CACHE_PREFIX.to_string(),
        }
    }

    pub fn with_prefix(store: S, prefix: impl Into<String>) -> Self {
        Self {
            store,
            prefix: prefix.into(),
        }
    }

    pub fn cid_to_authorizations(&self, client_id: &str) -> String {
        format!("{}{CID_TO_AUTHORIZATIONS}{client_id}", self.prefix)
    }

    fn id_to_authorization(&self, authorization_id: &str) -> String {
        format!("{}{ID_TO_AUTHORIZATION}{authorization_id}", self.prefix)
    }

    fn id_to_correlations(&self, authorization_id: &str) -> String {
        format!("{}{ID_TO_CORRELATIONS}{authorization_id}", self.prefix)
    }

    fn token_to_authorization(&self, token: &str) -> String {
        format!(
            "{}{UID_TO_AUTHORIZATIONS}{}",
            self.prefix,
            sha256_hex(token)
        )
    }

    fn parse(&self, data: &str) -> Result<JwtAuthentication, JwtStoreError> {
        serde_json::from_str(data).map_err(|error| JwtStoreError::new(error.to_string()))
    }

    fn store_error(error: String) -> JwtStoreError {
        JwtStoreError::new(error)
    }
}

impl<S: JwtRedisStore> JwtAuthorizationService for RedisJwtAuthorizationService<S> {
    fn save(&self, token: &JwtAuthentication) -> Result<(), JwtStoreError> {
        let id = &token.id;
        let cid_key = self.cid_to_authorizations(&token.client_id);
        let id_key = self.id_to_authorization(id);
        let token_key = self.token_to_authorization(&token.token);
        let correlations_key = self.id_to_correlations(id);
        let ttl = token
            .expires_at
            .signed_duration_since(token.issued_at)
            .to_std()
            .unwrap_or(StdDuration::ZERO);
        self.store
            .set_add(&cid_key, id, ttl)
            .map_err(Self::store_error)?;
        let payload =
            serde_json::to_string(token).map_err(|error| JwtStoreError::new(error.to_string()))?;
        self.store
            .set(&id_key, &payload, ttl)
            .map_err(Self::store_error)?;
        self.store
            .set(&token_key, &payload, ttl)
            .map_err(Self::store_error)?;
        for correlation in [&cid_key, &id_key, &token_key, &correlations_key] {
            self.store
                .set_add(&correlations_key, correlation, ttl)
                .map_err(Self::store_error)?;
        }
        Ok(())
    }

    fn remove(&self, authorization: &JwtAuthentication) -> Result<(), JwtStoreError> {
        let id = &authorization.id;
        let id_key = self.id_to_authorization(id);
        let token_key = self.token_to_authorization(&authorization.token);
        let correlations_key = self.id_to_correlations(id);
        let cid_key = self.cid_to_authorizations(&authorization.client_id);
        self.store.delete(&id_key).map_err(Self::store_error)?;
        self.store
            .delete(&correlations_key)
            .map_err(Self::store_error)?;
        self.store.delete(&token_key).map_err(Self::store_error)?;
        self.store
            .set_remove(&cid_key, id)
            .map_err(Self::store_error)?;
        Ok(())
    }

    fn find_by_id(&self, id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        let data = self
            .store
            .get(&self.id_to_authorization(id))
            .map_err(Self::store_error)?;
        data.as_deref().map(|value| self.parse(value)).transpose()
    }

    fn find_by_token(&self, token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        let data = self
            .store
            .get(&self.token_to_authorization(token))
            .map_err(Self::store_error)?;
        data.as_deref().map(|value| self.parse(value)).transpose()
    }
}
