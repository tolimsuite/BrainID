use crate::context::BdTokenContext;
use crate::error::{BdTokenError, BdTokenResult};
use crate::util::StpUtil;

pub const DEFAULT_REALM: &str = "bd-token";

pub fn ct_eq(a: &[u8], b: &[u8]) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff = 0u8;
    for (x, y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

pub fn decode_basic_authorization(header: &str) -> Option<String> {
    let rest = header
        .strip_prefix("Basic ")
        .or_else(|| header.strip_prefix("basic "))?;
    let rest = rest.trim();
    if rest.is_empty() {
        return None;
    }
    use base64::Engine;
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(rest.as_bytes())
        .ok()?;
    String::from_utf8(bytes).ok()
}

pub fn check(realm: &str, account: &str) -> BdTokenResult<()> {
    let expected = if account.is_empty() {
        StpUtil::try_get_config()
            .map(|c| c.http_basic.clone())
            .unwrap_or_default()
    } else {
        account.to_string()
    };
    if expected.is_empty() {
        return Err(BdTokenError::BasicAuthFailed {
            realm: realm.to_string(),
        });
    }

    let header = BdTokenContext::try_current()
        .and_then(|ctx| ctx.auth_meta().authorization)
        .ok_or_else(|| BdTokenError::BasicAuthFailed {
            realm: realm.to_string(),
        })?;

    let decoded =
        decode_basic_authorization(&header).ok_or_else(|| BdTokenError::BasicAuthFailed {
            realm: realm.to_string(),
        })?;

    if !ct_eq(decoded.as_bytes(), expected.as_bytes()) {
        return Err(BdTokenError::BasicAuthFailed {
            realm: realm.to_string(),
        });
    }
    Ok(())
}

pub fn check_account(account: &str) -> BdTokenResult<()> {
    check(DEFAULT_REALM, account)
}
