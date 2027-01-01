use std::collections::{BTreeMap, HashMap};
use std::sync::Arc;
use std::time::Duration;

use async_trait::async_trait;
use axum::body::Bytes;
use axum::extract::{Extension, Path, Query, State};
use axum::http::{HeaderMap, StatusCode};
use axum::response::Response;
use base64::Engine;
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_core::web;
use brainid_support::constant::API_PATH;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::http_url;
use chrono::Local;
use rand::Rng;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::auth_flow::{BIND_AFTER_AUTH_ATTRIBUTE, BIND_REDIRECT_ATTRIBUTE, remember_me_requested};
use crate::error::{exception_response, validation_exception};
use crate::identity::{
    IdentityProviderBindService, IdentityProviderStore, IdentityProviderUserDetails,
    SsoUserDetailsService, SsoUserLookup,
};
use crate::login::decrypt_submitted_password;
use crate::login_failure::{LoginFailureContext, LoginFailureRecorder};
use crate::login_flow::{
    LoginClientIp, LoginCompleter, LoginCompletionRequest, attach_session_cookie,
    bind_redirect_ok_html, bind_redirect_response, empty_response, ex000101_response,
    form_parameter_map, is_html_request, require_user_bind_response, resolve_or_create_session,
    response_ok_json, session_id_from_headers,
};
use crate::oidc_http::SESSION_AUTHENTICATION_ATTRIBUTE;
use crate::ports::{PasswordEncoder, SessionAttributes};

pub const OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE: &str = "brainid.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST";
pub const IDP_NOT_BIND_ATTRIBUTE: &str = "brainid.auth.idp_not_bind";

pub const DINGTALK_OAUTH: &str = "dingtalk_oauth";
pub const FEISHU_OAUTH: &str = "feishu_oauth";

pub const DINGTALK_AUTHORIZE_URL: &str = "https://login.dingtalk.com/oauth2/auth";
pub const DINGTALK_TOKEN_URL: &str = "https://api.dingtalk.com/v1.0/oauth2/userAccessToken";
pub const DINGTALK_USERINFO_URL: &str = "https://api.dingtalk.com/v1.0/contact/users/me";
pub const FEISHU_AUTHORIZE_URL: &str = "https://passport.feishu.cn/suite/passport/oauth/authorize";
pub const FEISHU_TOKEN_URL: &str = "https://passport.feishu.cn/suite/passport/oauth/token";
pub const FEISHU_USERINFO_URL: &str = "https://passport.feishu.cn/suite/passport/oauth/userinfo";

#[derive(Clone, PartialEq, Eq)]
pub enum IdpProviderConfig {
    DingTalk {
        app_key: String,
        app_secret: String,
        corp_id: Option<String>,
    },
    FeiShu {
        app_id: String,
        app_secret: String,
    },
}

impl std::fmt::Debug for IdpProviderConfig {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::DingTalk {
                app_key, corp_id, ..
            } => formatter
                .debug_struct("IdpProviderConfig::DingTalk")
                .field("app_key", app_key)
                .field("app_secret", &"[redacted]")
                .field("corp_id", corp_id)
                .finish(),
            Self::FeiShu { app_id, .. } => formatter
                .debug_struct("IdpProviderConfig::FeiShu")
                .field("app_id", app_id)
                .field("app_secret", &"[redacted]")
                .finish(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RegisteredIdentityProvider {
    pub id: String,
    pub code: String,
    pub name: Option<String>,
    pub provider_type: String,
    pub config: IdpProviderConfig,
}

#[async_trait]
pub trait IdentityProviderConfigSource: Send + Sync {
    async fn find_enabled(
        &self,
        code: &str,
    ) -> Result<Option<IdentityProviderEntity>, BrainIdException>;
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ProviderUserProfile {
    pub open_id: String,
    pub union_id: Option<String>,
    pub email: Option<String>,
    pub mobile: Option<String>,
    pub state_code: Option<String>,
    pub nick_name: Option<String>,
    pub avatar_url: Option<String>,
}

#[async_trait]
pub trait IdpOAuthClient: Send + Sync {
    async fn load_user(
        &self,
        provider: &RegisteredIdentityProvider,
        code: &str,
        redirect_uri: &str,
    ) -> Result<ProviderUserProfile, BrainIdException>;
}

fn config_parse_error() -> BrainIdException {
    BrainIdException::detailed(
        "idp_config_error",
        Messages::get0("error.uc.idp.config_parse_failed"),
        500,
    )
}

fn non_empty(value: Option<&str>) -> Option<String> {
    value
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

fn parse_config_object(config: Option<&str>) -> Result<Value, BrainIdException> {
    let raw = config.ok_or_else(config_parse_error)?;
    let value: Value = serde_json::from_str(raw).map_err(|_| config_parse_error())?;
    match value {
        Value::Object(_) => Ok(value),
        _ => Err(config_parse_error()),
    }
}

pub fn parse_registered_provider(
    entity: IdentityProviderEntity,
) -> Result<RegisteredIdentityProvider, BrainIdException> {
    let id = entity
        .base
        .id
        .clone()
        .filter(|value| !value.is_empty())
        .ok_or_else(config_parse_error)?;
    let code = entity
        .code
        .clone()
        .filter(|value| !value.is_empty())
        .ok_or_else(config_parse_error)?;
    let provider_type = entity.r#type.clone().unwrap_or_default();
    let object = parse_config_object(entity.config.as_deref())?;
    let get = |names: &[&str]| -> Option<String> {
        names
            .iter()
            .find_map(|name| object.get(*name).and_then(Value::as_str))
            .and_then(|value| non_empty(Some(value)))
    };
    let config = match provider_type.as_str() {
        DINGTALK_OAUTH => IdpProviderConfig::DingTalk {
            app_key: get(&["appKey", "app_key"]).ok_or_else(|| {
                BrainIdException::detailed(
                    "idp_config_error",
                    Messages::get0("error.authentication.dingtalk.config_required"),
                    400,
                )
            })?,
            app_secret: get(&["appSecret", "app_secret"]).ok_or_else(config_parse_error)?,
            corp_id: get(&["corpId", "corp_id"]),
        },
        FEISHU_OAUTH => IdpProviderConfig::FeiShu {
            app_id: get(&["appId", "app_id"]).ok_or_else(config_parse_error)?,
            app_secret: get(&["appSecret", "app_secret"]).ok_or_else(config_parse_error)?,
        },
        _ => return Err(config_parse_error()),
    };
    Ok(RegisteredIdentityProvider {
        id,
        code,
        name: entity.name,
        provider_type,
        config,
    })
}

fn generate_state() -> String {
    let mut bytes = [0u8; 32];
    rand::rng().fill_bytes(&mut bytes);
    base64::engine::general_purpose::URL_SAFE.encode(bytes)
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StoredAuthorizationRequest {
    pub state: String,
    pub provider_code: String,
    pub provider_type: String,
    pub authorization_uri: String,
    pub redirect_uri: String,
    pub client_id: String,
    pub scopes: Vec<String>,
    pub additional_parameters: BTreeMap<String, String>,
    pub attributes: BTreeMap<String, Value>,
}

fn authorization_query(base: &str, parameters: &[(&str, String)]) -> String {
    let mut url = format!("{base}?");
    let mut first = true;
    for (key, value) in parameters {
        if !first {
            url.push('&');
        }
        first = false;
        url.push_str(&urlencoding::encode(key));
        url.push('=');
        url.push_str(&urlencoding::encode(value));
    }
    url
}

pub fn callback_url(provider: &RegisteredIdentityProvider, public_base_url: &str) -> String {
    let path = format!(
        "{API_PATH}/login/{}/{}",
        provider.provider_type, provider.code
    );
    http_url::format(&format!(
        "{}/{}",
        public_base_url.trim_end_matches('/'),
        path.trim_start_matches('/')
    ))
}

pub fn build_stored_authorization_request(
    provider: &RegisteredIdentityProvider,
    public_base_url: &str,
    state: &str,
) -> StoredAuthorizationRequest {
    let redirect_uri = callback_url(provider, public_base_url);
    match &provider.config {
        IdpProviderConfig::DingTalk {
            app_key, corp_id, ..
        } => {
            let mut parameters: Vec<(&str, String)> = vec![
                ("response_type", "code".to_string()),
                ("client_id", app_key.clone()),
                (
                    "scope",
                    if corp_id.is_some() {
                        "openid corpid".to_string()
                    } else {
                        "openid".to_string()
                    },
                ),
                ("state", state.to_string()),
                ("redirect_uri", redirect_uri.clone()),
                ("prompt", "consent".to_string()),
            ];
            let mut additional = BTreeMap::new();
            additional.insert("prompt".to_string(), "consent".to_string());
            if let Some(corp_id) = corp_id {
                parameters.push(("corpid", corp_id.clone()));
                additional.insert("corpid".to_string(), corp_id.clone());
            }
            let authorization_uri = authorization_query(DINGTALK_AUTHORIZE_URL, &parameters);
            let mut attributes = BTreeMap::new();
            attributes.insert("response_type".to_string(), Value::String("code".into()));
            StoredAuthorizationRequest {
                state: state.to_string(),
                provider_code: provider.code.clone(),
                provider_type: provider.provider_type.clone(),
                authorization_uri,
                redirect_uri,
                client_id: app_key.clone(),
                scopes: vec!["openid".into(), "corpid".into()],
                additional_parameters: additional,
                attributes,
            }
        }
        IdpProviderConfig::FeiShu { app_id, .. } => {
            let parameters: Vec<(&str, String)> = vec![
                ("response_type", "code".to_string()),
                ("client_id", app_id.clone()),
                ("state", state.to_string()),
                ("redirect_uri", redirect_uri.clone()),
            ];
            let authorization_uri = authorization_query(FEISHU_AUTHORIZE_URL, &parameters);
            let mut attributes = BTreeMap::new();
            attributes.insert("response_type".to_string(), Value::String("code".into()));
            StoredAuthorizationRequest {
                state: state.to_string(),
                provider_code: provider.code.clone(),
                provider_type: provider.provider_type.clone(),
                authorization_uri,
                redirect_uri,
                client_id: app_id.clone(),
                scopes: Vec::new(),
                additional_parameters: BTreeMap::new(),
                attributes,
            }
        }
    }
}

fn parse_stored_authorization_request(value: &Value) -> Option<StoredAuthorizationRequest> {
    if let Ok(stored) = serde_json::from_value::<StoredAuthorizationRequest>(value.clone())
        && !stored.state.is_empty()
    {
        return Some(stored);
    }

    let object = match value {
        Value::Array(items) if items.len() == 2 => items.get(1)?,
        Value::Object(_) => value,
        _ => return None,
    };
    let state = object.get("state")?.as_str()?.to_string();
    let redirect_uri = object.get("redirectUri")?.as_str()?.to_string();
    let authorization_uri = object.get("authorizationUri")?.as_str()?.to_string();
    let client_id = object
        .get("clientId")
        .and_then(Value::as_str)
        .unwrap_or("")
        .to_string();
    let scopes = object
        .get("scopes")
        .and_then(Value::as_array)
        .map(|items| {
            items
                .iter()
                .filter_map(Value::as_str)
                .map(str::to_string)
                .collect()
        })
        .unwrap_or_default();
    let additional_parameters = object
        .get("additionalParameters")
        .and_then(Value::as_object)
        .map(|map| {
            map.iter()
                .filter_map(|(key, value)| {
                    value.as_str().map(|text| (key.clone(), text.to_string()))
                })
                .collect()
        })
        .unwrap_or_default();
    let provider_type = if redirect_uri.contains(&format!("/login/{DINGTALK_OAUTH}/")) {
        DINGTALK_OAUTH.to_string()
    } else if redirect_uri.contains(&format!("/login/{FEISHU_OAUTH}/")) {
        FEISHU_OAUTH.to_string()
    } else {
        return None;
    };
    let provider_code = redirect_uri.rsplit('/').next()?.to_string();
    let attributes = object
        .get("attributes")
        .and_then(Value::as_object)
        .map(|map| map.iter().map(|(k, v)| (k.clone(), v.clone())).collect())
        .unwrap_or_default();
    Some(StoredAuthorizationRequest {
        state,
        provider_code,
        provider_type,
        authorization_uri,
        redirect_uri,
        client_id,
        scopes,
        additional_parameters,
        attributes,
    })
}

fn response_header_location(location: &str) -> Response {
    match axum::http::HeaderValue::from_str(location) {
        Ok(value) => {
            let mut response = Response::new(axum::body::Body::empty());
            *response.status_mut() = StatusCode::FOUND;
            response
                .headers_mut()
                .insert(axum::http::header::LOCATION, value);
            response
        }
        Err(_) => exception_response(&BrainIdException::with_status(
            Messages::get0("error.uc.idp.config_parse_failed"),
            500,
        )),
    }
}

fn entry_point_response(is_html: bool, auth_public_base_url: &str) -> Response {
    if is_html {
        let location = format!("{}/login", auth_public_base_url.trim_end_matches('/'));
        return response_header_location(&location);
    }
    let mut response = web::json_response(&ApiRestResult::<()>::err_message("Unauthorized", "401"));
    *response.status_mut() = StatusCode::UNAUTHORIZED;
    response
}

fn oauth_error_response() -> Response {
    let mut response = ex000101_response();
    let header = crate::remember_me::clear_remember_me_cookie_header(
        web::options().cookie_domain.as_deref(),
    );
    web::append_cookie(response.headers_mut(), header);
    response
}

fn idp_error_body(error: &BrainIdException) -> Response {
    let mut response = web::json_response(&ApiRestResult::<()>::err_message(
        error.description(),
        error.error_code(),
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

fn bad_credentials_response() -> Response {
    let mut response = web::json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.status.ex000101"),
        "EX000101",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

fn user_bind_failed_response() -> Response {
    let mut response = web::json_response(&ApiRestResult::<()>::err_message(
        Messages::get0("error.authentication.idp_user.bind_failed"),
        "user_bind_idp_error",
    ));
    *response.status_mut() = StatusCode::BAD_REQUEST;
    response
}

#[derive(Clone)]
pub struct IdpLoginState {
    pub providers: Arc<dyn IdentityProviderConfigSource>,
    pub store: Arc<dyn IdentityProviderStore>,
    pub keyword_users: Arc<dyn SsoUserLookup>,
    pub sessions: Arc<dyn SessionAttributes>,
    pub oauth: Arc<dyn IdpOAuthClient>,
    pub completer: Arc<dyn LoginCompleter>,
    pub password_encoder: Arc<dyn PasswordEncoder>,
    pub auth_public_base_url: String,
    pub failure_recorder: Option<Arc<dyn LoginFailureRecorder>>,
}

impl IdpLoginState {
    async fn load_provider(
        &self,
        code: &str,
    ) -> Result<Option<RegisteredIdentityProvider>, BrainIdException> {
        let Some(entity) = self.providers.find_enabled(code).await? else {
            return Ok(None);
        };
        parse_registered_provider(entity).map(Some)
    }

    async fn session_is_authenticated(
        &self,
        session_id: &str,
    ) -> Result<Option<(String, Option<String>)>, BrainIdException> {
        let Some(value) = self
            .sessions
            .get(session_id, SESSION_AUTHENTICATION_ATTRIBUTE)
            .await?
        else {
            return Ok(None);
        };
        if value.get("authenticated").and_then(Value::as_bool) != Some(true) {
            return Ok(None);
        }
        let Some(user_id) = value.get("userId").and_then(Value::as_str) else {
            return Ok(None);
        };
        Ok(Some((
            user_id.to_string(),
            value
                .get("username")
                .and_then(Value::as_str)
                .map(str::to_string),
        )))
    }

    pub async fn redirect(
        &self,
        provider_type: &str,
        provider_code: &str,
        headers: &HeaderMap,
    ) -> Response {
        if provider_type != DINGTALK_OAUTH && provider_type != FEISHU_OAUTH {
            return entry_point_response(is_html_request(headers), &self.auth_public_base_url);
        }
        let is_html = is_html_request(headers);
        let provider = match self.load_provider(provider_code).await {
            Ok(Some(provider)) if provider.provider_type == provider_type => provider,
            Ok(_) => {
                tracing::error!("{}", Messages::get0("error.authentication.idp.not_exist"));
                return entry_point_response(is_html, &self.auth_public_base_url);
            }
            Err(error) => {
                tracing::error!("{error}");
                return entry_point_response(is_html, &self.auth_public_base_url);
            }
        };
        let state = generate_state();
        let stored =
            build_stored_authorization_request(&provider, &self.auth_public_base_url, &state);
        let location = stored.authorization_uri.clone();
        let request_value = match serde_json::to_value(&stored) {
            Ok(value) => value,
            Err(error) => return exception_response(&BrainIdException::new(error.to_string())),
        };
        let (session_id, created) = resolve_or_create_session(headers);
        if let Err(error) = self
            .sessions
            .set(
                &session_id,
                OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE,
                request_value,
            )
            .await
        {
            return exception_response(&error);
        }
        let response = response_header_location(&location);
        attach_session_cookie(response, &session_id, created)
    }

    pub async fn callback(
        &self,
        provider_type: &str,
        provider_code: &str,
        query: &HashMap<String, String>,
        headers: &HeaderMap,
        client_ip: Option<&str>,
    ) -> Response {
        if provider_type != DINGTALK_OAUTH && provider_type != FEISHU_OAUTH {
            return entry_point_response(is_html_request(headers), &self.auth_public_base_url);
        }
        let Some(session_id) = session_id_from_headers(headers) else {
            return oauth_error_response();
        };
        let stored_value = match self
            .sessions
            .get(&session_id, OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE)
            .await
        {
            Ok(Some(value)) => value,
            _ => return oauth_error_response(),
        };
        let _ = self
            .sessions
            .remove(&session_id, OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE)
            .await;
        let Some(stored) = parse_stored_authorization_request(&stored_value) else {
            return oauth_error_response();
        };
        let is_dingtalk = provider_type == DINGTALK_OAUTH;
        let code_param = if is_dingtalk { "authCode" } else { "code" };
        let code = query.get(code_param).map(String::as_str).unwrap_or("");
        if code.is_empty() {
            tracing::error!(
                "{}",
                Messages::get0(if is_dingtalk {
                    "log.authentication.dingtalk.login_missing_code"
                } else {
                    "log.authentication.feishu.login_missing_code"
                })
            );
            return oauth_error_response();
        }
        let state_value = query.get("state").map(String::as_str).unwrap_or("");
        if state_value.is_empty() {
            tracing::error!(
                "{}",
                Messages::get0(if is_dingtalk {
                    "log.authentication.dingtalk.login_missing_state"
                } else {
                    "log.authentication.feishu.login_missing_state"
                })
            );
            return oauth_error_response();
        }
        if stored.state != state_value {
            tracing::error!(
                "{}",
                Messages::get0(if is_dingtalk {
                    "log.authentication.dingtalk.login_state_mismatch"
                } else {
                    "log.authentication.feishu.login_state_mismatch"
                })
            );
            return oauth_error_response();
        }
        let provider = match self.load_provider(provider_code).await {
            Ok(Some(provider)) => provider,
            _ => {
                tracing::error!(
                    "{}",
                    Messages::get0(if is_dingtalk {
                        "log.authentication.dingtalk.login_missing_config"
                    } else {
                        "log.authentication.feishu.login_missing_config"
                    })
                );
                return oauth_error_response();
            }
        };
        let profile = match self
            .oauth
            .load_user(&provider, code, &stored.redirect_uri)
            .await
        {
            Ok(profile) => profile,
            Err(_) => return oauth_error_response(),
        };
        if profile.open_id.trim().is_empty() {
            tracing::error!(
                "{}",
                Messages::get0(if is_dingtalk {
                    "log.authentication.dingtalk.login_missing_open_id"
                } else {
                    "log.authentication.feishu.login_missing_open_id"
                })
            );
            return oauth_error_response();
        }
        let details = IdentityProviderUserDetails {
            email: profile.email,
            state_code: profile.state_code,
            mobile: profile.mobile,
            nick_name: profile.nick_name,
            union_id: profile.union_id,
            open_id: profile.open_id,
            avatar_url: profile.avatar_url,
            provider_id: provider.id.clone(),
            provider_type: provider.provider_type.clone(),
            additional_info: BTreeMap::new(),
        };
        self.authenticate_provider_user(&session_id, &provider, details, query, headers, client_ip)
            .await
    }

    async fn authenticate_provider_user(
        &self,
        session_id: &str,
        provider: &RegisteredIdentityProvider,
        details: IdentityProviderUserDetails,
        query: &HashMap<String, String>,
        headers: &HeaderMap,
        client_ip: Option<&str>,
    ) -> Response {
        let is_html = is_html_request(headers);
        let now = Local::now().naive_local();
        if let Ok(Some((current_user_id, username))) =
            self.session_is_authenticated(session_id).await
        {
            let bind_service = IdentityProviderBindService::new(self.store.clone());
            if let Err(error) = bind_service
                .bind_user_idp(&current_user_id, &details, Some(&current_user_id), now)
                .await
            {
                return exception_response(&error);
            }
            let _ = username;
            let _ = (BIND_AFTER_AUTH_ATTRIBUTE, BIND_REDIRECT_ATTRIBUTE);
            if is_html {
                return bind_redirect_response(&bind_redirect_ok_html());
            }
            return response_ok_json();
        }

        let bind_service = IdentityProviderBindService::new(self.store.clone());
        let bound = match bind_service
            .check_idp_user_is_exist_bind(&details.open_id, &details.provider_id)
            .await
        {
            Ok(bound) => bound,
            Err(error) => return exception_response(&error),
        };
        if !bound {
            let existing_user = match self.store.find_user_by_external_id(&details.open_id).await {
                Ok(user) => user,
                Err(error) => return exception_response(&error),
            };
            let Some(user) = existing_user else {
                return self.not_bind_response(session_id, &details, is_html).await;
            };
            let user_id = user.base.id.clone().unwrap_or_default();
            match bind_service
                .bind_user_idp(&user_id, &details, None, now)
                .await
            {
                Ok(_) => {}
                Err(error) if error.error_code() == "user_bind_idp_error" => {
                    tracing::error!(
                        "{}",
                        Messages::get(
                            "log.authentication.idp_bind.auto_bind_failed",
                            &[details.provider_id.clone(), details.open_id.clone()]
                        )
                    );
                    return self.not_bind_response(session_id, &details, is_html).await;
                }
                Err(error) => return exception_response(&error),
            }
        }

        if let Err(error) = bind_service
            .update_third_party_user(&details, &details.provider_id, None, now)
            .await
        {
            return exception_response(&error);
        }
        let _ = self
            .sessions
            .set(session_id, BIND_REDIRECT_ATTRIBUTE, Value::Bool(true))
            .await;
        let user_details = match bind_service
            .get_user_details(&details.open_id, &details.provider_id)
            .await
        {
            Ok(user_details) => user_details,
            Err(error) => return exception_response(&error),
        };
        if !(user_details.enabled
            && user_details.account_non_locked
            && user_details.account_non_expired
            && user_details.credentials_non_expired)
        {
            return oauth_error_response();
        }
        self.completer
            .complete(LoginCompletionRequest {
                session_id: session_id.to_string(),
                details: user_details,
                provider_type: provider.provider_type.clone(),
                remember_me: remember_me_requested(query.get("remember-me").map(String::as_str)),
                is_html,
                bind_redirect: true,
                bind_after_auth: false,
                client_ip: client_ip.map(str::to_string),
                user_agent: crate::audit::user_agent_header(headers),
            })
            .await
    }

    async fn not_bind_response(
        &self,
        session_id: &str,
        details: &IdentityProviderUserDetails,
        is_html: bool,
    ) -> Response {
        let value = match serde_json::to_value(details) {
            Ok(value) => value,
            Err(error) => return exception_response(&BrainIdException::new(error.to_string())),
        };
        if let Err(error) = self
            .sessions
            .set(session_id, IDP_NOT_BIND_ATTRIBUTE, value)
            .await
        {
            return exception_response(&error);
        }
        let _ = self
            .sessions
            .remove(session_id, SESSION_AUTHENTICATION_ATTRIBUTE)
            .await;
        require_user_bind_response(is_html)
    }

    pub async fn bind_user(
        &self,
        query: &HashMap<String, String>,
        headers: &HeaderMap,
        body: &[u8],
        client_ip: Option<&str>,
    ) -> Response {
        let query_string = {
            let mut serializer = url::form_urlencoded::Serializer::new(String::new());
            for (key, value) in query {
                serializer.append_pair(key, value);
            }
            serializer.finish()
        };
        let params = form_parameter_map(Some(&query_string), body);
        let Some(session_id) = session_id_from_headers(headers) else {
            return empty_response();
        };
        let failure_context = LoginFailureContext {
            session_id: Some(session_id.clone()),
            client_ip: client_ip.map(str::to_string),
            user_agent: crate::audit::user_agent_header(headers),
        };
        if matches!(
            self.session_is_authenticated(&session_id).await,
            Ok(Some(_))
        ) {
            return empty_response();
        }
        let pending = match self.sessions.get(&session_id, IDP_NOT_BIND_ATTRIBUTE).await {
            Ok(Some(value)) => serde_json::from_value::<IdentityProviderUserDetails>(value).ok(),
            _ => None,
        };
        let Some(details) = pending else {
            return empty_response();
        };
        let username = params.get("username").map(|v| v.trim()).unwrap_or("");
        let encrypted_password = params.get("password").map(String::as_str).unwrap_or("");
        if username.is_empty() {
            return exception_response(&validation_exception(
                "validation.authentication.idp_bind.username.required",
            ));
        }
        if encrypted_password.is_empty() {
            return exception_response(&validation_exception(
                "validation.authentication.idp_bind.password.required",
            ));
        }
        let secret = match self.sessions.get(&session_id, "BRAINID_LOGIN_SECRET").await {
            Ok(Some(Value::String(secret))) => secret,
            _ => {
                tracing::error!(
                    "{}",
                    Messages::get(
                        "log.authentication.idp_bind.decrypt_password_failed",
                        &[username.to_string()]
                    )
                );
                return user_bind_failed_response();
            }
        };
        let Some(password) = decrypt_submitted_password(encrypted_password, &secret) else {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.authentication.idp_bind.decrypt_password_failed",
                    &[username.to_string()]
                )
            );
            return user_bind_failed_response();
        };
        let user = match SsoUserDetailsService::new(self.keyword_users.clone())
            .load_user_by_username(username)
            .await
        {
            Ok(user) => user,
            Err(_) => {
                let _ = crate::password::matches_blocking(
                    self.password_encoder.clone(),
                    password.clone(),
                    crate::password::DUMMY_PASSWORD_HASH.to_string(),
                )
                .await;
                self.record_bind_failure(username, failure_context.clone())
                    .await;
                return bad_credentials_response();
            }
        };
        let stored_password = user
            .password
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        let password_matches = match stored_password {
            Some(encoded) => {
                crate::password::matches_blocking(
                    self.password_encoder.clone(),
                    password.clone(),
                    encoded.to_string(),
                )
                .await
            }
            None => {
                let _ = crate::password::matches_blocking(
                    self.password_encoder.clone(),
                    password.clone(),
                    crate::password::DUMMY_PASSWORD_HASH.to_string(),
                )
                .await;
                false
            }
        };
        if !password_matches {
            tracing::debug!(
                "{}",
                Messages::get0("log.authentication.idp_bind.password_mismatch")
            );
            self.record_bind_failure(username, failure_context.clone())
                .await;
            return bad_credentials_response();
        }
        if !(user.enabled
            && user.account_non_locked
            && user.account_non_expired
            && user.credentials_non_expired)
        {
            self.record_bind_failure(username, failure_context).await;
            return bad_credentials_response();
        }
        if let Some(encoded) = stored_password
            && self.password_encoder.needs_rehash(encoded)
            && let Ok(new_hash) =
                crate::password::encode_blocking(self.password_encoder.clone(), password.clone())
                    .await
            && let Err(error) = self
                .keyword_users
                .update_password_hash(&user.id, &new_hash)
                .await
        {
            tracing::warn!(%error, "{}", Messages::get0("log.auth.password.rehash_failed"));
        }
        let bind_service = IdentityProviderBindService::new(self.store.clone());
        match bind_service
            .check_idp_user_is_exist_bind(&details.open_id, &details.provider_id)
            .await
        {
            Ok(true) => {
                tracing::error!(
                    "{}",
                    Messages::get(
                        "log.authentication.idp_bind.user_already_bound",
                        &[details.provider_id.clone(), details.open_id.clone()]
                    )
                );
                let mut response = web::json_response(&ApiRestResult::<()>::err_message(
                    Messages::get0("error.authentication.idp_user.exist_bind"),
                    "idp_user_exist_bind",
                ));
                *response.status_mut() = StatusCode::BAD_REQUEST;
                return response;
            }
            Ok(false) => {}
            Err(error) => return idp_error_body(&error),
        }
        let now = Local::now().naive_local();
        match bind_service
            .bind_user_idp(&user.id, &details, None, now)
            .await
        {
            Ok(_) => {}
            Err(error) => return idp_error_body(&error),
        }
        let _ = self
            .sessions
            .remove(&session_id, IDP_NOT_BIND_ATTRIBUTE)
            .await;
        self.completer
            .complete(LoginCompletionRequest {
                session_id: session_id.clone(),
                details: user,
                provider_type: details.provider_type.clone(),
                remember_me: remember_me_requested(params.get("remember-me").map(String::as_str)),
                is_html: is_html_request(headers),
                bind_redirect: false,
                bind_after_auth: false,
                client_ip: client_ip.map(str::to_string),
                user_agent: crate::audit::user_agent_header(headers),
            })
            .await
    }

    async fn record_bind_failure(&self, username: &str, context: LoginFailureContext) {
        if let Some(recorder) = &self.failure_recorder {
            recorder.record(username, context).await;
        }
    }
}

pub async fn redirect_handler(
    State(state): State<IdpLoginState>,
    Path((provider_type, provider_code)): Path<(String, String)>,
    headers: HeaderMap,
) -> Response {
    state
        .redirect(&provider_type, &provider_code, &headers)
        .await
}

pub async fn callback_handler(
    State(state): State<IdpLoginState>,
    Path((provider_type, provider_code)): Path<(String, String)>,
    Query(query): Query<HashMap<String, String>>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
) -> Response {
    let client_ip = client_ip.map(|Extension(LoginClientIp(ip))| ip);
    state
        .callback(
            &provider_type,
            &provider_code,
            &query,
            &headers,
            client_ip.as_deref(),
        )
        .await
}

pub async fn bind_handler(
    State(state): State<IdpLoginState>,
    Query(query): Query<HashMap<String, String>>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    body: Bytes,
) -> Response {
    let client_ip = client_ip.map(|Extension(LoginClientIp(ip))| ip);
    state
        .bind_user(&query, &headers, &body, client_ip.as_deref())
        .await
}

pub struct ReqwestIdpOAuthClient {
    client: reqwest::Client,
}

impl Default for ReqwestIdpOAuthClient {
    fn default() -> Self {
        Self::new()
    }
}

impl ReqwestIdpOAuthClient {
    pub fn new() -> Self {
        let client = reqwest::Client::builder()
            .timeout(Duration::from_secs(10))
            .build()
            .unwrap_or_default();
        Self { client }
    }

    pub fn with_client(client: reqwest::Client) -> Self {
        Self { client }
    }

    async fn dingtalk_token(
        &self,
        app_key: &str,
        app_secret: &str,
        code: &str,
    ) -> Result<String, BrainIdException> {
        let response = self
            .client
            .post(DINGTALK_TOKEN_URL)
            .json(&serde_json::json!({
                "clientId": app_key,
                "clientSecret": app_secret,
                "code": code,
                "grantType": "authorization_code",
            }))
            .send()
            .await
            .map_err(|error| {
                let message = Messages::get(
                    "log.authentication.dingtalk.user_token_failed",
                    &[error.to_string()],
                );
                tracing::error!("{message}");
                oauth_client_error(&message)
            })?;
        let value: Value = response.json().await.map_err(|error| {
            let message = Messages::get(
                "log.authentication.dingtalk.user_token_failed",
                &[error.to_string()],
            );
            tracing::error!("{message}");
            oauth_client_error(&message)
        })?;
        let token = value
            .get("accessToken")
            .and_then(Value::as_str)
            .filter(|token| !token.is_empty());
        match token {
            Some(token) => Ok(token.to_string()),
            None => {
                tracing::error!(
                    "{}",
                    Messages::get0("log.authentication.dingtalk.login_missing_access_token")
                );
                Err(oauth_client_error("get_userinfo_error_code"))
            }
        }
    }

    async fn dingtalk_userinfo(
        &self,
        access_token: &str,
    ) -> Result<ProviderUserProfile, BrainIdException> {
        let response = self
            .client
            .get(DINGTALK_USERINFO_URL)
            .header("x-acs-dingtalk-access-token", access_token)
            .send()
            .await
            .map_err(|error| {
                let message = Messages::get(
                    "log.authentication.dingtalk.user_info_failed",
                    &[error.to_string()],
                );
                tracing::error!("{message}");
                oauth_client_error(&message)
            })?;
        let value: Value = response.json().await.map_err(|error| {
            let message = Messages::get(
                "log.authentication.dingtalk.user_info_failed",
                &[error.to_string()],
            );
            tracing::error!("{message}");
            oauth_client_error(&message)
        })?;
        Ok(dingtalk_profile_from_value(&value))
    }

    async fn feishu_access_token(
        &self,
        app_id: &str,
        app_secret: &str,
        code: &str,
        redirect_uri: &str,
    ) -> Result<String, BrainIdException> {
        let response = self
            .client
            .post(FEISHU_TOKEN_URL)
            .form(&[
                ("client_id", app_id),
                ("client_secret", app_secret),
                ("code", code),
                ("redirect_uri", redirect_uri),
                ("grant_type", "authorization_code"),
            ])
            .send()
            .await
            .map_err(|error| oauth_client_error(&error.to_string()))?;
        let value: Value = response
            .json()
            .await
            .map_err(|error| oauth_client_error(&error.to_string()))?;
        value
            .get("access_token")
            .and_then(Value::as_str)
            .filter(|token| !token.is_empty())
            .map(str::to_string)
            .ok_or_else(|| {
                tracing::error!(
                    "{}",
                    Messages::get0("log.authentication.feishu.login_missing_access_token")
                );
                oauth_client_error("get_userinfo_error_code")
            })
    }

    async fn feishu_userinfo(
        &self,
        access_token: &str,
    ) -> Result<ProviderUserProfile, BrainIdException> {
        let response = self
            .client
            .get(FEISHU_USERINFO_URL)
            .header("authorization", format!("Bearer {access_token}"))
            .send()
            .await
            .map_err(|error| oauth_client_error(&error.to_string()))?;
        let value: Value = response
            .json()
            .await
            .map_err(|error| oauth_client_error(&error.to_string()))?;
        Ok(feishu_profile_from_value(&value))
    }
}

fn oauth_client_error(message: &str) -> BrainIdException {
    BrainIdException::detailed("get_userinfo_error_code", message, 400)
}

fn dingtalk_profile_from_value(value: &Value) -> ProviderUserProfile {
    let text = |key: &str| value.get(key).and_then(Value::as_str).map(str::to_string);
    ProviderUserProfile {
        open_id: text("openId").unwrap_or_default(),
        union_id: text("unionId"),
        email: text("email"),
        mobile: text("mobile"),
        state_code: text("stateCode"),
        nick_name: text("nick"),
        avatar_url: text("avatarUrl"),
    }
}

fn feishu_profile_from_value(value: &Value) -> ProviderUserProfile {
    let text = |key: &str| value.get(key).and_then(Value::as_str).map(str::to_string);
    ProviderUserProfile {
        open_id: text("open_id").unwrap_or_default(),
        union_id: text("union_id"),
        email: text("email"),
        mobile: text("mobile"),
        state_code: None,
        nick_name: text("name"),
        avatar_url: text("avatar_url"),
    }
}

#[async_trait]
impl IdpOAuthClient for ReqwestIdpOAuthClient {
    async fn load_user(
        &self,
        provider: &RegisteredIdentityProvider,
        code: &str,
        redirect_uri: &str,
    ) -> Result<ProviderUserProfile, BrainIdException> {
        match &provider.config {
            IdpProviderConfig::DingTalk {
                app_key,
                app_secret,
                ..
            } => {
                let token = self.dingtalk_token(app_key, app_secret, code).await?;
                self.dingtalk_userinfo(&token).await
            }
            IdpProviderConfig::FeiShu { app_id, app_secret } => {
                let token = self
                    .feishu_access_token(app_id, app_secret, code, redirect_uri)
                    .await?;
                self.feishu_userinfo(&token).await
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use axum::Router;
    use axum::body::Body;
    use axum::http::{Request as HttpRequest, StatusCode};
    use axum::routing::{get, post};
    use brainid_communal::entity::account::row::UserIdpBindRow;
    use brainid_communal::entity::account::{ThirdPartyUserEntity, UserEntity, UserIdpBindEntity};
    use brainid_support::repository::base::BaseEntity;
    use http_body_util::BodyExt;
    use serde_json::Value;
    use tower::ServiceExt;

    use super::*;
    use crate::login_flow::LoginCompletionRequest;

    fn provider_entity(provider_type: &str, config: Value) -> IdentityProviderEntity {
        IdentityProviderEntity {
            base: BaseEntity {
                id: Some("idp-1".into()),
                ..Default::default()
            },
            name: Some("Provider".into()),
            code: Some("provider-code".into()),
            r#type: Some(provider_type.into()),
            config: Some(config.to_string()),
            enabled: Some(true),
            displayed: Some(true),
            ..Default::default()
        }
    }

    struct FakeProviders {
        entity: Option<IdentityProviderEntity>,
    }

    #[async_trait]
    impl IdentityProviderConfigSource for FakeProviders {
        async fn find_enabled(
            &self,
            _code: &str,
        ) -> Result<Option<IdentityProviderEntity>, BrainIdException> {
            Ok(self.entity.clone())
        }
    }

    #[derive(Default)]
    struct FakeStore {
        provider: Mutex<Option<IdentityProviderEntity>>,
        bind: Mutex<Option<UserIdpBindRow>>,
        third_party: Mutex<Option<ThirdPartyUserEntity>>,
        saved_binds: Mutex<Vec<UserIdpBindEntity>>,
        saved_third_party: Mutex<Vec<ThirdPartyUserEntity>>,
        count: Mutex<i64>,
        user: Mutex<Option<UserEntity>>,
        external_user: Mutex<Option<UserEntity>>,
    }

    #[async_trait]
    impl IdentityProviderStore for FakeStore {
        async fn find_provider(
            &self,
            _provider_id: &str,
        ) -> Result<Option<IdentityProviderEntity>, BrainIdException> {
            Ok(self.provider.lock().unwrap().clone())
        }
        async fn find_idp_bind(
            &self,
            _provider_id: &str,
            _open_id: &str,
        ) -> Result<Option<UserIdpBindRow>, BrainIdException> {
            Ok(self.bind.lock().unwrap().clone())
        }
        async fn find_third_party_user(
            &self,
            _open_id: &str,
            _provider_id: &str,
        ) -> Result<Option<ThirdPartyUserEntity>, BrainIdException> {
            Ok(self.third_party.lock().unwrap().clone())
        }
        async fn count_binds_for_third_party_user(
            &self,
            _third_party_user_id: &str,
        ) -> Result<i64, BrainIdException> {
            Ok(*self.count.lock().unwrap())
        }
        async fn save_third_party_user(
            &self,
            user: &ThirdPartyUserEntity,
        ) -> Result<ThirdPartyUserEntity, BrainIdException> {
            let mut saved = user.clone();
            if saved.base.id.is_none() {
                saved.base.id = Some("tp-1".into());
            }
            self.saved_third_party.lock().unwrap().push(saved.clone());
            *self.third_party.lock().unwrap() = Some(saved.clone());
            Ok(saved)
        }
        async fn save_idp_bind(&self, bind: &UserIdpBindEntity) -> Result<(), BrainIdException> {
            self.saved_binds.lock().unwrap().push(bind.clone());
            Ok(())
        }
        async fn find_user_by_id(
            &self,
            _user_id: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.lock().unwrap().clone())
        }
        async fn find_user_by_external_id(
            &self,
            _external_id: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.external_user.lock().unwrap().clone())
        }
    }

    struct FakeUsers {
        user: Option<UserEntity>,
    }

    #[async_trait]
    impl SsoUserLookup for FakeUsers {
        async fn find_user(&self, _keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.clone())
        }
    }

    #[derive(Default)]
    struct FakeOAuth {
        profile: Mutex<Option<ProviderUserProfile>>,
        calls: Mutex<Vec<(String, String, String)>>,
    }

    #[async_trait]
    impl IdpOAuthClient for FakeOAuth {
        async fn load_user(
            &self,
            provider: &RegisteredIdentityProvider,
            code: &str,
            redirect_uri: &str,
        ) -> Result<ProviderUserProfile, BrainIdException> {
            self.calls.lock().unwrap().push((
                provider.provider_type.clone(),
                code.to_string(),
                redirect_uri.to_string(),
            ));
            Ok(self.profile.lock().unwrap().clone().unwrap_or_default())
        }
    }

    #[derive(Default)]
    struct FakeSessions {
        values: Mutex<HashMap<(String, String), Value>>,
        removed: Mutex<Vec<(String, String)>>,
    }

    #[async_trait]
    impl SessionAttributes for FakeSessions {
        async fn get(
            &self,
            session_id: &str,
            name: &str,
        ) -> Result<Option<Value>, BrainIdException> {
            Ok(self
                .values
                .lock()
                .unwrap()
                .get(&(session_id.to_string(), name.to_string()))
                .cloned())
        }
        async fn set(
            &self,
            session_id: &str,
            name: &str,
            value: Value,
        ) -> Result<(), BrainIdException> {
            self.values
                .lock()
                .unwrap()
                .insert((session_id.to_string(), name.to_string()), value);
            Ok(())
        }
        async fn remove(&self, session_id: &str, name: &str) -> Result<(), BrainIdException> {
            self.removed
                .lock()
                .unwrap()
                .push((session_id.to_string(), name.to_string()));
            self.values
                .lock()
                .unwrap()
                .remove(&(session_id.to_string(), name.to_string()));
            Ok(())
        }
    }

    struct NoopEncoder;

    impl PasswordEncoder for NoopEncoder {
        fn matches(&self, raw: &str, encoded: &str) -> bool {
            raw == encoded
        }
        fn encode(&self, _raw: &str) -> Result<String, BrainIdException> {
            Ok(String::new())
        }
    }

    struct RecordingCompleter {
        requests: Mutex<Vec<LoginCompletionRequest>>,
    }

    #[async_trait]
    impl LoginCompleter for RecordingCompleter {
        async fn complete(&self, request: LoginCompletionRequest) -> Response {
            self.requests.lock().unwrap().push(request);
            response_ok_json()
        }
    }

    fn user() -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            email: Some("alice@example.com".into()),
            password: Some("secret".into()),
            ..Default::default()
        }
    }

    struct Fixture {
        store: Arc<FakeStore>,
        sessions: Arc<FakeSessions>,
        oauth: Arc<FakeOAuth>,
        completer: Arc<RecordingCompleter>,
        failure_recorder: Arc<RecordingFailureRecorder>,
        app: Router,
    }

    #[derive(Default)]
    struct RecordingFailureRecorder {
        recorded: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl LoginFailureRecorder for RecordingFailureRecorder {
        async fn record(&self, keyword: &str, _context: LoginFailureContext) {
            self.recorded.lock().unwrap().push(keyword.to_string());
        }
    }

    fn fixture(provider_type: &str, with_code: bool, authenticated: bool, bound: bool) -> Fixture {
        let config = if provider_type == DINGTALK_OAUTH {
            serde_json::json!({"appKey":"ding-key","appSecret":"ding-secret","corpId":"corp-1"})
        } else {
            serde_json::json!({"appId":"feishu-id","appSecret":"feishu-secret"})
        };
        let entity = provider_entity(provider_type, config);
        let store = Arc::new(FakeStore::default());
        *store.provider.lock().unwrap() = Some(entity.clone());
        if bound {
            *store.bind.lock().unwrap() = Some(UserIdpBindRow {
                user_id: Some("user-1".into()),
                open_id: Some("open-1".into()),
                idp_id: Some("idp-1".into()),
                ..Default::default()
            });
            *store.user.lock().unwrap() = Some(user());
        }
        let sessions = Arc::new(FakeSessions::default());
        if authenticated {
            sessions.values.lock().unwrap().insert(
                ("session-1".into(), SESSION_AUTHENTICATION_ATTRIBUTE.into()),
                serde_json::json!({"authenticated": true, "userId": "user-1", "username": "alice"}),
            );
        }
        let oauth = Arc::new(FakeOAuth::default());
        *oauth.profile.lock().unwrap() = Some(ProviderUserProfile {
            open_id: "open-1".into(),
            union_id: Some("union-1".into()),
            email: Some("alice@example.com".into()),
            mobile: Some("13800138000".into()),
            state_code: Some("86".into()),
            nick_name: Some("Alice".into()),
            avatar_url: Some("https://avatar".into()),
        });
        let completer = Arc::new(RecordingCompleter {
            requests: Mutex::new(Vec::new()),
        });
        let failure_recorder = Arc::new(RecordingFailureRecorder::default());
        let state = IdpLoginState {
            providers: Arc::new(FakeProviders {
                entity: Some(entity),
            }),
            store: store.clone(),
            keyword_users: Arc::new(FakeUsers {
                user: with_code.then(user),
            }),
            sessions: sessions.clone(),
            oauth: oauth.clone(),
            completer: completer.clone(),
            password_encoder: Arc::new(NoopEncoder),
            auth_public_base_url: "https://auth.example.com".into(),
            failure_recorder: Some(failure_recorder.clone()),
        };
        let app = Router::new()
            .route(
                "/login/{provider_type}/{provider_code}",
                get(callback_handler),
            )
            .route(
                "/authn/{provider_type}/{provider_code}",
                get(redirect_handler),
            )
            .route("/login/idp_bind_user", post(bind_handler))
            .with_state(state.clone());
        Fixture {
            store,
            sessions,
            oauth,
            completer,
            failure_recorder,
            app,
        }
    }

    async fn response_json(response: Response) -> Value {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        serde_json::from_slice(&bytes).unwrap()
    }

    fn session_cookie_value() -> String {
        use base64::Engine;
        format!(
            "v1.{}",
            base64::engine::general_purpose::URL_SAFE_NO_PAD.encode("auth=session-1")
        )
    }

    #[test]
    fn parses_plain_identity_provider_configs() {
        let plain = parse_registered_provider(provider_entity(
            DINGTALK_OAUTH,
            serde_json::json!({"appKey":"k","appSecret":"s","corpId":"c"}),
        ))
        .unwrap();
        assert_eq!(
            plain.config,
            IdpProviderConfig::DingTalk {
                app_key: "k".into(),
                app_secret: "s".into(),
                corp_id: Some("c".into())
            }
        );
    }

    #[test]
    fn builds_dingtalk_redirect_with_corp_scope_and_feishu_redirect_without_scope() {
        let ding = parse_registered_provider(provider_entity(
            DINGTALK_OAUTH,
            serde_json::json!({"appKey":"k","appSecret":"s","corpId":"c"}),
        ))
        .unwrap();
        let stored =
            build_stored_authorization_request(&ding, "https://auth.example.com/", "state-1");
        assert!(
            stored
                .authorization_uri
                .starts_with("https://login.dingtalk.com/oauth2/auth?")
        );
        assert!(stored.authorization_uri.contains("scope=openid%20corpid"));
        assert!(stored.authorization_uri.contains("corpid=c"));
        assert!(stored.authorization_uri.contains("prompt=consent"));
        assert!(stored.authorization_uri.contains("state=state-1"));
        assert_eq!(
            stored.redirect_uri,
            format!("https://auth.example.com{API_PATH}/login/dingtalk_oauth/provider-code")
        );

        let fei = parse_registered_provider(provider_entity(
            FEISHU_OAUTH,
            serde_json::json!({"appId":"id","appSecret":"secret"}),
        ))
        .unwrap();
        let stored =
            build_stored_authorization_request(&fei, "https://auth.example.com", "state-2");
        assert!(
            stored
                .authorization_uri
                .starts_with("https://passport.feishu.cn/suite/passport/oauth/authorize?")
        );
        assert!(stored.authorization_uri.contains("client_id=id"));
        assert!(stored.authorization_uri.contains("response_type=code"));
        assert!(stored.authorization_uri.contains("state=state-2"));
        assert!(!stored.authorization_uri.contains("scope="));
    }

    #[test]
    fn parses_legacy_oauth2_authorization_request_session_values() {
        let value = serde_json::json!([
            "brainid.security.oauth2.core.endpoint.OAuth2AuthorizationRequest",
            {
                "authorizationUri": "https://login.dingtalk.com/oauth2/auth",
                "clientId": "k",
                "redirectUri": "https://auth.example.com/apis/brainid.tolim.cn/v1/login/dingtalk_oauth/abc",
                "scopes": ["openid"],
                "state": "state-9",
                "additionalParameters": {},
                "attributes": {"response_type": "code"}
            }
        ]);
        let stored = parse_stored_authorization_request(&value).unwrap();
        assert_eq!(stored.state, "state-9");
        assert_eq!(stored.provider_type, DINGTALK_OAUTH);
        assert_eq!(stored.provider_code, "abc");
    }

    fn request(
        method: &str,
        uri: &str,
        cookie: Option<&str>,
        body: Option<&str>,
    ) -> HttpRequest<Body> {
        let mut builder = HttpRequest::builder().method(method).uri(uri);
        if let Some(cookie) = cookie {
            builder = builder.header("cookie", cookie);
        }
        if body.is_some() {
            builder = builder.header("content-type", "application/x-www-form-urlencoded");
        }
        builder
            .body(Body::from(body.unwrap_or("").to_string()))
            .unwrap()
    }

    #[tokio::test]
    async fn redirect_stores_state_in_session_and_returns_302() {
        for provider_type in [DINGTALK_OAUTH, FEISHU_OAUTH] {
            let fixture = fixture(provider_type, true, false, false);
            let response = fixture
                .app
                .clone()
                .oneshot(request(
                    "GET",
                    &format!("/authn/{provider_type}/provider-code"),
                    None,
                    None,
                ))
                .await
                .unwrap();
            assert_eq!(response.status(), StatusCode::FOUND);
            let location = response
                .headers()
                .get("location")
                .unwrap()
                .to_str()
                .unwrap()
                .to_string();
            assert!(location.starts_with("https://"));
            assert!(location.contains("state="));
            let values = fixture.sessions.values.lock().unwrap();
            let stored = values
                .values()
                .find(|value| value.get("state").is_some())
                .unwrap()
                .clone();
            assert_eq!(stored["providerType"], provider_type);
            assert_eq!(stored["providerCode"], "provider-code");

            assert!(response.extensions().get::<web::SessionCookie>().is_some());
        }
    }

    #[tokio::test]
    async fn callback_requires_matching_state_and_code() {
        let fixture = fixture(DINGTALK_OAUTH, true, false, true);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "dingtalk_oauth",
                "authorizationUri": "https://login.dingtalk.com/oauth2/auth", "redirectUri": "https://auth.example.com/cb",
                "clientId": "k", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "GET",
                "/login/dingtalk_oauth/provider-code?authCode=abc",
                Some(&cookie),
                None,
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = response_json(response).await;
        assert_eq!(body["status"], "EX000101");

        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "dingtalk_oauth",
                "authorizationUri": "https://login.dingtalk.com/oauth2/auth", "redirectUri": "https://auth.example.com/cb",
                "clientId": "k", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "GET",
                "/login/dingtalk_oauth/provider-code?authCode=abc&state=other",
                Some(&cookie),
                None,
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    }

    #[tokio::test]
    async fn bind_user_records_login_failure_for_wrong_password() {
        let fixture = fixture(FEISHU_OAUTH, true, false, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        let details = IdentityProviderUserDetails {
            open_id: "open-1".into(),
            provider_id: "idp-1".into(),
            provider_type: FEISHU_OAUTH.into(),
            ..Default::default()
        };
        let key = brainid_support::crypto::generate_aes_key();
        let encrypted = brainid_support::crypto::aes_gcm_encrypt("wrong", &key).unwrap();
        {
            let mut values = fixture.sessions.values.lock().unwrap();
            values.insert(
                ("session-1".into(), IDP_NOT_BIND_ATTRIBUTE.into()),
                serde_json::to_value(details).unwrap(),
            );
            values.insert(
                ("session-1".into(), "BRAINID_LOGIN_SECRET".into()),
                Value::String(key),
            );
        }
        let body = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("username", "alice")
            .append_pair("password", &encrypted)
            .finish();
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "POST",
                "/login/idp_bind_user",
                Some(&cookie),
                Some(&body),
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(
            *fixture.failure_recorder.recorded.lock().unwrap(),
            vec!["alice".to_string()]
        );
    }

    #[tokio::test]
    async fn bound_callback_completes_login_with_the_provider_factor() {
        let fixture = fixture(DINGTALK_OAUTH, true, false, true);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "dingtalk_oauth",
                "authorizationUri": "https://login.dingtalk.com/oauth2/auth", "redirectUri": "https://auth.example.com/cb",
                "clientId": "k", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "GET",
                "/login/dingtalk_oauth/provider-code?authCode=abc&state=s1",
                Some(&cookie),
                None,
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let requests = fixture.completer.requests.lock().unwrap();
        assert_eq!(requests.len(), 1);
        assert_eq!(requests[0].provider_type, DINGTALK_OAUTH);
        assert_eq!(requests[0].details.id, "user-1");
        assert!(requests[0].bind_redirect);
        assert_eq!(fixture.oauth.calls.lock().unwrap()[0].1, "abc");
        assert_eq!(
            fixture
                .sessions
                .values
                .lock()
                .unwrap()
                .get(&("session-1".into(), BIND_REDIRECT_ATTRIBUTE.into())),
            Some(&Value::Bool(true))
        );
    }

    #[tokio::test]
    async fn unbound_callback_returns_require_user_bind_and_stores_pending_details() {
        let fixture = fixture(FEISHU_OAUTH, false, false, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "feishu_oauth",
                "authorizationUri": "https://passport.feishu.cn/suite/passport/oauth/authorize", "redirectUri": "https://auth.example.com/cb",
                "clientId": "id", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "GET",
                "/login/feishu_oauth/provider-code?code=abc&state=s1",
                Some(&cookie),
                None,
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = response_json(response).await;
        assert_eq!(body["status"], "require_user_bind");
        assert_eq!(body["message"], "require_user_bind");
        assert!(fixture.completer.requests.lock().unwrap().is_empty());
        let pending = fixture
            .sessions
            .values
            .lock()
            .unwrap()
            .get(&("session-1".into(), IDP_NOT_BIND_ATTRIBUTE.into()))
            .cloned()
            .unwrap();
        assert_eq!(pending["openId"], "open-1");
        assert_eq!(pending["providerId"], "idp-1");
    }

    #[tokio::test]
    async fn html_fallback_callback_returns_the_popup_template() {
        let fixture = fixture(FEISHU_OAUTH, false, false, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "feishu_oauth",
                "authorizationUri": "https://passport.feishu.cn/suite/passport/oauth/authorize", "redirectUri": "https://auth.example.com/cb",
                "clientId": "id", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let mut request = request(
            "GET",
            "/login/feishu_oauth/provider-code?code=abc&state=s1",
            Some(&cookie),
            None,
        );
        request
            .headers_mut()
            .insert("accept", "text/html".parse().unwrap());
        let response = fixture.app.clone().oneshot(request).await.unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let content_type = response
            .headers()
            .get("content-type")
            .unwrap()
            .to_str()
            .unwrap()
            .to_string();
        assert!(content_type.contains("text/html"));
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        let html = String::from_utf8(bytes.to_vec()).unwrap();
        assert!(html.contains("window.opener.postMessage("));
    }

    #[tokio::test]
    async fn bind_user_authenticates_and_completes_the_pending_identity() {
        let fixture = fixture(FEISHU_OAUTH, true, false, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        let details = IdentityProviderUserDetails {
            open_id: "open-1".into(),
            provider_id: "idp-1".into(),
            provider_type: FEISHU_OAUTH.into(),
            ..Default::default()
        };
        let key = brainid_support::crypto::generate_aes_key();
        let encrypted = brainid_support::crypto::aes_gcm_encrypt("secret", &key).unwrap();
        {
            let mut values = fixture.sessions.values.lock().unwrap();
            values.insert(
                ("session-1".into(), IDP_NOT_BIND_ATTRIBUTE.into()),
                serde_json::to_value(details).unwrap(),
            );
            values.insert(
                ("session-1".into(), "BRAINID_LOGIN_SECRET".into()),
                Value::String(key),
            );
        }
        let body = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("username", "alice")
            .append_pair("password", &encrypted)
            .finish();
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "POST",
                "/login/idp_bind_user",
                Some(&cookie),
                Some(&body),
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let requests = fixture.completer.requests.lock().unwrap();
        assert_eq!(requests.len(), 1);
        assert_eq!(requests[0].provider_type, FEISHU_OAUTH);
        assert_eq!(requests[0].details.id, "user-1");
        assert_eq!(fixture.store.saved_binds.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn bind_user_returns_empty_200_without_a_pending_identity_or_wrong_password() {
        let fixture = fixture(FEISHU_OAUTH, true, false, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "POST",
                "/login/idp_bind_user",
                Some(&cookie),
                Some("username=a&password=b"),
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        assert!(bytes.is_empty());

        let details = IdentityProviderUserDetails {
            open_id: "open-1".into(),
            provider_id: "idp-1".into(),
            provider_type: FEISHU_OAUTH.into(),
            ..Default::default()
        };
        let key = brainid_support::crypto::generate_aes_key();
        let encrypted = brainid_support::crypto::aes_gcm_encrypt("wrong", &key).unwrap();
        {
            let mut values = fixture.sessions.values.lock().unwrap();
            values.insert(
                ("session-1".into(), IDP_NOT_BIND_ATTRIBUTE.into()),
                serde_json::to_value(details).unwrap(),
            );
            values.insert(
                ("session-1".into(), "BRAINID_LOGIN_SECRET".into()),
                Value::String(key),
            );
        }
        let body = url::form_urlencoded::Serializer::new(String::new())
            .append_pair("username", "alice")
            .append_pair("password", &encrypted)
            .finish();
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "POST",
                "/login/idp_bind_user",
                Some(&cookie),
                Some(&body),
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let value = response_json(response).await;
        assert_eq!(value["status"], "EX000101");
    }

    #[tokio::test]
    async fn already_authenticated_callback_binds_to_the_current_user() {
        let fixture = fixture(FEISHU_OAUTH, false, true, false);
        let cookie = format!("{}={}", web::SESSION_COOKIE_NAME, session_cookie_value());
        fixture.sessions.values.lock().unwrap().insert(
            ("session-1".into(), OAUTH2_AUTHORIZATION_REQUEST_ATTRIBUTE.into()),
            serde_json::json!({
                "state": "s1", "providerCode": "provider-code", "providerType": "feishu_oauth",
                "authorizationUri": "https://passport.feishu.cn/suite/passport/oauth/authorize", "redirectUri": "https://auth.example.com/cb",
                "clientId": "id", "scopes": [], "additionalParameters": {}, "attributes": {}
            }),
        );
        let response = fixture
            .app
            .clone()
            .oneshot(request(
                "GET",
                "/login/feishu_oauth/provider-code?code=abc&state=s1",
                Some(&cookie),
                None,
            ))
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        assert!(fixture.completer.requests.lock().unwrap().is_empty());
        let saved = fixture.store.saved_binds.lock().unwrap();
        assert_eq!(saved.len(), 1);
        assert_eq!(saved[0].user_id.as_deref(), Some("user-1"));
    }
}
