use std::collections::BTreeMap;
use std::sync::Arc;
use std::time::Duration;

use hmac::{Hmac, KeyInit, Mac};
use sha2::Sha256;

use crate::dao::BdTokenDao;
use crate::error::{BdTokenError, BdTokenResult};
use crate::http_basic::ct_eq;

type HmacSha256 = Hmac<Sha256>;

#[derive(Clone)]
pub struct RequestSign {
    secret: String,
    window_secs: i64,
    dao: Option<Arc<BdTokenDao>>,
}

impl std::fmt::Debug for RequestSign {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("RequestSign { .. }")
    }
}

impl RequestSign {
    pub fn new(secret: impl Into<String>, window_secs: i64) -> Self {
        Self {
            secret: secret.into(),
            window_secs: if window_secs > 0 { window_secs } else { 300 },
            dao: None,
        }
    }

    pub fn with_dao(mut self, dao: Arc<BdTokenDao>) -> Self {
        self.dao = Some(dao);
        self
    }

    fn canonical(params: &BTreeMap<String, String>) -> String {
        params
            .iter()
            .filter(|(k, _)| k.as_str() != "sign")
            .map(|(k, v)| format!("{k}={v}"))
            .collect::<Vec<_>>()
            .join("&")
    }

    pub fn sign_params(&self, params: &BTreeMap<String, String>) -> BdTokenResult<String> {
        if self.secret.is_empty() {
            return Err(BdTokenError::ConfigError(
                "request sign secret is empty".into(),
            ));
        }
        let mut mac = HmacSha256::new_from_slice(self.secret.as_bytes())
            .map_err(|e| BdTokenError::ConfigError(format!("invalid request sign secret: {e}")))?;
        mac.update(Self::canonical(params).as_bytes());
        Ok(hex::encode(mac.finalize().into_bytes()))
    }

    pub fn create_signed(
        &self,
        mut params: BTreeMap<String, String>,
    ) -> BdTokenResult<BTreeMap<String, String>> {
        let now = chrono::Utc::now().timestamp().to_string();
        let nonce = crate::token::random_hex(32)?;
        params.insert("timestamp".into(), now);
        params.insert("nonce".into(), nonce);
        let sign = self.sign_params(&params)?;
        params.insert("sign".into(), sign);
        Ok(params)
    }

    pub async fn verify_params(
        &self,
        params: &BTreeMap<String, String>,
        provided_sign: &str,
    ) -> BdTokenResult<()> {
        if self.secret.is_empty() {
            return Err(BdTokenError::ConfigError(
                "request sign secret is empty".into(),
            ));
        }
        let ts = params
            .get("timestamp")
            .and_then(|s| s.parse::<i64>().ok())
            .ok_or(BdTokenError::SignTimestampExpired)?;
        let now = chrono::Utc::now().timestamp();
        if (now - ts).abs() > self.window_secs {
            return Err(BdTokenError::SignTimestampExpired);
        }
        if let (Some(nonce), Some(dao)) = (params.get("nonce"), self.dao.as_ref()) {
            let nkey = dao.keys().sign_nonce(nonce);
            let inserted = dao
                .set_if_absent(
                    &nkey,
                    "1",
                    Some(Duration::from_secs(self.window_secs as u64)),
                )
                .await?;
            if !inserted {
                return Err(BdTokenError::NonceAlreadyUsed);
            }
        }
        let expected = self.sign_params(params)?;
        if !ct_eq(expected.as_bytes(), provided_sign.as_bytes()) {
            return Err(BdTokenError::SignInvalid);
        }
        Ok(())
    }
}

pub fn map_sign_err_to_sso(err: BdTokenError) -> BdTokenError {
    match err {
        BdTokenError::SignInvalid => BdTokenError::SsoSignInvalid,
        BdTokenError::SignTimestampExpired => BdTokenError::TicketExpired,
        other => other,
    }
}
