use std::collections::HashMap;

use serde_json::Value;
use url::form_urlencoded;

use crate::auth::{BrainIDAuth, is_safe_redirect_after, sanitize_redirect_after};
use crate::crypto::jwt::{parse_jwt, verify_jwt_with_key};
use crate::crypto::random_url_token;
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::{audience_contains, claim_number, save_protocol_session};

/// Build the JWT protocol unified login URL.
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let state = random_url_token();
    let base = format!(
        "{}/connect/{}/login",
        auth.config.auth_base_url.trim_end_matches('/'),
        auth.config.app_code
    );
    let url = match redirect_after.filter(|value| is_safe_redirect_after(value)) {
        Some(target) => {
            let query = {
                let mut serializer = form_urlencoded::Serializer::new(String::new());
                serializer.append_pair("target_url", target);
                serializer.finish()
            };
            format!("{base}?{query}")
        }
        None => base,
    };
    Ok(LoginStart { url, state })
}

/// Verify the JWT protocol `id_token` and establish a local session.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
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
    let sid = claims
        .get("sid")
        .and_then(Value::as_str)
        .filter(|sid| !sid.trim().is_empty())
        .map(str::to_string);
    let redirect_after = sanitize_redirect_after(params.get("target_url").map(String::as_str));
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
