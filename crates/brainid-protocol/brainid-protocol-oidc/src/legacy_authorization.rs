use std::collections::{BTreeMap, BTreeSet};

use chrono::{DateTime, NaiveDateTime, Utc};
use serde_json::Value;

use crate::authorization::{
    AUTHORIZATION_REQUEST_ATTRIBUTE, AuthorizationRequest, OAuth2Authorization, PRINCIPAL_ATTRIBUTE,
};
use crate::principal::{
    AuthenticationDetails, FactorAuthority, PrincipalAuthentication, UserPrincipal,
};
use crate::token::{
    AuthorizationToken, OAuth2AccessToken, OAuth2AuthorizationCode, OAuth2RefreshToken, OidcIdToken,
};

const JAVA_AUTHORIZATION_CLASS_SUFFIX: &str = ".OAuth2Authorization";
const JAVA_AUTHORIZATION_REQUEST_ATTRIBUTE: &str =
    "org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest";
const JAVA_PRINCIPAL_ATTRIBUTE: &str = "java.security.Principal";

/// Detects the Spring Authorization Server JSON document written by the Java 0.1.7 service.
pub(crate) fn is_legacy_authorization(value: &Value) -> bool {
    value
        .get("@class")
        .and_then(Value::as_str)
        .is_some_and(|class| class.ends_with(JAVA_AUTHORIZATION_CLASS_SUFFIX))
        || value
            .get("tokens")
            .and_then(Value::as_object)
            .is_some_and(|tokens| tokens.keys().any(|key| key.contains('.')))
}

pub(crate) fn is_legacy_payload(payload: &str) -> bool {
    serde_json::from_str::<Value>(payload).is_ok_and(|value| is_legacy_authorization(&value))
}

pub(crate) fn from_java_authorization(value: &Value) -> Option<OAuth2Authorization> {
    if !is_legacy_authorization(value) {
        return None;
    }
    let mut authorization = OAuth2Authorization::new(
        text(value, "registeredClientId")?,
        text(value, "principalName").unwrap_or_default(),
        value.get("authorizationGrantType").and_then(value_text)?,
        string_set(value.get("authorizedScopes")),
    );
    authorization.id = text(value, "id")?.to_string();

    let principal_name = authorization.principal_name.clone();
    if let Some(attributes) = value.get("attributes").and_then(Value::as_object) {
        for (name, attribute) in attributes {
            match name.as_str() {
                JAVA_PRINCIPAL_ATTRIBUTE => {
                    let principal = java_principal(attribute, &principal_name)?;
                    authorization
                        .set_serialized_attribute(PRINCIPAL_ATTRIBUTE, &principal)
                        .ok()?;
                }
                JAVA_AUTHORIZATION_REQUEST_ATTRIBUTE => {
                    let request = java_authorization_request(attribute)?;
                    authorization
                        .set_serialized_attribute(AUTHORIZATION_REQUEST_ATTRIBUTE, &request)
                        .ok()?;
                }
                _ => {
                    authorization
                        .attributes
                        .insert(name.clone(), attribute.clone());
                }
            }
        }
    }

    if let Some(tokens) = value.get("tokens").and_then(Value::as_object) {
        for (class_name, entry) in tokens {
            let Some(token) = entry.get("token").and_then(Value::as_object) else {
                continue;
            };
            let metadata = entry.get("metadata").and_then(Value::as_object);
            let invalidated = metadata
                .and_then(|metadata| metadata.get("metadata.token.invalidated"))
                .and_then(Value::as_bool)
                .unwrap_or(false);
            let metadata_claims = metadata
                .and_then(|metadata| metadata.get("metadata.token.claims"))
                .and_then(claims_map);
            if class_name.ends_with(".OAuth2AuthorizationCode") {
                authorization.tokens.authorization_code = Some(AuthorizationToken {
                    token: OAuth2AuthorizationCode::new(
                        token_text(token, "tokenValue")?,
                        instant(token.get("issuedAt")),
                        instant(token.get("expiresAt")),
                    ),
                    invalidated,
                    claims: None,
                });
            } else if class_name.ends_with(".OAuth2AccessToken") {
                authorization.tokens.access_token = Some(AuthorizationToken {
                    token: OAuth2AccessToken {
                        token_type: token
                            .get("tokenType")
                            .and_then(value_text)
                            .unwrap_or_else(|| "Bearer".to_string()),
                        token_value: token_text(token, "tokenValue")?,
                        issued_at: instant(token.get("issuedAt")),
                        expires_at: instant(token.get("expiresAt")),
                        scopes: string_set(token.get("scopes")),
                    },
                    invalidated,
                    claims: metadata_claims,
                });
            } else if class_name.ends_with(".OAuth2RefreshToken") {
                authorization.tokens.refresh_token = Some(AuthorizationToken {
                    token: OAuth2RefreshToken::new(
                        token_text(token, "tokenValue")?,
                        instant(token.get("issuedAt")),
                        instant(token.get("expiresAt")),
                    ),
                    invalidated,
                    claims: metadata_claims,
                });
            } else if class_name.ends_with(".OidcIdToken") {
                let claims = token.get("claims").and_then(claims_map).unwrap_or_default();
                authorization.tokens.id_token = Some(AuthorizationToken {
                    token: OidcIdToken {
                        token_value: token_text(token, "tokenValue")?,
                        issued_at: instant(token.get("issuedAt")),
                        expires_at: instant(token.get("expiresAt")),
                        claims: claims.clone(),
                    },
                    invalidated,
                    claims: Some(claims),
                });
            }
        }
    }
    Some(authorization)
}

fn java_authorization_request(value: &Value) -> Option<AuthorizationRequest> {
    let object = value.as_object()?;
    Some(AuthorizationRequest {
        client_id: text(value, "clientId")?.to_string(),
        redirect_uri: object
            .get("redirectUri")
            .and_then(Value::as_str)
            .map(str::to_string),
        scopes: string_set(object.get("scopes")),
        state: object
            .get("state")
            .and_then(Value::as_str)
            .map(str::to_string),
        authorization_uri: object
            .get("authorizationUri")
            .and_then(Value::as_str)
            .map(str::to_string),
        additional_parameters: object
            .get("additionalParameters")
            .and_then(claims_map)
            .unwrap_or_default(),
    })
}

fn java_principal(value: &Value, principal_name: &str) -> Option<PrincipalAuthentication> {
    let object = value.as_object()?;
    let principal_value = object.get("principal")?;
    let principal_object = principal_value.as_object();
    let principal = match principal_object {
        Some(principal) => UserPrincipal {
            id: principal
                .get("id")
                .and_then(Value::as_str)
                .unwrap_or(principal_name)
                .to_string(),
            username: principal
                .get("username")
                .and_then(Value::as_str)
                .unwrap_or(principal_name)
                .to_string(),
            email: string_value(principal.get("email")),
            email_verified: principal.get("emailVerified").and_then(Value::as_bool),
            phone: string_value(principal.get("phone")),
            phone_verified: principal.get("phoneVerified").and_then(Value::as_bool),
            nick_name: string_value(principal.get("nickName"))
                .or_else(|| string_value(principal.get("fullName"))),
            avatar: string_value(principal.get("avatar")),
            update_time: instant(principal.get("updateTime")),
            user_type: principal
                .get("userType")
                .and_then(|user_type| match user_type {
                    Value::String(text) => Some(text.clone()),
                    Value::Object(object) => object
                        .get("type")
                        .and_then(Value::as_str)
                        .map(str::to_string),
                    _ => None,
                }),
        },
        None => UserPrincipal::new(
            principal_name,
            principal_value.as_str().unwrap_or(principal_name),
        ),
    };
    let authorities = object
        .get("authorities")
        .and_then(Value::as_array)
        .map(|authorities| {
            authorities
                .iter()
                .filter_map(|authority| {
                    Some(FactorAuthority {
                        authority: text(authority, "authority")?.to_string(),
                        issued_at: instant(authority.get("issuedAt")),
                    })
                })
                .collect()
        })
        .unwrap_or_default();
    let details = object.get("details").and_then(|details| {
        let details = details.as_object()?;
        Some(AuthenticationDetails {
            remote_address: string_value(details.get("remoteAddress")),
            session_id: string_value(details.get("sessionId")),
            authentication_time: instant(details.get("authenticationTime")),
        })
    });
    let mut authentication = PrincipalAuthentication {
        principal,
        authorities,
        details,
        authenticated: object
            .get("authenticated")
            .and_then(Value::as_bool)
            .unwrap_or(true),
        ..PrincipalAuthentication::default()
    };
    authentication.provider_id = string_value(object.get("providerId"));
    authentication.provider_type = string_value(object.get("providerType"));
    Some(authentication)
}

fn text<'a>(value: &'a Value, key: &str) -> Option<&'a str> {
    value.get(key).and_then(Value::as_str)
}

fn token_text(token: &serde_json::Map<String, Value>, key: &str) -> Option<String> {
    token.get(key).and_then(Value::as_str).map(str::to_string)
}

fn string_value(value: Option<&Value>) -> Option<String> {
    value.and_then(Value::as_str).map(str::to_string)
}

fn value_text(value: &Value) -> Option<String> {
    match value {
        Value::String(text) => Some(text.clone()),
        Value::Object(object) => object
            .get("value")
            .and_then(Value::as_str)
            .map(str::to_string),
        _ => None,
    }
}

fn string_set(value: Option<&Value>) -> BTreeSet<String> {
    value
        .and_then(Value::as_array)
        .map(|items| {
            items
                .iter()
                .filter_map(Value::as_str)
                .map(str::to_string)
                .collect()
        })
        .unwrap_or_default()
}

fn claims_map(value: &Value) -> Option<BTreeMap<String, Value>> {
    value.as_object().map(|claims| {
        claims
            .iter()
            .map(|(name, value)| (name.clone(), value.clone()))
            .collect()
    })
}

fn instant(value: Option<&Value>) -> Option<DateTime<Utc>> {
    match value? {
        Value::String(text) => {
            if let Ok(parsed) = DateTime::parse_from_rfc3339(text) {
                return Some(parsed.with_timezone(&Utc));
            }
            for format in [
                "%Y-%m-%dT%H:%M:%S",
                "%Y-%m-%dT%H:%M:%S%.f",
                "%Y-%m-%d %H:%M:%S",
                "%Y-%m-%d %H:%M:%S%.f",
            ] {
                if let Ok(parsed) = NaiveDateTime::parse_from_str(text, format) {
                    return Some(parsed.and_utc());
                }
            }
            None
        }
        Value::Number(number) => {
            let seconds = number.as_f64()?;
            let seconds = if seconds.abs() > 1e11 {
                seconds / 1000.0
            } else {
                seconds
            };
            DateTime::from_timestamp(
                seconds.trunc() as i64,
                ((seconds.fract() * 1e9).round() as u32).min(999_999_999),
            )
        }
        Value::Array(items) => {
            let seconds = items.first()?.as_i64()?;
            let nanos = items.get(1).and_then(Value::as_i64).unwrap_or(0) as u32;
            DateTime::from_timestamp(seconds, nanos)
        }
        _ => None,
    }
}
