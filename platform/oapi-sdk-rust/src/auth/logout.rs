use std::collections::HashMap;

use hmac::{Hmac, KeyInit, Mac};
use serde_json::{Map, Value, json};
use sha2::Sha256;
use url::form_urlencoded;

use crate::auth::BrainIDAuth;
use crate::crypto::jwt::{BACKCHANNEL_LOGOUT_EVENT, parse_jwt};
use crate::crypto::jwks::verify_jwt_signature_cached;
use crate::crypto::{constant_time_equals, hex_lower, random_state_32};
use crate::error::BrainIDError;
use crate::config::BrainIDConfig;
use crate::model::{
    LogoutOutcome, LogoutTokenOutcome, SdkRequest, SdkResponse, MAX_LOGOUT_NOTIFICATION_BODY_BYTES,
};
use crate::protocol::{audience_contains, claim_number, ProtocolKind};

type HmacSha256 = Hmac<Sha256>;

/// Compute the L1 challenge proof: lowercase hex HMAC-SHA256(client_secret, jti).
pub fn compute_test_proof(jti: &str, client_secret: &str) -> String {
    let mut mac = HmacSha256::new_from_slice(client_secret.as_bytes())
        .expect("HMAC-SHA256 accepts keys of any length");
    mac.update(jti.as_bytes());
    let bytes = mac.finalize().into_bytes();
    hex_lower(&bytes)
}

/// Constant-time verification of an L1 challenge proof.
pub fn verify_test_proof(proof: &str, jti: &str, client_secret: &str) -> bool {
    let expected = compute_test_proof(jti, client_secret);
    constant_time_equals(expected.as_bytes(), proof.as_bytes())
}

/// Extract a cookie value from a `Cookie` header.
pub fn extract_cookie_value(cookie_header: &str, name: &str) -> Option<String> {
    for part in cookie_header.split(';') {
        let Some((key, value)) = part.trim().split_once('=') else {
            continue;
        };
        if key.trim() == name {
            let value = value.trim().trim_matches('"');
            if !value.is_empty() {
                return Some(value.to_string());
            }
        }
    }
    None
}

/// Extract a bearer token from an `Authorization` header.
pub fn bearer_token_from_header(header: &str) -> Option<String> {
    let header = header.trim();
    let index = header.find(char::is_whitespace)?;
    let (scheme, rest) = header.split_at(index);
    if !scheme.eq_ignore_ascii_case("bearer") {
        return None;
    }
    let token = rest.trim();
    if token.is_empty() {
        None
    } else {
        Some(token.to_string())
    }
}


impl BrainIDAuth {
    /// Process a logout token using the configured logout JWKS (or an optional override).
    pub async fn process_logout_token(
        &self,
        token: &str,
        jwks_uri_override: Option<&str>,
    ) -> Result<LogoutTokenOutcome, BrainIDError> {
        let token = token.trim();
        let parsed = parse_jwt(token)?;
        let typ = parsed.header.get("typ").and_then(Value::as_str);
        if typ != Some("logout+jwt") {
            return Err(BrainIDError::InvalidToken(
                "invalid logout token typ".to_string(),
            ));
        }
        let jwks_uri = if self.config.logout_jwks_uri_explicit() {
            self.config.logout_jwks_uri()
        } else if let Some(uri) = jwks_uri_override
            .map(str::trim)
            .filter(|uri| !uri.is_empty())
        {
            validate_jwks_uri_override(uri)?
        } else {
            self.config.logout_jwks_uri()
        };
        let now = self.now();
        verify_jwt_signature_cached(&self.jwks_cache, &jwks_uri, &parsed, now).await?;
        let validated = validate_logout_claims(&self.config, &parsed.payload, now)?;
        if validated.is_test {
            let proof = compute_test_proof(&validated.jti, &self.config.client_secret);
            return Ok(LogoutTokenOutcome::TestChallenge { proof });
        }
        let newly_seen = self
            .logout_store
            .mark_jti_seen(&validated.jti, self.config.revocation_ttl_seconds)
            .await?;
        if !newly_seen {
            return Ok(LogoutTokenOutcome::Duplicate);
        }
        if let Some(sid) = validated.sid.as_deref() {
            let mut deleted = self.session_store.delete_sessions_by_sid(sid).await?;
            self.logout_store
                .mark_revoked_sid(sid, self.config.revocation_ttl_seconds)
                .await?;
            // A sid that matches no local session means the application protocol did not
            // bind the session to the central sid (CAS/JWT/Form): fall back to the subject.
            if deleted == 0 {
                if let Some(subject) = validated.sub.as_deref() {
                    deleted += self
                        .session_store
                        .delete_sessions_by_subject(subject)
                        .await?;
                    self.logout_store
                        .mark_revoked_subject(subject, self.config.revocation_ttl_seconds)
                        .await?;
                }
            }
            Ok(LogoutTokenOutcome::Ok {
                deleted_sessions: deleted,
            })
        } else if let Some(subject) = validated.sub.as_deref() {
            let deleted = self
                .session_store
                .delete_sessions_by_subject(subject)
                .await?;
            self.logout_store
                .mark_revoked_subject(subject, self.config.revocation_ttl_seconds)
                .await?;
            Ok(LogoutTokenOutcome::Ok {
                deleted_sessions: deleted,
            })
        } else {
            Err(BrainIDError::InvalidToken(
                "missing sub and sid".to_string(),
            ))
        }
    }

    /// Handle an HTTP back-channel logout notification request.
    pub async fn handle_logout_notification(&self, request: SdkRequest) -> SdkResponse {
        if !request.method.eq_ignore_ascii_case("POST") {
            let mut response = SdkResponse::json(
                405,
                &json!({"error": "method_not_allowed"}),
            );
            response.set_header("Allow", "POST");
            return response;
        }
        if request.body.len() > MAX_LOGOUT_NOTIFICATION_BODY_BYTES {
            return error_response(400, "invalid_request", "body too large");
        }
        let base_content_type = request
            .content_type
            .as_deref()
            .unwrap_or("")
            .split(';')
            .next()
            .unwrap_or("")
            .trim()
            .to_ascii_lowercase();
        let token = match base_content_type.as_str() {
            "application/jwt" => match std::str::from_utf8(&request.body) {
                Ok(body) => {
                    let token = body.trim();
                    if token.is_empty() {
                        return error_response(400, "invalid_request", "empty logout token");
                    }
                    token.to_string()
                }
                Err(_) => {
                    return error_response(400, "invalid_request", "invalid logout token body");
                }
            },
            "application/x-www-form-urlencoded" => {
                let form = parse_form_body(&request.body);
                match extract_token_from_form_or_query(&form, &request.query) {
                    Some(token) => token,
                    None => {
                        return error_response(400, "invalid_request", "missing logout_token");
                    }
                }
            }
            "application/json" => {
                let value: Value = match serde_json::from_slice(&request.body) {
                    Ok(value) => value,
                    Err(_) => return error_response(400, "invalid_request", "invalid JSON body"),
                };
                let token = value
                    .get("logout_token")
                    .and_then(Value::as_str)
                    .map(str::trim)
                    .filter(|token| !token.is_empty());
                match token {
                    Some(token) => token.to_string(),
                    None => {
                        return error_response(400, "invalid_request", "missing logout_token");
                    }
                }
            }
            _ => {
                let form = parse_form_body(&request.body);
                match extract_token_from_form_or_query(&form, &request.query) {
                    Some(token) => token,
                    None => {
                        return error_response(400, "invalid_request", "missing logout_token");
                    }
                }
            }
        };
        match self.process_logout_token(&token, None).await {
            Ok(LogoutTokenOutcome::TestChallenge { proof }) => {
                SdkResponse::json(200, &json!({"proof": proof, "test": true}))
            }
            Ok(LogoutTokenOutcome::Ok { .. }) => {
                SdkResponse::json(200, &json!({"ok": true}))
            }
            Ok(LogoutTokenOutcome::Duplicate) => {
                SdkResponse::json(200, &json!({"ok": true, "duplicate": true}))
            }
            Err(error) => match error {
                BrainIDError::InvalidToken(_) | BrainIDError::InvalidRequest(_) => {
                    error_response(400, "invalid_request", &error.public_reason())
                }
                _ => error_response(500, "server_error", &error.public_reason()),
            },
        }
    }

    /// Handle a RabbitMQ logout message payload without touching any broker.
    pub async fn handle_logout_message(
        &self,
        payload: &str,
    ) -> Result<LogoutOutcome, BrainIDError> {
        let value: Value = serde_json::from_str(payload)
            .map_err(|_| BrainIDError::InvalidMessage("invalid JSON message".to_string()))?;
        let Some(object) = value.as_object() else {
            return Err(BrainIDError::InvalidMessage(
                "message must be a JSON object".to_string(),
            ));
        };
        let token = object
            .get("token")
            .and_then(Value::as_str)
            .map(str::trim)
            .filter(|token| !token.is_empty())
            .ok_or_else(|| BrainIDError::InvalidMessage("missing token".to_string()))?;
        match object.get("clientId").and_then(Value::as_str) {
            Some(client_id) if client_id == self.config.client_id => {}
            _ => {
                return Ok(LogoutOutcome::Ignored {
                    reason: "client_id_mismatch".to_string(),
                });
            }
        }
        if !self.config.app_id.trim().is_empty() {
            if let Some(app_id_value) = object.get("appId") {
                if app_id_value.as_str() != Some(self.config.app_id.as_str()) {
                    return Ok(LogoutOutcome::Ignored {
                        reason: "app_id_mismatch".to_string(),
                    });
                }
            }
        }
        let jwks_uri = object.get("jwksUri").and_then(Value::as_str);
        let outcome = self.process_logout_token(token, jwks_uri).await?;
        Ok(outcome.into())
    }

    /// Build the BrainID end-session redirect URL.
    pub fn logout_redirect_url(&self, id_token: Option<&str>) -> String {
        let end_session = self.config.end_session_endpoint();
        if self.config.protocol_kind() != ProtocolKind::Oidc {
            return end_session;
        }
        let Some(token) = id_token.map(str::trim).filter(|token| !token.is_empty()) else {
            return end_session;
        };
        let state = random_state_32();
        let query = {
            let mut serializer = form_urlencoded::Serializer::new(String::new());
            serializer
                .append_pair("id_token_hint", token)
                .append_pair("client_id", &self.config.client_id)
                .append_pair(
                    "post_logout_redirect_uri",
                    &self.config.post_logout_redirect_uri,
                )
                .append_pair("state", &state);
            serializer.finish()
        };
        format!("{end_session}?{query}")
    }

    pub fn session_cookie_header(&self, session_id: &str) -> String {
        let secure = if self.config.cookie_secure() {
            "; Secure"
        } else {
            ""
        };
        format!(
            "{}={}; Path=/; Max-Age={}; HttpOnly; SameSite=Lax{}",
            self.config.session_cookie_name,
            session_id,
            self.config.session_ttl_seconds,
            secure
        )
    }

    /// Set-Cookie header for the browser-bound pending login state cookie.
    pub fn state_cookie_header(&self, state: &str) -> String {
        let secure = if self.config.cookie_secure() {
            "; Secure"
        } else {
            ""
        };
        format!(
            "{}={}; Path=/; Max-Age={}; HttpOnly; SameSite=Lax{}",
            self.config.login_state_cookie_name(),
            state,
            self.config.pending_login_ttl_seconds,
            secure
        )
    }

    /// Set-Cookie header clearing the pending login state cookie.
    pub fn clear_state_cookie_header(&self) -> String {
        let secure = if self.config.cookie_secure() {
            "; Secure"
        } else {
            ""
        };
        format!(
            "{}=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax{}",
            self.config.login_state_cookie_name(),
            secure
        )
    }

    pub fn clear_session_cookie_header(&self) -> String {
        let secure = if self.config.cookie_secure() {
            "; Secure"
        } else {
            ""
        };
        format!(
            "{}=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax{}",
            self.config.session_cookie_name, secure
        )
    }

    /// Handle local logout: clear the local session and redirect to BrainID end-session.
    pub async fn handle_local_logout(&self, session_id: Option<&str>) -> SdkResponse {
        let mut id_token: Option<String> = None;
        if let Some(session_id) = session_id.filter(|value| !value.trim().is_empty()) {
            if let Ok(Some(session)) = self.session_store.get_session(session_id).await {
                if !session.id_token.trim().is_empty() {
                    id_token = Some(session.id_token.clone());
                }
                let _ = self.session_store.delete_session(session_id).await;
                if let Some(sid) = session.sid.as_deref().filter(|sid| !sid.is_empty()) {
                    let _ = self
                        .logout_store
                        .mark_revoked_sid(sid, self.config.revocation_ttl_seconds)
                        .await;
                }
                if !session.subject.is_empty() {
                    let _ = self
                        .logout_store
                        .mark_revoked_subject(&session.subject, self.config.revocation_ttl_seconds)
                        .await;
                }
            }
        }
        let location = self.logout_redirect_url(id_token.as_deref());
        let mut response = SdkResponse::new(302);
        response.set_header("Location", &location);
        response.set_header("Cache-Control", "no-store");
        response.set_header("Set-Cookie", &self.clear_session_cookie_header());
        response
    }

    /// Convenience wrapper extracting the session id from a `Cookie` header first.
    pub async fn handle_local_logout_cookie(&self, cookie_header: Option<&str>) -> SdkResponse {
        let session_id = cookie_header.and_then(|header| {
            extract_cookie_value(header, &self.config.session_cookie_name)
        });
        self.handle_local_logout(session_id.as_deref()).await
    }

}

/// Validate a message-supplied `jwksUri` override: absolute http(s) URL with a host;
/// plain HTTP is only allowed for loopback development hosts.
fn validate_jwks_uri_override(raw: &str) -> Result<String, BrainIDError> {
    let trimmed = raw.trim();
    let parsed = url::Url::parse(trimmed)
        .map_err(|_| BrainIDError::InvalidRequest("invalid jwks_uri".to_string()))?;
    let scheme = parsed.scheme();
    let host = parsed.host_str().unwrap_or("");
    if host.is_empty() || !matches!(scheme, "http" | "https") {
        return Err(BrainIDError::InvalidRequest("invalid jwks_uri".to_string()));
    }
    if scheme == "http" && !is_loopback_host(host) {
        return Err(BrainIDError::InvalidRequest("invalid jwks_uri".to_string()));
    }
    Ok(trimmed.trim_end_matches('/').to_string())
}

fn is_loopback_host(host: &str) -> bool {
    let normalized = host
        .trim_start_matches('[')
        .trim_end_matches(']')
        .to_ascii_lowercase();
    normalized == "localhost"
        || normalized == "127.0.0.1"
        || normalized == "::1"
        || normalized.ends_with(".localhost")
}

fn error_response(status: u16, error: &str, description: &str) -> SdkResponse {    SdkResponse::json(
        status,
        &json!({"error": error, "error_description": description}),
    )
}

fn extract_token_from_form_or_query(
    form: &HashMap<String, String>,
    query: &HashMap<String, String>,
) -> Option<String> {
    let token = form
        .get("logout_token")
        .or_else(|| query.get("logout_token"))?;
    let token = token.trim();
    if token.is_empty() {
        None
    } else {
        Some(token.to_string())
    }
}


struct ValidatedLogoutClaims {
    jti: String,
    sub: Option<String>,
    sid: Option<String>,
    is_test: bool,
}

fn validate_logout_claims(
    config: &BrainIDConfig,
    claims: &Map<String, Value>,
    now: u64,
) -> Result<ValidatedLogoutClaims, BrainIDError> {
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
    let iat = claim_number(claims, "iat")
        .ok_or_else(|| BrainIDError::InvalidToken("missing iat".to_string()))?;
    if iat > now_f + skew {
        return Err(BrainIDError::InvalidToken(
            "token issued in the future".to_string(),
        ));
    }
    if let Some(exp_value) = claims.get("exp") {
        let exp = exp_value
            .as_f64()
            .ok_or_else(|| BrainIDError::InvalidToken("invalid exp".to_string()))?;
        if now_f - skew >= exp {
            return Err(BrainIDError::InvalidToken("token expired".to_string()));
        }
    }
    let jti = claims
        .get("jti")
        .and_then(Value::as_str)
        .filter(|jti| !jti.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing jti".to_string()))?
        .to_string();
    if claims.contains_key("nonce") {
        return Err(BrainIDError::InvalidToken(
            "nonce is not allowed in logout token".to_string(),
        ));
    }
    let Some(events) = claims.get("events").and_then(Value::as_object) else {
        return Err(BrainIDError::InvalidToken(
            "missing events claim".to_string(),
        ));
    };
    let event_valid = events
        .get(BACKCHANNEL_LOGOUT_EVENT)
        .is_some_and(Value::is_object);
    if !event_valid {
        return Err(BrainIDError::InvalidToken(
            "missing backchannel logout event".to_string(),
        ));
    }
    let sub = match claims.get("sub") {
        None => None,
        Some(Value::String(value)) if value.trim().is_empty() => None,
        Some(Value::String(value)) => Some(value.clone()),
        Some(_) => {
            return Err(BrainIDError::InvalidToken(
                "invalid sub claim".to_string(),
            ));
        }
    };
    let sid = match claims.get("sid") {
        None => None,
        Some(Value::String(value)) if value.trim().is_empty() => None,
        Some(Value::String(value)) => Some(value.clone()),
        Some(_) => {
            return Err(BrainIDError::InvalidToken(
                "invalid sid claim".to_string(),
            ));
        }
    };
    if sub.is_none() && sid.is_none() {
        return Err(BrainIDError::InvalidToken(
            "missing sub and sid".to_string(),
        ));
    }
    let is_test = matches!(claims.get("brainid_test"), Some(Value::Bool(true)))
        || sub.as_deref() == Some("brainid:slo-verification");
    Ok(ValidatedLogoutClaims {
        jti,
        sub,
        sid,
        is_test,
    })
}


fn parse_form_body(body: &[u8]) -> HashMap<String, String> {
    url::form_urlencoded::parse(body)
        .map(|(key, value)| (key.into_owned(), value.into_owned()))
        .collect()
}
