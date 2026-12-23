#![allow(dead_code)]

use std::collections::BTreeSet;
use std::sync::Mutex;

use brainid_protocol_oidc::client::{
    ClientSettings, InMemoryRegisteredClientRepository, RegisteredClient, TokenSettings,
};
use brainid_protocol_oidc::error::{OidcError, error_codes};
use brainid_protocol_oidc::principal::{
    PrincipalAuthentication, SessionInformation, SessionRegistry, UserPrincipal,
};
use brainid_protocol_oidc::token_generation::{
    ExchangeLock, GeneratedToken, PasswordAuthenticationError, PasswordAuthenticator,
    TokenGenerationContext, TokenGenerator,
};
use chrono::{DateTime, Duration, Utc};

pub fn instant(text: &str) -> DateTime<Utc> {
    DateTime::parse_from_rfc3339(text)
        .unwrap()
        .with_timezone(&Utc)
}

pub fn scopes(values: &[&str]) -> BTreeSet<String> {
    values.iter().map(|value| (*value).to_string()).collect()
}

pub fn client(grant_types: &[&str], scopes_list: &[&str], redirect_uri: &str) -> RegisteredClient {
    let mut builder = RegisteredClient::builder()
        .id("registered-client-id")
        .client_id("client-id")
        .client_authentication_method("none")
        .redirect_uri(redirect_uri)
        .client_settings(ClientSettings {
            require_authorization_consent: false,
            require_proof_key: false,
            token_endpoint_authentication_signing_algorithm: None,
            back_channel_logout_uri: None,
        })
        .token_settings(TokenSettings::default());
    for grant_type in grant_types {
        builder = builder.authorization_grant_type(*grant_type);
    }
    for scope in scopes_list {
        builder = builder.scope(*scope);
    }
    builder.build()
}

pub fn clients(client: RegisteredClient) -> std::sync::Arc<InMemoryRegisteredClientRepository> {
    std::sync::Arc::new(InMemoryRegisteredClientRepository::with_clients([client]))
}

pub struct RecordingLock {
    result: Mutex<Option<Option<String>>>,
    pub try_calls: Mutex<Vec<(String, Duration)>>,
    pub unlock_calls: Mutex<Vec<(String, String)>>,
}

impl RecordingLock {
    pub fn granted() -> Self {
        Self {
            result: Mutex::new(Some(Some("lease-token".to_string()))),
            try_calls: Mutex::new(Vec::new()),
            unlock_calls: Mutex::new(Vec::new()),
        }
    }

    pub fn contended() -> Self {
        Self {
            result: Mutex::new(Some(None)),
            try_calls: Mutex::new(Vec::new()),
            unlock_calls: Mutex::new(Vec::new()),
        }
    }

    pub fn unlock_count(&self) -> usize {
        self.unlock_calls.lock().unwrap().len()
    }

    pub fn last_try(&self) -> Option<(String, Duration)> {
        self.try_calls.lock().unwrap().last().cloned()
    }
}

impl ExchangeLock for RecordingLock {
    fn try_lock(&self, key: &str, ttl: Duration) -> Result<Option<String>, OidcError> {
        self.try_calls.lock().unwrap().push((key.to_string(), ttl));
        Ok(self.result.lock().unwrap().clone().unwrap_or(None))
    }

    fn unlock(&self, key: &str, lease_token: &str) -> Result<(), OidcError> {
        self.unlock_calls
            .lock()
            .unwrap()
            .push((key.to_string(), lease_token.to_string()));
        Ok(())
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RecordedContext {
    pub token_type: String,
    pub session_id: Option<String>,
    pub principal: Option<String>,
    pub scopes: BTreeSet<String>,
    pub grant_type: String,
}

pub struct ScriptedGenerator {
    pub calls: Mutex<Vec<RecordedContext>>,
    pub access_token: Option<GeneratedToken>,
    pub refresh_token: Option<GeneratedToken>,
    pub id_token: Option<GeneratedToken>,
}

impl ScriptedGenerator {
    pub fn standard() -> Self {
        let issued_at = instant("2026-01-01T00:00:00Z");
        Self {
            calls: Mutex::new(Vec::new()),
            access_token: Some(GeneratedToken::Access {
                token_value: "access-token".into(),
                issued_at: Some(issued_at),
                expires_at: Some(issued_at + Duration::seconds(300)),
                claims: Some(std::collections::BTreeMap::from([(
                    "scope".to_string(),
                    serde_json::Value::String("openid".into()),
                )])),
            }),
            refresh_token: Some(GeneratedToken::Refresh {
                token_value: "refresh-token".into(),
                issued_at: Some(issued_at),
                expires_at: Some(issued_at + Duration::seconds(3600)),
            }),
            id_token: Some(GeneratedToken::IdToken {
                token_value: "id-token".into(),
                issued_at: Some(issued_at),
                expires_at: Some(issued_at + Duration::seconds(300)),
                claims: std::collections::BTreeMap::from([(
                    "sub".to_string(),
                    serde_json::Value::String("alice".into()),
                )]),
            }),
        }
    }

    pub fn access_only() -> Self {
        Self {
            refresh_token: None,
            id_token: None,
            ..Self::standard()
        }
    }

    pub fn id_only() -> Self {
        Self {
            access_token: None,
            refresh_token: None,
            ..Self::standard()
        }
    }

    pub fn call_count(&self) -> usize {
        self.calls.lock().unwrap().len()
    }
}

impl TokenGenerator for ScriptedGenerator {
    fn generate(
        &self,
        context: &TokenGenerationContext<'_>,
    ) -> Result<Option<GeneratedToken>, OidcError> {
        self.calls.lock().unwrap().push(RecordedContext {
            token_type: context.token_type.to_string(),
            session_id: context
                .session_information
                .map(|session| session.session_id.clone()),
            principal: context
                .principal
                .map(|principal| principal.name().to_string()),
            scopes: context.authorized_scopes.clone(),
            grant_type: context.authorization_grant_type.to_string(),
        });
        Ok(match context.token_type {
            "access_token" => self.access_token.clone(),
            "refresh_token" => self.refresh_token.clone(),
            "id_token" => self.id_token.clone(),
            _ => None,
        })
    }
}

pub struct SessionFixture(pub Vec<SessionInformation>);

impl SessionRegistry for SessionFixture {
    fn get_all_sessions(
        &self,
        principal: &str,
        _include_expired: bool,
    ) -> Result<Vec<SessionInformation>, OidcError> {
        Ok(self
            .0
            .iter()
            .filter(|session| session.principal == principal)
            .cloned()
            .collect())
    }
}

pub struct FixedPasswordAuthenticator;

impl PasswordAuthenticator for FixedPasswordAuthenticator {
    fn authenticate(
        &self,
        username: &str,
        password: &str,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        if password != "secret" {
            return Err(PasswordAuthenticationError::BadCredentials {
                description: "bad credentials".into(),
            });
        }
        Ok(PrincipalAuthentication::authenticated(UserPrincipal::new(
            "user-1", username,
        )))
    }
}

pub fn oauth_error(code: &str) -> brainid_protocol_oidc::error::OAuth2Error {
    brainid_protocol_oidc::error::OAuth2Error::new(code)
}

pub fn is_invalid_grant(error: &OidcError) -> bool {
    error.error_code() == Some(error_codes::INVALID_GRANT)
}
