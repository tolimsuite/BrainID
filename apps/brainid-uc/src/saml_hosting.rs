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
use brainid_protocol_core::ProtocolUser;
use brainid_protocol_saml::constant::{REPLAY_TTL_SECONDS, SAML_PROTOCOL_CACHE_PREFIX};
use brainid_protocol_saml::credentials::SamlSigningCredentials;
use brainid_protocol_saml::decoder::{SamlAuthnRequestDecoder, SamlLogoutMessageDecoder};
use brainid_protocol_saml::endpoint::render_post_redirect_page;
use brainid_protocol_saml::error::SamlAuthenticationException;
use brainid_protocol_saml::logout_message::SamlLogoutMessageGenerator;
use brainid_protocol_saml::message::SamlAuthnRequest;
use brainid_protocol_saml::metadata::SamlMetadataGenerator;
use brainid_protocol_saml::redirect::SamlRedirectBinding;
use brainid_protocol_saml::replay::{InMemorySamlReplayCache, SamlReplayCache};
use brainid_protocol_saml::request::SamlHttpRequest;
use brainid_protocol_saml::response_generator::SamlResponseGenerator;
use brainid_protocol_saml::urls::SamlEndpointUrls;
use brainid_protocol_saml::user::SamlUser;
use brainid_protocol_saml::validator::SamlRequestValidator;
use brainid_support::crypto::sha256_hex;
use brainid_support::i18n::Messages;
use sqlx::{PgPool, Row};

use crate::AppState;
use crate::authentication::uc_login_url;
use crate::cas_hosting::redirect_response;
use crate::error::ApiError;
use crate::protocol_support::{
    ProtocolRequest, has_text, html_response, protocol_unauthorized_response,
    response_with_content_type,
};
use crate::session::delete_session;

/// Redis-backed SAML replay cache (`protocol:saml:replay:<sha256(appId:requestId)>`,
/// 300 second TTL), falling back to the in-process cache if Redis is unreachable.
pub struct RedisSamlReplayCache {
    redis_url: String,
    fallback: InMemorySamlReplayCache,
}

impl RedisSamlReplayCache {
    pub fn new(redis_url: impl Into<String>) -> Self {
        Self {
            redis_url: redis_url.into(),
            fallback: InMemorySamlReplayCache::new(),
        }
    }
}

pub fn saml_replay_key(app_id: &str, request_id: &str) -> String {
    format!(
        "brainid:{SAML_PROTOCOL_CACHE_PREFIX}replay:{}",
        sha256_hex(format!("{app_id}:{request_id}"))
    )
}

/// Hibernate stores `legacy.time.Duration` columns as nanoseconds.
fn saml_duration_from_db(value: Option<i64>) -> Option<chrono::Duration> {
    value.map(chrono::Duration::nanoseconds)
}

impl SamlReplayCache for RedisSamlReplayCache {
    fn mark_processed(&self, app_id: &str, request_id: &str) -> bool {
        let key = saml_replay_key(app_id, request_id);
        let url = self.redis_url.clone();
        let mark = move || -> Result<bool, redis::RedisError> {
            let client = redis::Client::open(url.as_str())?;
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
        let outcome = match tokio::runtime::Handle::try_current() {
            Ok(handle)
                if matches!(
                    handle.runtime_flavor(),
                    tokio::runtime::RuntimeFlavor::MultiThread
                ) =>
            {
                tokio::task::block_in_place(mark)
            }
            _ => mark(),
        };
        match outcome {
            Ok(value) => value,
            Err(_) => self.fallback.mark_processed(app_id, request_id),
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

/// Loads the SAML protocol configuration plus the `saml_signing` app certificate,
/// mirroring `SamlApplicationServiceBase.getProtocolConfig`.
pub async fn load_saml_config(
    pool: &PgPool,
    app_code: &str,
) -> Result<Option<SamlProtocolConfig>, ApiError> {
    let row = sqlx::query(
        "SELECT a.id_, a.name_, a.code_, a.client_id, a.client_secret, a.template_, a.is_configured, sc.sp_entity_id, sc.acs_url, sc.name_id_format, sc.name_id_value_type, sc.assertion_time_to_live, sc.sign_assertion, sc.slo_url, sc.sp_signing_certificate, sc.require_signed_requests, sc.encrypt_assertion, sc.sp_encryption_certificate FROM brainid_app a JOIN brainid_app_saml_config sc ON sc.app_id = a.id_ AND (sc.is_deleted IS NULL OR sc.is_deleted = FALSE) WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1",
    )
    .bind(app_code)
    .fetch_optional(pool)
    .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let app_id: String = row.try_get("id_")?;
    let cert = sqlx::query(
        "SELECT private_key, cert_ FROM brainid_app_cert WHERE app_id = $1 AND using_type = 'saml_signing' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&app_id)
    .fetch_optional(pool)
    .await?;
    let Some(cert) = cert else {
        return Err(ApiError::from(app_cert_not_exist_exception()));
    };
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
        signing_private_key: cert.try_get("private_key")?,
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

/// GET `/authorize/saml/{appCode}/metadata`.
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
    let urls = SamlEndpointUrls::new(crate::uc_public_base_url());
    match SamlMetadataGenerator.generate(&config, &urls) {
        Ok(metadata) => Ok(response_with_content_type(
            StatusCode::OK,
            Some("application/samlmetadata+xml;charset=UTF-8"),
            metadata,
        )),
        Err(error) => Ok(ApiError::bad_request(error.message().to_string()).into_response()),
    }
}

/// GET/POST `/authorize/saml/{appCode}/sso`.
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
        && !session_user.user.has_application(app_code)
    {
        return Err(ApiError::forbidden(Messages::get0(
            "error.communal.app.access_denied",
        )));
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
    let audit_target = crate::protocol_audit::application_target(&config.app_id, &config.app_name);
    let urls = SamlEndpointUrls::new(crate::uc_public_base_url());
    let http_request = saml_http_request(&request);
    let authn_request =
        if request.method == Method::GET && !has_text(request.parameter("SAMLRequest")) {
            SamlAuthnRequest {
                relay_state: request.parameter("RelayState").map(str::to_string),
                ..SamlAuthnRequest::default()
            }
        } else {
            let decoder = SamlAuthnRequestDecoder::new();
            let authn_request = match decoder.decode(&http_request, &config) {
                Ok(authn_request) => authn_request,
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
            let validator = SamlRequestValidator::new(state.saml_replay.clone());
            if let Err(error) = validator.validate(&authn_request, &config, &urls) {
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
            authn_request
        };
    let session_hash = sha256_hex(&session_user.session_id);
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

/// GET/POST `/authorize/saml/{appCode}/slo`.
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
    if has_text(request.parameter("SAMLResponse")) {
        let decoder = SamlLogoutMessageDecoder::new(state.saml_replay.clone());
        return match decoder.decode_logout_response(&http_request, &config) {
            Ok(logout_response) => {
                tracing::info!(
                    "{}",
                    Messages::get(
                        "log.protocol.saml.logout_response_received",
                        std::slice::from_ref(&logout_response.issuer),
                    )
                );
                Ok(redirect_response(
                    uc_login_url(&crate::uc_public_base_url()),
                ))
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
    let urls = SamlEndpointUrls::new(crate::uc_public_base_url());
    let decoder = SamlLogoutMessageDecoder::new(state.saml_replay.clone());
    let logout_request = match decoder.decode_logout_request(&http_request, &config, &urls) {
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
    let credentials = match SamlSigningCredentials::create(&config) {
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
        &credentials,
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
        let mut redis = state.redis.clone();
        delete_session(&mut redis, &session_user.session_id, &session_user.username).await?;
    }
    Ok(crate::protocol_support::logout_redirect_response(
        redirect_url,
        session_user.is_some(),
    ))
}

/// GET `/authorize/saml/{appCode}/slo/init`.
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
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    if let Some(session_user) = session_user.as_ref()
        && !session_user.user.has_application(app_code)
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
    let urls = SamlEndpointUrls::new(crate::uc_public_base_url());
    let saml_user = saml_user_from_protocol_user(&session_user.user);
    let request_xml =
        match SamlLogoutMessageGenerator.generate_logout_request(&config, &saml_user, &urls) {
            Ok(request_xml) => request_xml,
            Err(error) => {
                log_saml_error("log.protocol.saml.logout_request_failed", &error);
                return Ok(saml_error_response(&error, &request));
            }
        };
    let credentials = match SamlSigningCredentials::create(&config) {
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
        &credentials,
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
        let mut redis = state.redis.clone();
        delete_session(&mut redis, &session_user.session_id, &session_user.username).await?;
    }
    Ok(crate::protocol_support::logout_redirect_response(
        redirect_url,
        true,
    ))
}

#[cfg(test)]
mod tests {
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
}
