use std::collections::HashMap;

use serde_json::Value;
use url::form_urlencoded;

use crate::auth::{
    BrainIDAuth, new_pending_login, pending_cookie_hash, sanitize_redirect_after,
};
use crate::crypto::jwt::{parse_jwt, verify_jwt_with_key};
use crate::crypto::{constant_time_equals, random_url_token};
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::{audience_contains, claim_number, save_protocol_session};

/// Build the JWT protocol unified login URL.
///
/// The URL always carries a random `nonce` that BrainID echoes in the signed
/// `id_token`; the pending login is bound to the browser state cookie.
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let state = random_url_token();
    let nonce = random_url_token();
    let base = format!(
        "{}/connect/{}/login",
        auth.config.auth_base_url.trim_end_matches('/'),
        auth.config.app_code
    );
    let pending = new_pending_login(
        state.clone(),
        nonce.clone(),
        String::new(),
        sanitize_redirect_after(redirect_after),
        auth.now(),
        String::new(),
    );
    auth.pending_login_store
        .save_pending_login(pending, auth.config.pending_login_ttl_seconds)
        .await?;
    let query = {
        let mut serializer = form_urlencoded::Serializer::new(String::new());
        serializer.append_pair("nonce", &nonce);
        if let Some(target) = redirect_after.filter(|value| crate::auth::is_safe_redirect_after(value))
        {
            serializer.append_pair("target_url", target);
        }
        serializer.finish()
    };
    Ok(LoginStart {
        url: format!("{base}?{query}"),
        state,
    })
}

/// Verify the JWT protocol `id_token` and establish a local session.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
    login_state_cookie: Option<&str>,
) -> Result<CallbackResult, BrainIDError> {
    let token = params
        .get("id_token")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidRequest("missing id_token".to_string()))?;
    let public_key = auth.jwt_public_key.as_ref().ok_or_else(|| {
        BrainIDError::ConfigError("jwt_public_key is not configured".to_string())
    })?;
    let parsed = parse_jwt(token)?;
    if !verify_jwt_with_key(&parsed, public_key) {
        return Err(BrainIDError::InvalidToken(
            "invalid token signature".to_string(),
        ));
    }
    let config = &auth.config;
    let claims = &parsed.payload;
    let now = auth.now();
    let skew = config.clock_skew_seconds as f64;
    let now_f = now as f64;
    let issuer = claims
        .get("iss")
        .and_then(Value::as_str)
        .ok_or_else(|| BrainIDError::InvalidToken("missing issuer".to_string()))?;
    if issuer.trim_end_matches('/') != config.jwt_issuer() {
        return Err(BrainIDError::InvalidToken("issuer mismatch".to_string()));
    }
    if !audience_contains(claims, &config.app_code) {
        return Err(BrainIDError::InvalidToken("audience mismatch".to_string()));
    }
    let subject = claims
        .get("sub")
        .and_then(Value::as_str)
        .filter(|subject| !subject.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing subject".to_string()))?
        .to_string();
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
    let jti = claims
        .get("jti")
        .and_then(Value::as_str)
        .filter(|jti| !jti.trim().is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing jti".to_string()))?;

    // A state cookie must match the pending login started by this SDK. Callbacks without
    // a matching pending login (IdP/portal-initiated) are rejected unless explicitly enabled.
    let pending = match pending_cookie_hash(login_state_cookie) {
        Some(cookie_hash) => auth
            .pending_login_store
            .consume_pending_login_by_state_cookie_hash(&cookie_hash)
            .await?,
        None => None,
    };
    let redirect_after;
    if let Some(pending) = pending.as_ref() {
        let nonce = claims
            .get("nonce")
            .and_then(Value::as_str)
            .ok_or_else(|| BrainIDError::InvalidToken("missing nonce".to_string()))?;
        if !constant_time_equals(nonce.as_bytes(), pending.nonce.as_bytes()) {
            return Err(BrainIDError::InvalidToken("nonce mismatch".to_string()));
        }
        let requested = sanitize_redirect_after(params.get("target_url").map(String::as_str));
        redirect_after = if requested != "/" {
            requested
        } else if pending.redirect_after.is_empty() {
            "/".to_string()
        } else {
            pending.redirect_after.clone()
        };
    } else if config.jwt_allow_unsolicited() {
        if claims.contains_key("nonce") {
            return Err(BrainIDError::InvalidToken(
                "nonce is not allowed in unsolicited id_token".to_string(),
            ));
        }
        redirect_after = sanitize_redirect_after(params.get("target_url").map(String::as_str));
    } else {
        return Err(BrainIDError::InvalidRequest(
            "missing or expired login state".to_string(),
        ));
    }

    let newly_seen = auth
        .logout_store
        .mark_jti_seen(jti, config.revocation_ttl_seconds)
        .await?;
    if !newly_seen {
        return Err(BrainIDError::InvalidToken(
            "replayed id_token".to_string(),
        ));
    }

    let sid = claims
        .get("sid")
        .and_then(Value::as_str)
        .filter(|sid| !sid.trim().is_empty())
        .map(str::to_string);
    save_protocol_session(
        auth,
        subject,
        sid,
        token.to_string(),
        String::new(),
        None,
        parsed.payload,
        redirect_after,
    )
    .await
}
