use std::fmt;
use std::str::FromStr;

use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

use crate::error::BrainIDError;
use crate::model::CallbackResult;
use crate::auth::BrainIDAuth;

pub mod cas;
pub mod form;
pub mod jwt;
pub mod oidc;
pub mod saml;

/// Supported BrainID application protocols.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Default, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum ProtocolKind {
    #[default]
    Oidc,
    Saml,
    Cas,
    Jwt,
    Form,
}

impl ProtocolKind {
    pub fn parse(raw: &str) -> Option<Self> {
        match raw.trim().to_ascii_lowercase().as_str() {
            "oidc" => Some(Self::Oidc),
            "saml" | "saml2" => Some(Self::Saml),
            "cas" => Some(Self::Cas),
            "jwt" => Some(Self::Jwt),
            "form" => Some(Self::Form),
            _ => None,
        }
    }

    pub fn as_str(self) -> &'static str {
        match self {
            Self::Oidc => "oidc",
            Self::Saml => "saml",
            Self::Cas => "cas",
            Self::Jwt => "jwt",
            Self::Form => "form",
        }
    }
}

impl fmt::Display for ProtocolKind {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(self.as_str())
    }
}

impl FromStr for ProtocolKind {
    type Err = BrainIDError;

    fn from_str(value: &str) -> Result<Self, Self::Err> {
        Self::parse(value)
            .ok_or_else(|| BrainIDError::ConfigError(format!("unsupported protocol: {value}")))
    }
}

pub(crate) fn audience_contains(claims: &Map<String, Value>, expected: &str) -> bool {
    match claims.get("aud") {
        Some(Value::String(audience)) => audience == expected,
        Some(Value::Array(audiences)) => audiences
            .iter()
            .any(|audience| audience.as_str() == Some(expected)),
        _ => false,
    }
}

pub(crate) fn claim_number(claims: &Map<String, Value>, name: &str) -> Option<f64> {
    claims.get(name).and_then(Value::as_f64)
}

pub(crate) fn parse_positive_u64(value: &Value) -> Option<u64> {
    if let Some(number) = value.as_u64() {
        Some(number)
    } else if let Some(number) = value.as_i64() {
        u64::try_from(number).ok()
    } else if let Some(number) = value.as_f64() {
        if number.is_finite()
            && number >= 0.0
            && number.fract() == 0.0
            && number <= u64::MAX as f64
        {
            Some(number as u64)
        } else {
            None
        }
    } else if let Some(text) = value.as_str() {
        text.trim().parse::<u64>().ok()
    } else {
        None
    }
}

#[allow(clippy::too_many_arguments)]
pub(crate) async fn save_protocol_session(
    auth: &BrainIDAuth,
    subject: String,
    sid: Option<String>,
    id_token: String,
    access_token: String,
    refresh_token: Option<String>,
    claims: Map<String, Value>,
    redirect_after: String,
) -> Result<CallbackResult, BrainIDError> {
    crate::auth::save_protocol_session(
        auth,
        subject,
        sid,
        id_token,
        access_token,
        refresh_token,
        claims,
        redirect_after,
    )
    .await
}
