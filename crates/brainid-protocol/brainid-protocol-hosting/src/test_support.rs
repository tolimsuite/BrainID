use std::collections::BTreeMap;
use std::sync::{Arc, Mutex, OnceLock};

use axum::http::{HeaderMap, HeaderValue, header};
use axum::response::Response;
use brainid_core::web;
use brainid_support::crypto::{self, CertificateInput};
use brainid_support::security::savedredirect::{BRAINID_SECURITY_SAVED_REDIRECT, SavedRedirect};
use chrono::Utc;
use sqlx::PgPool;
use sqlx::postgres::{PgConnectOptions, PgPoolOptions};

use crate::consent::{ConsentAppInfo, MemoryConsentService};
use crate::jwt_hosting::jwt_redis_keys;
use crate::oidc_client::{MemoryOidcClientStore, OidcClientState, OidcClientStore, SessionToSave};
use crate::{AppState, protocol_support};

struct TestSigning {
    certificate_pem: String,
    private_key_pem: String,
    public_key_pem: String,
}

fn der_tlv(tag: u8, value: &[u8]) -> Vec<u8> {
    let mut output = vec![tag];
    if value.len() < 0x80 {
        output.push(value.len() as u8);
    } else {
        let bytes = value.len().to_be_bytes();
        let first = bytes
            .iter()
            .position(|byte| *byte != 0)
            .unwrap_or(bytes.len() - 1);
        let significant = &bytes[first..];
        output.push(0x80 | significant.len() as u8);
        output.extend_from_slice(significant);
    }
    output.extend_from_slice(value);
    output
}

fn name_der(common_name: &str) -> Vec<u8> {
    let oid = der_tlv(0x06, &[0x55, 0x04, 0x03]);
    let mut attribute = oid;
    attribute.extend(der_tlv(0x0C, common_name.as_bytes()));
    let attribute = der_tlv(0x30, &attribute);
    let set = der_tlv(0x31, &attribute);
    der_tlv(0x30, &set)
}

fn test_signing() -> &'static TestSigning {
    static SIGNING: OnceLock<TestSigning> = OnceLock::new();
    SIGNING.get_or_init(|| {
        let (private_key, public_key) =
            crypto::generate_rsa_key_pair(2048).expect("RSA key generation succeeds");
        let name = name_der("test-idp");
        let public_key_der = crypto::public_key_der(&public_key).expect("public key DER");
        let now = Utc::now();
        let input = CertificateInput {
            subject_der: &name,
            issuer_der: &name,
            serial: &[1],
            not_before: now - chrono::Duration::days(1),
            not_after: now + chrono::Duration::days(30),
            public_key_der: &public_key_der,
        };
        let certificate_der = crypto::generate_self_signed_certificate(&input, &private_key)
            .expect("certificate generation succeeds");
        TestSigning {
            certificate_pem: crypto::pem_encode("CERTIFICATE", &certificate_der),
            private_key_pem: crypto::pem_encode(
                "PRIVATE KEY",
                &crypto::private_key_der(&private_key).expect("private key DER"),
            ),
            public_key_pem: crypto::pem_encode("PUBLIC KEY", &public_key_der),
        }
    })
}

pub(crate) fn signing_pems() -> (String, String) {
    let signing = test_signing();
    (
        signing.certificate_pem.clone(),
        signing.private_key_pem.clone(),
    )
}

pub(crate) struct TestApp {
    pub app_id: String,
    pub app_code: String,
    pub client_id: String,
    pub service_url: String,
    pub sp_entity_id: String,
    pub acs_url: String,
    pub slo_url: String,
}

pub(crate) struct TestUser {
    pub user_id: String,
    pub username: String,
    pub session_id: String,
}

pub(crate) struct HostingTestEnv {
    pub pool: PgPool,
    admin_pool: PgPool,
    pub state: AppState,
    pub store: Arc<MemoryOidcClientStore>,
    pub consent: Arc<MemoryConsentService>,
    pub schema: String,
    pub aes_secret: String,
    tracked_keys: Mutex<Vec<String>>,
    jwt_client_ids: Mutex<Vec<String>>,
}

impl HostingTestEnv {
    pub async fn cleanup(self) {
        let mut connection = self.state.redis.clone();
        let tracked_keys = self.tracked_keys.lock().expect("tracked keys lock").clone();
        for key in tracked_keys {
            let _: i64 = redis::cmd("DEL")
                .arg(&key)
                .query_async(&mut connection)
                .await
                .unwrap_or(0);
        }
        let jwt_client_ids = self
            .jwt_client_ids
            .lock()
            .expect("jwt client ids lock")
            .clone();
        for client_id in jwt_client_ids {
            let base_keys = jwt_redis_keys(&client_id, "placeholder");
            let ids: Vec<String> = redis::cmd("SMEMBERS")
                .arg(&base_keys.cid_to_authorizations)
                .query_async(&mut connection)
                .await
                .unwrap_or_default();
            for id in ids {
                let keys = jwt_redis_keys(&client_id, &id);
                for key in [
                    keys.id_to_authorization,
                    keys.uid_to_authorizations,
                    keys.id_to_correlations,
                ] {
                    let _: i64 = redis::cmd("DEL")
                        .arg(&key)
                        .query_async(&mut connection)
                        .await
                        .unwrap_or(0);
                }
            }
            let _: i64 = redis::cmd("DEL")
                .arg(&base_keys.cid_to_authorizations)
                .query_async(&mut connection)
                .await
                .unwrap_or(0);
        }
        let _ = sqlx::query(&format!(
            "DROP SCHEMA IF EXISTS \"{}\" CASCADE",
            self.schema
        ))
        .execute(&self.admin_pool)
        .await;
        self.pool.close().await;
        self.admin_pool.close().await;
    }

    pub fn track_cas_ticket(&self, ticket: &str) {
        let key = format!(
            "brainid:protocol:cas:ticket:{}",
            brainid_support::crypto::sha256_hex(ticket)
        );
        self.tracked_keys
            .lock()
            .expect("tracked keys lock")
            .push(key);
    }

    pub async fn seed_app(&self, kind: &str, require_consent: bool) -> TestApp {
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let app_id = format!("a{suffix}");
        let app_code = format!("c{suffix}");
        let client_id = format!("cli{suffix}");
        let service_url = format!("https://cas-sp.example.com/{suffix}/callback");
        let sp_entity_id = format!("https://sp.example.com/{suffix}");
        let acs_url = format!("{sp_entity_id}/acs");
        let slo_url = format!("{sp_entity_id}/slo");
        let protocol = match kind {
            "cas" => "CAS",
            "saml" => "SAML",
            "jwt" => "JWT",
            "form" => "FORM",
            other => panic!("unsupported protocol kind {other}"),
        };
        sqlx::query(
            "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, template_, authorization_type, is_configured, is_enabled, logout_notification_url, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, 'secret', $5, $5, 'all_access', TRUE, TRUE, 'https://rp.example.com/logout', 'test', 'test', FALSE)",
        )
        .bind(&app_id)
        .bind(format!("Test {app_code}"))
        .bind(&app_code)
        .bind(&client_id)
        .bind(protocol)
        .execute(&self.pool)
        .await
        .expect("insert test app");

        match kind {
            "cas" => {
                let urls = serde_json::to_string(&vec![service_url.clone()]).unwrap();
                sqlx::query(
                    "INSERT INTO brainid_app_cas_config (id_, app_id, service_urls, ticket_time_to_live, pgt_time_to_live, create_by, update_by, is_deleted) VALUES ($1, $2, $3::json, 60000000000, 60000000000, 'test', 'test', FALSE)",
                )
                .bind(format!("cas{suffix}"))
                .bind(&app_id)
                .bind(urls)
                .execute(&self.pool)
                .await
                .expect("insert cas config");
            }
            "saml" => {
                sqlx::query(
                    "INSERT INTO brainid_app_saml_config (id_, app_id, sp_entity_id, acs_url, assertion_time_to_live, sign_assertion, slo_url, require_signed_requests, encrypt_assertion, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, 300000000000, TRUE, $5, FALSE, FALSE, 'test', 'test', FALSE)",
                )
                .bind(format!("sc{suffix}"))
                .bind(&app_id)
                .bind(&sp_entity_id)
                .bind(&acs_url)
                .bind(&slo_url)
                .execute(&self.pool)
                .await
                .expect("insert saml config");
                let signing = test_signing();
                sqlx::query(
                    "INSERT INTO brainid_app_cert (id_, app_id, private_key, public_key, cert_, using_type, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5, 'saml_signing', 'test', 'test', FALSE)",
                )
                .bind(format!("cert{suffix}"))
                .bind(&app_id)
                .bind(&signing.private_key_pem)
                .bind(&signing.public_key_pem)
                .bind(&signing.certificate_pem)
                .execute(&self.pool)
                .await
                .expect("insert saml cert");
            }
            "jwt" => {
                sqlx::query(
                    "INSERT INTO brainid_app_jwt_config (id_, app_id, redirect_url, target_link_url, binding_type, id_token_subject_type, id_token_time_to_live, post_logout_redirect_uri, create_by, update_by, is_deleted) VALUES ($1, $2, 'https://jwt-rp.example.com/redirect', 'https://jwt-rp.example.com/home', 'get', 'USER_ID', 300000000000, 'https://jwt-rp.example.com/out', 'test', 'test', FALSE)",
                )
                .bind(format!("jc{suffix}"))
                .bind(&app_id)
                .execute(&self.pool)
                .await
                .expect("insert jwt config");
                let signing = test_signing();
                sqlx::query(
                    "INSERT INTO brainid_app_cert (id_, app_id, private_key, public_key, using_type, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, 'jwt_encrypt', 'test', 'test', FALSE)",
                )
                .bind(format!("jcert{suffix}"))
                .bind(&app_id)
                .bind(&signing.private_key_pem)
                .bind(&signing.public_key_pem)
                .execute(&self.pool)
                .await
                .expect("insert jwt cert");
                self.jwt_client_ids
                    .lock()
                    .expect("jwt client ids lock")
                    .push(client_id.clone());
            }
            "form" => {
                sqlx::query(
                    "INSERT INTO brainid_app_form_config (id_, app_id, login_url, username_field, password_field, password_encrypt_type, username_encrypt_type, submit_type, other_field, create_by, update_by, is_deleted) VALUES ($1, $2, 'https://form-rp.example.com/login', 'login_name', 'login_pwd', 'BASE64', 'BASE64', 'POST', '[]', 'test', 'test', FALSE)",
                )
                .bind(format!("fc{suffix}"))
                .bind(&app_id)
                .execute(&self.pool)
                .await
                .expect("insert form config");
            }
            _ => {}
        }

        self.consent.insert_app(ConsentAppInfo {
            app_id: app_id.clone(),
            app_code: app_code.clone(),
            app_name: format!("Test {app_code}"),
            app_icon: None,
            enabled: true,
            require_auth_consent: require_consent,
        });

        TestApp {
            app_id,
            app_code,
            client_id,
            service_url,
            sp_entity_id,
            acs_url,
            slo_url,
        }
    }

    pub async fn seed_form_account(
        &self,
        app: &TestApp,
        user_id: &str,
        account: &str,
        plain_password: &str,
    ) {
        let encrypted = crypto::aes_gcm_encrypt(plain_password, &self.aes_secret)
            .expect("encrypt form account password");
        let id = format!("fa{}", uuid::Uuid::new_v4().simple());
        sqlx::query(
            "INSERT INTO brainid_app_account (id_, app_id, user_id, account_, password_, default_, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5, TRUE, 'test', 'test', FALSE)",
        )
        .bind(id)
        .bind(&app.app_id)
        .bind(user_id)
        .bind(account)
        .bind(encrypted)
        .execute(&self.pool)
        .await
        .expect("insert form app account");
    }

    pub async fn seed_user(&self, need_change_password: bool) -> TestUser {
        let suffix = uuid::Uuid::new_v4().simple().to_string();
        let user_id = format!("u{suffix}");
        let username = format!("un{suffix}");
        let session_id = format!("s{suffix}");
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, password_, data_origin, create_by, update_by, status_, need_change_password, user_type, is_deleted) VALUES ($1, $2, 'hash', 'manual', 'test', 'test', 'enabled', $3, 'user', FALSE)",
        )
        .bind(&user_id)
        .bind(&username)
        .bind(need_change_password)
        .execute(&self.pool)
        .await
        .expect("insert test user");
        TestUser {
            user_id,
            username,
            session_id,
        }
    }

    pub async fn seed_session(
        &self,
        session_id: &str,
        user_id: &str,
        username: &str,
        provider_type: &str,
        need_change_password: bool,
    ) {
        let now = Utc::now();
        let attributes = BTreeMap::from([(
            "brainid.auth.authentication".to_string(),
            serde_json::json!({
                "authenticated": true,
                "userId": user_id,
                "username": username,
                "needChangePassword": need_change_password,
                "providerType": provider_type,
                "authenticationTime": now.to_rfc3339(),
            }),
        )]);
        self.store
            .save_session(
                session_id,
                &SessionToSave {
                    creation_time: now,
                    last_accessed_time: now,
                    max_inactive_interval_seconds: 1800,
                    attributes: &attributes,
                    principal_username: Some(username),
                },
            )
            .await
            .expect("save session");
    }

    pub async fn set_session_need_change_password(&self, session_id: &str, value: bool) {
        let session = self
            .store
            .load_session(session_id)
            .await
            .unwrap()
            .expect("session exists");
        let mut authentication = session
            .attributes
            .get("brainid.auth.authentication")
            .cloned()
            .expect("authentication attribute");
        authentication["needChangePassword"] = serde_json::Value::Bool(value);
        let mut attributes = session.attributes.clone();
        attributes.insert("brainid.auth.authentication".to_string(), authentication);
        self.store
            .save_session(
                session_id,
                &SessionToSave {
                    creation_time: session.creation_time,
                    last_accessed_time: Utc::now(),
                    max_inactive_interval_seconds: session.max_inactive_interval_seconds,
                    attributes: &attributes,
                    principal_username: Some("test"),
                },
            )
            .await
            .expect("update session authentication");
    }

    pub async fn saved_redirect(&self, session_id: &str) -> Option<SavedRedirect> {
        let session = self.store.load_session(session_id).await.unwrap()?;
        let value = session
            .attributes
            .get(BRAINID_SECURITY_SAVED_REDIRECT)?
            .clone();
        Some(serde_json::from_value(value).expect("valid SavedRedirect json"))
    }
}

pub(crate) fn session_headers(session_id: &str) -> HeaderMap {
    let mut headers = HeaderMap::new();
    headers.insert(
        header::COOKIE,
        HeaderValue::from_str(&format!("{}={session_id}", web::SESSION_COOKIE_NAME))
            .expect("cookie header"),
    );
    headers.insert(header::ACCEPT, HeaderValue::from_static("text/html"));
    headers
}

pub(crate) fn location(response: &Response) -> Option<String> {
    response
        .headers()
        .get(header::LOCATION)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string)
}

pub(crate) fn reset_password_location() -> String {
    format!(
        "{}/reset-password",
        crate::auth_public_base_url().trim_end_matches('/')
    )
}

pub(crate) async fn body_string(response: Response) -> String {
    let bytes = axum::body::to_bytes(response.into_body(), usize::MAX)
        .await
        .expect("read body");
    String::from_utf8(bytes.to_vec()).expect("utf8 body")
}

pub(crate) async fn setup_env() -> Option<HostingTestEnv> {
    let url = std::env::var("BRAINID_TEST_DATABASE_URL")
        .ok()
        .filter(|value| !value.is_empty())?;
    let options: PgConnectOptions = url.parse().expect("valid test database URL");
    let admin_pool = PgPoolOptions::new()
        .max_connections(2)
        .connect_with(options.clone())
        .await
        .expect("connect to test database");
    let schema = format!("brainid_proto_host_test_{}", uuid::Uuid::new_v4().simple());
    sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
        .execute(&admin_pool)
        .await
        .expect("create test schema");
    let pool = PgPoolOptions::new()
        .max_connections(8)
        .connect_with(options.options([("search_path", format!("{schema},public"))]))
        .await
        .expect("connect to test schema");
    brainid_core::migrations::migrate(&pool)
        .await
        .expect("apply test migrations");

    let redis_url = std::env::var("BRAINID_TEST_REDIS_URL")
        .ok()
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| "redis://127.0.0.1:6379/15".to_string());
    let redis_client = redis::Client::open(redis_url.as_str()).expect("redis client");
    let redis = redis_client
        .get_connection_manager()
        .await
        .expect("redis connection manager");

    let store = Arc::new(MemoryOidcClientStore::new());
    let consent = Arc::new(MemoryConsentService::new());
    let protocol_session_limiter = Arc::new(protocol_support::AnonymousSessionLimiter::new(
        redis.clone(),
    ));
    let aes_secret = crypto::generate_aes_key();
    sqlx::query(
        "INSERT INTO brainid_setting (id_, name_, value_, create_by, update_by, is_deleted) VALUES ($1, 'security.aes_secret', $2, 'test', 'test', FALSE)",
    )
    .bind(format!("set{}", uuid::Uuid::new_v4().simple()))
    .bind(&aes_secret)
    .execute(&pool)
    .await
    .expect("seed isolated aes_secret setting");

    let state = AppState {
        pool: pool.clone(),
        redis: redis.clone(),
        saml_replay: Arc::new(brainid_protocol_saml::replay::InMemorySamlReplayCache::new()),
        oidc_client: OidcClientState::new(store.clone()),
        rabbitmq: None,
        audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
        protocol_session_limiter,
        consent: consent.clone(),
    };
    Some(HostingTestEnv {
        pool,
        admin_pool,
        state,
        store,
        consent,
        schema,
        aes_secret,
        tracked_keys: Mutex::new(Vec::new()),
        jwt_client_ids: Mutex::new(Vec::new()),
    })
}
