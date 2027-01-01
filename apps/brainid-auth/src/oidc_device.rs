use std::collections::{BTreeMap, BTreeSet};
use std::sync::{Arc, Mutex};

use axum::Json;
use axum::body::Bytes;
use axum::extract::State;
use axum::http::{HeaderMap, Method, StatusCode, Uri};
use axum::response::{IntoResponse, Response};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::RegisteredClient;
use brainid_protocol_oidc::constants::{
    OIDC_PROTOCOL_CACHE_PREFIX, TOKEN_REQUEST_ERROR_URI, grant_types, parameter_names, scopes,
    token_types,
};
use brainid_protocol_oidc::error::{OAuth2Error, error_codes};
use brainid_protocol_oidc::principal::PrincipalAuthentication;
use brainid_protocol_oidc::request::{
    AccessTokenAuthentication, ClientPrincipal, TokenEndpointResponse,
};
use brainid_protocol_oidc::services::{KeyValueStore, OAuth2AuthorizationConsent, generate_key};
use brainid_protocol_oidc::token::{AuthorizationToken, OAuth2AccessToken, OAuth2RefreshToken};
use brainid_protocol_oidc::token_generation::{
    GeneratedToken, TokenGenerationContext, TokenGenerator,
};
use brainid_protocol_oidc::validation::RequestParameters;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};

use crate::oidc_http::{self, OidcState};

pub const DEVICE_CODE_GRANT_TYPE: &str = "urn:ietf:params:oauth:grant-type:device_code";
const DEVICE_ERROR_URI: &str = "https://datatracker.ietf.org/doc/html/rfc8628#section-3.5";
const DEVICE_CONSENT_SUCCESS_REDIRECT: &str = "/?success";
const USER_CODE_ALPHABET: &[u8] = b"BCDFGHJKLMNPQRSTVWXZ";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct DeviceAuthorizationState {
    pub registered_client_id: String,
    pub requested_scopes: BTreeSet<String>,
    pub authorized_scopes: Option<BTreeSet<String>>,
    pub user_code: String,
    pub expires_at: Option<DateTime<Utc>>,
    pub principal: Option<PrincipalAuthentication>,
    pub user_code_invalidated: bool,
    pub device_code_invalidated: bool,
    pub denied: bool,
    pub consent_state: Option<String>,
}

pub trait DeviceAuthorizationStore: Send + Sync {
    fn save(
        &self,
        device_code: &str,
        authorization: &DeviceAuthorizationState,
    ) -> Result<(), BrainIdException>;

    fn find(&self, device_code: &str)
    -> Result<Option<DeviceAuthorizationState>, BrainIdException>;

    fn consume(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException>;

    fn bind_user_code(&self, user_code: &str, device_code: &str) -> Result<(), BrainIdException>;

    fn find_device_code_by_user_code(
        &self,
        user_code: &str,
    ) -> Result<Option<String>, BrainIdException>;
}

fn storage_error(error: String) -> BrainIdException {
    BrainIdException::new(error)
}

fn device_key(device_code: &str) -> String {
    format!("protocol:oidc:device_code:{}", generate_key(device_code))
}

fn user_code_key(user_code: &str) -> String {
    format!("protocol:oidc:device_user_code:{}", generate_key(user_code))
}

pub struct RedisDeviceAuthorizationStore {
    store: std::sync::Arc<dyn KeyValueStore>,
}

impl RedisDeviceAuthorizationStore {
    pub fn new(store: std::sync::Arc<dyn KeyValueStore>) -> Self {
        Self { store }
    }

    fn ttl_seconds(authorization: &DeviceAuthorizationState) -> u64 {
        authorization
            .expires_at
            .map(|expires_at| (expires_at - Utc::now()).num_seconds())
            .unwrap_or_default()
            .max(1) as u64
    }
}

impl DeviceAuthorizationStore for RedisDeviceAuthorizationStore {
    fn save(
        &self,
        device_code: &str,
        authorization: &DeviceAuthorizationState,
    ) -> Result<(), BrainIdException> {
        let payload = serde_json::to_string(authorization)
            .map_err(|error| storage_error(error.to_string()))?;
        self.store
            .set_ex(
                &device_key(device_code),
                &payload,
                Self::ttl_seconds(authorization),
            )
            .map_err(storage_error)
    }

    fn find(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        let Some(payload) = self
            .store
            .get(&device_key(device_code))
            .map_err(storage_error)?
        else {
            return Ok(None);
        };
        let authorization = serde_json::from_str(&payload)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(Some(authorization))
    }

    fn consume(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        let Some(payload) = self
            .store
            .take(&device_key(device_code))
            .map_err(storage_error)?
        else {
            return Ok(None);
        };
        let authorization = serde_json::from_str(&payload)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        Ok(Some(authorization))
    }

    fn bind_user_code(&self, user_code: &str, device_code: &str) -> Result<(), BrainIdException> {
        let Some(authorization) = self.find(device_code)? else {
            return Ok(());
        };
        self.store
            .set_ex(
                &user_code_key(user_code),
                device_code,
                Self::ttl_seconds(&authorization),
            )
            .map_err(storage_error)
    }

    fn find_device_code_by_user_code(
        &self,
        user_code: &str,
    ) -> Result<Option<String>, BrainIdException> {
        self.store
            .get(&user_code_key(user_code))
            .map_err(storage_error)
    }
}

#[derive(Default)]
pub struct MemoryDeviceAuthorizationStore {
    authorizations: Mutex<BTreeMap<String, DeviceAuthorizationState>>,
    user_codes: Mutex<BTreeMap<String, String>>,
}

impl DeviceAuthorizationStore for MemoryDeviceAuthorizationStore {
    fn save(
        &self,
        device_code: &str,
        authorization: &DeviceAuthorizationState,
    ) -> Result<(), BrainIdException> {
        self.authorizations
            .lock()
            .unwrap()
            .insert(device_code.to_string(), authorization.clone());
        Ok(())
    }

    fn find(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        Ok(self
            .authorizations
            .lock()
            .unwrap()
            .get(device_code)
            .cloned())
    }

    fn consume(
        &self,
        device_code: &str,
    ) -> Result<Option<DeviceAuthorizationState>, BrainIdException> {
        Ok(self.authorizations.lock().unwrap().remove(device_code))
    }

    fn bind_user_code(&self, user_code: &str, device_code: &str) -> Result<(), BrainIdException> {
        self.user_codes
            .lock()
            .unwrap()
            .insert(user_code.to_string(), device_code.to_string());
        Ok(())
    }

    fn find_device_code_by_user_code(
        &self,
        user_code: &str,
    ) -> Result<Option<String>, BrainIdException> {
        Ok(self.user_codes.lock().unwrap().get(user_code).cloned())
    }
}

fn error(error_code: &str, parameter: &str) -> OAuth2Error {
    OAuth2Error::parameter(error_code, parameter, Some(TOKEN_REQUEST_ERROR_URI))
}

fn invalid_grant() -> Response {
    oidc_http::oauth_error(&OAuth2Error::new(error_codes::INVALID_GRANT))
}

fn device_error(error_code: &str) -> Response {
    let mut error = OAuth2Error::new(error_code);
    error.uri = Some(DEVICE_ERROR_URI.to_string());
    oidc_http::oauth_error(&error)
}

fn invalid_request(parameter: &str) -> Response {
    oidc_http::oauth_error(&error(error_codes::INVALID_REQUEST, parameter))
}

pub fn generate_user_code() -> String {
    let bytes = brainid_support::crypto::random_bytes(8);
    let mut code: String = bytes
        .iter()
        .map(|byte| USER_CODE_ALPHABET[*byte as usize % USER_CODE_ALPHABET.len()] as char)
        .collect();
    code.insert(4, '-');
    code
}

pub fn normalize_user_code(raw: &str) -> Option<String> {
    let cleaned: String = raw
        .to_uppercase()
        .chars()
        .filter(|character| character.is_ascii_alphanumeric())
        .collect();
    if cleaned.len() != 8 {
        return None;
    }
    Some(format!("{}-{}", &cleaned[..4], &cleaned[4..]))
}

fn requested_scopes(params: &RequestParameters) -> Result<BTreeSet<String>, OAuth2Error> {
    let scope = oidc_http::single_param(params, parameter_names::SCOPE, TOKEN_REQUEST_ERROR_URI)?;
    Ok(scope
        .unwrap_or_default()
        .split_whitespace()
        .map(str::to_string)
        .collect())
}

pub async fn device_authorization(
    State(state): State<OidcState>,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let params = RequestParameters::from_query(std::str::from_utf8(&body).unwrap_or(""));
    let authorization = oidc_http::authorization_header(&headers);
    let client_state = state.clone();
    let client_params = params.clone();
    let client = match tokio::task::spawn_blocking(move || {
        oidc_http::authenticate_client_for_state(
            &client_state,
            authorization.as_deref(),
            &client_params,
        )
    })
    .await
    {
        Ok(Ok(client)) => client,
        Ok(Err(error)) => return oidc_http::client_auth_failure(&error),
        Err(_) => return oidc_http::internal_error_response(),
    };
    let requested_scopes = match requested_scopes(&params) {
        Ok(scopes) => scopes,
        Err(error) => return oidc_http::oauth_error(&error),
    };
    let registered_client = &client.registered_client;
    if !registered_client.has_grant_type(DEVICE_CODE_GRANT_TYPE) {
        return oidc_http::oauth_error(&error(
            error_codes::UNAUTHORIZED_CLIENT,
            parameter_names::CLIENT_ID,
        ));
    }
    if requested_scopes
        .iter()
        .any(|scope| !registered_client.scopes.contains(scope))
        || requested_scopes.contains(scopes::OPENID)
    {
        return oidc_http::oauth_error(&error(error_codes::INVALID_SCOPE, parameter_names::SCOPE));
    }
    let Some(store) = state.device_authorizations.as_ref() else {
        return oidc_http::internal_error_response();
    };
    let device_code = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(96));
    let user_code = generate_user_code();
    let ttl_seconds = registered_client
        .token_settings
        .device_code_time_to_live
        .num_seconds()
        .max(1);
    let expires_at = Utc::now() + chrono::Duration::seconds(ttl_seconds);
    let authorization_state = DeviceAuthorizationState {
        registered_client_id: registered_client.id.clone(),
        requested_scopes,
        user_code: user_code.clone(),
        expires_at: Some(expires_at),
        ..DeviceAuthorizationState::default()
    };
    if store.save(&device_code, &authorization_state).is_err()
        || store.bind_user_code(&user_code, &device_code).is_err()
    {
        return oidc_http::internal_error_response();
    }
    let verification_uri = state.device_verification_uri.clone();
    let verification_uri_complete = format!(
        "{verification_uri}?user_code={}",
        urlencoding::encode(&user_code)
    );
    let mut response = Json(json!({
        "device_code": device_code,
        "user_code": user_code,
        "verification_uri": verification_uri,
        "verification_uri_complete": verification_uri_complete,
        "expires_in": ttl_seconds,
    }))
    .into_response();
    oidc_http::no_store(&mut response);
    response
}

pub async fn device_verification(
    State(state): State<OidcState>,
    method: Method,
    uri: Uri,
    headers: HeaderMap,
    body: Bytes,
) -> Response {
    let params = oidc_http::authorize_parameters(&method, uri.query(), &body);
    if method == Method::POST && !oidc_http::csrf_request_valid(&headers, &params) {
        return StatusCode::FORBIDDEN.into_response();
    }
    if params.get_first(parameter_names::USER_CODE).is_none() {
        return StatusCode::NOT_FOUND.into_response();
    }
    if method == Method::POST && params.get_first(parameter_names::STATE).is_some() {
        return submit_device_consent(&state, &headers, &params, &uri).await;
    }
    let state_value = params.get_first(parameter_names::STATE);
    let Some(raw_user_code) = params.get_first(parameter_names::USER_CODE) else {
        return StatusCode::NOT_FOUND.into_response();
    };
    let Some(user_code) = normalize_user_code(raw_user_code) else {
        return invalid_request(parameter_names::USER_CODE);
    };
    if state_value.is_some() {
        return invalid_request(parameter_names::STATE);
    }
    let Some(store) = state.device_authorizations.as_ref() else {
        return oidc_http::internal_error_response();
    };
    let device_code = match store.find_device_code_by_user_code(&user_code) {
        Ok(Some(device_code)) => device_code,
        Ok(None) => return invalid_grant(),
        Err(_) => return oidc_http::internal_error_response(),
    };
    let Some(mut authorization) = (match store.find(&device_code) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_grant();
    };
    if authorization
        .expires_at
        .is_some_and(|expires_at| expires_at <= Utc::now())
    {
        authorization.user_code_invalidated = true;
        let _ = store.save(&device_code, &authorization);
        return invalid_grant();
    }
    if authorization.user_code_invalidated {
        return invalid_grant();
    }
    let session_id = oidc_http::session_id_from_headers(&headers);
    let loaded = match oidc_http::load_principal(&state, session_id.as_deref()).await {
        Ok(value) => value,
        Err(()) => return oidc_http::internal_error_response(),
    };
    let Some((authentication, principal)) = loaded else {
        return invalid_request(parameter_names::USER_CODE);
    };
    if authentication.need_change_password {
        return oidc_http::redirect(&password_reset_redirect_for_uri(&uri));
    }
    if let Err(response) =
        oidc_http::enforce_grant_app_access(&state, &principal.principal.id).await
    {
        return response;
    }
    let Some(client) = (match state
        .clients
        .find_by_id(&authorization.registered_client_id)
    {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return oidc_http::internal_error_response();
    };
    let current_consent = match state.consents.find_by_id(&client.id, principal.name()) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    };
    let Some(csrf_token) = oidc_http::csrf_form_token(&headers) else {
        return oidc_http::redirect(&uri.to_string());
    };
    let consent_state = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(32));
    authorization.principal = Some(principal.clone());
    authorization.consent_state = Some(consent_state.clone());
    if store.save(&device_code, &authorization).is_err() {
        return oidc_http::internal_error_response();
    }
    let html = render_device_consent_page(
        &client.client_id,
        principal.name(),
        &authorization.requested_scopes,
        current_consent.as_ref().map(|consent| &consent.scopes),
        &csrf_token,
        &consent_state,
        &user_code,
        uri.path(),
    );
    oidc_http::html_response(html)
}

fn password_reset_redirect_for_uri(uri: &Uri) -> String {
    let target = uri
        .path_and_query()
        .map(|value| value.as_str())
        .unwrap_or_else(|| uri.path());
    format!("/reset-password?redirect={}", urlencoding::encode(target))
}

async fn submit_device_consent(
    state: &OidcState,
    headers: &HeaderMap,
    params: &RequestParameters,
    uri: &Uri,
) -> Response {
    let client_id = match oidc_http::required_param(
        params,
        parameter_names::CLIENT_ID,
        TOKEN_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oidc_http::oauth_error(&error),
    };
    let state_value =
        match oidc_http::required_param(params, parameter_names::STATE, TOKEN_REQUEST_ERROR_URI) {
            Ok(value) => value,
            Err(error) => return oidc_http::oauth_error(&error),
        };
    let raw_user_code = match oidc_http::required_param(
        params,
        parameter_names::USER_CODE,
        TOKEN_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oidc_http::oauth_error(&error),
    };
    let Some(user_code) = normalize_user_code(&raw_user_code) else {
        return invalid_request(parameter_names::USER_CODE);
    };
    let session_id = oidc_http::session_id_from_headers(headers);
    let loaded = match oidc_http::load_principal(state, session_id.as_deref()).await {
        Ok(value) => value,
        Err(()) => return oidc_http::internal_error_response(),
    };
    let Some((authentication, principal)) = loaded else {
        return invalid_request(parameter_names::STATE);
    };
    if authentication.need_change_password {
        return oidc_http::redirect(&password_reset_redirect_for_uri(uri));
    }
    if let Err(response) = oidc_http::enforce_grant_app_access(state, &principal.principal.id).await
    {
        return response;
    }
    let Some(store) = state.device_authorizations.as_ref() else {
        return oidc_http::internal_error_response();
    };
    let Some(device_code) = (match store.find_device_code_by_user_code(&user_code) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_request(parameter_names::STATE);
    };
    let Some(mut authorization) = (match store.find(&device_code) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_request(parameter_names::STATE);
    };
    if authorization.consent_state.as_deref() != Some(state_value.as_str()) {
        return invalid_request(parameter_names::STATE);
    }
    if authorization
        .principal
        .as_ref()
        .map(PrincipalAuthentication::name)
        != Some(principal.name())
    {
        return invalid_request(parameter_names::STATE);
    }
    let Some(client) = (match state.clients.find_by_client_id(&client_id) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_request(parameter_names::CLIENT_ID);
    };
    if client.id != authorization.registered_client_id {
        return invalid_request(parameter_names::CLIENT_ID);
    }
    let selected: BTreeSet<String> = params
        .values(parameter_names::SCOPE)
        .iter()
        .cloned()
        .collect();
    if !selected.is_subset(&authorization.requested_scopes) {
        return oidc_http::oauth_error(&error(error_codes::INVALID_SCOPE, parameter_names::SCOPE));
    }
    let current_consent = match state.consents.find_by_id(&client.id, principal.name()) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    };
    let mut authorized_scopes = selected;
    if let Some(current) = &current_consent {
        for requested in &authorization.requested_scopes {
            if current.scopes.contains(requested) {
                authorized_scopes.insert(requested.clone());
            }
        }
    }
    if authorized_scopes.is_empty() {
        if let Some(current) = current_consent {
            let _ = state.consents.remove(&current);
        }
        authorization.device_code_invalidated = true;
        authorization.user_code_invalidated = true;
        authorization.denied = true;
        authorization.consent_state = None;
        let _ = store.save(&device_code, &authorization);
        return oidc_http::oauth_error(&error(
            error_codes::ACCESS_DENIED,
            parameter_names::CLIENT_ID,
        ));
    }
    let mut consent = current_consent.unwrap_or_else(|| {
        OAuth2AuthorizationConsent::new(client.id.clone(), principal.name().to_string())
    });
    for scope in &authorized_scopes {
        consent.add_scope(scope.clone());
    }
    if state.consents.save(&consent).is_err() {
        return oidc_http::internal_error_response();
    }
    if state.app_scoped
        && let Some(service) = state.unified_consent.as_ref()
    {
        let app_id = state
            .app_config
            .as_ref()
            .map(|config| config.app_id.clone())
            .unwrap_or_else(|| client.id.clone());
        let scopes: Vec<String> = authorized_scopes.iter().cloned().collect();
        if let Err(error) = service
            .record_consent(&app_id, principal.name(), &scopes)
            .await
        {
            tracing::error!(
                "{}",
                Messages::get("log.auth.consent.approve_failed", &[error.to_string()])
            );
            return oidc_http::internal_error_response();
        }
    }
    authorization.authorized_scopes = Some(authorized_scopes);
    authorization.user_code_invalidated = true;
    authorization.consent_state = None;
    if store.save(&device_code, &authorization).is_err() {
        return oidc_http::internal_error_response();
    }
    oidc_http::redirect(DEVICE_CONSENT_SUCCESS_REDIRECT)
}

#[allow(clippy::too_many_arguments)]
fn render_device_consent_page(
    client_id: &str,
    principal_name: &str,
    requested_scopes: &BTreeSet<String>,
    previously_authorized: Option<&BTreeSet<String>>,
    csrf_token: &str,
    state: &str,
    user_code: &str,
    action: &str,
) -> String {
    let client_id = oidc_http::escape_html(client_id);
    let principal_name = oidc_http::escape_html(principal_name);
    let state = oidc_http::escape_html(state);
    let csrf_token = oidc_http::escape_html(csrf_token);
    let user_code = oidc_http::escape_html(user_code);
    let action = oidc_http::escape_html(action);
    let previously = previously_authorized.cloned().unwrap_or_default();
    let mut checkboxes = String::new();
    for scope in requested_scopes {
        if scope == scopes::OPENID || previously.contains(scope) {
            continue;
        }
        let scope = oidc_http::escape_html(scope);
        checkboxes.push_str(&format!(
            "<div><input type=\"checkbox\" name=\"scope\" value=\"{scope}\" id=\"{scope}\"><label for=\"{scope}\">{scope}</label></div>"
        ));
    }
    let mut previous = String::new();
    for scope in requested_scopes
        .iter()
        .filter(|scope| previously.contains(*scope))
    {
        let scope = oidc_http::escape_html(scope);
        previous.push_str(&format!(
            "<div><input type=\"checkbox\" name=\"scope\" id=\"{scope}\" checked disabled><label for=\"{scope}\">{scope}</label></div>"
        ));
    }
    format!(
        concat!(
            "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">",
            "<title>Consent required</title></head><body>",
            "<h1>Consent required</h1>",
            "<p>{client_id} wants to access your account {principal_name}</p>",
            "<p>You have provided the code <span>{user_code}</span>. Verify that this code matches what is shown on your device.</p>",
            "{previous}",
            "<form name=\"consent_form\" method=\"post\" action=\"{action}\">",
            "<input type=\"hidden\" name=\"_csrf\" value=\"{csrf_token}\">",
            "<input type=\"hidden\" name=\"client_id\" value=\"{client_id}\">",
            "<input type=\"hidden\" name=\"state\" value=\"{state}\">",
            "<input type=\"hidden\" name=\"user_code\" value=\"{user_code}\">",
            "{checkboxes}",
            "<button type=\"submit\">Submit Consent</button>",
            "</form></body></html>"
        ),
        client_id = client_id,
        principal_name = principal_name,
        user_code = user_code,
        previous = previous,
        action = action,
        csrf_token = csrf_token,
        state = state,
        checkboxes = checkboxes,
    )
}

fn token_response(authentication: &AccessTokenAuthentication) -> Response {
    let body = TokenEndpointResponse::from_authentication(authentication);
    let mut response = Json(body).into_response();
    oidc_http::no_store(&mut response);
    response
}

fn generated_access_token(
    generator: &Arc<dyn TokenGenerator>,
    client: &RegisteredClient,
    principal: &PrincipalAuthentication,
    authorized_scopes: &BTreeSet<String>,
) -> Result<(OAuth2AccessToken, Option<BTreeMap<String, Value>>), ()> {
    let context = TokenGenerationContext {
        token_type: token_types::ACCESS_TOKEN,
        registered_client: client,
        authorization: None,
        principal: Some(principal),
        authorized_scopes,
        authorization_grant_type: DEVICE_CODE_GRANT_TYPE,
        session_information: None,
        implicit_request: None,
    };
    let generated = generator.generate(&context).map_err(|_| ())?.ok_or(())?;
    match generated {
        GeneratedToken::Access {
            token_value,
            issued_at,
            expires_at,
            claims,
        } => Ok((
            OAuth2AccessToken::bearer(
                token_value,
                issued_at,
                expires_at,
                authorized_scopes.clone(),
            ),
            claims,
        )),
        _ => Err(()),
    }
}

fn generated_refresh_token(
    generator: &Arc<dyn TokenGenerator>,
    client: &RegisteredClient,
    principal: &PrincipalAuthentication,
    authorized_scopes: &BTreeSet<String>,
) -> Result<Option<OAuth2RefreshToken>, ()> {
    if !client.has_grant_type(grant_types::REFRESH_TOKEN) {
        return Ok(None);
    }
    let context = TokenGenerationContext {
        token_type: token_types::REFRESH_TOKEN,
        registered_client: client,
        authorization: None,
        principal: Some(principal),
        authorized_scopes,
        authorization_grant_type: DEVICE_CODE_GRANT_TYPE,
        session_information: None,
        implicit_request: None,
    };
    let generated = generator.generate(&context).map_err(|_| ())?.ok_or(())?;
    match generated {
        GeneratedToken::Refresh {
            token_value,
            issued_at,
            expires_at,
        } => Ok(Some(OAuth2RefreshToken::new(
            token_value,
            issued_at,
            expires_at,
        ))),
        _ => Err(()),
    }
}

pub fn device_code_token(
    state: &OidcState,
    client_principal: &ClientPrincipal,
    params: &RequestParameters,
    generator: Arc<dyn TokenGenerator>,
) -> Response {
    let device_code = match oidc_http::required_param(
        params,
        parameter_names::DEVICE_CODE,
        TOKEN_REQUEST_ERROR_URI,
    ) {
        Ok(value) => value,
        Err(error) => return oidc_http::oauth_error(&error),
    };
    let Some(store) = state.device_authorizations.as_ref() else {
        return oidc_http::internal_error_response();
    };
    let lock_key = format!(
        "{}device_code_exchange_lock:{}",
        OIDC_PROTOCOL_CACHE_PREFIX,
        generate_key(&device_code)
    );
    let lease_token = match state
        .exchange_lock
        .try_lock(&lock_key, chrono::Duration::seconds(30))
    {
        Ok(Some(token)) => token,
        Ok(None) => return invalid_grant(),
        Err(_) => return oidc_http::internal_error_response(),
    };
    let response = device_code_token_locked(
        state,
        client_principal,
        &device_code,
        store.as_ref(),
        generator,
    );
    match state.exchange_lock.unlock(&lock_key, &lease_token) {
        Ok(()) => response,
        Err(_) => oidc_http::internal_error_response(),
    }
}

fn enforce_device_grant_app_access(state: &OidcState, user_id: &str) -> Result<(), Response> {
    if state.app_access.is_none() || state.app_config.is_none() {
        return Ok(());
    }
    if let Ok(handle) = tokio::runtime::Handle::try_current() {
        // device_code_token runs on a spawn_blocking thread where block_on and block_in_place panic.
        return std::thread::scope(|scope| {
            scope
                .spawn(|| handle.block_on(oidc_http::enforce_grant_app_access(state, user_id)))
                .join()
                .unwrap_or_else(|_| Err(oidc_http::internal_error_response()))
        });
    }
    tokio::runtime::Builder::new_current_thread()
        .enable_all()
        .build()
        .map_err(|_| oidc_http::internal_error_response())?
        .block_on(oidc_http::enforce_grant_app_access(state, user_id))
}

fn device_code_token_locked(
    state: &OidcState,
    client_principal: &ClientPrincipal,
    device_code: &str,
    store: &dyn DeviceAuthorizationStore,
    generator: Arc<dyn TokenGenerator>,
) -> Response {
    let Some(mut authorization) = (match store.consume(device_code) {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_grant();
    };
    let Some(registered_client) = (match state
        .clients
        .find_by_id(&authorization.registered_client_id)
    {
        Ok(value) => value,
        Err(_) => return oidc_http::internal_error_response(),
    }) else {
        return invalid_grant();
    };
    if registered_client.id != client_principal.registered_client.id {
        authorization.device_code_invalidated = true;
        let _ = store.save(device_code, &authorization);
        return invalid_grant();
    }
    if authorization
        .expires_at
        .is_some_and(|expires_at| expires_at <= Utc::now())
    {
        authorization.device_code_invalidated = true;
        let _ = store.save(device_code, &authorization);
        return device_error("expired_token");
    }
    if !authorization.user_code_invalidated {
        let _ = store.save(device_code, &authorization);
        return device_error("authorization_pending");
    }
    if authorization.device_code_invalidated || authorization.denied {
        let _ = store.save(device_code, &authorization);
        return device_error("access_denied");
    }
    let Some(principal) = authorization.principal.clone() else {
        let _ = store.save(device_code, &authorization);
        return device_error("authorization_pending");
    };
    if let Err(response) = enforce_device_grant_app_access(state, &principal.principal.id) {
        if response.status() != StatusCode::INTERNAL_SERVER_ERROR {
            authorization.device_code_invalidated = true;
        }
        let _ = store.save(device_code, &authorization);
        return response;
    }
    let authorized_scopes = authorization.authorized_scopes.clone().unwrap_or_default();
    let Ok((access_token, access_claims)) = generated_access_token(
        &generator,
        &registered_client,
        &principal,
        &authorized_scopes,
    ) else {
        let _ = store.save(device_code, &authorization);
        return oidc_http::oauth_error(&OAuth2Error::described(
            error_codes::SERVER_ERROR,
            brainid_support::i18n::Messages::get0(
                "error.protocol.oidc.access_token_generation_failed",
            ),
        ));
    };
    let refresh_token = match generated_refresh_token(
        &generator,
        &registered_client,
        &principal,
        &authorized_scopes,
    ) {
        Ok(value) => value,
        Err(()) => {
            let _ = store.save(device_code, &authorization);
            return oidc_http::oauth_error(&OAuth2Error::described(
                error_codes::SERVER_ERROR,
                brainid_support::i18n::Messages::get0(
                    "error.protocol.oidc.refresh_token_generation_failed",
                ),
            ));
        }
    };
    let mut stored = OAuth2Authorization::new(
        &registered_client.id,
        principal.name(),
        DEVICE_CODE_GRANT_TYPE,
        authorized_scopes.clone(),
    );
    if stored.set_principal_authentication(&principal).is_err() {
        let _ = store.save(device_code, &authorization);
        return oidc_http::internal_error_response();
    }
    stored.tokens.access_token = Some(AuthorizationToken {
        token: access_token.clone(),
        invalidated: false,
        claims: access_claims,
    });
    if let Some(refresh_token) = &refresh_token {
        stored.tokens.refresh_token = Some(AuthorizationToken::new(refresh_token.clone()));
    }
    if state.authorizations.save(&stored).is_err() {
        let _ = store.save(device_code, &authorization);
        return oidc_http::internal_error_response();
    }
    authorization.device_code_invalidated = true;
    let _ = store.save(device_code, &authorization);
    token_response(&AccessTokenAuthentication {
        registered_client,
        client_principal: client_principal.clone(),
        access_token,
        refresh_token,
        additional_parameters: BTreeMap::new(),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn user_code_is_eight_alphanumerics_with_a_dash() {
        let code = generate_user_code();
        assert_eq!(code.len(), 9);
        assert_eq!(code.as_bytes()[4], b'-');
        assert!(
            code.chars()
                .filter(|character| *character != '-')
                .all(|character| USER_CODE_ALPHABET.contains(&(character as u8)))
        );
    }

    #[test]
    fn normalizes_user_code_input_like_legacy() {
        assert_eq!(
            normalize_user_code("bcdf ghjk").as_deref(),
            Some("BCDF-GHJK")
        );
        assert_eq!(
            normalize_user_code("BCDF-GHJK").as_deref(),
            Some("BCDF-GHJK")
        );
        assert_eq!(normalize_user_code("BCDF-GHJ"), None);
        assert_eq!(normalize_user_code("BCDF-GHJK1"), None);
    }

    use std::collections::HashMap;
    use std::sync::OnceLock;
    use std::sync::atomic::{AtomicBool, Ordering};

    use async_trait::async_trait;
    use axum::Router;
    use axum::body::Body;
    use axum::http::{HeaderValue, Request as HttpRequest, header};
    use axum::routing::{get, post};
    use brainid_application_oidc::RsaJwk;
    use brainid_core::web;
    use brainid_protocol_oidc::client::{
        ClientSettings, InMemoryRegisteredClientRepository, OidcClientConfig,
        RegisteredClientRepository, TokenSettings,
    };
    use brainid_protocol_oidc::constants::client_authentication_methods;
    use brainid_protocol_oidc::error::OidcError;
    use brainid_protocol_oidc::principal::{SessionInformation, SessionRegistry, UserPrincipal};
    use brainid_protocol_oidc::services::{
        AuthorizationConsentService, AuthorizationService, InMemoryAuthorizationConsentService,
        InMemoryAuthorizationService,
    };
    use brainid_protocol_oidc::token::TokenType;
    use brainid_protocol_oidc::token_generation::ExchangeLock;
    use brainid_support::security::savedredirect::SavedRedirect;
    use chrono::Duration;
    use http_body_util::BodyExt;
    use tower::ServiceExt;

    use crate::oidc::{InternalJwkSource, RedisStringStore};
    use crate::oidc_app::AppAccessChecker;
    use crate::oidc_http::{OidcSessions, OidcUserLookup, SessionAuthentication};

    #[derive(Default)]
    struct MemoryStringStore {
        value: std::sync::Mutex<Option<String>>,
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

    fn shared_jwk() -> RsaJwk {
        static JWK: OnceLock<RsaJwk> = OnceLock::new();
        JWK.get_or_init(|| {
            let (private, public) = brainid_support::crypto::generate_rsa_key_pair(2048).unwrap();
            RsaJwk::from_rsa_keys("device-test-kid", &private, &public).unwrap()
        })
        .clone()
    }

    async fn test_jwk_source() -> Arc<InternalJwkSource> {
        let stored = serde_json::to_string(&shared_jwk()).unwrap();
        Arc::new(
            InternalJwkSource::new(
                Arc::new(MemoryStringStore {
                    value: std::sync::Mutex::new(Some(stored)),
                }),
                "brainid",
            )
            .with_master_key(brainid_support::crypto::generate_aes_key()),
        )
    }

    fn device_client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("internal-device")
            .client_id("device-client")
            .client_name("Device client")
            .client_secret("secret")
            .client_authentication_method(client_authentication_methods::CLIENT_SECRET_BASIC)
            .authorization_grant_type(DEVICE_CODE_GRANT_TYPE)
            .authorization_grant_type(grant_types::REFRESH_TOKEN)
            .scope(scopes::PROFILE)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .token_settings(TokenSettings {
                access_token_time_to_live: Duration::minutes(10),
                refresh_token_time_to_live: Duration::hours(8),
                device_code_time_to_live: Duration::minutes(5),
                reuse_refresh_tokens: false,
                ..TokenSettings::default()
            })
            .build()
    }

    fn app_config() -> OidcClientConfig {
        OidcClientConfig {
            app_id: "app-1".into(),
            app_name: "App One".into(),
            client_id: "device-client".into(),
            client_secret: "secret".into(),
            app_code: "app-one".into(),
            app_template: "oidc".into(),
            client_auth_methods: vec!["client_secret_basic".into()],
            auth_grant_types: vec![DEVICE_CODE_GRANT_TYPE.into()],
            response_types: vec![],
            redirect_uris: vec![],
            post_logout_redirect_uris: vec![],
            grant_scopes: vec![scopes::PROFILE.into()],
            require_auth_consent: Some(false),
            require_proof_key: Some(false),
            token_endpoint_auth_signing_algorithm: None,
            authorization_code_time_to_live: Some(Duration::minutes(5)),
            device_code_time_to_live: Some(Duration::minutes(5)),
            refresh_token_time_to_live: Some(Duration::hours(1)),
            id_token_time_to_live: Some(Duration::minutes(15)),
            access_token_time_to_live: Some(Duration::minutes(10)),
            id_token_signature_algorithm: Some("RS256".into()),
            access_token_format: Some("self-contained".into()),
            reuse_refresh_token: Some(false),
            jwks: vec![shared_jwk()],
            configured: Some(true),
        }
    }

    struct TestAppAccess {
        allowed: AtomicBool,
        checked: std::sync::Mutex<Vec<(String, String)>>,
    }

    #[async_trait]
    impl AppAccessChecker for TestAppAccess {
        async fn can_access(
            &self,
            app_code: &str,
            user_id: &str,
        ) -> Result<bool, BrainIdException> {
            self.checked
                .lock()
                .unwrap()
                .push((app_code.to_string(), user_id.to_string()));
            Ok(self.allowed.load(Ordering::SeqCst))
        }
    }

    struct TestSessions {
        sessions: std::sync::Mutex<HashMap<String, SessionAuthentication>>,
    }

    impl TestSessions {
        fn set_need_change_password(&self, session_id: &str, value: bool) {
            self.sessions
                .lock()
                .unwrap()
                .get_mut(session_id)
                .unwrap()
                .need_change_password = value;
        }
    }

    #[async_trait]
    impl OidcSessions for TestSessions {
        async fn authentication(
            &self,
            session_id: &str,
        ) -> Result<Option<SessionAuthentication>, BrainIdException> {
            Ok(self.sessions.lock().unwrap().get(session_id).cloned())
        }

        async fn save_saved_request(
            &self,
            _session_id: &str,
            _saved: &SavedRedirect,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn remove_saved_request(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }

        async fn remove_session(&self, session_id: &str) -> Result<(), BrainIdException> {
            self.sessions.lock().unwrap().remove(session_id);
            Ok(())
        }

        async fn touch_last_access(&self, _session_id: &str) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    struct TestUsers;

    #[async_trait]
    impl OidcUserLookup for TestUsers {
        async fn find_user_principal(
            &self,
            user_id: &str,
        ) -> Result<Option<UserPrincipal>, BrainIdException> {
            Ok((user_id == "user-1").then(|| UserPrincipal {
                id: "user-1".into(),
                username: "alice".into(),
                email: None,
                email_verified: None,
                phone: None,
                phone_verified: None,
                nick_name: None,
                avatar: None,
                update_time: None,
                user_type: Some("user".into()),
            }))
        }
    }

    struct TestRegistry;

    impl SessionRegistry for TestRegistry {
        fn get_all_sessions(
            &self,
            _principal: &str,
            _include_expired: bool,
        ) -> Result<Vec<SessionInformation>, OidcError> {
            Ok(Vec::new())
        }
    }

    #[derive(Default)]
    struct MemoryExchangeLock {
        held: std::sync::Mutex<HashMap<String, String>>,
    }

    impl ExchangeLock for MemoryExchangeLock {
        fn try_lock(&self, key: &str, _ttl: Duration) -> Result<Option<String>, OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.contains_key(key) {
                return Ok(None);
            }
            let token = uuid::Uuid::new_v4().to_string();
            held.insert(key.to_string(), token.clone());
            Ok(Some(token))
        }

        fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError> {
            let mut held = self.held.lock().unwrap();
            if held.get(key).map(String::as_str) == Some(lease_token) {
                held.remove(key);
            }
            Ok(())
        }
    }

    struct RecordingAuthorizations {
        inner: InMemoryAuthorizationService,
        saved: std::sync::Mutex<Vec<OAuth2Authorization>>,
    }

    impl AuthorizationService for RecordingAuthorizations {
        fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
            self.saved.lock().unwrap().push(authorization.clone());
            self.inner.save(authorization)
        }

        fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
            self.inner.remove(authorization)
        }

        fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
            self.inner.find_by_id(id)
        }

        fn find_by_token(
            &self,
            token: &str,
            token_type: Option<TokenType>,
        ) -> Result<Option<OAuth2Authorization>, OidcError> {
            self.inner.find_by_token(token, token_type)
        }
    }

    struct DeviceFixture {
        app: Router,
        store: Arc<MemoryDeviceAuthorizationStore>,
        app_access: Arc<TestAppAccess>,
        sessions: Arc<TestSessions>,
        consents: Arc<InMemoryAuthorizationConsentService>,
        authorizations: Arc<RecordingAuthorizations>,
    }

    async fn fixture(need_change_password: bool, allowed: bool) -> DeviceFixture {
        let store = Arc::new(MemoryDeviceAuthorizationStore::default());
        let app_access = Arc::new(TestAppAccess {
            allowed: AtomicBool::new(allowed),
            checked: std::sync::Mutex::new(Vec::new()),
        });
        let sessions = Arc::new(TestSessions {
            sessions: std::sync::Mutex::new(HashMap::from([(
                "session-1".to_string(),
                SessionAuthentication {
                    user_id: "user-1".into(),
                    username: "alice".into(),
                    need_change_password,
                    authenticated_at: Some(Utc::now()),
                    applications: Vec::new(),
                    authorities: Vec::new(),
                    provider_type: Some("username_password".into()),
                },
            )])),
        });
        let consents = Arc::new(InMemoryAuthorizationConsentService::new());
        let authorizations = Arc::new(RecordingAuthorizations {
            inner: InMemoryAuthorizationService::new(),
            saved: std::sync::Mutex::new(Vec::new()),
        });
        let clients: Arc<dyn RegisteredClientRepository> =
            Arc::new(InMemoryRegisteredClientRepository::with_clients([
                device_client(),
            ]));
        let state = OidcState {
            issuer: "https://auth.example.com/connect/app-one".into(),
            auth_login_url: "https://auth.example.com/login".into(),
            jwk_source: test_jwk_source().await,
            clients,
            authorizations: authorizations.clone(),
            consents: consents.clone(),
            exchange_lock: Arc::new(MemoryExchangeLock::default()),
            session_registry: Arc::new(TestRegistry),
            sessions: sessions.clone(),
            users: Arc::new(TestUsers),
            back_channel_logout: None,
            session_revoked: None,
            authorization_endpoint: "https://auth.example.com/connect/app-one/authorize".into(),
            password_authenticator: None,
            app_access: Some(app_access.clone()),
            device_authorizations: Some(store.clone()),
            device_verification_uri: "https://auth.example.com/connect/app-one/device_verification"
                .into(),
            app_scoped: true,
            id_token_time_to_live: None,
            app_config: Some(app_config()),
            pool: None,
            redis: None,
            auth_public_base_url: "https://auth.example.com".into(),
            unified_consent: None,
            audit: None,
        };
        let app = Router::new()
            .route("/oauth2/device_authorization", post(device_authorization))
            .route(
                "/oauth2/device_verification",
                get(device_verification).post(device_verification),
            )
            .route("/oauth2/token", post(oidc_http::token))
            .with_state(state);
        DeviceFixture {
            app,
            store,
            app_access,
            sessions,
            consents,
            authorizations,
        }
    }

    fn basic() -> String {
        let encoded = base64::engine::general_purpose::STANDARD.encode("device-client:secret");
        format!("Basic {encoded}")
    }

    fn cookies(session_id: &str) -> String {
        format!(
            "{}={}; {}={}",
            web::SESSION_COOKIE_NAME,
            web::session_cookie_value(session_id),
            web::CSRF_COOKIE_NAME,
            "csrf-value"
        )
    }

    fn form(pairs: &[(&str, &str)]) -> String {
        url::form_urlencoded::Serializer::new(String::new())
            .extend_pairs(pairs.iter().copied())
            .finish()
    }

    async fn body_json(response: Response) -> Value {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        serde_json::from_slice(&bytes).unwrap_or(Value::Null)
    }

    async fn body_text(response: Response) -> String {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        String::from_utf8(bytes.to_vec()).unwrap()
    }

    fn html_input_value(html: &str, name: &str) -> String {
        let marker = format!("name=\"{name}\" value=\"");
        let start = html.find(&marker).unwrap() + marker.len();
        let end = html[start..].find('"').unwrap();
        html[start..start + end].to_string()
    }

    async fn start_device(fixture: &DeviceFixture) -> (String, String) {
        let response = fixture
            .app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri("/oauth2/device_authorization")
                    .header(header::AUTHORIZATION, basic())
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from("scope=profile"))
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let body = body_json(response).await;
        (
            body["device_code"].as_str().unwrap().to_string(),
            body["user_code"].as_str().unwrap().to_string(),
        )
    }

    async fn open_consent_page(fixture: &DeviceFixture, user_code: &str) -> (StatusCode, String) {
        let response = fixture
            .app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("GET")
                    .uri(format!(
                        "/oauth2/device_verification?user_code={}",
                        urlencoding::encode(user_code)
                    ))
                    .header(header::COOKIE, cookies("session-1"))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        let status = response.status();
        (status, body_text(response).await)
    }

    async fn approve_device(
        fixture: &DeviceFixture,
        user_code: &str,
        consent_state: &str,
    ) -> Response {
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            HeaderValue::from_str(&cookies("session-1")).unwrap(),
        );
        let csrf = oidc_http::csrf_form_token(&headers).unwrap();
        fixture
            .app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri("/oauth2/device_verification")
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .header(header::COOKIE, cookies("session-1"))
                    .body(Body::from(form(&[
                        ("_csrf", &csrf),
                        ("client_id", "device-client"),
                        ("state", consent_state),
                        ("user_code", user_code),
                        ("scope", "profile"),
                    ])))
                    .unwrap(),
            )
            .await
            .unwrap()
    }

    async fn exchange_device(fixture: &DeviceFixture, device_code: &str) -> Response {
        fixture
            .app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri("/oauth2/token")
                    .header(header::AUTHORIZATION, basic())
                    .header(header::CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .body(Body::from(form(&[
                        ("grant_type", DEVICE_CODE_GRANT_TYPE),
                        ("device_code", device_code),
                    ])))
                    .unwrap(),
            )
            .await
            .unwrap()
    }

    #[tokio::test]
    async fn device_verification_rejects_user_without_app_access() {
        let fixture = fixture(false, false).await;
        let (device_code, user_code) = start_device(&fixture).await;
        let (status, _body) = open_consent_page(&fixture, &user_code).await;
        assert_eq!(status, StatusCode::BAD_REQUEST);
        let state = fixture.store.find(&device_code).unwrap().unwrap();
        assert!(state.principal.is_none());
        assert!(state.consent_state.is_none());
        assert!(state.authorized_scopes.is_none());
    }

    #[tokio::test]
    async fn device_consent_submit_rejects_when_access_revoked_after_consent_page() {
        let fixture = fixture(false, true).await;
        let (device_code, user_code) = start_device(&fixture).await;
        let (status, html) = open_consent_page(&fixture, &user_code).await;
        assert_eq!(status, StatusCode::OK);
        let consent_state = html_input_value(&html, "state");

        fixture.app_access.allowed.store(false, Ordering::SeqCst);
        let response = approve_device(&fixture, &user_code, &consent_state).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert_eq!(body_json(response).await["error"], "invalid_grant");

        let state = fixture.store.find(&device_code).unwrap().unwrap();
        assert!(!state.user_code_invalidated);
        assert!(!state.denied);
        assert!(state.authorized_scopes.is_none());
        assert!(
            fixture
                .consents
                .find_by_id("internal-device", "alice")
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn device_code_exchange_enforces_app_access_at_exchange_time() {
        let fixture = fixture(false, true).await;
        let (allowed_code, allowed_user_code) = start_device(&fixture).await;
        let (status, html) = open_consent_page(&fixture, &allowed_user_code).await;
        assert_eq!(status, StatusCode::OK);
        let consent_state = html_input_value(&html, "state");
        let response = approve_device(&fixture, &allowed_user_code, &consent_state).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        assert_eq!(
            response.headers().get(header::LOCATION).unwrap(),
            DEVICE_CONSENT_SUCCESS_REDIRECT
        );

        let response = exchange_device(&fixture, &allowed_code).await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(body_json(response).await["access_token"].is_string());
        assert_eq!(fixture.authorizations.saved.lock().unwrap().len(), 1);

        let (revoked_code, revoked_user_code) = start_device(&fixture).await;
        let (status, html) = open_consent_page(&fixture, &revoked_user_code).await;
        assert_eq!(status, StatusCode::OK);
        let consent_state = html_input_value(&html, "state");
        let response = approve_device(&fixture, &revoked_user_code, &consent_state).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let approved = fixture.store.find(&revoked_code).unwrap().unwrap();
        assert!(approved.user_code_invalidated);
        assert!(approved.authorized_scopes.is_some());

        fixture.app_access.allowed.store(false, Ordering::SeqCst);
        let response = exchange_device(&fixture, &revoked_code).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let body = body_json(response).await;
        assert_eq!(body["error"], "invalid_grant");
        assert!(body["access_token"].is_null());
        assert_eq!(fixture.authorizations.saved.lock().unwrap().len(), 1);
        assert!(
            fixture
                .app_access
                .checked
                .lock()
                .unwrap()
                .contains(&("app-one".to_string(), "user-1".to_string()))
        );

        let response = exchange_device(&fixture, &revoked_code).await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        assert!(body_json(response).await["access_token"].is_null());
        assert_eq!(fixture.authorizations.saved.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn need_change_password_session_is_redirected_before_device_approval() {
        let fixture = fixture(true, true).await;
        let (device_code, user_code) = start_device(&fixture).await;
        let (status, _body) = open_consent_page(&fixture, &user_code).await;
        assert_eq!(status, StatusCode::FOUND);

        let response = fixture
            .app
            .clone()
            .oneshot(
                HttpRequest::builder()
                    .method("GET")
                    .uri(format!(
                        "/oauth2/device_verification?user_code={}",
                        urlencoding::encode(&user_code)
                    ))
                    .header(header::COOKIE, cookies("session-1"))
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        let target = url::Url::parse(&format!("http://localhost{location}"))
            .unwrap()
            .query_pairs()
            .into_owned()
            .find(|(key, _)| key == "redirect")
            .map(|(_, value)| value)
            .expect("redirect query on reset password url");
        assert!(location.starts_with("/reset-password?redirect="));
        assert_eq!(
            target,
            format!(
                "/oauth2/device_verification?user_code={}",
                urlencoding::encode(&user_code)
            )
        );
        let state = fixture.store.find(&device_code).unwrap().unwrap();
        assert!(state.principal.is_none());
        assert!(state.consent_state.is_none());

        fixture
            .sessions
            .set_need_change_password("session-1", false);
        let (status, html) = open_consent_page(&fixture, &user_code).await;
        assert_eq!(status, StatusCode::OK);
        let consent_state = html_input_value(&html, "state");

        fixture.sessions.set_need_change_password("session-1", true);
        let response = approve_device(&fixture, &user_code, &consent_state).await;
        assert_eq!(response.status(), StatusCode::FOUND);
        let location = response
            .headers()
            .get(header::LOCATION)
            .unwrap()
            .to_str()
            .unwrap();
        assert!(location.starts_with("/reset-password?redirect="));
        assert!(location.contains("redirect=%2F"));

        let state = fixture.store.find(&device_code).unwrap().unwrap();
        assert!(!state.user_code_invalidated);
        assert!(state.authorized_scopes.is_none());
        assert!(
            fixture
                .consents
                .find_by_id("internal-device", "alice")
                .unwrap()
                .is_none()
        );
    }
}
