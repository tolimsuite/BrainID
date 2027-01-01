use reqwest::header::{ACCEPT, AUTHORIZATION, CONTENT_TYPE};
use serde_json::{Map, Value, json};
use url::form_urlencoded;

use crate::auth::logout::{bearer_token_from_header, extract_cookie_value};
use crate::auth::{BrainIDAuth, basic_auth_header};
use crate::config::BrainIDConfig;
use crate::crypto::jwks::verify_jwt_signature_cached;
use crate::crypto::jwt::{is_three_segment_jwt, parse_jwt, ParsedJwt};
use crate::error::BrainIDError;
use crate::model::{AuthResult, SdkResponse, Session};
use crate::protocol::{audience_contains, claim_number};

impl BrainIDAuth {
    /// Authenticate a local session id, applying expiry, revocation and optional introspection.
    pub async fn authenticate_session(
        &self,
        session_id: &str,
    ) -> Result<Option<Session>, BrainIDError> {
        if session_id.trim().is_empty() {
            return Ok(None);
        }
        let Some(mut session) = self.session_store.get_session(session_id).await? else {
            return Ok(None);
        };
        let now = self.now();
        if now >= session.expires_at {
            let _ = self.session_store.delete_session(session_id).await;
            return Ok(None);
        }
        if let Some(sid) = session.sid.as_deref().filter(|sid| !sid.is_empty()) {
            if self.logout_store.revoked_sid(sid).await? {
                let _ = self.session_store.delete_session(session_id).await;
                return Ok(None);
            }
        }
        for alias in crate::model::subject_aliases(&session) {
            if self.logout_store.revoked_subject(&alias).await? {
                let _ = self.session_store.delete_session(session_id).await;
                return Ok(None);
            }
        }
        if self.config.introspection_enabled {
            let active = match self.introspect_token(&session.access_token).await {
                Ok(result) => is_active(&result),
                Err(_) => false,
            };
            if !active {
                let _ = self.session_store.delete_session(session_id).await;
                return Ok(None);
            }
        }
        session.last_accessed_at = now;
        self.session_store.save_session(session.clone()).await?;
        Ok(Some(session))
    }

    /// Verify a bearer token (JWT or opaque) including revocation and optional introspection.
    pub async fn verify_bearer_token(
        &self,
        token: &str,
    ) -> Result<Map<String, Value>, BrainIDError> {
        let token = token.trim();
        if token.is_empty() {
            return Err(BrainIDError::InvalidToken("empty bearer token".to_string()));
        }
        if is_three_segment_jwt(token) {
            let parsed = parse_jwt(token)?;
            let now = self.now();
            let jwks_uri = self.config.app_jwks_uri();
            verify_jwt_signature_cached(&self.jwks_cache, &jwks_uri, &parsed, now).await?;
            validate_bearer_claims(&self.config, &parsed, now)?;
            let claims = &parsed.payload;
            if let Some(sid) = claims.get("sid").and_then(Value::as_str) {
                if !sid.is_empty() && self.logout_store.revoked_sid(sid).await? {
                    return Err(BrainIDError::InvalidToken(
                        "session has been revoked".to_string(),
                    ));
                }
            }
            if let Some(subject) = claims.get("sub").and_then(Value::as_str) {
                if !subject.is_empty()
                    && self.logout_store.revoked_subject(subject).await?
                {
                    return Err(BrainIDError::InvalidToken(
                        "subject has been revoked".to_string(),
                    ));
                }
            }
            if let Some(jti) = claims.get("jti").and_then(Value::as_str) {
                if !jti.is_empty() && self.logout_store.revoked_jti(jti).await? {
                    return Err(BrainIDError::InvalidToken(
                        "token has been revoked".to_string(),
                    ));
                }
            }
            if self.config.introspection_enabled {
                let result = self.introspect_token(token).await.map_err(|_| {
                    BrainIDError::InvalidToken("token introspection failed".to_string())
                })?;
                if !is_active(&result) {
                    return Err(BrainIDError::InvalidToken(
                        "token is not active".to_string(),
                    ));
                }
            }
            Ok(parsed.payload)
        } else {
            if !self.config.introspection_enabled {
                return Err(BrainIDError::InvalidToken(
                    "opaque token requires introspection".to_string(),
                ));
            }
            let result = self.introspect_token(token).await.map_err(|_| {
                BrainIDError::InvalidToken("token introspection failed".to_string())
            })?;
            if !is_active(&result) {
                return Err(BrainIDError::InvalidToken(
                    "token is not active".to_string(),
                ));
            }
            Ok(result)
        }
    }

    /// Call the introspection endpoint (fail closed).
    pub async fn introspect_token(
        &self,
        token: &str,
    ) -> Result<Map<String, Value>, BrainIDError> {
        let body = {
            let mut serializer = form_urlencoded::Serializer::new(String::new());
            serializer
                .append_pair("token", token)
                .append_pair("token_type_hint", "access_token");
            serializer.finish()
        };
        let response = self
            .http
            .post(self.config.introspection_endpoint())
            .header(
                AUTHORIZATION,
                basic_auth_header(&self.config.client_id, &self.config.client_secret),
            )
            .header(CONTENT_TYPE, "application/x-www-form-urlencoded")
            .header(ACCEPT, "application/json")
            .body(body)
            .send()
            .await
            .map_err(|error| {
                BrainIDError::ServerError(format!("introspection request failed: {error}"))
            })?;
        let status = response.status();
        if !status.is_success() {
            return Err(BrainIDError::ServerError(format!(
                "introspection endpoint returned HTTP {}",
                status.as_u16()
            )));
        }
        let text = response.text().await.map_err(|error| {
            BrainIDError::ServerError(format!("failed to read introspection response: {error}"))
        })?;
        let value: Value = serde_json::from_str(&text).map_err(|_| {
            BrainIDError::ServerError("introspection response is not valid JSON".to_string())
        })?;
        match value {
            Value::Object(map) => Ok(map),
            _ => Err(BrainIDError::ServerError(
                "introspection response is not a JSON object".to_string(),
            )),
        }
    }

    /// Handle the L2 session check endpoint for valid HTTP methods.
    pub async fn handle_session_check_for_method(
        &self,
        method: &str,
        cookie_header: Option<&str>,
        authorization_header: Option<&str>,
    ) -> SdkResponse {
        if !method.eq_ignore_ascii_case("GET") && !method.eq_ignore_ascii_case("POST") {
            let mut response =
                SdkResponse::json(405, &json!({"error": "method_not_allowed"}));
            response.set_header("Allow", "GET, POST");
            return response;
        }
        self.handle_session_check(cookie_header, authorization_header)
            .await
    }

    /// Handle the L2 session check endpoint.
    pub async fn handle_session_check(
        &self,
        cookie_header: Option<&str>,
        authorization_header: Option<&str>,
    ) -> SdkResponse {
        match resolve_authenticated_session(self, cookie_header, authorization_header).await {
            Some(auth_result) => SdkResponse::json(
                200,
                &json!({
                    "authenticated": true,
                    "subject": auth_result.subject,
                    "sid": auth_result.sid,
                    "session_id": auth_result.session_id,
                }),
            ),
            None => SdkResponse::json(401, &json!({"authenticated": false})),
        }
    }

    /// Resolve the authenticated principal from cookie/bearer headers.
    pub async fn resolve_request_auth(
        &self,
        cookie_header: Option<&str>,
        authorization_header: Option<&str>,
    ) -> Option<AuthResult> {
        resolve_authenticated_session(self, cookie_header, authorization_header).await
    }
}

/// Resolve an authenticated session from a session cookie, falling back to a bearer token.
pub async fn resolve_authenticated_session(
    auth: &BrainIDAuth,
    cookie_header: Option<&str>,
    authorization_header: Option<&str>,
) -> Option<AuthResult> {
    if let Some(cookie_header) = cookie_header {
        if let Some(session_id) =
            extract_cookie_value(cookie_header, &auth.config().session_cookie_name)
        {
            if let Ok(Some(session)) = auth.authenticate_session(&session_id).await {
                return Some(AuthResult::from_session(session));
            }
        }
    }
    if let Some(token) = authorization_header.and_then(bearer_token_from_header) {
        if let Ok(claims) = auth.verify_bearer_token(&token).await {
            return Some(AuthResult::from_bearer_claims(claims));
        }
    }
    None
}

fn validate_bearer_claims(
    config: &BrainIDConfig,
    parsed: &ParsedJwt,
    now: u64,
) -> Result<(), BrainIDError> {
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
    let exp = claim_number(claims, "exp")
        .ok_or_else(|| BrainIDError::InvalidToken("missing exp".to_string()))?;
    if now_f - skew >= exp {
        return Err(BrainIDError::InvalidToken("token expired".to_string()));
    }
    if claims.contains_key("nbf") {
        let nbf = claim_number(claims, "nbf")
            .ok_or_else(|| BrainIDError::InvalidToken("invalid nbf".to_string()))?;
        if nbf > now_f + skew {
            return Err(BrainIDError::InvalidToken("token not yet valid".to_string()));
        }
    }
    Ok(())
}


fn is_active(result: &Map<String, Value>) -> bool {
    matches!(result.get("active"), Some(Value::Bool(true)))
}
