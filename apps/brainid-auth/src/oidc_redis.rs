use std::collections::BTreeSet;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::{RegisteredClient, RegisteredClientRepository};
use brainid_protocol_oidc::error::OidcError;
use brainid_protocol_oidc::principal::{SessionInformation, SessionRegistry};
use brainid_protocol_oidc::services::{AuthorizationService, KeyValueStore};
use brainid_protocol_oidc::token::TokenType;
use brainid_protocol_oidc::token_generation::ExchangeLock;
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Duration, Local, TimeZone, Utc};
use serde_json::Value;

use crate::oidc::{
    LogoutAuthorizationStore, SESSION_INDEX_TTL_SECONDS, SESSION_SID_KEY_PREFIX, prefixed_key,
};

fn connect(url: &str) -> Result<redis::Connection, String> {
    let client = redis::Client::open(url).map_err(|error| error.to_string())?;
    client.get_connection().map_err(|error| error.to_string())
}

#[derive(Clone)]
pub struct RedisKeyValueStore {
    url: String,
}

impl RedisKeyValueStore {
    pub fn new(url: impl Into<String>) -> Self {
        Self { url: url.into() }
    }
}

impl KeyValueStore for RedisKeyValueStore {
    fn get(&self, key: &str) -> Result<Option<String>, String> {
        let mut connection = connect(&self.url)?;
        redis::cmd("GET")
            .arg(key)
            .query(&mut connection)
            .map_err(|error| error.to_string())
    }

    fn take(&self, key: &str) -> Result<Option<String>, String> {
        let mut connection = connect(&self.url)?;
        let script = redis::Script::new(
            "local value = redis.call('GET', KEYS[1]) if value then redis.call('DEL', KEYS[1]) end return value",
        );
        script
            .key(key)
            .invoke(&mut connection)
            .map_err(|error| error.to_string())
    }

    fn set_ex(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), String> {
        let mut connection = connect(&self.url)?;
        let _: () = redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("EX")
            .arg(ttl_seconds.max(1))
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(())
    }

    fn delete(&self, keys: &[String]) -> Result<(), String> {
        if keys.is_empty() {
            return Ok(());
        }
        let mut connection = connect(&self.url)?;
        let mut command = redis::cmd("DEL");
        for key in keys {
            command.arg(key);
        }
        let _: i64 = command
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(())
    }

    fn set_members(&self, key: &str) -> Result<BTreeSet<String>, String> {
        let mut connection = connect(&self.url)?;
        let members: Vec<String> = redis::cmd("SMEMBERS")
            .arg(key)
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(members.into_iter().collect())
    }

    fn set_add(&self, key: &str, members: &[String]) -> Result<(), String> {
        if members.is_empty() {
            return Ok(());
        }
        let mut connection = connect(&self.url)?;
        let mut command = redis::cmd("SADD");
        command.arg(key);
        for member in members {
            command.arg(member);
        }
        let _: i64 = command
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(())
    }

    fn set_remove(&self, key: &str, members: &[String]) -> Result<(), String> {
        if members.is_empty() {
            return Ok(());
        }
        let mut connection = connect(&self.url)?;
        let mut command = redis::cmd("SREM");
        command.arg(key);
        for member in members {
            command.arg(member);
        }
        let _: i64 = command
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(())
    }

    fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), String> {
        let mut connection = connect(&self.url)?;
        let _: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl_seconds.max(1))
            .query(&mut connection)
            .map_err(|error| error.to_string())?;
        Ok(())
    }
}

pub struct PrefixedKeyValueStore {
    inner: Arc<dyn KeyValueStore>,
    prefix: String,
}

impl PrefixedKeyValueStore {
    pub fn new(inner: Arc<dyn KeyValueStore>, prefix: impl Into<String>) -> Self {
        Self {
            inner,
            prefix: prefix.into(),
        }
    }

    fn key(&self, key: &str) -> String {
        format!("{}{}", self.prefix, key)
    }
}

impl KeyValueStore for PrefixedKeyValueStore {
    fn get(&self, key: &str) -> Result<Option<String>, String> {
        self.inner.get(&self.key(key))
    }

    fn take(&self, key: &str) -> Result<Option<String>, String> {
        self.inner.take(&self.key(key))
    }

    fn set_ex(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), String> {
        self.inner.set_ex(&self.key(key), value, ttl_seconds)
    }

    fn delete(&self, keys: &[String]) -> Result<(), String> {
        let keys: Vec<String> = keys.iter().map(|key| self.key(key)).collect();
        self.inner.delete(&keys)
    }

    fn set_members(&self, key: &str) -> Result<BTreeSet<String>, String> {
        self.inner.set_members(&self.key(key))
    }

    fn set_add(&self, key: &str, members: &[String]) -> Result<(), String> {
        self.inner.set_add(&self.key(key), members)
    }

    fn set_remove(&self, key: &str, members: &[String]) -> Result<(), String> {
        self.inner.set_remove(&self.key(key), members)
    }

    fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), String> {
        self.inner.expire(&self.key(key), ttl_seconds)
    }
}

#[derive(Clone)]
pub struct RedisExchangeLock {
    url: String,
    prefix: String,
}

impl RedisExchangeLock {
    pub fn new(url: impl Into<String>) -> Self {
        Self {
            url: url.into(),
            prefix: String::new(),
        }
    }

    pub fn with_prefix(mut self, prefix: impl Into<String>) -> Self {
        self.prefix = prefix.into();
        self
    }
}

impl ExchangeLock for RedisExchangeLock {
    fn try_lock(&self, key: &str, ttl: Duration) -> Result<Option<String>, OidcError> {
        let mut connection = connect(&self.url).map_err(OidcError::internal)?;
        let key = format!("{}{key}", self.prefix);
        let lease_token = uuid::Uuid::new_v4().to_string();
        let acquired: Option<String> = redis::cmd("SET")
            .arg(&key)
            .arg(&lease_token)
            .arg("NX")
            .arg("EX")
            .arg(ttl.num_seconds().max(1))
            .query(&mut connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        Ok(acquired.map(|_| lease_token))
    }

    fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError> {
        let mut connection = connect(&self.url).map_err(OidcError::internal)?;
        let key = format!("{}{key}", self.prefix);
        let script = redis::Script::new(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end",
        );
        let _: i64 = script
            .key(&key)
            .arg(lease_token)
            .invoke(&mut connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        Ok(())
    }
}

#[derive(Clone)]
pub struct RedisOidcSessionRegistry {
    url: String,
    include_bd_token_sessions: bool,
}

impl RedisOidcSessionRegistry {
    pub fn new(url: impl Into<String>) -> Self {
        Self {
            url: url.into(),
            include_bd_token_sessions: false,
        }
    }

    pub fn with_bd_token_sessions(mut self) -> Self {
        self.include_bd_token_sessions = true;
        self
    }
}

fn session_last_request(authentication: &Value) -> DateTime<Utc> {
    for key in ["lastAccessTime", "authenticationTime"] {
        if let Some(value) = authentication.get(key).and_then(Value::as_str)
            && let Ok(parsed) = DateTime::parse_from_rfc3339(value)
        {
            return parsed.with_timezone(&Utc);
        }
    }
    Utc::now()
}

fn legacy_authentication_time(value: &str) -> Option<DateTime<Utc>> {
    let naive = chrono::NaiveDateTime::parse_from_str(value, "%Y-%m-%d %H:%M:%S").ok()?;
    Local
        .from_local_datetime(&naive)
        .earliest()
        .map(|time| time.with_timezone(&Utc))
}

fn bd_token_sessions_for_username(
    connection: &mut redis::Connection,
    principal: &str,
) -> Result<Vec<SessionInformation>, OidcError> {
    let index_key = format!(
        "{}{principal}",
        brainid_bd_token::session::USERNAME_SESSION_INDEX_PREFIX
    );
    let session_ids: Vec<String> = redis::cmd("SMEMBERS")
        .arg(&index_key)
        .query(connection)
        .map_err(|error| OidcError::internal(error.to_string()))?;
    let now = Utc::now();
    let mut sessions = Vec::new();
    for session_id in session_ids {
        let token_key = brainid_bd_token::session::token_info_storage_key(&session_id);
        let raw: Option<String> = redis::cmd("GET")
            .arg(&token_key)
            .query(connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        let Some(raw) = raw else {
            continue;
        };
        let Ok(value) = serde_json::from_str::<Value>(&raw) else {
            continue;
        };
        if value.get("login_type").and_then(Value::as_str) != Some("sso") {
            continue;
        }
        if value
            .get("expire_time")
            .and_then(Value::as_str)
            .and_then(|value| DateTime::parse_from_rfc3339(value).ok())
            .is_some_and(|expires| expires.with_timezone(&Utc) <= now)
        {
            continue;
        }
        let last_request = value
            .get("last_active_time")
            .and_then(Value::as_str)
            .and_then(|value| DateTime::parse_from_rfc3339(value).ok())
            .map(|parsed| parsed.with_timezone(&Utc))
            .unwrap_or(now);
        sessions.push(SessionInformation::new(principal, session_id, last_request));
    }
    Ok(sessions)
}

impl SessionRegistry for RedisOidcSessionRegistry {
    fn get_all_sessions(
        &self,
        principal: &str,
        _include_expired: bool,
    ) -> Result<Vec<SessionInformation>, OidcError> {
        let mut connection = connect(&self.url).map_err(OidcError::internal)?;
        let mut cursor = "0".to_string();
        let mut sessions = Vec::new();
        loop {
            let (next_cursor, keys): (String, Vec<String>) = redis::cmd("SCAN")
                .arg(&cursor)
                .arg("MATCH")
                .arg("brainid:auth:session:sessions:*")
                .arg("COUNT")
                .arg(200)
                .query(&mut connection)
                .map_err(|error| OidcError::internal(error.to_string()))?;
            for key in keys {
                let authentication: Option<(String, DateTime<Utc>)> = match redis::cmd("GET")
                    .arg(&key)
                    .query::<Option<String>>(&mut connection)
                {
                    Ok(Some(raw)) => {
                        serde_json::from_str::<Value>(&raw)
                            .ok()
                            .and_then(|document| {
                                let authentication = document
                                    .get("attributes")
                                    .and_then(|attributes| {
                                        attributes.get("brainid.auth.authentication")
                                    })?
                                    .clone();
                                if authentication.get("authenticated").and_then(Value::as_bool)
                                    != Some(true)
                                {
                                    return None;
                                }
                                let username = authentication
                                    .get("username")
                                    .and_then(Value::as_str)?
                                    .to_string();
                                Some((username, session_last_request(&authentication)))
                            })
                    }
                    Ok(None) => None,
                    Err(error) if error.to_string().contains("WRONGTYPE") => {
                        let context: Option<String> = redis::cmd("HGET")
                            .arg(&key)
                            .arg("sessionAttr:BRAINID_SECURITY_CONTEXT")
                            .query(&mut connection)
                            .map_err(|error| OidcError::internal(error.to_string()))?;
                        context.and_then(|raw| {
                            let context = serde_json::from_str::<Value>(&raw).ok()?;
                            let authentication = context.get("authentication")?;
                            if authentication.get("authenticated").and_then(Value::as_bool)
                                != Some(true)
                            {
                                return None;
                            }
                            let username = authentication
                                .get("principal")
                                .and_then(|principal| principal.get("username"))
                                .and_then(Value::as_str)?
                                .to_string();
                            let last_request = authentication
                                .get("details")
                                .and_then(|details| details.get("authenticationTime"))
                                .and_then(Value::as_str)
                                .and_then(legacy_authentication_time)
                                .unwrap_or_else(Utc::now);
                            Some((username, last_request))
                        })
                    }
                    Err(error) => return Err(OidcError::internal(error.to_string())),
                };
                let Some((username, last_request)) = authentication else {
                    continue;
                };
                if username != principal {
                    continue;
                }
                let Some(session_id) = key.rsplit(':').next().map(str::to_string) else {
                    continue;
                };
                let last_access_key = format!(
                    "{}{}",
                    crate::session_limit::LAST_ACCESS_KEY_PREFIX,
                    session_id
                );
                let last_request = redis::cmd("GET")
                    .arg(&last_access_key)
                    .query::<Option<String>>(&mut connection)
                    .ok()
                    .flatten()
                    .and_then(|value| DateTime::parse_from_rfc3339(&value).ok())
                    .map(|parsed| parsed.with_timezone(&Utc))
                    .unwrap_or(last_request);
                sessions.push(SessionInformation::new(principal, session_id, last_request));
            }
            if next_cursor == "0" || next_cursor.is_empty() {
                break;
            }
            cursor = next_cursor;
        }
        if self.include_bd_token_sessions {
            for session in bd_token_sessions_for_username(&mut connection, principal)? {
                if sessions
                    .iter()
                    .any(|existing| existing.session_id == session.session_id)
                {
                    continue;
                }
                sessions.push(session);
            }
        }
        Ok(sessions)
    }
}

pub struct IndexedAuthorizationService {
    base: Arc<dyn AuthorizationService>,
    url: String,
    cache_prefix: String,
}

impl IndexedAuthorizationService {
    pub fn new(
        base: Arc<dyn AuthorizationService>,
        url: impl Into<String>,
        cache_prefix: impl Into<String>,
    ) -> Self {
        Self {
            base,
            url: url.into(),
            cache_prefix: cache_prefix.into(),
        }
    }

    fn session_id(authorization: &OAuth2Authorization) -> Option<String> {
        authorization
            .id_token()
            .and_then(|token| token.token.claim_str("sid"))
            .filter(|sid| !sid.trim().is_empty())
            .map(str::to_string)
    }

    fn index_key(&self, session_id: &str) -> String {
        prefixed_key(
            &self.cache_prefix,
            &format!("{SESSION_SID_KEY_PREFIX}{session_id}"),
        )
    }

    fn add_index(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let Some(session_id) = Self::session_id(authorization) else {
            return Ok(());
        };
        let mut connection = connect(&self.url).map_err(OidcError::internal)?;
        let key = self.index_key(&session_id);
        let _: i64 = redis::cmd("SADD")
            .arg(&key)
            .arg(&authorization.id)
            .query(&mut connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        let _: i64 = redis::cmd("EXPIRE")
            .arg(&key)
            .arg(SESSION_INDEX_TTL_SECONDS)
            .query(&mut connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        Ok(())
    }

    fn remove_index(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        let Some(session_id) = Self::session_id(authorization) else {
            return Ok(());
        };
        let mut connection = connect(&self.url).map_err(OidcError::internal)?;
        let _: i64 = redis::cmd("SREM")
            .arg(self.index_key(&session_id))
            .arg(&authorization.id)
            .query(&mut connection)
            .map_err(|error| OidcError::internal(error.to_string()))?;
        Ok(())
    }
}

impl AuthorizationService for IndexedAuthorizationService {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.base.save(authorization)?;
        self.add_index(authorization)
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.remove_index(authorization)?;
        self.base.remove(authorization)
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        self.base.find_by_id(id)
    }

    fn find_by_token(
        &self,
        token: &str,
        token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        self.base.find_by_token(token, token_type)
    }
}

pub struct RedisLogoutAuthorizationStore {
    authorizations: Arc<dyn AuthorizationService>,
    clients: Arc<dyn RegisteredClientRepository>,
}

impl RedisLogoutAuthorizationStore {
    pub fn new(
        authorizations: Arc<dyn AuthorizationService>,
        clients: Arc<dyn RegisteredClientRepository>,
    ) -> Self {
        Self {
            authorizations,
            clients,
        }
    }
}

fn logout_error(error: OidcError) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

#[async_trait]
impl LogoutAuthorizationStore for RedisLogoutAuthorizationStore {
    async fn find_authorization(
        &self,
        authorization_id: &str,
    ) -> Result<Option<OAuth2Authorization>, BrainIdException> {
        self.authorizations
            .find_by_id(authorization_id)
            .map_err(logout_error)
    }

    async fn remove_authorization(
        &self,
        authorization: &OAuth2Authorization,
    ) -> Result<(), BrainIdException> {
        self.authorizations
            .remove(authorization)
            .map_err(logout_error)
    }

    async fn find_client(
        &self,
        registered_client_id: &str,
    ) -> Result<Option<RegisteredClient>, BrainIdException> {
        self.clients
            .find_by_id(registered_client_id)
            .map_err(logout_error)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_protocol_oidc::services::MemoryKeyValueStore;

    #[test]
    fn prefixed_store_applies_prefix_to_values_sets_and_deletes() {
        let memory = Arc::new(MemoryKeyValueStore::new());
        let store = PrefixedKeyValueStore::new(memory.clone(), "brainid:");
        store
            .set_ex("token:consent:client:alice", "{}", 600)
            .unwrap();
        assert!(memory.contains_key("brainid:token:consent:client:alice"));
        assert_eq!(
            store.get("token:consent:client:alice").unwrap().as_deref(),
            Some("{}")
        );
        store
            .set_add("id_to_correlations:a", &["k1".to_string()])
            .unwrap();
        assert_eq!(
            store
                .set_members("id_to_correlations:a")
                .unwrap()
                .into_iter()
                .collect::<Vec<_>>(),
            vec!["k1".to_string()]
        );
        store.delete(&["id_to_correlations:a".to_string()]).unwrap();
        assert!(!memory.contains_key("brainid:id_to_correlations:a"));
    }

    #[test]
    fn legacy_authentication_time_is_interpreted_in_the_local_timezone() {
        let local = chrono::NaiveDate::from_ymd_opt(2026, 12, 22)
            .unwrap()
            .and_hms_opt(22, 41, 45)
            .unwrap();
        let expected = Local
            .from_local_datetime(&local)
            .earliest()
            .unwrap()
            .with_timezone(&Utc);
        assert_eq!(
            legacy_authentication_time("2026-12-22 22:41:45"),
            Some(expected)
        );
        assert_eq!(legacy_authentication_time("not-a-time"), None);
    }

    #[tokio::test]
    async fn session_registry_lists_bd_token_sessions_for_username() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url.clone()).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = brainid_bd_token::session::SessionStore::from_redis(connection);
        let username = format!("oidc-registry-{}", uuid::Uuid::new_v4());
        let session_id = uuid::Uuid::new_v4().to_string();
        store
            .establish_login(
                &session_id,
                &format!("user-{}", uuid::Uuid::new_v4()),
                Some(serde_json::json!({ "username": username.clone() })),
            )
            .await
            .expect("login");
        let registry = RedisOidcSessionRegistry::new(url).with_bd_token_sessions();
        let sessions = registry
            .get_all_sessions(&username, false)
            .expect("get sessions");
        assert!(
            sessions.iter().any(|session| {
                session.session_id == session_id && session.principal == username
            })
        );
        store.delete_session(&session_id).await.expect("delete");
        assert!(
            registry
                .get_all_sessions(&username, false)
                .expect("get sessions after logout")
                .is_empty()
        );
    }
}
