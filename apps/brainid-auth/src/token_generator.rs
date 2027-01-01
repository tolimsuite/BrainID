use std::collections::BTreeMap;
use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_application_oidc::RsaJwk;
use brainid_protocol_oidc::constants::{
    ACCESS_TOKEN_FORMAT_SELF_CONTAINED, grant_types, parameter_names, token_types,
};
use brainid_protocol_oidc::error::OidcError;
use brainid_protocol_oidc::token_customizer::{TokenCustomizationContext, TokenCustomizer};
use brainid_protocol_oidc::token_generation::{
    GeneratedToken, TokenGenerationContext, TokenGenerator,
};
use chrono::{Duration, Utc};
use serde_json::{Number, Value, json};

use crate::oidc::SigningMaterial;

pub const ID_TOKEN_TIME_TO_LIVE_MINUTES: i64 = 30;

pub struct JwtTokenGenerator {
    material: Arc<SigningMaterial>,
    issuer: String,
    customizer: TokenCustomizer,
    id_token_time_to_live: Option<Duration>,
}

impl JwtTokenGenerator {
    pub fn new(jwk: RsaJwk, issuer: impl Into<String>) -> Self {
        let material =
            SigningMaterial::from_jwk(&jwk).expect("valid RSA signing JWK for token generation");
        Self::new_with_material(Arc::new(material), issuer)
    }

    pub fn new_with_material(material: Arc<SigningMaterial>, issuer: impl Into<String>) -> Self {
        Self {
            material,
            issuer: issuer.into(),
            customizer: TokenCustomizer::new(),
            id_token_time_to_live: None,
        }
    }

    pub fn with_id_token_time_to_live(mut self, time_to_live: Option<Duration>) -> Self {
        self.customizer = self.customizer.with_id_token_time_to_live(time_to_live);
        self.id_token_time_to_live = time_to_live;
        self
    }

    fn sign(&self, claims: &BTreeMap<String, Value>) -> Result<String, OidcError> {
        let header = json!({
            "alg": "RS256",
            "kid": self.material.kid(),
        });
        let claims = Value::Object(claims.iter().map(|(k, v)| (k.clone(), v.clone())).collect());
        self.material
            .sign_jwt(&header, &claims)
            .map_err(|error| OidcError::internal(error.description().to_string()))
    }

    fn access_token(
        &self,
        context: &TokenGenerationContext<'_>,
    ) -> Result<GeneratedToken, OidcError> {
        let client = context.registered_client;
        let issued_at = Utc::now();
        let expires_at = issued_at + client.token_settings.access_token_time_to_live;
        let subject = subject(context)?;
        let mut claims = BTreeMap::new();
        claims.insert("iss".into(), Value::String(self.issuer.clone()));
        claims.insert("sub".into(), Value::String(subject));
        claims.insert("aud".into(), Value::String(client.client_id.clone()));
        claims.insert("iat".into(), epoch(issued_at));
        claims.insert("exp".into(), epoch(expires_at));
        claims.insert("nbf".into(), epoch(issued_at));
        claims.insert(
            "jti".into(),
            Value::String(uuid::Uuid::new_v4().to_string()),
        );
        if !context.authorized_scopes.is_empty() {
            claims.insert(
                "scope".into(),
                Value::Array(
                    context
                        .authorized_scopes
                        .iter()
                        .cloned()
                        .map(Value::String)
                        .collect(),
                ),
            );
        }
        self.customize(context, &mut claims, issued_at)?;
        let (token_value, claims) =
            if client.token_settings.access_token_format != ACCESS_TOKEN_FORMAT_SELF_CONTAINED {
                (opaque_token(), Some(claims))
            } else {
                (self.sign(&claims)?, Some(claims))
            };
        Ok(GeneratedToken::Access {
            token_value,
            issued_at: Some(issued_at),
            expires_at: Some(expires_at),
            claims,
        })
    }

    fn refresh_token(
        &self,
        context: &TokenGenerationContext<'_>,
    ) -> Result<GeneratedToken, OidcError> {
        let issued_at = Utc::now();
        let expires_at = issued_at
            + context
                .registered_client
                .token_settings
                .refresh_token_time_to_live;
        Ok(GeneratedToken::Refresh {
            token_value: opaque_token(),
            issued_at: Some(issued_at),
            expires_at: Some(expires_at),
        })
    }

    fn id_token(&self, context: &TokenGenerationContext<'_>) -> Result<GeneratedToken, OidcError> {
        let client = context.registered_client;
        let issued_at = Utc::now();
        let expires_at = issued_at
            + self
                .id_token_time_to_live
                .unwrap_or_else(|| Duration::minutes(ID_TOKEN_TIME_TO_LIVE_MINUTES));
        let subject = subject(context)?;
        let mut claims = BTreeMap::new();
        claims.insert("iss".into(), Value::String(self.issuer.clone()));
        claims.insert("sub".into(), Value::String(subject));
        claims.insert("aud".into(), Value::String(client.client_id.clone()));
        claims.insert("azp".into(), Value::String(client.client_id.clone()));
        claims.insert("iat".into(), epoch(issued_at));
        claims.insert("exp".into(), epoch(expires_at));
        claims.insert(
            "jti".into(),
            Value::String(uuid::Uuid::new_v4().to_string()),
        );
        match context.authorization_grant_type {
            grant_types::AUTHORIZATION_CODE => {
                let authorization = context
                    .authorization
                    .ok_or_else(|| OidcError::internal("authorization cannot be null"))?;
                let request = authorization
                    .authorization_request()
                    .map_err(|error| OidcError::internal(error.to_string()))?
                    .unwrap_or_default();
                if let Some(nonce) = request
                    .additional_parameters
                    .get(parameter_names::NONCE)
                    .and_then(Value::as_str)
                    .filter(|nonce| !nonce.trim().is_empty())
                {
                    claims.insert("nonce".into(), Value::String(nonce.to_string()));
                }
                if let Some(session) = context.session_information {
                    claims.insert("sid".into(), Value::String(session.session_id.clone()));
                    let auth_time = context
                        .principal
                        .and_then(|principal| principal.latest_factor_issued_at())
                        .ok_or_else(|| OidcError::internal("authenticationTime cannot be null"))?;
                    claims.insert("auth_time".into(), epoch(auth_time));
                }
            }
            grant_types::REFRESH_TOKEN => {
                if let Some(authorization) = context.authorization
                    && let Some(id_token) = authorization.id_token()
                {
                    for claim in ["sid", "auth_time"] {
                        if let Some(value) = id_token.token.claim(claim)
                            && !value.is_null()
                        {
                            claims.insert(claim.to_string(), value.clone());
                        }
                    }
                }
            }
            _ => {}
        }
        self.customize(context, &mut claims, issued_at)?;
        let token_value = self.sign(&claims)?;
        Ok(GeneratedToken::IdToken {
            token_value,
            issued_at: Some(issued_at),
            expires_at: Some(expires_at),
            claims,
        })
    }

    fn customize(
        &self,
        context: &TokenGenerationContext<'_>,
        claims: &mut BTreeMap<String, Value>,
        issued_at: chrono::DateTime<Utc>,
    ) -> Result<(), OidcError> {
        let customization = TokenCustomizationContext {
            token_type: context.token_type,
            authorized_scopes: context.authorized_scopes,
            principal: context.principal,
            authorization: context.authorization,
            implicit_request: context.implicit_request,
            session_information: context.session_information,
            issued_at: Some(issued_at),
        };
        self.customizer.customize(&customization, claims)
    }
}

impl TokenGenerator for JwtTokenGenerator {
    fn generate(
        &self,
        context: &TokenGenerationContext<'_>,
    ) -> Result<Option<GeneratedToken>, OidcError> {
        match context.token_type {
            token_types::ACCESS_TOKEN => self.access_token(context).map(Some),
            token_types::REFRESH_TOKEN => self.refresh_token(context).map(Some),
            token_types::ID_TOKEN => self.id_token(context).map(Some),
            _ => Ok(None),
        }
    }
}

fn subject(context: &TokenGenerationContext<'_>) -> Result<String, OidcError> {
    if let Some(principal) = context.principal {
        let id = principal.principal.id.trim();
        if !id.is_empty() {
            return Ok(id.to_string());
        }
    }
    if let Some(authorization) = context.authorization {
        let subject = authorization.subject()?;
        if !subject.is_empty() {
            return Ok(subject);
        }
    }
    Ok(context
        .principal
        .map(|principal| principal.name().to_string())
        .unwrap_or_default())
}

pub fn opaque_token() -> String {
    URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(96))
}

fn epoch(at: chrono::DateTime<Utc>) -> Value {
    Value::Number(Number::from(at.timestamp()))
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_protocol_oidc::authorization::OAuth2Authorization;
    use brainid_protocol_oidc::client::RegisteredClient;
    use brainid_protocol_oidc::constants::{grant_types, scopes, token_types};
    use brainid_protocol_oidc::principal::{PrincipalAuthentication, UserPrincipal};
    use std::collections::BTreeSet;

    fn generator() -> JwtTokenGenerator {
        let (private, public) = brainid_support::crypto::generate_rsa_key_pair(2048).unwrap();
        let jwk = RsaJwk::from_rsa_keys("kid", &private, &public).unwrap();
        JwtTokenGenerator::new(jwk, "https://auth.example.com")
    }

    fn client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("client-id")
            .client_id("client-id")
            .authorization_grant_type(grant_types::AUTHORIZATION_CODE)
            .scope(scopes::OPENID)
            .scope(scopes::PROFILE)
            .build()
    }

    fn claims_subject(
        generator: &JwtTokenGenerator,
        context: &TokenGenerationContext<'_>,
    ) -> String {
        generator
            .generate(context)
            .unwrap()
            .unwrap()
            .claims()
            .unwrap()["sub"]
            .as_str()
            .unwrap()
            .to_string()
    }

    #[test]
    fn tokens_use_the_immutable_user_id_as_subject() {
        let generator = generator();
        let client = client();
        let mut user = UserPrincipal::new("user-1", "alice");
        user.update_time = Some(Utc::now());
        let principal = PrincipalAuthentication::authenticated(user);
        let authorized_scopes =
            BTreeSet::from([scopes::OPENID.to_string(), scopes::PROFILE.to_string()]);
        let authorization = OAuth2Authorization::new(
            client.id.clone(),
            "alice",
            grant_types::AUTHORIZATION_CODE,
            authorized_scopes.clone(),
        );
        for token_type in [token_types::ACCESS_TOKEN, token_types::ID_TOKEN] {
            let context = TokenGenerationContext {
                token_type,
                registered_client: &client,
                authorization: Some(&authorization),
                principal: Some(&principal),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::AUTHORIZATION_CODE,
                session_information: None,
                implicit_request: None,
            };
            assert_eq!(claims_subject(&generator, &context), "user-1");
        }
    }

    #[test]
    fn legacy_authorizations_without_a_stored_principal_keep_the_principal_name() {
        let generator = generator();
        let client = client();
        let authorization = OAuth2Authorization::new(
            client.id.clone(),
            "alice",
            grant_types::AUTHORIZATION_CODE,
            BTreeSet::from([scopes::OPENID.to_string()]),
        );
        let authorized_scopes = BTreeSet::from([scopes::OPENID.to_string()]);
        for token_type in [token_types::ACCESS_TOKEN, token_types::ID_TOKEN] {
            let context = TokenGenerationContext {
                token_type,
                registered_client: &client,
                authorization: Some(&authorization),
                principal: None,
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::AUTHORIZATION_CODE,
                session_information: None,
                implicit_request: None,
            };
            assert_eq!(claims_subject(&generator, &context), "alice");
        }
    }
}
