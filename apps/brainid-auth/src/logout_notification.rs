use std::collections::HashMap;
use std::net::SocketAddr;
use std::sync::{Arc, RwLock};
use std::time::Duration;

use async_trait::async_trait;
use brainid_application_oidc::RsaJwk;
use brainid_core::logout_notification::{
    ClaimedLogoutNotification, claim_due_logout_notification,
    logout_notification_retry_delay_seconds, mark_logout_notification_delivered,
    mark_logout_notification_failed, mark_logout_notification_retry,
};
use brainid_core::message::rabbitmq::RabbitMqPublisherFactory;
use brainid_rabbitmq::constant::LOGOUT_NOTIFICATION_ROUTING_KEY;
use brainid_rabbitmq::message::LogoutNotificationMessage;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::outbound::{
    OutboundPolicy, ValidatedOutboundUrl, validate_outbound_url,
};
use chrono::{DateTime, Utc};
use reqwest::dns::{Addrs, Name as DnsName, Resolve, Resolving};
use serde_json::json;
use sqlx::PgPool;
use tokio::task::JoinHandle;
use tokio::time::MissedTickBehavior;

use crate::oidc::{InternalJwkSource, SigningMaterial};

pub const LOGOUT_NOTIFICATION_EVENT: &str = "logout";
pub const BACKCHANNEL_LOGOUT_EVENT_URI: &str = "http://schemas.openid.net/event/backchannel-logout";
pub const LOGOUT_NOTIFICATION_TIMEOUT: Duration = Duration::from_secs(5);
pub const LOGOUT_NOTIFICATION_WORKER_INTERVAL: Duration = Duration::from_secs(1);

/// Whether the logout token carries `sid`. OIDC, SAML and JWT sessions have a `sid` surfaced by
/// their protocol responses, while CAS and Form SDK sessions only expose a subject and are
/// therefore revoked by `sub`.
pub fn protocol_uses_sid(protocol: Option<&str>) -> bool {
    !matches!(
        protocol.map(str::to_ascii_lowercase).as_deref(),
        Some("cas") | Some("form")
    )
}

pub fn create_logout_notification_token_with_material(
    issuer: &str,
    delivery: &ClaimedLogoutNotification,
    client_id: &str,
    now: DateTime<Utc>,
    material: &SigningMaterial,
) -> Result<String, BrainIdException> {
    let header = json!({
        "alg": "RS256",
        "typ": "logout+jwt",
        "kid": material.kid(),
    });
    let mut claims = json!({
        "iss": issuer,
        "aud": [delivery.app_id, client_id],
        "iat": now.timestamp(),
        "jti": delivery.jti,
        "event": LOGOUT_NOTIFICATION_EVENT,
        "sub": delivery.user_id,
        "events": { BACKCHANNEL_LOGOUT_EVENT_URI: {} },
    });
    if protocol_uses_sid(delivery.protocol.as_deref())
        && let Some(claims) = claims.as_object_mut()
    {
        claims.insert(
            "sid".to_string(),
            serde_json::Value::String(delivery.session_hash.clone()),
        );
    }
    material.sign_jwt(&header, &claims)
}

pub fn create_logout_notification_token(
    issuer: &str,
    delivery: &ClaimedLogoutNotification,
    client_id: &str,
    now: DateTime<Utc>,
    jwk: &RsaJwk,
) -> Result<String, BrainIdException> {
    let material = SigningMaterial::from_jwk(jwk).map_err(|_| {
        BrainIdException::new(Messages::get0("error.auth.oidc.logout_token_sign_failed"))
    })?;
    create_logout_notification_token_with_material(issuer, delivery, client_id, now, &material)
}

#[async_trait]
pub trait LogoutNotificationHttp: Send + Sync {
    async fn post_logout_notification(&self, url: &str, token: &str) -> Result<(), String>;
}

#[derive(Default)]
struct PinnedResolver {
    addresses: RwLock<HashMap<String, Vec<SocketAddr>>>,
}

impl PinnedResolver {
    fn pin(&self, host: &str, addresses: &[SocketAddr]) {
        if let Ok(mut map) = self.addresses.write() {
            map.insert(normalize_pin_host(host), addresses.to_vec());
        }
    }

    fn lookup(&self, host: &str) -> Vec<SocketAddr> {
        self.addresses
            .read()
            .map(|map| {
                map.get(&normalize_pin_host(host))
                    .cloned()
                    .unwrap_or_default()
            })
            .unwrap_or_default()
    }
}

fn normalize_pin_host(host: &str) -> String {
    host.trim().trim_end_matches('.').to_ascii_lowercase()
}

impl Resolve for PinnedResolver {
    fn resolve(&self, name: DnsName) -> Resolving {
        let addresses = self.lookup(name.as_str());
        Box::pin(async move {
            if addresses.is_empty() {
                return Err("outbound destination address is not pinned".into());
            }
            Ok(Box::new(addresses.into_iter()) as Addrs)
        })
    }
}

pub struct ReqwestLogoutNotificationHttp {
    client: reqwest::Client,
    resolver: Arc<PinnedResolver>,
    policy: OutboundPolicy,
}

impl ReqwestLogoutNotificationHttp {
    pub fn new() -> Self {
        Self::new_with_policy(OutboundPolicy::from_env())
    }

    pub fn new_with_policy(policy: OutboundPolicy) -> Self {
        let resolver = Arc::new(PinnedResolver::default());
        Self {
            client: reqwest::Client::builder()
                .redirect(reqwest::redirect::Policy::none())
                .dns_resolver(resolver.clone())
                .build()
                .expect("logout notification HTTP client"),
            resolver,
            policy,
        }
    }

    async fn validate_and_pin(&self, url: &str) -> Result<ValidatedOutboundUrl, String> {
        let validated = validate_outbound_url(url, self.policy)
            .await
            .map_err(|error| error.to_string())?;
        self.resolver.pin(&validated.host, &validated.addresses);
        Ok(validated)
    }
}

impl Default for ReqwestLogoutNotificationHttp {
    fn default() -> Self {
        Self::new()
    }
}

#[async_trait]
impl LogoutNotificationHttp for ReqwestLogoutNotificationHttp {
    async fn post_logout_notification(&self, url: &str, token: &str) -> Result<(), String> {
        let validated = self.validate_and_pin(url).await?;
        let response = self
            .client
            .post(validated.url.as_str())
            .header(reqwest::header::CONTENT_TYPE, "application/jwt")
            .timeout(LOGOUT_NOTIFICATION_TIMEOUT)
            .body(token.to_string())
            .send()
            .await
            .map_err(|error| error.to_string())?;
        if response.status().is_success() {
            Ok(())
        } else {
            Err(format!(
                "unexpected HTTP status {}",
                response.status().as_u16()
            ))
        }
    }
}

async fn send_logout_notification(
    issuer: &str,
    jwk_source: &InternalJwkSource,
    http: &dyn LogoutNotificationHttp,
    rabbitmq: Option<&RabbitMqPublisherFactory>,
    delivery: &ClaimedLogoutNotification,
) -> Result<(), String> {
    let (Some(client_id), Some(url)) = (
        delivery.client_id.as_deref(),
        delivery
            .logout_notification_url
            .as_deref()
            .filter(|url| !url.trim().is_empty()),
    ) else {
        return Err(Messages::get0(
            "error.auth.logout_notification.target_unavailable",
        ));
    };
    let material = jwk_source
        .signing_material()
        .await
        .map_err(|error| error.to_string())?;
    let app_issuer = format!(
        "{}/connect/{}",
        issuer.trim_end_matches('/'),
        delivery.app_code
    );
    let token = create_logout_notification_token_with_material(
        &app_issuer,
        delivery,
        client_id,
        Utc::now(),
        &material,
    )
    .map_err(|error| error.to_string())?;
    let http_result = http.post_logout_notification(url, &token).await;
    let mq_result = if let Some(factory) = rabbitmq {
        let jwks_uri = format!("{}/connect/jwks", issuer.trim_end_matches('/'));
        let message =
            LogoutNotificationMessage::new(delivery.app_id.clone(), client_id, token, jwks_uri);
        serde_json::to_string(&message)
            .map_err(|error| error.to_string())
            .and_then(|payload| {
                factory
                    .message_publisher()
                    .publish_event_json(LOGOUT_NOTIFICATION_ROUTING_KEY, &payload)
                    .map_err(|error| error.to_string())
            })
    } else {
        Ok(())
    };
    match (http_result, mq_result) {
        (Ok(()), Ok(())) => Ok(()),
        (Err(error), _) => Err(error),
        (Ok(()), Err(error)) => Err(error),
    }
}

pub async fn process_due_logout_notifications(
    pool: &PgPool,
    issuer: &str,
    jwk_source: &InternalJwkSource,
    http: &dyn LogoutNotificationHttp,
    rabbitmq: Option<&RabbitMqPublisherFactory>,
) -> Result<usize, sqlx::Error> {
    let mut processed = 0usize;
    loop {
        let mut transaction = pool.begin().await?;
        let Some(delivery) = claim_due_logout_notification(&mut transaction).await? else {
            transaction.commit().await?;
            break;
        };
        let outcome = send_logout_notification(issuer, jwk_source, http, rabbitmq, &delivery).await;
        match outcome {
            Ok(()) => {
                mark_logout_notification_delivered(&mut transaction, &delivery.id).await?;
                transaction.commit().await?;
                tracing::info!(
                    app_id = %delivery.app_id,
                    delivery_id = %delivery.id,
                    "{}",
                    Messages::get0("log.auth.logout_notification.delivered")
                );
            }
            Err(error) => {
                let attempts = delivery.attempts + 1;
                let retry_delay = logout_notification_retry_delay_seconds(attempts);
                if let Some(delay_seconds) = retry_delay {
                    mark_logout_notification_retry(
                        &mut transaction,
                        &delivery.id,
                        attempts,
                        delay_seconds,
                        &error,
                    )
                    .await?;
                } else {
                    mark_logout_notification_failed(
                        &mut transaction,
                        &delivery.id,
                        attempts,
                        &error,
                    )
                    .await?;
                }
                transaction.commit().await?;
                if retry_delay.is_some() {
                    tracing::warn!(
                        app_id = %delivery.app_id,
                        delivery_id = %delivery.id,
                        attempts,
                        error = %error,
                        "{}",
                        Messages::get0("log.auth.logout_notification.delivery_retry")
                    );
                } else {
                    tracing::error!(
                        app_id = %delivery.app_id,
                        delivery_id = %delivery.id,
                        attempts,
                        error = %error,
                        "{}",
                        Messages::get0("log.auth.logout_notification.delivery_failed")
                    );
                }
            }
        }
        processed += 1;
    }
    Ok(processed)
}

pub async fn enqueue_logout_notifications_for_session(pool: &PgPool, session_id: &str) {
    match brainid_core::logout_notification::enqueue_logout_notifications(pool, session_id).await {
        Ok(queued) => {
            if queued > 0 {
                tracing::info!(
                    queued,
                    "{}",
                    Messages::get0("log.auth.logout_notification.enqueued")
                );
            }
        }
        Err(error) => tracing::error!(
            %error,
            "{}",
            Messages::get0("log.auth.logout_notification.enqueue_failed")
        ),
    }
}

pub async fn migrate_session_applications_for_session_rotation(
    pool: &PgPool,
    old_session_id: &str,
    new_session_id: &str,
) {
    if old_session_id.is_empty() || old_session_id == new_session_id {
        return;
    }
    let old_session_hash =
        brainid_core::security::session_termination::hash_session_id(old_session_id);
    let new_session_hash =
        brainid_core::security::session_termination::hash_session_id(new_session_id);
    match brainid_core::logout_notification::migrate_session_applications(
        pool,
        &old_session_hash,
        &new_session_hash,
    )
    .await
    {
        Ok(migrated) if migrated > 0 => tracing::info!(
            migrated,
            "{}",
            Messages::get0("log.auth.logout_notification.session_applications_migrated")
        ),
        Ok(_) => {}
        Err(error) => tracing::error!(
            %error,
            "{}",
            Messages::get0("log.auth.logout_notification.session_application_migration_failed")
        ),
    }
}

pub fn spawn_logout_notification_worker(
    pool: PgPool,
    issuer: String,
    jwk_source: Arc<InternalJwkSource>,
    rabbitmq: Option<RabbitMqPublisherFactory>,
) -> JoinHandle<()> {
    tokio::spawn(async move {
        let http = ReqwestLogoutNotificationHttp::new();
        let mut interval = tokio::time::interval(LOGOUT_NOTIFICATION_WORKER_INTERVAL);
        interval.set_missed_tick_behavior(MissedTickBehavior::Skip);
        loop {
            interval.tick().await;
            if let Err(error) = process_due_logout_notifications(
                &pool,
                &issuer,
                &jwk_source,
                &http,
                rabbitmq.as_ref(),
            )
            .await
            {
                tracing::error!(
                    %error,
                    "{}",
                    Messages::get0("log.auth.logout_notification.worker_failed")
                );
            }
        }
    })
}

#[cfg(test)]
mod tests {
    use std::collections::VecDeque;
    use std::sync::Mutex;

    use axum::Router;
    use axum::body::Bytes;
    use axum::extract::State as AxumState;
    use axum::http::{HeaderMap, StatusCode};
    use axum::response::{IntoResponse, Response};
    use axum::routing::post;
    use base64::Engine;
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use rsa::pkcs1v15::{Signature as RsaSignature, VerifyingKey};
    use rsa::signature::Verifier;
    use serde_json::Value;
    use sha2::Sha256;
    use sqlx::postgres::{PgConnectOptions, PgPoolOptions};
    use sqlx::{PgPool, Row};
    use uuid::Uuid;

    use super::*;
    use crate::oidc::{RedisStringStore, public_key_from_jwk};

    struct MemoryStringStore {
        value: Mutex<Option<String>>,
    }

    #[async_trait]
    impl RedisStringStore for MemoryStringStore {
        async fn get(&self, _key: &str) -> Result<Option<String>, BrainIdException> {
            Ok(self.value.lock().unwrap().clone())
        }

        async fn set(&self, _key: &str, value: &str) -> Result<(), BrainIdException> {
            *self.value.lock().unwrap() = Some(value.to_string());
            Ok(())
        }
    }

    fn loopback_http() -> ReqwestLogoutNotificationHttp {
        ReqwestLogoutNotificationHttp::new_with_policy(OutboundPolicy {
            allow_loopback: true,
            allow_private: false,
        })
    }

    fn test_jwk() -> RsaJwk {
        let (private, public) = brainid_support::crypto::generate_rsa_key_pair(2048).unwrap();
        RsaJwk::from_rsa_keys("test-kid", &private, &public).unwrap()
    }

    fn test_jwk_source(jwk: &RsaJwk) -> InternalJwkSource {
        let serialized = serde_json::to_string(jwk).unwrap();
        InternalJwkSource::new(
            Arc::new(MemoryStringStore {
                value: Mutex::new(Some(serialized)),
            }),
            "brainid",
        )
        .with_master_key(brainid_support::crypto::generate_aes_key())
    }

    fn delivery() -> ClaimedLogoutNotification {
        ClaimedLogoutNotification {
            id: "delivery-1".to_string(),
            jti: "jti-1".to_string(),
            app_id: "app-1".to_string(),
            app_code: "app-code".to_string(),
            client_id: Some("client-1".to_string()),
            logout_notification_url: Some("https://app.example.com/logout".to_string()),
            session_hash: "sid-hash".to_string(),
            user_id: "user-1".to_string(),
            protocol: Some("oidc".to_string()),
            attempts: 0,
        }
    }

    fn decode_part(token: &str, index: usize) -> Value {
        let part = token.split('.').nth(index).unwrap();
        serde_json::from_slice(&URL_SAFE_NO_PAD.decode(part).unwrap()).unwrap()
    }

    #[test]
    fn token_has_the_required_claims_and_verifies_with_the_public_jwk() {
        let jwk = test_jwk();
        let now = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let token = create_logout_notification_token(
            "https://auth.example.com",
            &delivery(),
            "client-1",
            now,
            &jwk,
        )
        .unwrap();
        let parts: Vec<&str> = token.split('.').collect();
        assert_eq!(parts.len(), 3);
        let header = decode_part(&token, 0);
        assert_eq!(header["alg"], "RS256");
        assert_eq!(header["typ"], "logout+jwt");
        assert_eq!(header["kid"], "test-kid");
        let claims = decode_part(&token, 1);
        assert_eq!(claims["iss"], "https://auth.example.com");
        assert_eq!(claims["aud"], json!(["app-1", "client-1"]));
        assert_eq!(claims["iat"], now.timestamp());
        assert_eq!(claims["jti"], "jti-1");
        assert_eq!(claims["event"], "logout");
        assert_eq!(claims["sub"], "user-1");
        assert_eq!(claims["sid"], "sid-hash");
        assert_eq!(claims["events"][BACKCHANNEL_LOGOUT_EVENT_URI], json!({}));
        assert!(claims.get("nonce").is_none());
        let public = public_key_from_jwk(&jwk).unwrap();
        let signature =
            RsaSignature::try_from(URL_SAFE_NO_PAD.decode(parts[2]).unwrap().as_slice()).unwrap();
        VerifyingKey::<Sha256>::new(public)
            .verify(format!("{}.{}", parts[0], parts[1]).as_bytes(), &signature)
            .unwrap();
    }

    #[test]
    fn logout_token_carries_sid_only_for_protocols_with_a_session_id() {
        let jwk = test_jwk();
        let now = DateTime::parse_from_rfc3339("2026-01-01T00:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        for (protocol, expects_sid) in [
            (Some("oidc"), true),
            (Some("saml"), true),
            (Some("jwt"), true),
            (None, true),
            (Some("cas"), false),
            (Some("form"), false),
            (Some("CAS"), false),
            (Some("FORM"), false),
        ] {
            assert_eq!(protocol_uses_sid(protocol), expects_sid, "{protocol:?}");
            let mut delivery = delivery();
            delivery.protocol = protocol.map(str::to_string);
            let token = create_logout_notification_token(
                "https://auth.example.com",
                &delivery,
                "client-1",
                now,
                &jwk,
            )
            .unwrap();
            let claims = decode_part(&token, 1);
            assert_eq!(claims["sub"], "user-1", "{protocol:?}");
            if expects_sid {
                assert_eq!(claims["sid"], "sid-hash", "{protocol:?}");
            } else {
                assert!(
                    claims.get("sid").is_none(),
                    "protocol {protocol:?} must omit sid"
                );
            }
        }
    }

    #[derive(Clone)]
    struct RecordingLogoutServer {
        statuses: Arc<Mutex<VecDeque<u16>>>,
        tokens: Arc<Mutex<Vec<String>>>,
        content_types: Arc<Mutex<Vec<String>>>,
    }

    async fn receive_logout(
        AxumState(server): AxumState<RecordingLogoutServer>,
        headers: HeaderMap,
        body: Bytes,
    ) -> Response {
        let content_type = headers
            .get("content-type")
            .and_then(|value| value.to_str().ok())
            .unwrap_or_default()
            .to_string();
        server.content_types.lock().unwrap().push(content_type);
        server
            .tokens
            .lock()
            .unwrap()
            .push(String::from_utf8(body.to_vec()).unwrap());
        let status = server.statuses.lock().unwrap().pop_front().unwrap_or(200);
        StatusCode::from_u16(status).unwrap().into_response()
    }

    async fn start_logout_server(
        statuses: Vec<u16>,
    ) -> (String, Arc<Mutex<Vec<String>>>, Arc<Mutex<Vec<String>>>) {
        let server = RecordingLogoutServer {
            statuses: Arc::new(Mutex::new(VecDeque::from(statuses))),
            tokens: Arc::new(Mutex::new(Vec::new())),
            content_types: Arc::new(Mutex::new(Vec::new())),
        };
        let app = Router::new()
            .route("/logout", post(receive_logout))
            .with_state(server.clone());
        let listener = tokio::net::TcpListener::bind(("127.0.0.1", 0))
            .await
            .unwrap();
        let address = listener.local_addr().unwrap();
        tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });
        (
            format!("http://{address}/logout"),
            server.tokens,
            server.content_types,
        )
    }

    async fn test_environment() -> Option<(PgPool, PgPool, String)> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        let options: PgConnectOptions = url.parse().expect("valid test database URL");
        let admin = PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!("brainid_auth_logout_test_{}", Uuid::new_v4().simple());
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create test schema");
        let pool = PgPoolOptions::new()
            .max_connections(4)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to test schema");
        brainid_core::migrations::migrate(&pool)
            .await
            .expect("apply migrations");
        Some((admin, pool, schema))
    }

    async fn drop_schema(admin: &PgPool, schema: &str) {
        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(admin)
            .await
            .expect("drop test schema");
    }

    async fn seed_app(pool: &PgPool, id: &str, url: &str) {
        sqlx::query(
            "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, is_enabled, create_by, update_by, is_deleted, logout_notification_url) VALUES ($1, $1, $1, $1, 'secret', TRUE, 'test', 'test', FALSE, $2)",
        )
        .bind(id)
        .bind(url)
        .execute(pool)
        .await
        .expect("seed app");
    }

    async fn prepare_outbox(pool: &PgPool, session_id: &str, app_ids: &[&str]) {
        let session_hash = brainid_core::security::session_termination::hash_session_id(session_id);
        for app_id in app_ids {
            brainid_core::logout_notification::register_session_application(
                pool,
                &session_hash,
                app_id,
                "user-1",
                "oidc",
            )
            .await
            .unwrap();
        }
        brainid_core::logout_notification::enqueue_logout_notifications(pool, session_id)
            .await
            .unwrap();
    }

    #[tokio::test]
    async fn failed_delivery_retries_with_the_same_jti_then_marks_delivered() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        let (url, tokens, content_types) = start_logout_server(vec![500, 200]).await;
        seed_app(&pool, "app-1", &url).await;
        prepare_outbox(&pool, "raw-session", &["app-1"]).await;
        let source = test_jwk_source(&test_jwk());
        let http = loopback_http();
        let issuer = "https://auth.example.com";

        assert_eq!(
            process_due_logout_notifications(&pool, issuer, &source, &http, None)
                .await
                .unwrap(),
            1
        );
        let row = sqlx::query(
            "SELECT jti, status, attempts, last_error, delivered_time IS NULL AS undelivered, next_attempt_time > CURRENT_TIMESTAMP AS scheduled FROM brainid_logout_notification",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        let jti: String = row.get("jti");
        assert_eq!(row.get::<String, _>("status"), "pending");
        assert_eq!(row.get::<i32, _>("attempts"), 1);
        assert_eq!(
            row.get::<Option<String>, _>("last_error").as_deref(),
            Some("unexpected HTTP status 500")
        );
        assert!(row.get::<bool, _>("undelivered"));
        assert!(row.get::<bool, _>("scheduled"));
        assert_eq!(
            process_due_logout_notifications(&pool, issuer, &source, &http, None)
                .await
                .unwrap(),
            0
        );

        sqlx::query(
            "UPDATE brainid_logout_notification SET next_attempt_time = CURRENT_TIMESTAMP - INTERVAL '1 second'",
        )
        .execute(&pool)
        .await
        .unwrap();
        assert_eq!(
            process_due_logout_notifications(&pool, issuer, &source, &http, None)
                .await
                .unwrap(),
            1
        );
        let row = sqlx::query(
            "SELECT jti, status, attempts, last_error, delivered_time IS NOT NULL AS delivered FROM brainid_logout_notification",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(row.get::<String, _>("jti"), jti);
        assert_eq!(row.get::<String, _>("status"), "delivered");
        assert_eq!(row.get::<i32, _>("attempts"), 1);
        assert_eq!(row.get::<Option<String>, _>("last_error"), None);
        assert!(row.get::<bool, _>("delivered"));

        {
            let tokens = tokens.lock().unwrap();
            assert_eq!(tokens.len(), 2);
            assert_eq!(
                content_types.lock().unwrap().as_slice(),
                ["application/jwt", "application/jwt"]
            );
            let first = decode_part(&tokens[0], 1);
            let second = decode_part(&tokens[1], 1);
            assert_eq!(first["jti"], second["jti"]);
            assert_eq!(first["jti"], Value::String(jti));
            assert_eq!(first["aud"], json!(["app-1", "app-1"]));
            assert_eq!(first["iss"], "https://auth.example.com/connect/app-1");
            assert_eq!(second["iss"], "https://auth.example.com/connect/app-1");
            assert_eq!(
                second["sid"],
                brainid_core::security::session_termination::hash_session_id("raw-session")
            );
        }
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn applications_fail_independently_and_stop_after_five_attempts() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        let (ok_url, _ok_tokens, _ok_content_types) = start_logout_server(vec![]).await;
        let (bad_url, bad_tokens, _bad_content_types) =
            start_logout_server(vec![500, 500, 500, 500, 500]).await;
        seed_app(&pool, "app-ok", &ok_url).await;
        seed_app(&pool, "app-bad", &bad_url).await;
        prepare_outbox(&pool, "raw-session", &["app-ok", "app-bad"]).await;
        let source = test_jwk_source(&test_jwk());
        let http = loopback_http();
        let issuer = "https://auth.example.com";

        assert_eq!(
            process_due_logout_notifications(&pool, issuer, &source, &http, None)
                .await
                .unwrap(),
            2
        );
        let ok_status: String = sqlx::query_scalar(
            "SELECT status FROM brainid_logout_notification WHERE app_id = 'app-ok'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        let bad_attempts: i32 = sqlx::query_scalar(
            "SELECT attempts FROM brainid_logout_notification WHERE app_id = 'app-bad'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(ok_status, "delivered");
        assert_eq!(bad_attempts, 1);

        for _ in 0..4 {
            sqlx::query(
                "UPDATE brainid_logout_notification SET next_attempt_time = CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE status = 'pending'",
            )
            .execute(&pool)
            .await
            .unwrap();
            assert_eq!(
                process_due_logout_notifications(&pool, issuer, &source, &http, None)
                    .await
                    .unwrap(),
                1
            );
        }
        let (bad_status, bad_attempts): (String, i32) = sqlx::query_as(
            "SELECT status, attempts FROM brainid_logout_notification WHERE app_id = 'app-bad'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(bad_status, "failed");
        assert_eq!(bad_attempts, 5);
        let ok_status: String = sqlx::query_scalar(
            "SELECT status FROM brainid_logout_notification WHERE app_id = 'app-ok'",
        )
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(ok_status, "delivered");
        assert_eq!(bad_tokens.lock().unwrap().len(), 5);

        sqlx::query("UPDATE brainid_logout_notification SET next_attempt_time = CURRENT_TIMESTAMP - INTERVAL '1 second'")
            .execute(&pool)
            .await
            .unwrap();
        assert_eq!(
            process_due_logout_notifications(&pool, issuer, &source, &http, None)
                .await
                .unwrap(),
            0
        );
        drop_schema(&admin, &schema).await;
    }

    #[tokio::test]
    async fn session_rotation_migrates_registered_applications_to_the_new_hash() {
        let Some((admin, pool, schema)) = test_environment().await else {
            return;
        };
        let old_hash = brainid_core::security::session_termination::hash_session_id("old-session");
        let new_hash = brainid_core::security::session_termination::hash_session_id("new-session");
        brainid_core::logout_notification::register_session_application(
            &pool, &old_hash, "app-1", "user-1", "oidc",
        )
        .await
        .unwrap();
        migrate_session_applications_for_session_rotation(&pool, "old-session", "new-session")
            .await;
        let old_count: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_session_application WHERE session_hash = $1",
        )
        .bind(&old_hash)
        .fetch_one(&pool)
        .await
        .unwrap();
        assert_eq!(old_count, 0);
        let row: (String, String) =
            sqlx::query_as("SELECT session_hash, app_id FROM brainid_session_application")
                .fetch_one(&pool)
                .await
                .unwrap();
        assert_eq!(row, (new_hash, "app-1".to_string()));
        drop_schema(&admin, &schema).await;
    }

    async fn start_redirect_server(
        status: StatusCode,
        location: String,
        hits: Arc<std::sync::atomic::AtomicUsize>,
    ) -> String {
        async fn redirect_handler(
            AxumState((status, location, hits)): AxumState<(
                StatusCode,
                String,
                Arc<std::sync::atomic::AtomicUsize>,
            )>,
        ) -> Response {
            hits.fetch_add(1, std::sync::atomic::Ordering::SeqCst);
            (status, [(axum::http::header::LOCATION, location)]).into_response()
        }
        let listener = tokio::net::TcpListener::bind(("127.0.0.1", 0))
            .await
            .unwrap();
        let address = listener.local_addr().unwrap();
        let app = Router::new()
            .route("/start", post(redirect_handler))
            .with_state((status, location, hits));
        tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });
        format!("http://{address}/start")
    }

    #[tokio::test]
    async fn logout_notification_does_not_follow_302_or_307_redirects() {
        let sink_tokens = Arc::new(Mutex::new(Vec::new()));
        async fn sink(
            AxumState(tokens): AxumState<Arc<Mutex<Vec<String>>>>,
            body: Bytes,
        ) -> StatusCode {
            tokens
                .lock()
                .unwrap()
                .push(String::from_utf8_lossy(&body).into_owned());
            StatusCode::OK
        }
        let sink_listener = tokio::net::TcpListener::bind(("127.0.0.1", 0))
            .await
            .unwrap();
        let sink_address = sink_listener.local_addr().unwrap();
        let sink_app = Router::new()
            .route("/land", post(sink))
            .with_state(sink_tokens.clone());
        tokio::spawn(async move {
            let _ = axum::serve(sink_listener, sink_app).await;
        });
        let sink_url = format!("http://{sink_address}/land");

        for status in [StatusCode::FOUND, StatusCode::TEMPORARY_REDIRECT] {
            let hits = Arc::new(std::sync::atomic::AtomicUsize::new(0));
            let start_url = start_redirect_server(status, sink_url.clone(), hits.clone()).await;
            let result = loopback_http()
                .post_logout_notification(&start_url, "signed.logout.jwt")
                .await;
            assert_eq!(
                result,
                Err(format!("unexpected HTTP status {}", status.as_u16()))
            );
            assert_eq!(hits.load(std::sync::atomic::Ordering::SeqCst), 1);
            assert!(sink_tokens.lock().unwrap().is_empty());
        }
    }

    #[tokio::test]
    async fn default_policy_rejects_loopback_private_and_link_local_destinations() {
        let (url, tokens, _content_types) = start_logout_server(vec![]).await;
        let client = ReqwestLogoutNotificationHttp::new_with_policy(OutboundPolicy::secure());
        let error = client
            .post_logout_notification(&url, "signed.logout.jwt")
            .await
            .unwrap_err();
        assert!(
            error.contains("loopback") || error.contains("not allowed"),
            "{error}"
        );
        assert!(tokens.lock().unwrap().is_empty());
        for url in [
            "https://10.0.0.1/hook",
            "https://172.16.0.1/hook",
            "https://192.168.1.10/hook",
            "https://169.254.169.254/latest",
            "https://100.64.0.1/hook",
        ] {
            let error = client
                .post_logout_notification(url, "signed.logout.jwt")
                .await
                .unwrap_err();
            assert!(
                error.contains("not allowed"),
                "{url} must be rejected: {error}"
            );
        }
    }

    #[tokio::test]
    async fn pinned_resolver_rejects_unpinned_hosts_and_returns_pinned_addresses() {
        let resolver = PinnedResolver::default();
        let name: reqwest::dns::Name = "app.example.test".parse().unwrap();
        assert!(Resolve::resolve(&resolver, name).await.is_err());
        let addresses = vec!["127.0.0.1:443".parse::<SocketAddr>().unwrap()];
        resolver.pin("APP.Example.Test.", &addresses);
        let name: reqwest::dns::Name = "app.example.test".parse().unwrap();
        let resolved: Vec<SocketAddr> = Resolve::resolve(&resolver, name).await.unwrap().collect();
        assert_eq!(resolved, addresses);
    }
}
