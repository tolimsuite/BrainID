use std::collections::{BTreeMap, BTreeSet};

use serde::de::DeserializeOwned;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::error::OidcError;
use crate::principal::PrincipalAuthentication;
use crate::token::{
    AuthorizationToken, OAuth2AccessToken, OAuth2AuthorizationCode, OAuth2RefreshToken,
    OidcIdToken, TokenKind, TokenType,
};

pub const AUTHORIZATION_REQUEST_ATTRIBUTE: &str = "authorization_request";
pub const PRINCIPAL_ATTRIBUTE: &str = "principal";
pub const STATE_ATTRIBUTE: &str = "state";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthorizationRequest {
    pub client_id: String,
    pub redirect_uri: Option<String>,
    pub scopes: BTreeSet<String>,
    pub state: Option<String>,
    pub authorization_uri: Option<String>,
    pub additional_parameters: BTreeMap<String, Value>,
}

impl AuthorizationRequest {
    pub fn authorization_code(client_id: impl Into<String>) -> Self {
        Self {
            client_id: client_id.into(),
            ..Default::default()
        }
    }

    pub fn redirect_uri(mut self, redirect_uri: impl Into<String>) -> Self {
        self.redirect_uri = Some(redirect_uri.into());
        self
    }

    pub fn scopes(mut self, scopes: impl IntoIterator<Item = impl Into<String>>) -> Self {
        self.scopes = scopes.into_iter().map(Into::into).collect();
        self
    }

    pub fn state(mut self, state: impl Into<String>) -> Self {
        self.state = Some(state.into());
        self
    }

    pub fn authorization_uri(mut self, authorization_uri: impl Into<String>) -> Self {
        self.authorization_uri = Some(authorization_uri.into());
        self
    }

    pub fn additional_parameter(
        mut self,
        name: impl Into<String>,
        value: impl Into<Value>,
    ) -> Self {
        self.additional_parameters.insert(name.into(), value.into());
        self
    }

    pub fn parameter_str(&self, name: &str) -> Option<&str> {
        self.additional_parameters.get(name).and_then(Value::as_str)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AuthorizationTokens {
    pub authorization_code: Option<AuthorizationToken<OAuth2AuthorizationCode>>,
    pub access_token: Option<AuthorizationToken<OAuth2AccessToken>>,
    pub refresh_token: Option<AuthorizationToken<OAuth2RefreshToken>>,
    pub id_token: Option<AuthorizationToken<OidcIdToken>>,
    pub previous_refresh_tokens: Vec<OAuth2RefreshToken>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct OAuth2Authorization {
    pub id: String,
    pub registered_client_id: String,
    pub principal_name: String,
    pub authorization_grant_type: String,
    pub authorized_scopes: BTreeSet<String>,
    pub attributes: BTreeMap<String, Value>,
    pub tokens: AuthorizationTokens,
}

impl OAuth2Authorization {
    pub fn new(
        registered_client_id: impl Into<String>,
        principal_name: impl Into<String>,
        authorization_grant_type: impl Into<String>,
        authorized_scopes: BTreeSet<String>,
    ) -> Self {
        Self {
            id: uuid::Uuid::new_v4().to_string(),
            registered_client_id: registered_client_id.into(),
            principal_name: principal_name.into(),
            authorization_grant_type: authorization_grant_type.into(),
            authorized_scopes,
            attributes: BTreeMap::new(),
            tokens: AuthorizationTokens::default(),
        }
    }

    pub fn with_id(mut self, id: impl Into<String>) -> Self {
        self.id = id.into();
        self
    }

    pub fn with_attribute(mut self, key: impl Into<String>, value: impl Into<Value>) -> Self {
        self.attributes.insert(key.into(), value.into());
        self
    }

    pub fn set_attribute(&mut self, key: impl Into<String>, value: impl Into<Value>) {
        self.attributes.insert(key.into(), value.into());
    }

    pub fn set_serialized_attribute<T: Serialize>(
        &mut self,
        key: &str,
        value: &T,
    ) -> Result<(), OidcError> {
        let serialized =
            serde_json::to_value(value).map_err(|error| OidcError::internal(error.to_string()))?;
        self.attributes.insert(key.to_string(), serialized);
        Ok(())
    }

    pub fn serialized_attribute<T: DeserializeOwned>(
        &self,
        key: &str,
    ) -> Result<Option<T>, OidcError> {
        match self.attributes.get(key) {
            Some(value) => serde_json::from_value(value.clone())
                .map(Some)
                .map_err(|error| OidcError::internal(error.to_string())),
            None => Ok(None),
        }
    }

    pub fn state(&self) -> Option<&str> {
        self.attributes.get(STATE_ATTRIBUTE).and_then(Value::as_str)
    }

    pub fn with_authorization_request(
        mut self,
        request: &AuthorizationRequest,
    ) -> Result<Self, OidcError> {
        self.set_serialized_attribute(AUTHORIZATION_REQUEST_ATTRIBUTE, request)?;
        Ok(self)
    }

    pub fn authorization_request(&self) -> Result<Option<AuthorizationRequest>, OidcError> {
        self.serialized_attribute(AUTHORIZATION_REQUEST_ATTRIBUTE)
    }

    pub fn with_principal_authentication(
        mut self,
        authentication: &PrincipalAuthentication,
    ) -> Result<Self, OidcError> {
        self.set_serialized_attribute(PRINCIPAL_ATTRIBUTE, authentication)?;
        Ok(self)
    }

    pub fn set_principal_authentication(
        &mut self,
        authentication: &PrincipalAuthentication,
    ) -> Result<(), OidcError> {
        self.set_serialized_attribute(PRINCIPAL_ATTRIBUTE, authentication)
    }

    pub fn principal_authentication(&self) -> Result<Option<PrincipalAuthentication>, OidcError> {
        self.serialized_attribute(PRINCIPAL_ATTRIBUTE)
    }

    pub fn subject(&self) -> Result<String, OidcError> {
        if let Some(authentication) = self.principal_authentication()?
            && authentication.authenticated
        {
            let id = authentication.principal.id.trim();
            if !id.is_empty() {
                return Ok(id.to_string());
            }
        }
        Ok(self.principal_name.clone())
    }

    pub fn with_authorization_code(mut self, token: OAuth2AuthorizationCode) -> Self {
        self.tokens.authorization_code = Some(AuthorizationToken::new(token));
        self
    }

    pub fn with_access_token(mut self, token: OAuth2AccessToken) -> Self {
        self.tokens.access_token = Some(AuthorizationToken::new(token));
        self
    }

    pub fn with_refresh_token(mut self, token: OAuth2RefreshToken) -> Self {
        self.tokens.refresh_token = Some(AuthorizationToken::new(token));
        self
    }

    pub fn with_id_token(mut self, token: OidcIdToken) -> Self {
        let claims = token.claims.clone();
        self.tokens.id_token = Some(AuthorizationToken::with_claims(token, claims));
        self
    }

    pub fn authorization_code(&self) -> Option<&AuthorizationToken<OAuth2AuthorizationCode>> {
        self.tokens.authorization_code.as_ref()
    }

    pub fn access_token(&self) -> Option<&AuthorizationToken<OAuth2AccessToken>> {
        self.tokens.access_token.as_ref()
    }

    pub fn refresh_token(&self) -> Option<&AuthorizationToken<OAuth2RefreshToken>> {
        self.tokens.refresh_token.as_ref()
    }

    pub fn previous_refresh_tokens(&self) -> &[OAuth2RefreshToken] {
        &self.tokens.previous_refresh_tokens
    }

    pub fn matches_retired_refresh_token(&self, token: &str) -> bool {
        self.tokens.previous_refresh_tokens.iter().any(|retired| {
            crate::token_generation::constant_time_token_equals(token, &retired.token_value)
        })
    }

    pub fn id_token(&self) -> Option<&AuthorizationToken<OidcIdToken>> {
        self.tokens.id_token.as_ref()
    }

    pub fn token_kind_by_value(&self, token: &str) -> Option<TokenKind> {
        if self
            .tokens
            .authorization_code
            .as_ref()
            .is_some_and(|stored| stored.token.token_value == token)
        {
            return Some(TokenKind::AuthorizationCode);
        }
        if self
            .tokens
            .access_token
            .as_ref()
            .is_some_and(|stored| stored.token.token_value == token)
        {
            return Some(TokenKind::AccessToken);
        }
        if self
            .tokens
            .refresh_token
            .as_ref()
            .is_some_and(|stored| stored.token.token_value == token)
        {
            return Some(TokenKind::RefreshToken);
        }
        if self
            .tokens
            .id_token
            .as_ref()
            .is_some_and(|stored| stored.token.token_value == token)
        {
            return Some(TokenKind::IdToken);
        }
        if self.matches_retired_refresh_token(token) {
            return Some(TokenKind::RefreshToken);
        }
        None
    }

    pub fn matches_token(&self, token: &str, token_type: Option<TokenType>) -> bool {
        match token_type {
            None => {
                self.state() == Some(token)
                    || self
                        .tokens
                        .authorization_code
                        .as_ref()
                        .is_some_and(|stored| stored.token.token_value == token)
                    || self
                        .tokens
                        .access_token
                        .as_ref()
                        .is_some_and(|stored| stored.token.token_value == token)
                    || self
                        .tokens
                        .refresh_token
                        .as_ref()
                        .is_some_and(|stored| stored.token.token_value == token)
                    || self.matches_retired_refresh_token(token)
            }
            Some(TokenType::State) => self.state() == Some(token),
            Some(TokenType::Code) => self
                .tokens
                .authorization_code
                .as_ref()
                .is_some_and(|stored| stored.token.token_value == token),
            Some(TokenType::AccessToken) => self
                .tokens
                .access_token
                .as_ref()
                .is_some_and(|stored| stored.token.token_value == token),
            Some(TokenType::RefreshToken) => {
                self.tokens
                    .refresh_token
                    .as_ref()
                    .is_some_and(|stored| stored.token.token_value == token)
                    || self.matches_retired_refresh_token(token)
            }
            Some(TokenType::IdToken) => self
                .tokens
                .id_token
                .as_ref()
                .is_some_and(|stored| stored.token.token_value == token),
        }
    }

    pub fn invalidate_token(&mut self, kind: TokenKind) {
        match kind {
            TokenKind::AuthorizationCode => {
                if let Some(token) = self.tokens.authorization_code.as_mut() {
                    token.invalidate();
                }
            }
            TokenKind::AccessToken => {
                if let Some(token) = self.tokens.access_token.as_mut() {
                    token.invalidate();
                }
            }
            TokenKind::RefreshToken => {
                if let Some(token) = self.tokens.refresh_token.as_mut() {
                    token.invalidate();
                }
                if let Some(token) = self.tokens.access_token.as_mut() {
                    token.invalidate();
                }
                if let Some(token) = self.tokens.authorization_code.as_mut()
                    && !token.is_invalidated()
                {
                    token.invalidate();
                }
            }
            TokenKind::IdToken => {
                if let Some(token) = self.tokens.id_token.as_mut() {
                    token.invalidate();
                }
            }
        }
    }

    pub fn with_invalidated_token(mut self, kind: TokenKind) -> Self {
        self.invalidate_token(kind);
        self
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn invalidating_a_refresh_token_also_invalidates_access_and_code() {
        let code = OAuth2AuthorizationCode::new("code", None, None);
        let access = OAuth2AccessToken::bearer("access", None, None, BTreeSet::new());
        let refresh = OAuth2RefreshToken::new("refresh", None, None);
        let authorization =
            OAuth2Authorization::new("client", "alice", "authorization_code", BTreeSet::new())
                .with_authorization_code(code)
                .with_access_token(access)
                .with_refresh_token(refresh);
        let invalidated = authorization
            .clone()
            .with_invalidated_token(TokenKind::RefreshToken);
        assert!(invalidated.authorization_code().unwrap().is_invalidated());
        assert!(invalidated.access_token().unwrap().is_invalidated());
        assert!(invalidated.refresh_token().unwrap().is_invalidated());
        let access_only = authorization.with_invalidated_token(TokenKind::AccessToken);
        assert!(!access_only.authorization_code().unwrap().is_invalidated());
        assert!(access_only.access_token().unwrap().is_invalidated());
        assert!(!access_only.refresh_token().unwrap().is_invalidated());
    }

    #[test]
    fn matches_tokens_by_type_and_untyped_lookup() {
        let authorization =
            OAuth2Authorization::new("client", "alice", "authorization_code", BTreeSet::new())
                .with_attribute(STATE_ATTRIBUTE, "state-value")
                .with_authorization_code(OAuth2AuthorizationCode::new("code", None, None))
                .with_access_token(OAuth2AccessToken::bearer(
                    "access",
                    None,
                    None,
                    BTreeSet::new(),
                ))
                .with_refresh_token(OAuth2RefreshToken::new("refresh", None, None));
        assert!(authorization.matches_token("state-value", Some(TokenType::State)));
        assert!(authorization.matches_token("code", Some(TokenType::Code)));
        assert!(authorization.matches_token("access", Some(TokenType::AccessToken)));
        assert!(authorization.matches_token("refresh", Some(TokenType::RefreshToken)));
        assert!(!authorization.matches_token("code", Some(TokenType::AccessToken)));
        assert!(authorization.matches_token("state-value", None));
        assert!(authorization.matches_token("refresh", None));
        assert!(!authorization.matches_token("missing", None));
        assert_eq!(
            authorization.token_kind_by_value("code"),
            Some(TokenKind::AuthorizationCode)
        );
    }
}
