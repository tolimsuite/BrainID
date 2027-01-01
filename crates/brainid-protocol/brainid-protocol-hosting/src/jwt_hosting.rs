use axum::extract::Request;
use axum::extract::{Path, State};
use axum::http::{Method, StatusCode};
use axum::response::{IntoResponse, Response};
use brainid_application_core::exception::{
    app_cert_not_exist_exception, app_not_config_exception, app_not_exist_exception,
};
use brainid_application_jwt::JwtProtocolConfig;
use brainid_audit::enums::EventStatus;
use brainid_audit::event::types::EventType;
use brainid_communal::constant::protocol_constants::APP_CODE_VARIABLE;
use brainid_communal::constant::protocol_constants::jwt_endpoint_constants::JWT_SSO_PATH;
use brainid_communal::enums::app::{JwtBindingType, JwtIdTokenSubjectType};
use brainid_protocol_jwt::authentication::{
    JwtLoginAuthenticationTokenProvider, JwtLoginOutcome, JwtLogoutAuthenticationConverter,
    JwtLogoutAuthenticationProvider, JwtRequestAuthenticationTokenConverter, sanitize_nonce,
};
use brainid_protocol_jwt::authorization::{
    JwtAuthentication, JwtAuthorizationService, JwtLoginAccount, JwtStoreError,
};
use brainid_protocol_jwt::client::JwtRegisteredClient;
use brainid_protocol_jwt::constant::JWT_PROTOCOL_CACHE_PREFIX;
use brainid_protocol_jwt::endpoint::{failure_response, render_login_redirect_page};
use brainid_protocol_jwt::error::JwtAuthenticationException;
use brainid_protocol_jwt::principal::JwtPrincipal;
use brainid_support::crypto::sha256_hex;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use sqlx::{PgPool, Row};

use crate::AppState;
use crate::app_account::service::AppAccountStore;
use crate::app_account::store::PostgresAppAccountStore;
use crate::error::ApiError;
use crate::protocol_support::{
    ProtocolRequest, html_content_type, html_response, protocol_unauthorized_response,
    response_with_content_type,
};
use crate::session::delete_session;

fn parse_jwt_binding_type(raw: &str) -> Option<JwtBindingType> {
    JwtBindingType::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "REDIRECT" => Some(JwtBindingType::Redirect),
        "POST" => Some(JwtBindingType::Post),
        _ => None,
    })
}

fn parse_jwt_subject_type(raw: &str) -> Option<JwtIdTokenSubjectType> {
    JwtIdTokenSubjectType::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "USER_ID" => Some(JwtIdTokenSubjectType::UserId),
        "APP_USER" => Some(JwtIdTokenSubjectType::AppUser),
        _ => None,
    })
}

const PROTOCOL_CACHE_KEY_PREFIX: &str = "brainid:";

fn jwt_duration_seconds_from_db(value: Option<i64>) -> Option<String> {
    value.map(|nanos| (nanos / 1_000_000_000).to_string())
}

fn member_without_cache_prefix(key: &str) -> String {
    key.strip_prefix(PROTOCOL_CACHE_KEY_PREFIX)
        .unwrap_or(key)
        .to_string()
}

pub async fn load_jwt_config(
    pool: &PgPool,
    app_code: &str,
) -> Result<Option<JwtProtocolConfig>, ApiError> {
    let row = sqlx::query(
        "SELECT a.id_, a.name_, a.code_, a.client_id, a.client_secret, a.template_, a.is_configured, a.logout_notification_url, jc.redirect_url, jc.target_link_url, jc.binding_type, jc.id_token_subject_type, jc.id_token_time_to_live, jc.post_logout_redirect_uri FROM brainid_app a JOIN brainid_app_jwt_config jc ON jc.app_id = a.id_ AND (jc.is_deleted IS NULL OR jc.is_deleted = FALSE) WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1",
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
        "SELECT id_, private_key, public_key FROM brainid_app_cert WHERE app_id = $1 AND using_type = 'jwt_encrypt' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&app_id)
    .fetch_optional(pool)
    .await?;
    let Some(cert) = cert else {
        return Err(ApiError::from(app_cert_not_exist_exception()));
    };
    let cert_id: Option<String> = cert.try_get("id_")?;
    let stored_private_key: Option<String> = cert.try_get("private_key")?;
    let jwt_private_key = crate::saml_hosting::decrypt_cert_private_key(
        pool,
        cert_id.as_deref().unwrap_or_default(),
        stored_private_key.as_deref().unwrap_or_default(),
    )
    .await?;
    let target_link_url: Option<String> = row.try_get("target_link_url")?;
    let post_logout_redirect_uri: Option<String> = row.try_get("post_logout_redirect_uri")?;
    let post_logout_redirect_uri = post_logout_redirect_uri
        .filter(|value| !value.trim().is_empty())
        .or_else(|| target_link_url.clone());
    let binding_type: Option<String> = row.try_get("binding_type")?;
    let subject_type: Option<String> = row.try_get("id_token_subject_type")?;
    let config = JwtProtocolConfig {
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
        redirect_url: row.try_get("redirect_url")?,
        target_link_url,
        binding_type: binding_type.as_deref().and_then(parse_jwt_binding_type),
        id_token_time_to_live: jwt_duration_seconds_from_db(
            row.try_get::<Option<i64>, _>("id_token_time_to_live")?,
        ),
        jwt_public_key: cert.try_get("public_key")?,
        jwt_private_key: Some(jwt_private_key),
        id_token_subject_type: subject_type.as_deref().and_then(parse_jwt_subject_type),
        post_logout_redirect_uri,
        configured: row.try_get("is_configured")?,
    };
    Ok(Some(config))
}

struct StaticJwtAuthorizationService {
    account: Option<JwtLoginAccount>,
}

impl JwtAuthorizationService for StaticJwtAuthorizationService {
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

    fn get_default_login_account(
        &self,
        _client: &JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<JwtLoginAccount> {
        self.account.clone()
    }
}

fn jwt_error_response(error: &JwtAuthenticationException, is_html: bool) -> Response {
    match failure_response(error.error(), is_html) {
        Ok(failure) => {
            let status =
                StatusCode::from_u16(failure.status).unwrap_or(StatusCode::INTERNAL_SERVER_ERROR);
            let content_type = failure.content_type.map(html_content_type);
            response_with_content_type(status, content_type.as_deref(), failure.body)
        }
        Err(parse_error) => ApiError::Internal(Box::new(parse_error)).into_response(),
    }
}

fn jwt_subject(
    config: &JwtProtocolConfig,
    principal: &JwtPrincipal,
    default_account: Option<&JwtLoginAccount>,
) -> Option<String> {
    match config.id_token_subject_type {
        Some(JwtIdTokenSubjectType::UserId) => Some(principal.id.clone()),
        Some(JwtIdTokenSubjectType::AppUser) => {
            default_account.map(|account| account.username.clone())
        }
        None => None,
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtRedisKeys {
    pub cid_to_authorizations: String,
    pub id_to_authorization: String,
    pub uid_to_authorizations: String,
    pub id_to_correlations: String,
}

pub fn jwt_redis_keys(client_id: &str, authorization_id: &str) -> JwtRedisKeys {
    JwtRedisKeys {
        cid_to_authorizations: format!(
            "{PROTOCOL_CACHE_KEY_PREFIX}{JWT_PROTOCOL_CACHE_PREFIX}cid_to_authorizations:{client_id}"
        ),
        id_to_authorization: format!(
            "{PROTOCOL_CACHE_KEY_PREFIX}{JWT_PROTOCOL_CACHE_PREFIX}id_to_authorization:{authorization_id}"
        ),
        uid_to_authorizations: format!(
            "{PROTOCOL_CACHE_KEY_PREFIX}{JWT_PROTOCOL_CACHE_PREFIX}uid_to_authorizations:{}",
            sha256_hex(authorization_id)
        ),
        id_to_correlations: format!(
            "{PROTOCOL_CACHE_KEY_PREFIX}{JWT_PROTOCOL_CACHE_PREFIX}id_to_correlations:{authorization_id}"
        ),
    }
}

pub async fn save_jwt_authorization(
    redis: &mut ConnectionManager,
    authorization: &JwtAuthentication,
) -> Result<(), String> {
    let keys = jwt_redis_keys(&authorization.client_id, &authorization.id);
    let ttl = authorization
        .expires_at
        .signed_duration_since(authorization.issued_at)
        .num_seconds()
        .max(1);
    let payload = serde_json::to_string(authorization).map_err(|error| error.to_string())?;
    let _: i64 = redis::cmd("SADD")
        .arg(&keys.cid_to_authorizations)
        .arg(&authorization.id)
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    let _: i64 = redis::cmd("EXPIRE")
        .arg(&keys.cid_to_authorizations)
        .arg(ttl)
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    let _: String = redis::cmd("SET")
        .arg(&keys.id_to_authorization)
        .arg(&payload)
        .arg("EX")
        .arg(ttl)
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    let _: String = redis::cmd("SET")
        .arg(&keys.uid_to_authorizations)
        .arg(&authorization.token)
        .arg("EX")
        .arg(ttl)
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    let _: i64 = redis::cmd("SADD")
        .arg(&keys.id_to_correlations)
        .arg(member_without_cache_prefix(&keys.cid_to_authorizations))
        .arg(member_without_cache_prefix(&keys.id_to_authorization))
        .arg(member_without_cache_prefix(&keys.uid_to_authorizations))
        .arg(member_without_cache_prefix(&keys.id_to_correlations))
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    let _: i64 = redis::cmd("EXPIRE")
        .arg(&keys.id_to_correlations)
        .arg(ttl)
        .query_async(redis)
        .await
        .map_err(|error| error.to_string())?;
    Ok(())
}

pub async fn jwt_sso_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match jwt_sso_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn jwt_sso_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_jwt_config(&state.pool, app_code).await? else {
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
    let is_html = request.is_html();
    let Some(session_user) = session_user else {
        return Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await);
    };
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
    let gate = crate::consent::enforce_consent_gate(
        state.consent.as_ref(),
        crate::consent::ConsentGateRequest {
            app_id: &config.app_id,
            app_code,
            protocol: crate::consent::ConsentProtocol::Jwt,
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
            return Ok(crate::cas_hosting::redirect_response(url));
        }
        crate::consent::ConsentGateOutcome::ConsentRequired => {
            return Err(ApiError::rejection(
                axum::http::StatusCode::INTERNAL_SERVER_ERROR,
                Messages::get0("error.auth.consent.save_failed"),
            ));
        }
    }
    let audit_actor = crate::protocol_audit::actor_from_session_user(&session_user);
    let audit_failure_actor = crate::protocol_audit::ProtocolAuditActor {
        provider_type: Some("jwt"),
        ..crate::protocol_audit::actor_from_session_user(&session_user)
    };
    let audit_target = crate::protocol_audit::application_target(&config.app_id, &config.app_name);
    let user = session_user.user.clone();
    let principal = JwtPrincipal::authenticated(user.id.clone(), user.username.clone());
    let default_account = if config.id_token_subject_type == Some(JwtIdTokenSubjectType::AppUser) {
        match PostgresAppAccountStore::new(state.pool.clone())
            .find_by_app_id_and_user_id_and_defaulted_is_true(&config.app_id, &user.id)
            .await?
        {
            Some(account) => Some(JwtLoginAccount {
                app_id: account.app_id.unwrap_or_default(),
                user_id: account.user_id.unwrap_or_default(),
                username: account.account.unwrap_or_default(),
                password: account.password.unwrap_or_default(),
                is_default: account.defaulted == Some(true),
            }),
            None => None,
        }
    } else {
        None
    };
    let authorization_service = StaticJwtAuthorizationService {
        account: default_account.clone(),
    };
    let target_url = request.parameter("target_url").map(str::to_string);
    let nonce = match sanitize_nonce(request.parameter("nonce")) {
        Ok(nonce) => nonce,
        Err(error) => return Ok(jwt_error_response(&error, is_html)),
    };
    let token = match JwtRequestAuthenticationTokenConverter::convert(
        Some(principal.clone()),
        target_url,
        Some(config.clone()),
    ) {
        Ok(token) => token.with_nonce(nonce),
        Err(error) => return Ok(jwt_error_response(&error, is_html)),
    };
    let session_id = session_user.session_id.clone();
    let provider = JwtLoginAuthenticationTokenProvider::new(&authorization_service);
    match provider.authenticate(token, &crate::auth_public_base_url(), &session_id) {
        Err(error) => {
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                EventStatus::Fail,
                audit_target.clone(),
                &audit_failure_actor,
            );
            Ok(jwt_error_response(&error, is_html))
        }
        Ok(JwtLoginOutcome::NotAuthenticated) => Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await),
        Ok(JwtLoginOutcome::Authenticated(authentication)) => {
            let authentication = *authentication;
            let Some(subject) = jwt_subject(&config, &principal, default_account.as_ref()) else {
                crate::protocol_audit::publish_protocol_authentication(
                    state,
                    &request.headers,
                    EventType::AppSso,
                    EventStatus::Fail,
                    audit_target.clone(),
                    &audit_failure_actor,
                );
                let error = JwtAuthenticationException::server_error();
                return Ok(jwt_error_response(&error, is_html));
            };
            let issuer = format!(
                "{}{}",
                crate::auth_public_base_url(),
                JWT_SSO_PATH.replace(APP_CODE_VARIABLE, &config.app_code)
            );
            let stored = JwtAuthentication::new(
                authentication.id_token.token_value.clone(),
                issuer,
                subject,
                config.app_code.clone(),
                config.client_id.clone(),
                principal.clone(),
                authentication.id_token.issued_at,
                authentication.id_token.expires_at,
            );
            let mut redis = state.redis.clone();
            if save_jwt_authorization(&mut redis, &stored).await.is_err() {
                crate::protocol_audit::publish_protocol_authentication(
                    state,
                    &request.headers,
                    EventType::AppSso,
                    EventStatus::Fail,
                    audit_target.clone(),
                    &audit_failure_actor,
                );
                let error = JwtAuthenticationException::server_error();
                return Ok(jwt_error_response(&error, is_html));
            }
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                EventStatus::Success,
                audit_target,
                &audit_actor,
            );
            tracing::info!("{}", Messages::get0("log.protocol.jwt.authorization_saved"));
            let Some(binding_type) = config.binding_type else {
                let error = JwtAuthenticationException::server_error();
                return Ok(jwt_error_response(&error, is_html));
            };
            let target = authentication
                .target_url
                .clone()
                .or_else(|| config.target_link_url.clone());
            let html = render_login_redirect_page(
                config.redirect_url.as_deref().unwrap_or_default(),
                binding_type.http_method(),
                &authentication.id_token.token_value,
                target.as_deref(),
                &uuid::Uuid::new_v4().to_string(),
            );
            crate::logout_notification::register_session_application(
                state,
                &session_id,
                &config.app_id,
                &user.id,
                "jwt",
            )
            .await;
            Ok(html_response(html))
        }
    }
}

pub async fn jwt_slo_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match jwt_slo_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn jwt_slo_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_jwt_config(&state.pool, app_code).await? else {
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
    let is_html = request.is_html();
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    let principal = session_user.as_ref().map(|session_user| {
        JwtPrincipal::authenticated(
            session_user.user.id.clone(),
            session_user.user.username.clone(),
        )
    });
    let values = request.parameter_values("post_logout_redirect_uri");
    let session_id = session_user
        .as_ref()
        .map(|session_user| session_user.session_id.clone());
    let token = match JwtLogoutAuthenticationConverter::convert(
        &values,
        Some(config.clone()),
        principal,
        session_id,
    ) {
        Ok(token) => token,
        Err(error) => return Ok(jwt_error_response(&error, is_html)),
    };
    match JwtLogoutAuthenticationProvider.authenticate(token) {
        Err(error) => {
            if let Some(session_user) = session_user.as_ref() {
                let actor = crate::protocol_audit::ProtocolAuditActor {
                    provider_type: Some("jwt"),
                    ..crate::protocol_audit::actor_from_session_user(session_user)
                };
                crate::protocol_audit::publish_protocol_authentication(
                    state,
                    &request.headers,
                    EventType::AppSlo,
                    EventStatus::Fail,
                    crate::protocol_audit::application_target(&config.app_id, &config.app_name),
                    &actor,
                );
            }
            Ok(jwt_error_response(&error, is_html))
        }
        Ok(token) => {
            let had_session = token.requires_session_logout() && session_user.is_some();
            if token.requires_session_logout()
                && let Some(session_user) = session_user.as_ref()
            {
                crate::logout_notification::terminate_central_session(
                    state,
                    &session_user.session_id,
                    &session_user.username,
                )
                .await;
                delete_session(state, &session_user.session_id, &session_user.username).await?;
            }
            Ok(crate::protocol_support::logout_redirect_response(
                token.post_logout_redirect_uri.unwrap_or_default(),
                had_session,
            ))
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::consent::ConsentService;
    use crate::oidc_client::OidcClientStore;

    fn config(subject_type: Option<JwtIdTokenSubjectType>) -> JwtProtocolConfig {
        JwtProtocolConfig {
            id_token_subject_type: subject_type,
            ..JwtProtocolConfig::default()
        }
    }

    #[test]
    fn builds_legacy_compatible_redis_keys() {
        let keys = jwt_redis_keys("client-id", "auth-id");
        assert_eq!(
            keys.cid_to_authorizations,
            "brainid:protocol:jwt:cid_to_authorizations:client-id"
        );
        assert_eq!(
            keys.id_to_authorization,
            "brainid:protocol:jwt:id_to_authorization:auth-id"
        );
        assert_eq!(
            keys.uid_to_authorizations,
            format!(
                "brainid:protocol:jwt:uid_to_authorizations:{}",
                sha256_hex("auth-id")
            )
        );
        assert_eq!(
            keys.id_to_correlations,
            "brainid:protocol:jwt:id_to_correlations:auth-id"
        );
        assert_eq!(
            member_without_cache_prefix(&keys.uid_to_authorizations),
            format!(
                "protocol:jwt:uid_to_authorizations:{}",
                sha256_hex("auth-id")
            )
        );
    }

    #[test]
    fn reads_jwt_config_ttl_as_hibernate_nanoseconds() {
        assert_eq!(
            jwt_duration_seconds_from_db(Some(300_000_000_000)),
            Some("300".to_string())
        );
        assert_eq!(
            jwt_duration_seconds_from_db(Some(1_500_000_000)),
            Some("1".to_string())
        );
        assert_eq!(jwt_duration_seconds_from_db(None), None);
    }

    #[test]
    fn derives_subject_from_configured_subject_type() {
        let principal = JwtPrincipal::authenticated("user-id", "alice");
        let account = JwtLoginAccount {
            app_id: "app-id".to_string(),
            user_id: "user-id".to_string(),
            username: "app-account".to_string(),
            password: String::new(),
            is_default: true,
        };
        assert_eq!(
            jwt_subject(
                &config(Some(JwtIdTokenSubjectType::UserId)),
                &principal,
                None
            ),
            Some("user-id".to_string())
        );
        assert_eq!(
            jwt_subject(
                &config(Some(JwtIdTokenSubjectType::AppUser)),
                &principal,
                Some(&account)
            ),
            Some("app-account".to_string())
        );
        assert_eq!(jwt_subject(&config(None), &principal, Some(&account)), None);
    }

    #[test]
    fn binding_methods_follow_wire_codes_and_legacy_enum_names() {
        assert_eq!(
            parse_jwt_binding_type("get"),
            Some(JwtBindingType::Redirect)
        );
        assert_eq!(
            parse_jwt_binding_type("REDIRECT"),
            Some(JwtBindingType::Redirect)
        );
        assert_eq!(parse_jwt_binding_type("post"), Some(JwtBindingType::Post));
        assert_eq!(parse_jwt_binding_type("POST"), Some(JwtBindingType::Post));
        assert_eq!(
            parse_jwt_subject_type("user_id"),
            Some(JwtIdTokenSubjectType::UserId)
        );
        assert_eq!(
            parse_jwt_subject_type("APP_USER"),
            Some(JwtIdTokenSubjectType::AppUser)
        );
        assert_eq!(JwtBindingType::Redirect.http_method(), "GET");
        assert_eq!(JwtBindingType::Post.http_method(), "POST");
    }

    #[test]
    fn renders_failure_responses_with_protocol_statuses() {
        let error = JwtAuthenticationException::server_error();
        assert_eq!(
            jwt_error_response(&error, false).status(),
            StatusCode::INTERNAL_SERVER_ERROR
        );
        let invalid = JwtAuthenticationException::invalid_request("bad");
        let response = jwt_error_response(&invalid, false);
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(
            response
                .headers()
                .get(axum::http::header::CONTENT_TYPE)
                .unwrap(),
            "application/json;charset=UTF-8"
        );
        assert_eq!(
            jwt_error_response(&invalid, true).status(),
            StatusCode::BAD_REQUEST
        );
    }

    async fn call_jwt(
        env: &crate::test_support::HostingTestEnv,
        session_id: &str,
        app_code: &str,
        endpoint: &str,
        method: Method,
        query: Option<&str>,
        body: Option<&str>,
    ) -> Response {
        let uri = match query {
            Some(query) => format!("/connect/{app_code}/jwt/{endpoint}?{query}"),
            None => format!("/connect/{app_code}/jwt/{endpoint}"),
        };
        let builder = axum::http::Request::builder()
            .method(method)
            .uri(&uri)
            .header(
                axum::http::header::COOKIE,
                format!("{}={session_id}", brainid_core::web::SESSION_COOKIE_NAME),
            )
            .header(axum::http::header::ACCEPT, "text/html");
        let http_request = match body {
            Some(body) => builder
                .header(
                    axum::http::header::CONTENT_TYPE,
                    "application/x-www-form-urlencoded",
                )
                .body(axum::body::Body::from(body.to_string()))
                .unwrap(),
            None => builder.body(axum::body::Body::empty()).unwrap(),
        };
        if endpoint == "slo" {
            jwt_slo_inner(&env.state, app_code, http_request)
                .await
                .unwrap_or_else(IntoResponse::into_response)
        } else {
            jwt_sso_inner(&env.state, app_code, http_request)
                .await
                .unwrap_or_else(IntoResponse::into_response)
        }
    }

    #[tokio::test]
    async fn jwt_sso_need_change_password_redirects_before_consent_and_token() {
        use crate::test_support::{body_string, location, reset_password_location, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("jwt", true).await;
        let target_url = format!("https://jwt-rp.example.com/{}/home", app.app_code);
        let query = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("target_url", &target_url)
            .append_pair("nonce", "nonce-abc")
            .finish();

        let user = env.seed_user(true).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "username_password",
            true,
        )
        .await;
        let blocked = call_jwt(
            &env,
            &user.session_id,
            &app.app_code,
            "sso",
            Method::GET,
            Some(&query),
            None,
        )
        .await;
        assert_eq!(blocked.status(), StatusCode::FOUND);
        assert_eq!(
            location(&blocked).as_deref(),
            Some(reset_password_location().as_str())
        );
        assert_eq!(env.consent.pending_count(), 0);
        let saved = env
            .saved_redirect(&user.session_id)
            .await
            .expect("JWT saved redirect");
        assert_eq!(
            saved.action.as_deref(),
            Some(format!("/connect/{}/jwt/sso", app.app_code).as_str())
        );
        let mut redis = env.state.redis.clone();
        let keys = jwt_redis_keys(&app.client_id, "placeholder");
        let stored_ids: Vec<String> = redis::cmd("SMEMBERS")
            .arg(&keys.cid_to_authorizations)
            .query_async(&mut redis)
            .await
            .unwrap();
        assert!(
            stored_ids.is_empty(),
            "no JWT authorization may be stored before password reset"
        );

        env.set_session_need_change_password(&user.session_id, false)
            .await;
        env.consent
            .record_consent_for_protocol(
                &app.app_id,
                &user.user_id,
                crate::consent::ConsentProtocol::Jwt,
                &[],
            )
            .await
            .unwrap();
        let after_reset = call_jwt(
            &env,
            &user.session_id,
            &app.app_code,
            "sso",
            Method::GET,
            Some(&query),
            None,
        )
        .await;
        assert_eq!(after_reset.status(), StatusCode::OK);
        let html = body_string(after_reset).await;
        assert!(
            html.contains("name=\"id_token\" value=\""),
            "expected id_token form field after reset"
        );
        {
            use base64::Engine;
            use base64::engine::general_purpose::URL_SAFE_NO_PAD;
            let marker = "name=\"id_token\" value=\"";
            let start = html.find(marker).expect("id_token field") + marker.len();
            let end = html[start..].find('"').expect("id_token end") + start;
            let id_token = &html[start..end];
            let payload = id_token.split('.').nth(1).expect("id_token payload");
            let claims: serde_json::Value = serde_json::from_slice(
                &URL_SAFE_NO_PAD
                    .decode(payload)
                    .expect("id_token payload base64url"),
            )
            .expect("id_token claims JSON");
            assert_eq!(
                claims["sid"],
                brainid_core::security::session_termination::hash_session_id(&user.session_id)
            );
            assert_eq!(claims["nonce"], "nonce-abc");
            assert!(
                claims["jti"]
                    .as_str()
                    .is_some_and(|value| !value.is_empty()),
                "id_token must carry a unique jti"
            );
        }

        let normal_app = env.seed_app("jwt", false).await;
        let normal_user = env.seed_user(false).await;
        env.seed_session(
            &normal_user.session_id,
            &normal_user.user_id,
            &normal_user.username,
            "oidc",
            false,
        )
        .await;
        let normal = call_jwt(
            &env,
            &normal_user.session_id,
            &normal_app.app_code,
            "sso",
            Method::GET,
            Some(&query),
            None,
        )
        .await;
        assert_eq!(normal.status(), StatusCode::OK);
        assert!(
            body_string(normal)
                .await
                .contains("name=\"id_token\" value=\"")
        );

        env.cleanup().await;
    }

    #[tokio::test]
    async fn jwt_slo_is_not_blocked_by_need_change_password() {
        use crate::test_support::{location, setup_env};

        let Some(env) = setup_env().await else {
            return;
        };
        let app = env.seed_app("jwt", false).await;
        let user = env.seed_user(true).await;
        env.seed_session(
            &user.session_id,
            &user.user_id,
            &user.username,
            "oidc",
            true,
        )
        .await;
        let body = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("post_logout_redirect_uri", "https://jwt-rp.example.com/out")
            .finish();
        let response = call_jwt(
            &env,
            &user.session_id,
            &app.app_code,
            "slo",
            Method::POST,
            None,
            Some(&body),
        )
        .await;
        let status = response.status();
        let redirect_location = location(&response);
        assert_eq!(
            status,
            StatusCode::FOUND,
            "unexpected JWT SLO status (location: {redirect_location:?})"
        );
        assert_eq!(
            redirect_location.as_deref(),
            Some("https://jwt-rp.example.com/out")
        );
        assert!(
            env.store
                .load_session(&user.session_id)
                .await
                .unwrap()
                .is_none(),
            "JWT SLO must still terminate the session"
        );
        env.cleanup().await;
    }
}
