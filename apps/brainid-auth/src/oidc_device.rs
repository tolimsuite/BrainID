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
    let client =
        match oidc_http::authenticate_client_for_state(&state, authorization.as_deref(), &params) {
            Ok(client) => client,
            Err(error) => return oidc_http::client_auth_failure(&error),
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
        return submit_device_consent(&state, &headers, &params).await;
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
    let Some((_, principal)) = loaded else {
        return invalid_request(parameter_names::USER_CODE);
    };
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

async fn submit_device_consent(
    state: &OidcState,
    headers: &HeaderMap,
    params: &RequestParameters,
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
    let Some((_, principal)) = loaded else {
        return invalid_request(parameter_names::STATE);
    };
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
}
