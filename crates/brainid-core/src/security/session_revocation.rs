use std::collections::BTreeMap;

use brainid_rabbitmq::error::RabbitMqError;
use brainid_rabbitmq::listener::{OidcSessionInformation, OidcSessionRegistry, SessionRegistry};
use serde::Deserialize;

use crate::security::session_termination::{
    principal_index_key, principal_index_member, session_expires_key, session_key, session_username,
};

fn transport(error: impl std::fmt::Display) -> RabbitMqError {
    RabbitMqError::Transport(error.to_string())
}

fn blocking_connection(url: &str) -> Result<redis::Connection, RabbitMqError> {
    let client = redis::Client::open(url).map_err(transport)?;
    client.get_connection().map_err(transport)
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredOidcClientSession {
    #[serde(default)]
    session_id: String,
    #[serde(default)]
    subject: Option<String>,
    #[serde(default)]
    provider_session_id: Option<String>,
}

pub struct RedisOidcClientSessionRegistry {
    url: String,
    prefix: String,
}

impl RedisOidcClientSessionRegistry {
    pub fn new(url: impl Into<String>, prefix: impl Into<String>) -> Self {
        let prefix = prefix.into();
        let prefix = prefix.trim_end_matches(':').to_string();
        Self {
            url: url.into(),
            prefix,
        }
    }

    fn entry_key(&self, session_id: &str) -> String {
        format!("{}:entry:{session_id}", self.prefix)
    }

    fn sid_index_key(&self, provider_session_id: &str) -> String {
        format!("{}:sid:{provider_session_id}", self.prefix)
    }

    fn subject_index_key(&self, subject: &str) -> String {
        format!("{}:subject:{subject}", self.prefix)
    }
}

impl OidcSessionRegistry for RedisOidcClientSessionRegistry {
    fn remove_by_provider_session_id(
        &self,
        provider_session_id: &str,
    ) -> Result<Vec<OidcSessionInformation>, RabbitMqError> {
        if provider_session_id.trim().is_empty() {
            return Ok(Vec::new());
        }
        let mut connection = blocking_connection(&self.url)?;
        let candidates: Vec<String> = redis::cmd("SMEMBERS")
            .arg(self.sid_index_key(provider_session_id))
            .query(&mut connection)
            .map_err(transport)?;
        let mut removed = Vec::new();
        for candidate in candidates {
            let candidate_key = self.entry_key(&candidate);
            let raw: Option<String> = redis::cmd("GET")
                .arg(&candidate_key)
                .query(&mut connection)
                .map_err(transport)?;
            let Some(raw) = raw else {
                continue;
            };
            let Ok(stored) = serde_json::from_str::<StoredOidcClientSession>(&raw) else {
                let _: i64 = redis::cmd("DEL")
                    .arg(&candidate_key)
                    .query(&mut connection)
                    .map_err(transport)?;
                continue;
            };
            if stored.provider_session_id.as_deref() != Some(provider_session_id) {
                continue;
            }
            let session_id = if stored.session_id.is_empty() {
                candidate.clone()
            } else {
                stored.session_id
            };
            let _: i64 = redis::cmd("DEL")
                .arg(self.entry_key(&session_id))
                .arg(&candidate_key)
                .query(&mut connection)
                .map_err(transport)?;
            let _: i64 = redis::cmd("SREM")
                .arg(self.sid_index_key(provider_session_id))
                .arg(&session_id)
                .arg(&candidate)
                .query(&mut connection)
                .map_err(transport)?;
            if let Some(subject) = stored
                .subject
                .as_deref()
                .filter(|value| !value.trim().is_empty())
            {
                let _: i64 = redis::cmd("SREM")
                    .arg(self.subject_index_key(subject))
                    .arg(&session_id)
                    .arg(&candidate)
                    .query(&mut connection)
                    .map_err(transport)?;
            }
            removed.push(OidcSessionInformation::new(session_id));
        }
        Ok(removed)
    }
}

pub struct RedisLocalSessionRegistry {
    url: String,
    namespace: String,
}

impl RedisLocalSessionRegistry {
    pub fn new(url: impl Into<String>, namespace: impl Into<String>) -> Self {
        Self {
            url: url.into(),
            namespace: namespace.into(),
        }
    }
}

fn remove_bd_token_session(url: &str, session_id: &str) -> Result<(), RabbitMqError> {
    let url = url.to_string();
    let session_id = session_id.to_string();
    let result = std::thread::Builder::new()
        .name("brainid-bd-token-revocation".to_string())
        .spawn(move || -> Result<(), String> {
            let runtime = tokio::runtime::Builder::new_current_thread()
                .enable_all()
                .build()
                .map_err(|error| error.to_string())?;
            runtime.block_on(async move {
                let client = redis::Client::open(url).map_err(|error| error.to_string())?;
                let connection = redis::aio::ConnectionManager::new(client)
                    .await
                    .map_err(|error| error.to_string())?;
                let store = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
                    connection,
                    brainid_bd_token::session::CLIENT_LOGIN_TYPE,
                );
                store
                    .delete_session(&session_id)
                    .await
                    .map_err(|error| error.to_string())
            })
        })
        .map_err(transport)?
        .join()
        .map_err(|_| RabbitMqError::Transport("bd-token revocation thread panicked".to_string()))?;
    result.map_err(RabbitMqError::Transport)
}

impl SessionRegistry for RedisLocalSessionRegistry {
    fn remove_session_information(&self, session_id: &str) -> Result<(), RabbitMqError> {
        if session_id.trim().is_empty() {
            return Ok(());
        }
        let mut connection = blocking_connection(&self.url)?;
        let key = session_key(&self.namespace, session_id);
        let entries: BTreeMap<String, String> = redis::cmd("HGETALL")
            .arg(&key)
            .query(&mut connection)
            .map_err(transport)?;
        let _: i64 = redis::cmd("DEL")
            .arg(&key)
            .arg(session_expires_key(&self.namespace, session_id))
            .query(&mut connection)
            .map_err(transport)?;
        if let Some(username) = session_username(&entries) {
            let index_key = principal_index_key(&self.namespace, &username);
            let _: i64 = redis::cmd("SREM")
                .arg(&index_key)
                .arg(principal_index_member(session_id))
                .arg(session_id)
                .query(&mut connection)
                .map_err(transport)?;
        }
        let token_key = format!(
            "{}token:{session_id}",
            brainid_bd_token::session::STORAGE_KEY_PREFIX
        );
        let exists: bool = redis::cmd("EXISTS")
            .arg(&token_key)
            .query(&mut connection)
            .map_err(transport)?;
        if exists {
            remove_bd_token_session(&self.url, session_id)?;
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use brainid_rabbitmq::constant::SESSION_REVOKED_ROUTING_KEY;
    use brainid_rabbitmq::error::RabbitMqError;
    use brainid_rabbitmq::listener::OidcSessionRegistry;
    use brainid_rabbitmq::message::SessionRevokedMessage;
    use brainid_rabbitmq::publisher::MessagePublisher;
    use std::sync::Mutex;

    use super::RedisOidcClientSessionRegistry;
    use crate::error::CoreError;
    use crate::message::rabbitmq::RabbitMqSessionRevokedNotifier;
    use crate::security::session_termination::{
        SessionRevokedNotifier, hash_session_id, notify_session_revoked,
    };

    #[derive(Default)]
    struct RecordingPublisher {
        calls: Mutex<Vec<(String, String)>>,
        fail: bool,
    }

    impl MessagePublisher for RecordingPublisher {
        fn publish_json(&self, routing_key: &str, payload_json: &str) -> Result<(), RabbitMqError> {
            self.calls
                .lock()
                .unwrap()
                .push((routing_key.to_string(), payload_json.to_string()));
            if self.fail {
                return Err(RabbitMqError::Transport("publish failed".to_string()));
            }
            Ok(())
        }
    }

    #[test]
    fn session_revoked_notifier_publishes_the_hashed_session_id() {
        let publisher = std::sync::Arc::new(RecordingPublisher::default());
        let notifier = RabbitMqSessionRevokedNotifier::new(publisher.clone());
        notifier.publish_session_revoked("session-1").unwrap();
        let calls = publisher.calls.lock().unwrap();
        assert_eq!(calls.len(), 1);
        assert_eq!(calls[0].0, SESSION_REVOKED_ROUTING_KEY);
        assert_eq!(
            calls[0].1,
            serde_json::to_string(&SessionRevokedMessage::new(hash_session_id("session-1")))
                .unwrap()
        );
    }

    #[test]
    fn session_revoked_notifier_maps_publish_failures_to_core_errors() {
        let publisher = std::sync::Arc::new(RecordingPublisher {
            fail: true,
            ..RecordingPublisher::default()
        });
        let notifier = RabbitMqSessionRevokedNotifier::new(publisher);
        assert!(matches!(
            notifier.publish_session_revoked("session-1").unwrap_err(),
            CoreError::Dependency(_)
        ));
    }

    struct RecordingNotifier {
        calls: Mutex<Vec<String>>,
        fail: bool,
    }

    impl SessionRevokedNotifier for RecordingNotifier {
        fn publish_session_revoked(&self, session_id: &str) -> Result<(), CoreError> {
            self.calls.lock().unwrap().push(session_id.to_string());
            if self.fail {
                return Err(CoreError::Message("notify failed".to_string()));
            }
            Ok(())
        }
    }

    #[test]
    fn notify_session_revoked_ignores_failures_after_logging() {
        let notifier = RecordingNotifier {
            calls: Mutex::new(Vec::new()),
            fail: true,
        };
        notify_session_revoked(Some(&notifier), "session-1");
        assert_eq!(notifier.calls.lock().unwrap().as_slice(), &["session-1"]);
    }

    #[test]
    fn hashed_session_ids_match_the_legacy_port() {
        assert_eq!(
            hash_session_id("raw-session-id"),
            "BdnLJGJ0tKgwYptoYROnrjFOE-1Z2gPSInfP4ADvH1U"
        );
        assert_eq!(hash_session_id("caf\u{e9}").len(), 43);
    }

    #[test]
    fn blank_provider_session_id_does_not_connect_to_redis() {
        let registry = RedisOidcClientSessionRegistry::new(
            "redis://127.0.0.1:1",
            "brainid:oidc:client-session:uc:",
        );
        assert!(
            registry
                .remove_by_provider_session_id("  ")
                .unwrap()
                .is_empty()
        );
    }

    #[test]
    fn session_revoked_messages_use_the_legacy_key_prefix() {
        let registry = RedisOidcClientSessionRegistry::new(
            "redis://localhost",
            "brainid:oidc:client-session:mgt::",
        );
        assert_eq!(
            registry.entry_key("session-1"),
            "brainid:oidc:client-session:mgt:entry:session-1"
        );
        assert_eq!(
            registry.sid_index_key("sid-1"),
            "brainid:oidc:client-session:mgt:sid:sid-1"
        );
        assert_eq!(
            registry.subject_index_key("subject-1"),
            "brainid:oidc:client-session:mgt:subject:subject-1"
        );
    }

    #[tokio::test]
    async fn local_session_registry_revokes_bd_token_sso_client_sessions() {
        let Ok(url) = std::env::var("BRAINID_TEST_REDIS_URL") else {
            return;
        };
        let client = redis::Client::open(url.clone()).expect("redis url");
        let connection = redis::aio::ConnectionManager::new(client)
            .await
            .expect("redis connection");
        let store = brainid_bd_token::session::SessionStore::from_redis_for_login_type(
            connection,
            brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        );
        let session_id = uuid::Uuid::new_v4().to_string();
        store
            .establish_login(&session_id, "user-core-revoke", None)
            .await
            .expect("establish login");
        assert!(store.is_logged_in(&session_id).await);
        use brainid_rabbitmq::listener::SessionRegistry;

        let registry = super::RedisLocalSessionRegistry::new(url, "brainid:session");
        registry
            .remove_session_information(&session_id)
            .expect("remove session information");
        assert!(!store.is_logged_in(&session_id).await);
    }
}
