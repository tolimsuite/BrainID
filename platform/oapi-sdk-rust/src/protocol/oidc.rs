use std::collections::HashMap;

use reqwest::header::{ACCEPT, AUTHORIZATION, CONTENT_TYPE};
use serde_json::{Map, Value};
use url::form_urlencoded;

use crate::auth::{
    BrainIDAuth, new_pending_login, sanitize_redirect_after, verify_pending_state_cookie,
};
use crate::crypto::jwks::verify_jwt_signature_cached;
use crate::crypto::jwt::parse_jwt;
use crate::crypto::{constant_time_equals, random_url_token};
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart, PendingLogin};
use crate::protocol::{
    audience_contains, claim_number, parse_positive_u64, save_protocol_session,
};

pub fn pkce_s256_challenge(code_verifier: &str) -> String {
    use base64::Engine;
    use base64::engine::general_purpose::URL_SAFE_NO_PAD;
    use sha2::{Digest, Sha256};
    URL_SAFE_NO_PAD.encode(Sha256::digest(code_verifier.as_bytes()))
}

/// Build the OIDC authorization URL and persist the one-time pending login.
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let state = random_url_token();
    let nonce = random_url_token();
    let code_verifier = random_url_token();
    let code_challenge = pkce_s256_challenge(&code_verifier);
    let redirect_after = sanitize_redirect_after(redirect_after);
    let pending = new_pending_login(
        state.clone(),
        nonce.clone(),
        code_verifier,
        redirect_after,
        auth.now(),
        String::new(),
    );
    auth.pending_login_store
        .save_pending_login(pending, auth.config.pending_login_ttl_seconds)
        .await?;
    let query = {
        let mut serializer = form_urlencoded::Serializer::new(String::new());
        serializer
            .append_pair("response_type", "code")
            .append_pair("client_id", &auth.config.client_id)
            .append_pair("redirect_uri", &auth.config.redirect_uri)
            .append_pair("scope", &auth.config.scopes.join(" "))
            .append_pair("state", &state)
            .append_pair("nonce", &nonce)
            .append_pair("code_challenge", &code_challenge)
            .append_pair("code_challenge_method", "S256");
        serializer.finish()
    };
    let url = format!("{}?{}", auth.config.authorization_endpoint(), query);
    Ok(LoginStart { url, state })
}

async fn exchange_code(
    auth: &BrainIDAuth,
    code: &str,
    pending: &PendingLogin,
) -> Result<TokenResponse, BrainIDError> {
    let body = {
        let mut serializer = form_urlencoded::Serializer::new(String::new());
        serializer
            .append_pair("grant_type", "authorization_code")
            .append_pair("code", code)
            .append_pair("redirect_uri", &auth.config.redirect_uri)
            .append_pair("code_verifier", &pending.code_verifier);
        serializer.finish()
    };
    let response = auth
        .http
        .post(auth.config.token_endpoint())
        .header(
            AUTHORIZATION,
            crate::auth::basic_auth_header(&auth.config.client_id, &auth.config.client_secret),
        )
        .header(CONTENT_TYPE, "application/x-www-form-urlencoded")
        .header(ACCEPT, "application/json")
        .body(body)
        .send()
        .await
        .map_err(|error| {
            BrainIDError::TokenExchangeError(format!("token endpoint request failed: {error}"))
        })?;
    let status = response.status();
    let text = response.text().await.map_err(|error| {
        BrainIDError::TokenExchangeError(format!("failed to read token response: {error}"))
    })?;
    if !status.is_success() {
        let detail = token_error_detail(&text);
        let message = match detail {
            Some(detail) => format!(
                "token exchange failed with HTTP {}: {detail}",
                status.as_u16()
            ),
            None => format!("token exchange failed with HTTP {}", status.as_u16()),
        };
        return Err(BrainIDError::TokenExchangeError(message));
    }
    let value: Value = serde_json::from_str(&text).map_err(|_| {
        BrainIDError::TokenExchangeError("token endpoint returned invalid JSON".to_string())
    })?;
    TokenResponse::from_value(&value)
}

fn validate_callback_params(
    params: &HashMap<String, String>,
) -> Result<(String, String), BrainIDError> {
    if let Some(error) = params.get("error") {
        let description = params
            .get("error_description")
            .map(|value| format!(": {value}"))
            .unwrap_or_default();
        return Err(BrainIDError::InvalidRequest(format!(
            "authorization error: {error}{description}"
        )));
    }
    let code = params
        .get("code")
        .map(String::as_str)
        .filter(|value| !value.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidRequest("missing code".to_string()))?;
    let state = params
        .get("state")
        .map(String::as_str)
        .filter(|value| !value.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidRequest("missing state".to_string()))?;
    Ok((code.to_string(), state.to_string()))
}

/// Complete the OIDC authorization code flow.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
    login_state_cookie: Option<&str>,
) -> Result<CallbackResult, BrainIDError> {
    let (code, state) = validate_callback_params(params)?;
    let pending = auth
        .pending_login_store
        .consume_pending_login(&state)
        .await?
        .ok_or_else(|| BrainIDError::InvalidRequest("invalid or expired state".to_string()))?;
    verify_pending_state_cookie(&pending, login_state_cookie)?;
    let tokens = exchange_code(auth, &code, &pending).await?;
    let claims = verify_id_token(auth, &tokens.id_token, &pending.nonce).await?;
    let subject = claims
        .get("sub")
        .and_then(Value::as_str)
        .filter(|subject| !subject.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing subject".to_string()))?
        .to_string();
    let sid = claims
        .get("sid")
        .and_then(Value::as_str)
        .filter(|sid| !sid.trim().is_empty())
        .map(str::to_string);
    let redirect_after = if pending.redirect_after.is_empty() {
        "/".to_string()
    } else {
        pending.redirect_after
    };
    save_protocol_session(
        auth,
        subject,
        sid,
        tokens.id_token,
        tokens.access_token,
        tokens.refresh_token,
        claims,
        redirect_after,
    )
    .await
}

/// Verify and validate an OIDC ID token from the token endpoint.
pub(crate) async fn verify_id_token(
    auth: &BrainIDAuth,
    token: &str,
    expected_nonce: &str,
) -> Result<Map<String, Value>, BrainIDError> {
    let parsed = parse_jwt(token)?;
    let now = auth.now();
    let jwks_uri = auth.config.app_jwks_uri();
    verify_jwt_signature_cached(&auth.jwks_cache, &jwks_uri, &parsed, now).await?;
    validate_id_token_claims(auth, &parsed, expected_nonce, now)?;
    Ok(parsed.payload)
}

fn validate_id_token_claims(
    auth: &BrainIDAuth,
    parsed: &crate::crypto::jwt::ParsedJwt,
    expected_nonce: &str,
    now: u64,
) -> Result<(), BrainIDError> {
    let config = &auth.config;
    let claims = &parsed.payload;
    let skew = config.clock_skew_seconds as f64;
    let now_f = now as f64;
    let issuer = claims
        .get("iss")
        .and_then(Value::as_str)
        .ok_or_else(|| BrainIDError::InvalidToken("missing issuer".to_string()))?;
    if issuer.trim_end_matches('/') != config.issuer() {
        return Err(BrainIDError::InvalidToken("issuer mismatch".to_string()));
    }
    if !audience_contains(claims, &config.client_id) {
        return Err(BrainIDError::InvalidToken("audience mismatch".to_string()));
    }
    let subject_valid = claims
        .get("sub")
        .and_then(Value::as_str)
        .is_some_and(|subject| !subject.trim().is_empty());
    if !subject_valid {
        return Err(BrainIDError::InvalidToken("missing subject".to_string()));
    }
    let exp = claim_number(claims, "exp")
        .ok_or_else(|| BrainIDError::InvalidToken("missing exp".to_string()))?;
    if now_f - skew >= exp {
        return Err(BrainIDError::InvalidToken("token expired".to_string()));
    }
    if claims.contains_key("iat") {
        let iat = claim_number(claims, "iat")
            .ok_or_else(|| BrainIDError::InvalidToken("invalid iat".to_string()))?;
        if iat > now_f + skew {
            return Err(BrainIDError::InvalidToken(
                "token issued in the future".to_string(),
            ));
        }
    }
    let nonce = claims
        .get("nonce")
        .and_then(Value::as_str)
        .ok_or_else(|| BrainIDError::InvalidToken("missing nonce".to_string()))?;
    if !constant_time_equals(nonce.as_bytes(), expected_nonce.as_bytes()) {
        return Err(BrainIDError::InvalidToken("nonce mismatch".to_string()));
    }
    Ok(())
}

fn token_error_detail(text: &str) -> Option<String> {
    let value: Value = serde_json::from_str(text).ok()?;
    let error = value.get("error").and_then(Value::as_str);
    let description = value.get("error_description").and_then(Value::as_str);
    match (error, description) {
        (Some(error), Some(description)) => Some(format!("{error} ({description})")),
        (Some(error), None) => Some(error.to_string()),
        (None, Some(description)) => Some(description.to_string()),
        (None, None) => None,
    }
}

struct TokenResponse {
    id_token: String,
    access_token: String,
    refresh_token: Option<String>,
    _expires_in: u64,
}

impl TokenResponse {
    fn from_value(value: &Value) -> Result<Self, BrainIDError> {
        let object = value.as_object().ok_or_else(|| {
            BrainIDError::TokenExchangeError(
                "token endpoint response is not a JSON object".to_string(),
            )
        })?;
        let id_token = object
            .get("id_token")
            .and_then(Value::as_str)
            .filter(|token| !token.trim().is_empty())
            .ok_or_else(|| {
                BrainIDError::TokenExchangeError(
                    "token endpoint response missing id_token".to_string(),
                )
            })?
            .to_string();
        let access_token = match object.get("access_token") {
            None | Some(Value::Null) => String::new(),
            Some(Value::String(token)) => token.clone(),
            Some(_) => {
                return Err(BrainIDError::TokenExchangeError(
                    "token endpoint response has invalid access_token".to_string(),
                ));
            }
        };
        let refresh_token = match object.get("refresh_token") {
            None | Some(Value::Null) => None,
            Some(Value::String(token)) if token.trim().is_empty() => None,
            Some(Value::String(token)) => Some(token.clone()),
            Some(_) => {
                return Err(BrainIDError::TokenExchangeError(
                    "token endpoint response has invalid refresh_token".to_string(),
                ));
            }
        };
        let expires_in = match object.get("expires_in") {
            None | Some(Value::Null) => 3600,
            Some(value) => parse_positive_u64(value).ok_or_else(|| {
                BrainIDError::TokenExchangeError(
                    "token endpoint response has invalid expires_in".to_string(),
                )
            })?,
        };
        Ok(Self {
            id_token,
            access_token,
            refresh_token,
            _expires_in: expires_in,
        })
    }
}
