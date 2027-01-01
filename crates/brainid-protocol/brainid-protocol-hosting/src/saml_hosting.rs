use std::sync::{Arc, OnceLock};
use std::time::Duration as StdDuration;

use axum::extract::{Path, Request, State};
use axum::http::{Method, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_not_config_exception, app_not_exist_exception,
};
use brainid_application_saml::SamlProtocolConfig;
use brainid_audit::enums::EventStatus;
use brainid_audit::event::types::EventType;
use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};
use brainid_core::security::session_termination::hash_session_id;
use brainid_protocol_core::ProtocolUser;
use brainid_protocol_saml::constant::{
    MAX_FUTURE_SECONDS, MAX_PAST_SECONDS, REPLAY_TTL_SECONDS, SAML_PROTOCOL_CACHE_PREFIX,
};
use brainid_protocol_saml::credentials::SamlSigningCredentials;
use brainid_protocol_saml::decoder::{SamlAuthnRequestDecoder, SamlLogoutMessageDecoder};
use brainid_protocol_saml::endpoint::render_post_redirect_page;
use brainid_protocol_saml::error::SamlAuthenticationException;
use brainid_protocol_saml::logout_message::SamlLogoutMessageGenerator;
use brainid_protocol_saml::message::SamlAuthnRequest;
use brainid_protocol_saml::metadata::SamlMetadataGenerator;
use brainid_protocol_saml::redirect::SamlRedirectBinding;
use brainid_protocol_saml::replay::SamlReplayCache;
use brainid_protocol_saml::request::SamlHttpRequest;
use brainid_protocol_saml::response_generator::SamlResponseGenerator;
use brainid_protocol_saml::urls::SamlEndpointUrls;
use brainid_protocol_saml::user::SamlUser;
use brainid_protocol_saml::validator::SamlRequestValidator;
use brainid_support::crypto::sha256_hex;
use brainid_support::i18n::Messages;
use chrono::{Local, TimeZone, Utc};
use sqlx::{PgPool, Row};
use tokio::sync::Semaphore;

use crate::AppState;
use crate::authentication::auth_login_url;
use crate::cas_hosting::redirect_response;
use crate::error::ApiError;
use crate::protocol_support::{
    ProtocolRequest, has_text, html_response, protocol_unauthorized_response,
    response_with_content_type,
};
use crate::session::delete_session;

const SAML_BLOCKING_CONCURRENCY: usize = 8;

static SAML_BLOCKING_SEMAPHORE: OnceLock<Arc<Semaphore>> = OnceLock::new();

fn saml_blocking_semaphore() -> Arc<Semaphore> {
    SAML_BLOCKING_SEMAPHORE
        .get_or_init(|| Arc::new(Semaphore::new(SAML_BLOCKING_CONCURRENCY)))
        .clone()
}

/// Runs CPU-heavy SAML inflate/XML parsing/canonicalization work off the Tokio worker pool,
/// bounded by a process-wide semaphore so concurrent unauthenticated requests cannot exhaust
/// blocking threads.
pub(crate) async fn run_saml_blocking<F, T>(work: F) -> Result<T, ApiError>
where
    F: FnOnce() -> T + Send + 'static,
    T: Send + 'static,
{
    let permit = saml_blocking_semaphore()
        .acquire_owned()
        .await
        .map_err(|_| {
            ApiError::rejection(
                StatusCode::SERVICE_UNAVAILABLE,
                Messages::get0("error.protocol.saml.processing_failed"),
            )
        })?;
    match tokio::task::spawn_blocking(move || {
        let _permit = permit;
        work()
    })
    .await
    {
        Ok(value) => Ok(value),
        Err(_) => Err(ApiError::rejection(
            StatusCode::INTERNAL_SERVER_ERROR,
            Messages::get0("error.protocol.saml.processing_failed"),
        )),
    }
}

pub struct RedisSamlReplayCache {
    redis_url: String,
}

impl RedisSamlReplayCache {
    pub fn new(redis_url: impl Into<String>) -> Self {
        Self {
            redis_url: redis_url.into(),
        }
    }
}

pub fn saml_replay_key(app_id: &str, request_id: &str) -> String {
    format!(
        "brainid:{SAML_PROTOCOL_CACHE_PREFIX}replay:{}",
        sha256_hex(format!("{app_id}:{request_id}"))
    )
}

fn saml_duration_from_db(value: Option<i64>) -> Option<chrono::Duration> {
    value.map(chrono::Duration::nanoseconds)
}

impl SamlReplayCache for RedisSamlReplayCache {
    fn mark_processed(&self, app_id: &str, request_id: &str) -> bool {
        let key = saml_replay_key(app_id, request_id);
        let mark = || -> Result<bool, redis::RedisError> {
            let client = redis::Client::open(self.redis_url.as_str())?;
            let mut connection =
                client.get_connection_with_timeout(StdDuration::from_millis(500))?;
            let result: Option<String> = redis::cmd("SET")
                .arg(&key)
                .arg("1")
                .arg("NX")
                .arg("EX")
                .arg(REPLAY_TTL_SECONDS)
                .query(&mut connection)?;
            Ok(result.is_some())
        };
        match mark() {
            Ok(value) => value,
            Err(error) => {
                // Fail closed: a replay cache that is unavailable must not let a request
                // through, and must not silently fall back to per-process state.
                tracing::warn!(
                    error = %error,
                    app_id,
                    "{}",
                    Messages::get(
                        "log.protocol.saml.replay_cache_unavailable",
                        &[error.to_string()]
                    )
                );
                false
            }
        }
    }
}

fn parse_saml_name_id_format(raw: &str) -> Option<SamlNameIdFormat> {
    SamlNameIdFormat::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "UNSPECIFIED" => Some(SamlNameIdFormat::Unspecified),
        "EMAIL" => Some(SamlNameIdFormat::Email),
        "PERSISTENT" => Some(SamlNameIdFormat::Persistent),
        _ => None,
    })
}

fn parse_saml_name_id_value_type(raw: &str) -> Option<SamlNameIdValueType> {
    SamlNameIdValueType::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "USERNAME" => Some(SamlNameIdValueType::Username),
        "EMAIL" => Some(SamlNameIdValueType::Email),
        "USER_ID" => Some(SamlNameIdValueType::UserId),
        _ => None,
    })
}

/// Decrypts a certificate private key stored with the versioned envelope (or legacy plaintext)
/// and lazily migrates legacy plaintext values to encrypted storage. Shared with JWT hosting.
pub(crate) async fn decrypt_cert_private_key(
    pool: &PgPool,
    cert_id: &str,
    stored: &str,
) -> Result<String, ApiError> {
    if stored.trim().is_empty() {
        return Ok(String::new());
    }
    let db_key: Option<String> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = 'security.aes_secret' AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .fetch_optional(pool)
    .await
    .map_err(|error| {
        ApiError::from(brainid_support::exception::BrainIdException::new(
            error.to_string(),
        ))
    })?;
    let db_key = db_key.filter(|value| !value.trim().is_empty());
    let master_key = match brainid_support::crypto::external_master_key() {
        Ok(Some(key)) => Some(key),
        Ok(None) => db_key,
        Err(_) => {
            return Err(ApiError::from(
                brainid_support::exception::BrainIdException::new(Messages::get0(
                    "error.support.crypto.master_key_invalid",
                )),
            ));
        }
    };
    let plaintext =
        brainid_support::crypto::decrypt_private_key_at_rest(stored, master_key.as_deref())
            .map_err(|_| {
                ApiError::from(brainid_support::exception::BrainIdException::new(
                    Messages::get0("error.support.crypto.decryption_failed"),
                ))
            })?;
    if brainid_support::crypto::private_key_needs_upgrade(stored)
        && let Some(master_key) = master_key.as_deref()
        && let Ok(encrypted) = brainid_support::crypto::encrypt_at_rest(stored, Some(master_key))
    {
        let updated = sqlx::query(
            "UPDATE brainid_app_cert SET private_key = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND private_key = $3",
        )
        .bind(cert_id)
        .bind(&encrypted)
        .bind(stored)
        .execute(pool)
        .await;
        if let Err(error) = updated {
            tracing::warn!(
                %error,
                "{}",
                Messages::get0("log.protocol.saml.cert_migration_failed")
            );
        }
    }
    Ok(plaintext)
}

pub async fn load_saml_config(
    pool: &PgPool,
    app_code: &str,
) -> Result<Option<SamlProtocolConfig>, ApiError> {
    let row = sqlx::query(
        "SELECT a.id_, a.name_, a.code_, a.client_id, a.client_secret, a.template_, a.is_configured, a.logout_notification_url, sc.sp_entity_id, sc.acs_url, sc.name_id_format, sc.name_id_value_type, sc.assertion_time_to_live, sc.sign_assertion, sc.slo_url, sc.sp_signing_certificate, sc.require_signed_requests, sc.encrypt_assertion, sc.sp_encryption_certificate FROM brainid_app a JOIN brainid_app_saml_config sc ON sc.app_id = a.id_ AND (sc.is_deleted IS NULL OR sc.is_deleted = FALSE) WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1",
    )
    .bind(app_code)
    .fetch_optional(pool)
    .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let logout_notification_url: Option<String> = row.try_get("logout_notification_url")?;
    if !logout_notification_url.is_some_and(|value| !value.trim().is_empty()) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let app_id: String = row.try_get("id_")?;
    let cert = sqlx::query(
        "SELECT id_, private_key, cert_ FROM brainid_app_cert WHERE app_id = $1 AND using_type = 'saml_signing' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&app_id)
    .fetch_optional(pool)
    .await?;
    let Some(cert) = cert else {
        return Err(ApiError::from(app_cert_not_exist_exception()));
    };
    let cert_id: Option<String> = cert.try_get("id_")?;
    let stored_private_key: Option<String> = cert.try_get("private_key")?;
    let signing_private_key = decrypt_cert_private_key(
        pool,
        cert_id.as_deref().unwrap_or_default(),
        stored_private_key.as_deref().unwrap_or_default(),
    )
    .await?;
    let name_id_format: Option<String> = row.try_get("name_id_format")?;
    let name_id_value_type: Option<String> = row.try_get("name_id_value_type")?;
    let assertion_ttl: Option<i64> = row.try_get("assertion_time_to_live")?;
    let config = SamlProtocolConfig {
        app_id,
        app_name: row
            .try_get::<Option<String>, _>("name_")?
            .unwrap_or_default(),
        client_id: row
            .try_get::<Option<String>, _>("client_id")?
            .unwrap_or_default(),
        client_secret: row
            .try_get::<Option<String>, _>("client_secret")?
            .unwrap_or_default(),
        app_code: row
            .try_get::<Option<String>, _>("code_")?
            .unwrap_or_default(),
        app_template: row
            .try_get::<Option<String>, _>("template_")?
            .unwrap_or_default(),
        sp_entity_id: row.try_get("sp_entity_id")?,
        acs_url: row.try_get("acs_url")?,
        name_id_format: name_id_format
            .as_deref()
            .and_then(parse_saml_name_id_format),
        name_id_value_type: name_id_value_type
            .as_deref()
            .and_then(parse_saml_name_id_value_type),
        assertion_time_to_live: saml_duration_from_db(assertion_ttl),
        sign_assertion: row.try_get("sign_assertion")?,
        slo_url: row.try_get("slo_url")?,
        sp_signing_certificate: row.try_get("sp_signing_certificate")?,
        require_signed_requests: row.try_get("require_signed_requests")?,
        encrypt_assertion: row.try_get("encrypt_assertion")?,
        sp_encryption_certificate: row.try_get("sp_encryption_certificate")?,
        signing_private_key: Some(signing_private_key),
        signing_certificate: cert.try_get("cert_")?,
        configured: row.try_get("is_configured")?,
    };
    Ok(Some(config))
}

fn saml_error_response(
    _error: &SamlAuthenticationException,
    request: &ProtocolRequest,
) -> Response {
    crate::error::send_error_response(StatusCode::BAD_REQUEST, &request.path, request.is_html())
}

async fn validate_saml_authn_request(
    state: &AppState,
    config: &SamlProtocolConfig,
    urls: &SamlEndpointUrls,
    authn_request: &SamlAuthnRequest,
) -> Result<(), SamlAuthenticationException> {
    let replay = state.saml_replay.clone();
    let config = config.clone();
    let urls = urls.clone();
    let authn_request = authn_request.clone();
    match run_saml_blocking(move || {
        SamlRequestValidator::new(replay).validate(&authn_request, &config, &urls)
    })
    .await
    {
        Ok(result) => result,
        Err(_) => Err(SamlAuthenticationException::initialization_failed()),
    }
}

async fn validate_saml_authn_request_checks(
    state: &AppState,
    config: &SamlProtocolConfig,
    urls: &SamlEndpointUrls,
    authn_request: &SamlAuthnRequest,
) -> Result<(), SamlAuthenticationException> {
    let replay = state.saml_replay.clone();
    let config = config.clone();
    let urls = urls.clone();
    let authn_request = authn_request.clone();
    match run_saml_blocking(move || {
        SamlRequestValidator::new(replay).validate_checks(&authn_request, &config, &urls)
    })
    .await
    {
        Ok(result) => result,
        Err(_) => Err(SamlAuthenticationException::initialization_failed()),
    }
}

fn force_authn_requires_reauthentication(
    authn_request: &SamlAuthnRequest,
    login_time: Option<chrono::NaiveDateTime>,
    now: chrono::DateTime<Utc>,
) -> bool {
    if !authn_request.force_authn {
        return false;
    }
    let Some(issue_instant) = authn_request.issue_instant else {
        return false;
    };
    if issue_instant < now - chrono::Duration::seconds(MAX_PAST_SECONDS)
        || issue_instant > now + chrono::Duration::seconds(MAX_FUTURE_SECONDS)
    {
        return false;
    }
    let Some(login_time) = login_time else {
        return true;
    };
    let Some(login_instant) = Local.from_local_datetime(&login_time).earliest() else {
        return true;
    };
    let login_instant = login_instant.with_timezone(&Utc);
    login_instant + chrono::Duration::seconds(MAX_FUTURE_SECONDS) < issue_instant
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum SamlSsoSessionDecision {
    Proceed,
    RequireAuthentication,
    NoPassive,
}

fn saml_sso_session_decision(
    authn_request: &SamlAuthnRequest,
    has_session: bool,
    login_time: Option<chrono::NaiveDateTime>,
    now: chrono::DateTime<Utc>,
) -> SamlSsoSessionDecision {
    if !has_session {
        return if authn_request.is_passive {
            SamlSsoSessionDecision::NoPassive
        } else {
            SamlSsoSessionDecision::RequireAuthentication
        };
    }
    if force_authn_requires_reauthentication(authn_request, login_time, now) {
        if authn_request.is_passive {
            SamlSsoSessionDecision::NoPassive
        } else {
            SamlSsoSessionDecision::RequireAuthentication
        }
    } else {
        SamlSsoSessionDecision::Proceed
    }
}

fn saml_no_passive_response(
    config: &SamlProtocolConfig,
    authn_request: &SamlAuthnRequest,
    urls: &SamlEndpointUrls,
    request: &ProtocolRequest,
) -> Response {
    match SamlResponseGenerator::new().generate_no_passive(config, authn_request, urls) {
        Ok(response) => html_response(render_post_redirect_page(
            &response.acs_url,
            &response.saml_response_base64,
            response.relay_state.as_deref(),
            &uuid::Uuid::new_v4().to_string(),
        )),
        Err(error) => {
            log_saml_error("log.protocol.saml.authn_request_failed", &error);
            saml_error_response(&error, request)
        }
    }
}

fn log_saml_error(key: &str, error: &SamlAuthenticationException) {
    tracing::info!(
        "{}",
        Messages::get(
            key,
            &[error.code().to_string(), error.message().to_string()]
        )
    );
}

fn saml_user_from_protocol_user(user: &ProtocolUser) -> SamlUser {
    SamlUser {
        id: user.id.clone(),
        username: user.username.clone(),
        email: user.email.clone(),
        phone: user.phone.clone(),
        full_name: user.full_name.clone(),
        nick_name: user.nick_name.clone(),
    }
}

fn matches_current_user(
    config: &SamlProtocolConfig,
    user: &ProtocolUser,
    name_id: Option<&str>,
) -> bool {
    let value_type = config
        .name_id_value_type
        .unwrap_or(SamlNameIdValueType::Username);
    let expected = match value_type {
        SamlNameIdValueType::Username => Some(user.username.as_str()),
        SamlNameIdValueType::Email => user.email.as_deref(),
        SamlNameIdValueType::UserId => Some(user.id.as_str()),
    };
    expected
        .filter(|value| !value.trim().is_empty())
        .is_some_and(|expected| name_id == Some(expected))
}

fn saml_http_request(request: &ProtocolRequest) -> SamlHttpRequest {
    SamlHttpRequest::from_parts(
        request.method.as_str(),
        request.query.as_deref(),
        request.parameters.clone(),
    )
}

pub async fn saml_metadata_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
) -> Response {
    match saml_metadata_inner(&state, &app_code).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn saml_metadata_inner(state: &AppState, app_code: &str) -> Result<Response, ApiError> {
    let Some(config) = load_saml_config(&state.pool, app_code).await? else {
        return Err(ApiError::from(app_not_exist_exception()));
    };
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
    match SamlMetadataGenerator.generate(&config, &urls) {
        Ok(metadata) => Ok(response_with_content_type(
            StatusCode::OK,
            Some("application/samlmetadata+xml;charset=UTF-8"),
            metadata,
        )),
        Err(error) => Ok(ApiError::bad_request(error.message().to_string()).into_response()),
    }
}

pub async fn saml_sso_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match saml_sso_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn saml_sso_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_saml_config(&state.pool, app_code).await? else {
        return Err(ApiError::from(app_not_exist_exception()));
    };
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    if let Some(session_user) = session_user.as_ref()
        && !crate::cas_hosting::has_application_access(state, &session_user.user.id, app_code)
            .await?
    {
        return Err(ApiError::forbidden(Messages::get0(
            "error.communal.app.access_denied",
        )));
    }
    let audit_target = crate::protocol_audit::application_target(&config.app_id, &config.app_name);
    let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
    let http_request = saml_http_request(&request);
    let idp_initiated =
        request.method == Method::GET && !has_text(request.parameter("SAMLRequest"));
    let authn_request = if idp_initiated {
        SamlAuthnRequest {
            relay_state: request.parameter("RelayState").map(str::to_string),
            ..SamlAuthnRequest::default()
        }
    } else {
        let decode_config = config.clone();
        let decode_request = http_request.clone();
        let decode_result = run_saml_blocking(move || {
            SamlAuthnRequestDecoder::new().decode(&decode_request, &decode_config)
        })
        .await?;
        match decode_result {
            Ok(authn_request) => authn_request,
            Err(error) => {
                if let Some(session_user) = session_user.as_ref() {
                    log_saml_error("log.protocol.saml.authn_request_failed", &error);
                    crate::protocol_audit::publish_protocol_authentication(
                        state,
                        &request.headers,
                        EventType::AppSso,
                        EventStatus::Fail,
                        audit_target.clone(),
                        &crate::protocol_audit::actor_from_session_user(session_user),
                    );
                    return Ok(saml_error_response(&error, &request));
                }
                return Ok(protocol_unauthorized_response(
                    state,
                    &request.headers,
                    &request.unauthorized_context(),
                )
                .await);
            }
        }
    };
    let decision = saml_sso_session_decision(
        &authn_request,
        session_user.is_some(),
        session_user
            .as_ref()
            .and_then(|session_user| session_user.login_time),
        Utc::now(),
    );
    if decision == SamlSsoSessionDecision::NoPassive {
        if let Err(error) = validate_saml_authn_request(state, &config, &urls, &authn_request).await
        {
            log_saml_error("log.protocol.saml.authn_request_failed", &error);
            if let Some(session_user) = session_user.as_ref() {
                crate::protocol_audit::publish_protocol_authentication(
                    state,
                    &request.headers,
                    EventType::AppSso,
                    EventStatus::Fail,
                    audit_target.clone(),
                    &crate::protocol_audit::actor_from_session_user(session_user),
                );
            }
            return Ok(saml_error_response(&error, &request));
        }
        return Ok(saml_no_passive_response(
            &config,
            &authn_request,
            &urls,
            &request,
        ));
    }
    let Some(session_user) = session_user else {
        return Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await);
    };
    let audit_actor = crate::protocol_audit::actor_from_session_user(&session_user);
    if decision == SamlSsoSessionDecision::RequireAuthentication {
        return Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await);
    }
    if session_user.need_change_password {
        return Ok(
            crate::protocol_support::protocol_password_reset_required_response(
                state,
                &request.headers,
                &request.unauthorized_context(),
            )
            .await,
        );
    }
    if !idp_initiated {
        let validation =
            validate_saml_authn_request_checks(state, &config, &urls, &authn_request).await;
        if let Err(error) = validation {
            log_saml_error("log.protocol.saml.authn_request_failed", &error);
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                EventStatus::Fail,
                audit_target.clone(),
                &audit_actor,
            );
            return Ok(saml_error_response(&error, &request));
        }
    }
    let gate = crate::consent::enforce_consent_gate(
        state.consent.as_ref(),
        crate::consent::ConsentGateRequest {
            app_id: &config.app_id,
            app_code,
            protocol: crate::consent::ConsentProtocol::Saml,
            scopes: &[],
            user_id: &session_user.user.id,
            resume: request.resume_request(),
            redirect_uri: None,
            state: None,
            prompt_none: false,
            force_consent: false,
            auth_public_base_url: &crate::auth_public_base_url(),
        },
    )
    .await
    .map_err(ApiError::from)?;
    match gate {
        crate::consent::ConsentGateOutcome::Proceed => {}
        crate::consent::ConsentGateOutcome::Redirect { url, .. } => {
            return Ok(redirect_response(url));
        }
        crate::consent::ConsentGateOutcome::ConsentRequired => {
            return Err(ApiError::rejection(
                StatusCode::INTERNAL_SERVER_ERROR,
                Messages::get0("error.auth.consent.save_failed"),
            ));
        }
    }
    if !idp_initiated {
        let validation = validate_saml_authn_request(state, &config, &urls, &authn_request).await;
        if let Err(error) = validation {
            log_saml_error("log.protocol.saml.authn_request_failed", &error);
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                EventStatus::Fail,
                audit_target.clone(),
                &audit_actor,
            );
            return Ok(saml_error_response(&error, &request));
        }
    }
    let session_hash = hash_session_id(&session_user.session_id);
    let saml_user = saml_user_from_protocol_user(&session_user.user);
    let response = match SamlResponseGenerator::new().generate(
        &config,
        &saml_user,
        &authn_request,
        &session_hash,
        &urls,
    ) {
        Ok(response) => response,
        Err(error) => {
            log_saml_error("log.protocol.saml.authn_request_failed", &error);
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                EventStatus::Fail,
                audit_target.clone(),
                &audit_actor,
            );
            return Ok(saml_error_response(&error, &request));
        }
    };
    crate::protocol_audit::publish_protocol_authentication(
        state,
        &request.headers,
        EventType::AppSso,
        EventStatus::Success,
        audit_target,
        &audit_actor,
    );
    crate::logout_notification::register_session_application(
        state,
        &session_user.session_id,
        &config.app_id,
        &session_user.user.id,
        "saml",
    )
    .await;
    tracing::info!(
        "{}",
        Messages::get(
            "log.protocol.saml.response_issued",
            std::slice::from_ref(&config.app_name),
        )
    );
    let html = render_post_redirect_page(
        &response.acs_url,
        &response.saml_response_base64,
        response.relay_state.as_deref(),
        &uuid::Uuid::new_v4().to_string(),
    );
    Ok(html_response(html))
}

pub async fn saml_slo_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match saml_slo_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn saml_slo_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_saml_config(&state.pool, app_code).await? else {
        return Err(ApiError::from(app_not_exist_exception()));
    };
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let http_request = saml_http_request(&request);
    let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
    if has_text(request.parameter("SAMLResponse")) {
        let decode_config = config.clone();
        let decode_request = http_request.clone();
        let decode_urls = urls.clone();
        let replay = state.saml_replay.clone();
        let decoded = run_saml_blocking(move || {
            SamlLogoutMessageDecoder::new(replay).decode_logout_response(
                &decode_request,
                &decode_config,
                &decode_urls,
            )
        })
        .await?;
        return match decoded {
            Ok(logout_response) => {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.protocol.saml.logout_response_received",
                        std::slice::from_ref(&logout_response.issuer),
                    )
                );
                Ok(redirect_response(auth_login_url(
                    &crate::auth_public_base_url(),
                )))
            }
            Err(error) => {
                log_saml_error("log.protocol.saml.logout_request_failed", &error);
                Ok(saml_error_response(&error, &request))
            }
        };
    }
    if !has_text(request.parameter("SAMLRequest")) {
        return Ok(saml_error_response(
            &SamlAuthenticationException::invalid_request(),
            &request,
        ));
    }
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    let decode_config = config.clone();
    let decode_request = http_request.clone();
    let decode_urls = urls.clone();
    let replay = state.saml_replay.clone();
    let decoded = run_saml_blocking(move || {
        SamlLogoutMessageDecoder::new(replay).decode_logout_request(
            &decode_request,
            &decode_config,
            &decode_urls,
        )
    })
    .await?;
    let logout_request = match decoded {
        Ok(logout_request) => logout_request,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    let response_xml = match SamlLogoutMessageGenerator.generate_logout_response(
        &config,
        Some(&logout_request.id),
        &urls,
    ) {
        Ok(response_xml) => response_xml,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    let credentials = match SamlSigningCredentials::create_cached(&config) {
        Ok(credentials) => credentials,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    let redirect_url = match SamlRedirectBinding::encode_signed_redirect(
        config.slo_url.as_deref().unwrap_or_default(),
        "SAMLResponse",
        &response_xml,
        logout_request.relay_state.as_deref(),
        credentials.as_ref(),
    ) {
        Ok(redirect_url) => redirect_url,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    if let Some(session_user) = session_user.as_ref()
        && !matches_current_user(
            &config,
            &session_user.user,
            logout_request.name_id.as_deref(),
        )
    {
        let error = SamlAuthenticationException::invalid_name_id();
        log_saml_error("log.protocol.saml.logout_request_failed", &error);
        return Ok(saml_error_response(&error, &request));
    }
    if let Some(session_user) = session_user.as_ref() {
        crate::protocol_audit::publish_protocol_authentication(
            state,
            &request.headers,
            EventType::AppSlo,
            EventStatus::Success,
            crate::protocol_audit::application_target(&config.app_id, &config.app_name),
            &crate::protocol_audit::actor_from_session_user(session_user),
        );
        crate::logout_notification::terminate_central_session(
            state,
            &session_user.session_id,
            &session_user.username,
        )
        .await;
        delete_session(state, &session_user.session_id, &session_user.username).await?;
    }
    Ok(crate::protocol_support::logout_redirect_response(
        redirect_url,
        session_user.is_some(),
    ))
}

pub async fn saml_slo_init_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match saml_slo_init_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn saml_slo_init_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_saml_config(&state.pool, app_code).await? else {
        return Err(ApiError::from(app_not_exist_exception()));
    };
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    if request.method == Method::GET {
        return Ok(crate::protocol_support::logout_confirmation_response(
            &request.path,
            request.query.as_deref(),
            &request.headers,
        ));
    }
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    if let Some(session_user) = session_user.as_ref()
        && !crate::cas_hosting::has_application_access(state, &session_user.user.id, app_code)
            .await?
    {
        return Err(ApiError::forbidden(Messages::get0(
            "error.communal.app.access_denied",
        )));
    }
    let Some(session_user) = session_user else {
        return Ok(crate::error::send_error_response(
            StatusCode::UNAUTHORIZED,
            &request.path,
            request.is_html(),
        ));
    };
    let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
    let saml_user = saml_user_from_protocol_user(&session_user.user);
    let request_xml =
        match SamlLogoutMessageGenerator.generate_logout_request(&config, &saml_user, &urls) {
            Ok(request_xml) => request_xml,
            Err(error) => {
                log_saml_error("log.protocol.saml.logout_request_failed", &error);
                return Ok(saml_error_response(&error, &request));
            }
        };
    let credentials = match SamlSigningCredentials::create_cached(&config) {
        Ok(credentials) => credentials,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    let redirect_url = match SamlRedirectBinding::encode_signed_redirect(
        config.slo_url.as_deref().unwrap_or_default(),
        "SAMLRequest",
        &request_xml,
        None,
        credentials.as_ref(),
    ) {
        Ok(redirect_url) => redirect_url,
        Err(error) => {
            log_saml_error("log.protocol.saml.logout_request_failed", &error);
            return Ok(saml_error_response(&error, &request));
        }
    };
    {
        crate::protocol_audit::publish_protocol_authentication(
            state,
            &request.headers,
            EventType::AppSlo,
            EventStatus::Success,
            crate::protocol_audit::application_target(&config.app_id, &config.app_name),
            &crate::protocol_audit::actor_from_session_user(&session_user),
        );
        crate::logout_notification::terminate_central_session(
            state,
            &session_user.session_id,
            &session_user.username,
        )
        .await;
        delete_session(state, &session_user.session_id, &session_user.username).await?;
    }
    Ok(crate::protocol_support::logout_redirect_response(
        redirect_url,
        true,
    ))
}

#[cfg(test)]
mod tests {
    use std::sync::OnceLock;

    use crate::consent::ConsentService;
    use crate::oidc_client::OidcClientStore;
    use axum::http::header;
    use base64::Engine;
    use base64::engine::general_purpose::STANDARD;
    use brainid_support::crypto::{self, CertificateInput};

    use super::*;

    fn protocol_user() -> ProtocolUser {
        ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            email: Some("alice@example.com".to_string()),
            ..ProtocolUser::default()
        }
    }

    fn saml_config(value_type: Option<SamlNameIdValueType>) -> SamlProtocolConfig {
        SamlProtocolConfig {
            name_id_value_type: value_type,
            ..SamlProtocolConfig::default()
        }
    }

    struct TestSigning {
        certificate_pem: String,
        private_key_pem: String,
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
            let name = name_der("idp");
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
            }
        })
    }

    fn no_passive_config() -> SamlProtocolConfig {
        let signing = test_signing();
        SamlProtocolConfig {
            app_code: "app-code".to_string(),
            sp_entity_id: Some("https://sp.example.com".to_string()),
            acs_url: Some("https://sp.example.com/acs".to_string()),
            signing_certificate: Some(signing.certificate_pem.clone()),
            signing_private_key: Some(signing.private_key_pem.clone()),
            ..SamlProtocolConfig::default()
        }
    }

    fn local_login(at: chrono::DateTime<Utc>) -> chrono::NaiveDateTime {
        at.with_timezone(&Local).naive_local()
    }

    #[test]
    fn replay_cache_key_matches_legacy_layout() {
        assert_eq!(
            saml_replay_key("app-id", "request-id"),
            format!(
                "brainid:protocol:saml:replay:{}",
                sha256_hex("app-id:request-id")
            )
        );
    }

    #[test]
    fn reads_saml_config_ttl_as_hibernate_nanoseconds() {
        assert_eq!(
            saml_duration_from_db(Some(300_000_000_000)),
            Some(chrono::Duration::seconds(300))
        );
        assert_eq!(saml_duration_from_db(None), None);
    }

    #[test]
    fn converts_protocol_user_to_saml_user() {
        let user = ProtocolUser {
            full_name: Some("Alice Example".to_string()),
            ..protocol_user()
        };
        let saml_user = saml_user_from_protocol_user(&user);
        assert_eq!(saml_user.id, "user-id");
        assert_eq!(saml_user.username, "alice");
        assert_eq!(saml_user.email.as_deref(), Some("alice@example.com"));
        assert_eq!(saml_user.full_name.as_deref(), Some("Alice Example"));
        assert!(saml_user.phone.is_none());
    }

    #[test]
    fn parses_saml_enum_codes_and_legacy_enum_names() {
        assert_eq!(
            parse_saml_name_id_format("unspecified"),
            Some(SamlNameIdFormat::Unspecified)
        );
        assert_eq!(
            parse_saml_name_id_format("PERSISTENT"),
            Some(SamlNameIdFormat::Persistent)
        );
        assert_eq!(
            parse_saml_name_id_value_type("email"),
            Some(SamlNameIdValueType::Email)
        );
        assert_eq!(
            parse_saml_name_id_value_type("USER_ID"),
            Some(SamlNameIdValueType::UserId)
        );
        assert_eq!(parse_saml_name_id_format("unknown"), None);
    }

    #[test]
    fn matches_name_id_using_configured_value_type() {
        let user = protocol_user();
        assert!(matches_current_user(
            &saml_config(None),
            &user,
            Some("alice")
        ));
        assert!(matches_current_user(
            &saml_config(Some(SamlNameIdValueType::Email)),
            &user,
            Some("alice@example.com")
        ));
        assert!(matches_current_user(
            &saml_config(Some(SamlNameIdValueType::UserId)),
            &user,
            Some("user-id")
        ));
        assert!(!matches_current_user(
            &saml_config(Some(SamlNameIdValueType::Email)),
            &user,
            Some("alice")
        ));
        assert!(!matches_current_user(&saml_config(None), &user, None));
    }

    #[test]
    fn builds_saml_http_request_parameters_from_protocol_request() {
        let parameters = crate::protocol_support::parse_protocol_parameters(
            &Method::POST,
            None,
            Some("application/x-www-form-urlencoded"),
            b"SAMLRequest=abc&RelayState=https%3A%2F%2Fsp.example.com",
        );
        let request = SamlHttpRequest::from_parts("POST", None, parameters);
        assert_eq!(request.parameter("SAMLRequest"), Some("abc"));
        assert_eq!(
            request.parameter("RelayState"),
            Some("https://sp.example.com")
        );
    }

    #[test]
    fn saml_session_decision_covers_passive_and_force_authn_cases() {
        let now = Utc::now();
        let normal = SamlAuthnRequest::default();
        assert_eq!(
            saml_sso_session_decision(&normal, true, None, now),
            SamlSsoSessionDecision::Proceed
        );
        assert_eq!(
            saml_sso_session_decision(&normal, false, None, now),
            SamlSsoSessionDecision::RequireAuthentication
        );

        let passive = SamlAuthnRequest {
            is_passive: true,
            ..SamlAuthnRequest::default()
        };
        assert_eq!(
            saml_sso_session_decision(&passive, true, None, now),
            SamlSsoSessionDecision::Proceed
        );
        assert_eq!(
            saml_sso_session_decision(&passive, false, None, now),
            SamlSsoSessionDecision::NoPassive
        );

        let forced = SamlAuthnRequest {
            force_authn: true,
            issue_instant: Some(now - chrono::Duration::seconds(120)),
            ..SamlAuthnRequest::default()
        };
        let old_login = local_login(now - chrono::Duration::seconds(300));
        let fresh_login = local_login(now - chrono::Duration::seconds(30));
        assert_eq!(
            saml_sso_session_decision(&forced, true, Some(old_login), now),
            SamlSsoSessionDecision::RequireAuthentication
        );
        assert_eq!(
            saml_sso_session_decision(&forced, true, Some(fresh_login), now),
            SamlSsoSessionDecision::Proceed
        );
        assert_eq!(
            saml_sso_session_decision(&forced, true, None, now),
            SamlSsoSessionDecision::RequireAuthentication
        );
        assert_eq!(
            saml_sso_session_decision(&forced, false, None, now),
            SamlSsoSessionDecision::RequireAuthentication
        );

        let forced_passive = SamlAuthnRequest {
            is_passive: true,
            ..forced.clone()
        };
        assert_eq!(
            saml_sso_session_decision(&forced_passive, true, Some(old_login), now),
            SamlSsoSessionDecision::NoPassive
        );
        assert_eq!(
            saml_sso_session_decision(&forced_passive, false, None, now),
            SamlSsoSessionDecision::NoPassive
        );
        assert_eq!(
            saml_sso_session_decision(&forced_passive, true, Some(fresh_login), now),
            SamlSsoSessionDecision::Proceed
        );
    }

    #[test]
    fn force_authn_handles_missing_issue_instant_and_clock_skew() {
        let now = Utc::now();
        let login = local_login(now - chrono::Duration::seconds(300));
        let mut request = SamlAuthnRequest {
            force_authn: true,
            issue_instant: Some(now - chrono::Duration::seconds(120)),
            ..SamlAuthnRequest::default()
        };
        assert!(force_authn_requires_reauthentication(
            &request,
            Some(login),
            now
        ));
        request.issue_instant = Some(now + chrono::Duration::seconds(30));
        assert!(!force_authn_requires_reauthentication(
            &request,
            Some(local_login(now)),
            now
        ));
        request.issue_instant = Some(now + chrono::Duration::seconds(600));
        assert!(!force_authn_requires_reauthentication(
            &request,
            Some(login),
            now
        ));
        request.issue_instant = Some(now - chrono::Duration::seconds(600));
        assert!(!force_authn_requires_reauthentication(
            &request,
            Some(login),
            now
        ));
        request.issue_instant = None;
        assert!(!force_authn_requires_reauthentication(
            &request,
            Some(login),
            now
        ));
        request.issue_instant = Some(now - chrono::Duration::seconds(120));
        request.force_authn = false;
        assert!(!force_authn_requires_reauthentication(
            &request,
            Some(login),
            now
        ));
    }

    #[tokio::test]
    async fn no_passive_response_posts_signed_status_response_to_configured_acs() {
        let config = no_passive_config();
        let urls = SamlEndpointUrls::new("https://uc.example.com");
        let authn_request = SamlAuthnRequest {
            id: Some("_req-passive".to_string()),
            relay_state: Some("relay-passive".to_string()),
            ..SamlAuthnRequest::default()
        };
        let mut headers = axum::http::HeaderMap::new();
        headers.insert(
            axum::http::header::ACCEPT,
            axum::http::HeaderValue::from_static("text/html"),
        );
        let request = ProtocolRequest {
            method: Method::POST,
            path: "/connect/app-code/saml/sso".to_string(),
            query: None,
            headers,
            body: axum::body::Bytes::new(),
            parameters: std::collections::BTreeMap::new(),
            client_key: "test-client".to_string(),
        };
        let response = saml_no_passive_response(&config, &authn_request, &urls, &request);
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get(axum::http::header::CONTENT_TYPE)
                .unwrap(),
            "text/html;charset=UTF-8"
        );
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let html = String::from_utf8(body.to_vec()).unwrap();
        assert!(html.contains("action=\"https://sp.example.com/acs\""));
        assert!(html.contains("name=\"RelayState\" value=\"relay-passive\""));
        let marker = "name=\"SAMLResponse\" value=\"";
        let start = html.find(marker).expect("SAMLResponse field") + marker.len();
        let end = html[start..].find('"').expect("closing quote") + start;
        let xml = String::from_utf8(
            STANDARD
                .decode(&html[start..end])
                .expect("SAMLResponse base64"),
        )
        .expect("UTF-8 XML");
        assert!(xml.contains("urn:oasis:names:tc:SAML:2.0:status:NoPassive"));
        assert!(xml.contains("InResponseTo=\"_req-passive\""));
        assert!(xml.contains("Destination=\"https://sp.example.com/acs\""));

        let invalid = SamlProtocolConfig {
            signing_private_key: None,
            ..config
        };
        let response = saml_no_passive_response(&invalid, &authn_request, &urls, &request);
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = axum::body::to_bytes(response.into_body(), usize::MAX)
            .await
            .unwrap();
        let body = String::from_utf8(body.to_vec()).unwrap();
        assert!(body.contains("Whitelabel Error Page"));
        assert!(!body.contains("INVALID_CONFIG"));
        assert!(!body.contains("private"));
    }

    fn saml_sso_uri_and_form(
        app: &crate::test_support::TestApp,
        binding: &str,
        relay_state: &str,
    ) -> (String, String, String) {
        let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
        let destination = urls.sso_url(&app.app_code);
        let id = format!("_{}", uuid::Uuid::new_v4().simple());
        let xml = format!(
            "<saml2p:AuthnRequest xmlns:saml2p=\"{}\" xmlns:saml2=\"{}\" ID=\"{}\" Version=\"2.0\" IssueInstant=\"{}\" Destination=\"{}\" AssertionConsumerServiceURL=\"{}\"><saml2:Issuer>{}</saml2:Issuer></saml2p:AuthnRequest>",
            brainid_protocol_saml::constant::SAML_PROTOCOL_NS,
            brainid_protocol_saml::constant::SAML_ASSERTION_NS,
            id,
            brainid_protocol_saml::message::format_instant(Utc::now()),
            destination,
            app.acs_url,
            app.sp_entity_id,
        );
        let encoded = if binding == "GET" {
            brainid_protocol_saml::redirect::deflate_and_base64(&xml).expect("deflate SAMLRequest")
        } else {
            STANDARD.encode(xml.as_bytes())
        };
        let encoded_pairs = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("SAMLRequest", &encoded)
            .append_pair("RelayState", relay_state)
            .finish();
        let uri = format!("/connect/{}/saml/sso", app.app_code);
        if binding == "GET" {
            (format!("{uri}?{encoded_pairs}"), encoded_pairs, encoded)
        } else {
            (uri, encoded_pairs, encoded)
        }
    }

    async fn call_saml_sso(
        env: &crate::test_support::HostingTestEnv,
        app_code: &str,
        session_id: &str,
        uri: &str,
        method: Method,
        body: String,
    ) -> Response {
        let headers = crate::test_support::session_headers(session_id);
        let cookie = headers.get(header::COOKIE).unwrap().clone();
        let builder = axum::http::Request::builder()
            .method(method)
            .uri(uri)
            .header(header::COOKIE, cookie)
            .header(header::ACCEPT, "text/html");
        let http_request = if body.is_empty() {
            builder.body(axum::body::Body::empty()).unwrap()
        } else {
            builder
                .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(axum::body::Body::from(body))
                .unwrap()
        };
        saml_sso_inner(&env.state, app_code, http_request)
            .await
            .unwrap_or_else(IntoResponse::into_response)
    }

    #[tokio::test]
    async fn saml_sso_need_change_password_redirects_before_consent_and_assertion() {
        use crate::authentication::{LoginResume, resume_after_login};
        use crate::test_support::{body_string, location, reset_password_location, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("saml", true).await;
        let relay = format!("relay-{}", uuid::Uuid::new_v4().simple());

        let post_user = env.seed_user(true).await;
        env.seed_session(
            &post_user.session_id,
            &post_user.user_id,
            &post_user.username,
            "username_password",
            true,
        )
        .await;
        let (post_uri, post_body, post_encoded) = saml_sso_uri_and_form(&app, "POST", &relay);
        let post_response = call_saml_sso(
            &env,
            &app.app_code,
            &post_user.session_id,
            &post_uri,
            Method::POST,
            post_body,
        )
        .await;
        assert_eq!(post_response.status(), StatusCode::FOUND);
        assert_eq!(
            location(&post_response).as_deref(),
            Some(reset_password_location().as_str())
        );
        assert_eq!(env.consent.pending_count(), 0);
        let post_saved = env
            .saved_redirect(&post_user.session_id)
            .await
            .expect("post SAML saved request");
        assert_eq!(
            post_saved.action.as_deref(),
            Some(format!("/connect/{}/saml/sso", app.app_code).as_str())
        );
        assert_eq!(post_saved.method, "POST");
        assert!(
            post_saved
                .parameters
                .iter()
                .any(|parameter| parameter.key == "SAMLRequest" && parameter.value == post_encoded)
        );
        assert!(
            post_saved
                .parameters
                .iter()
                .any(|parameter| parameter.key == "RelayState" && parameter.value == relay)
        );
        let LoginResume::Html(html) = resume_after_login(Some(&post_saved), "csrf-token") else {
            panic!("POST saved redirect resumes through auto-submit form");
        };
        assert!(html.contains("name=\"SAMLRequest\""));

        let get_user = env.seed_user(true).await;
        env.seed_session(
            &get_user.session_id,
            &get_user.user_id,
            &get_user.username,
            "oidc",
            true,
        )
        .await;
        let (get_uri, get_query, _) = saml_sso_uri_and_form(&app, "GET", &relay);
        let get_response = call_saml_sso(
            &env,
            &app.app_code,
            &get_user.session_id,
            &get_uri,
            Method::GET,
            String::new(),
        )
        .await;
        assert_eq!(get_response.status(), StatusCode::FOUND);
        assert_eq!(
            location(&get_response).as_deref(),
            Some(reset_password_location().as_str())
        );
        let get_saved = env
            .saved_redirect(&get_user.session_id)
            .await
            .expect("get SAML saved request");
        assert_eq!(get_saved.method, "GET");
        assert_eq!(get_saved.raw_query.as_deref(), Some(get_query.as_str()));

        env.set_session_need_change_password(&get_user.session_id, false)
            .await;
        env.consent
            .record_consent_for_protocol(
                &app.app_id,
                &get_user.user_id,
                crate::consent::ConsentProtocol::Saml,
                &[],
            )
            .await
            .unwrap();
        let LoginResume::Redirect(resume_location) = resume_after_login(Some(&get_saved), "csrf")
        else {
            panic!("expected GET SAML resume redirect");
        };
        let after_reset = call_saml_sso(
            &env,
            &app.app_code,
            &get_user.session_id,
            &resume_location,
            Method::GET,
            String::new(),
        )
        .await;
        assert_eq!(after_reset.status(), StatusCode::OK);
        let html = body_string(after_reset).await;
        assert!(
            html.contains("name=\"SAMLResponse\""),
            "expected SAML assertion after reset"
        );

        let normal_app = env.seed_app("saml", false).await;
        let normal_user = env.seed_user(false).await;
        env.seed_session(
            &normal_user.session_id,
            &normal_user.user_id,
            &normal_user.username,
            "oidc",
            false,
        )
        .await;
        let (normal_uri, normal_body, _) = saml_sso_uri_and_form(&normal_app, "POST", &relay);
        let normal_response = call_saml_sso(
            &env,
            &normal_app.app_code,
            &normal_user.session_id,
            &normal_uri,
            Method::POST,
            normal_body,
        )
        .await;
        assert_eq!(normal_response.status(), StatusCode::OK);
        assert!(
            body_string(normal_response)
                .await
                .contains("name=\"SAMLResponse\"")
        );

        env.cleanup().await;
    }

    #[tokio::test]
    async fn saml_slo_initiator_is_not_blocked_by_need_change_password() {
        use crate::test_support::{location, session_headers, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("saml", false).await;
        let user = env.seed_user(true).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "oidc",
            true,
        )
        .await;
        let uri = format!("/connect/{}/saml/slo/init", app.app_code);
        let mut headers = session_headers(&user.session_id);
        headers.insert(
            header::CONTENT_TYPE,
            axum::http::HeaderValue::from_static("application/x-www-form-urlencoded"),
        );
        let request = axum::http::Request::builder()
            .method(Method::POST)
            .uri(&uri)
            .header(header::COOKIE, headers.get(header::COOKIE).unwrap())
            .header(header::ACCEPT, "text/html")
            .body(axum::body::Body::empty())
            .unwrap();
        let response = saml_slo_init_inner(&env.state, &app.app_code, request)
            .await
            .unwrap_or_else(IntoResponse::into_response);
        assert_eq!(response.status(), StatusCode::FOUND);
        let target = location(&response).unwrap_or_default();
        assert!(
            target.starts_with(&app.slo_url) && target.contains("SAMLRequest="),
            "expected SAML SLO redirect to SP slo_url, got {target}"
        );
        assert!(
            env.store
                .load_session(&user.session_id)
                .await
                .unwrap()
                .is_none(),
            "SAML SLO must still terminate the session"
        );
        env.cleanup().await;
    }

    #[test]
    fn redis_replay_cache_fails_closed_when_storage_is_unavailable() {
        let cache = RedisSamlReplayCache::new("redis://127.0.0.1:1");
        assert!(
            !cache.mark_processed("app-1", "logout:_req"),
            "storage failures must fail closed instead of falling back to process memory"
        );
        assert!(!cache.mark_processed("app-1", "logout:_req"));
    }

    #[tokio::test]
    async fn saml_session_index_equals_logout_sid_hash() {
        use crate::test_support::{body_string, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("saml", false).await;
        let user = env.seed_user(false).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "oidc",
            false,
        )
        .await;
        let (uri, _, _) = saml_sso_uri_and_form(&app, "GET", "relay-sid");
        let response = call_saml_sso(
            &env,
            &app.app_code,
            &user.session_id,
            &uri,
            Method::GET,
            String::new(),
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let html = body_string(response).await;
        let marker = "name=\"SAMLResponse\" value=\"";
        let start = html.find(marker).expect("SAMLResponse field") + marker.len();
        let end = html[start..].find('"').expect("closing quote") + start;
        let xml = String::from_utf8(
            STANDARD
                .decode(&html[start..end])
                .expect("SAMLResponse base64"),
        )
        .expect("UTF-8 XML");
        let marker = "SessionIndex=\"";
        let start = xml.find(marker).expect("SessionIndex attribute") + marker.len();
        let end = xml[start..].find('"').expect("SessionIndex end") + start;
        let session_index = &xml[start..end];
        let expected = hash_session_id(&user.session_id);
        assert_eq!(session_index, expected);
        assert_ne!(session_index, sha256_hex(&user.session_id));
        env.cleanup().await;
    }

    #[tokio::test]
    async fn saml_csrf_gate_accepts_only_verifiably_signed_authn_requests() {
        use crate::protocol::ProtocolEndpointKind;
        use crate::test_support::{setup_env, signing_pems};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("saml", false).await;
        let user = env.seed_user(false).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "oidc",
            false,
        )
        .await;
        let (certificate_pem, private_key_pem) = signing_pems();
        sqlx::query(
            "UPDATE brainid_app_saml_config SET sp_signing_certificate = $1 WHERE app_id = $2",
        )
        .bind(&certificate_pem)
        .bind(&app.app_id)
        .execute(&env.pool)
        .await
        .unwrap();
        let urls = SamlEndpointUrls::new(crate::auth_public_base_url());
        let request_xml = format!(
            "<saml2p:AuthnRequest xmlns:saml2p=\"{}\" xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\"_signed\" Version=\"2.0\" IssueInstant=\"{}\" Destination=\"{}\" AssertionConsumerServiceURL=\"{}\"><saml2:Issuer>{}</saml2:Issuer></saml2p:AuthnRequest>",
            brainid_protocol_saml::constant::SAML_PROTOCOL_NS,
            brainid_protocol_saml::message::format_instant(Utc::now()),
            urls.sso_url(&app.app_code),
            app.acs_url,
            app.sp_entity_id,
        );
        let credentials =
            SamlSigningCredentials::create_from_pem(&certificate_pem, &private_key_pem)
                .expect("signing credentials");
        let signed_xml = brainid_protocol_saml::xml_security::sign_enveloped(
            &request_xml,
            "_signed",
            credentials.certificate_der(),
            credentials.private_key(),
        )
        .expect("signed AuthnRequest");
        let make_request = |path: &str, xml: &str| {
            let encoded = STANDARD.encode(xml.as_bytes());
            let body = url::form_urlencoded::Serializer::new(String::new())
                .append_pair("SAMLRequest", &encoded)
                .append_pair("RelayState", "relay-1")
                .finish();
            let headers = crate::test_support::session_headers(&user.session_id);
            axum::http::Request::builder()
                .method(Method::POST)
                .uri(path)
                .header(
                    axum::http::header::COOKIE,
                    headers
                        .get(axum::http::header::COOKIE)
                        .expect("session cookie")
                        .clone(),
                )
                .header(axum::http::header::ACCEPT, "text/html")
                .header(
                    axum::http::header::CONTENT_TYPE,
                    "application/x-www-form-urlencoded",
                )
                .body(axum::body::Body::from(body))
                .unwrap()
        };
        for path in [
            format!("/connect/{}/saml/sso", app.app_code),
            format!("/connect/{}/login", app.app_code),
        ] {
            let returned = crate::protocol_support::protocol_sso_post_csrf_gate(
                &env.state,
                ProtocolEndpointKind::Saml,
                make_request(&path, &signed_xml),
            )
            .await
            .expect("verifiably signed AuthnRequest bypasses confirmation");
            let (_, body) = returned.into_parts();
            let body = axum::body::to_bytes(body, usize::MAX).await.unwrap();
            assert!(
                String::from_utf8(body.to_vec())
                    .unwrap()
                    .contains("SAMLRequest="),
                "{path}"
            );

            let tampered = signed_xml.replace(&app.sp_entity_id, "https://evil.example.com");
            let response = crate::protocol_support::protocol_sso_post_csrf_gate(
                &env.state,
                ProtocolEndpointKind::Saml,
                make_request(&path, &tampered),
            )
            .await
            .expect_err("tampered SAML signature must require confirmation");
            assert_eq!(response.status(), StatusCode::OK, "{path}");
            assert_eq!(
                response
                    .headers()
                    .get(axum::http::header::CONTENT_TYPE)
                    .and_then(|value| value.to_str().ok()),
                Some("text/html;charset=UTF-8"),
                "{path}"
            );
        }
        env.cleanup().await;
    }
}
