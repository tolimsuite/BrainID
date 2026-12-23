use std::collections::{BTreeMap, BTreeSet};

use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::client::RegisteredClient;
use crate::error::OAuth2Error;
use crate::principal::PrincipalAuthentication;
use crate::token::{OAuth2AccessToken, OAuth2RefreshToken};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ClientPrincipal {
    pub registered_client: RegisteredClient,
    pub authentication_method: String,
    pub authenticated: bool,
}

impl ClientPrincipal {
    pub fn authenticated(
        registered_client: RegisteredClient,
        authentication_method: impl Into<String>,
    ) -> Self {
        Self {
            registered_client,
            authentication_method: authentication_method.into(),
            authenticated: true,
        }
    }

    pub fn unauthenticated(
        registered_client: RegisteredClient,
        authentication_method: impl Into<String>,
    ) -> Self {
        Self {
            registered_client,
            authentication_method: authentication_method.into(),
            authenticated: false,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ImplicitRequestToken {
    pub authorization_uri: String,
    pub client_id: String,
    pub principal: PrincipalAuthentication,
    pub redirect_uri: Option<String>,
    pub state: Option<String>,
    pub scopes: BTreeSet<String>,
    pub response_types: BTreeSet<String>,
    pub response_mode: Option<String>,
    pub additional_parameters: BTreeMap<String, Value>,
    pub authenticated: bool,
}

impl ImplicitRequestToken {
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        authorization_uri: impl Into<String>,
        client_id: impl Into<String>,
        principal: PrincipalAuthentication,
        redirect_uri: Option<String>,
        state: Option<String>,
        scopes: Option<BTreeSet<String>>,
        response_types: BTreeSet<String>,
        response_mode: Option<String>,
        additional_parameters: Option<BTreeMap<String, Value>>,
    ) -> Self {
        Self {
            authorization_uri: authorization_uri.into(),
            client_id: client_id.into(),
            principal,
            redirect_uri,
            state,
            scopes: scopes.unwrap_or_default(),
            response_types,
            response_mode,
            additional_parameters: additional_parameters.unwrap_or_default(),
            authenticated: false,
        }
    }

    pub fn with_authenticated(mut self) -> Self {
        self.authenticated = true;
        self
    }

    pub fn with_redirect_uri(mut self, redirect_uri: Option<String>) -> Self {
        self.redirect_uri = redirect_uri;
        self
    }

    pub fn additional_parameter_str(&self, name: &str) -> Option<&str> {
        self.additional_parameters.get(name).and_then(Value::as_str)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PasswordGrantRequest {
    pub username: String,
    pub password: String,
    pub scopes: BTreeSet<String>,
    pub client_principal: Option<ClientPrincipal>,
    pub additional_parameters: BTreeMap<String, Value>,
}

impl PasswordGrantRequest {
    pub fn new(
        username: impl Into<String>,
        password: impl Into<String>,
        scopes: BTreeSet<String>,
        client_principal: Option<ClientPrincipal>,
        additional_parameters: BTreeMap<String, Value>,
    ) -> Self {
        Self {
            username: username.into(),
            password: password.into(),
            scopes,
            client_principal,
            additional_parameters,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AuthorizationCodeGrantRequest {
    pub code: String,
    pub client_principal: Option<ClientPrincipal>,
    pub redirect_uri: Option<String>,
    pub additional_parameters: BTreeMap<String, Value>,
}

impl AuthorizationCodeGrantRequest {
    pub fn new(
        code: impl Into<String>,
        client_principal: Option<ClientPrincipal>,
        redirect_uri: Option<String>,
    ) -> Self {
        Self {
            code: code.into(),
            client_principal,
            redirect_uri,
            additional_parameters: BTreeMap::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RefreshTokenGrantRequest {
    pub refresh_token: String,
    pub client_principal: Option<ClientPrincipal>,
    pub scopes: BTreeSet<String>,
    pub additional_parameters: BTreeMap<String, Value>,
}

impl RefreshTokenGrantRequest {
    pub fn new(
        refresh_token: impl Into<String>,
        client_principal: Option<ClientPrincipal>,
        scopes: BTreeSet<String>,
    ) -> Self {
        Self {
            refresh_token: refresh_token.into(),
            client_principal,
            scopes,
            additional_parameters: BTreeMap::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TokenRevocationRequest {
    pub token: String,
    pub token_type_hint: Option<String>,
    pub client_principal: Option<ClientPrincipal>,
}

impl TokenRevocationRequest {
    pub fn new(
        token: impl Into<String>,
        token_type_hint: Option<String>,
        client_principal: Option<ClientPrincipal>,
    ) -> Self {
        Self {
            token: token.into(),
            token_type_hint,
            client_principal,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AccessTokenAuthentication {
    pub registered_client: RegisteredClient,
    pub client_principal: ClientPrincipal,
    pub access_token: OAuth2AccessToken,
    pub refresh_token: Option<OAuth2RefreshToken>,
    pub additional_parameters: BTreeMap<String, Value>,
}

impl AccessTokenAuthentication {
    pub fn id_token_value(&self) -> Option<&str> {
        self.additional_parameters
            .get(crate::constants::parameter_names::ID_TOKEN)
            .and_then(Value::as_str)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ImplicitAccessTokenAuthentication {
    pub registered_client: RegisteredClient,
    pub client_principal: ClientPrincipal,
    pub access_token: Option<OAuth2AccessToken>,
    pub additional_parameters: BTreeMap<String, Value>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ImplicitAuthenticationResult {
    AuthorizationRequired(Box<ImplicitRequestToken>),
    Authorized(Box<ImplicitAccessTokenAuthentication>),
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct TokenEndpointResponse {
    pub access_token: String,
    pub token_type: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub expires_in: Option<i64>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub refresh_token: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub scope: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id_token: Option<String>,
}

impl TokenEndpointResponse {
    pub fn from_authentication(authentication: &AccessTokenAuthentication) -> Self {
        let scope = if authentication.access_token.scopes.is_empty() {
            None
        } else {
            Some(
                authentication
                    .access_token
                    .scopes
                    .iter()
                    .cloned()
                    .collect::<Vec<_>>()
                    .join(" "),
            )
        };
        Self {
            access_token: authentication.access_token.token_value.clone(),
            token_type: authentication.access_token.token_type.clone(),
            expires_in: authentication.access_token.expires_in_seconds(),
            refresh_token: authentication
                .refresh_token
                .as_ref()
                .map(|token| token.token_value.clone()),
            scope,
            id_token: authentication.id_token_value().map(str::to_string),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct OAuth2ErrorResponse {
    pub error: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error_description: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error_uri: Option<String>,
}

impl OAuth2ErrorResponse {
    pub fn from_error(error: &OAuth2Error) -> Self {
        Self {
            error: error.error_code.clone(),
            error_description: error.description.clone(),
            error_uri: error.uri.clone(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_token_endpoint_response_with_oauth_field_names() {
        let response = TokenEndpointResponse {
            access_token: "access".into(),
            token_type: "Bearer".into(),
            expires_in: Some(300),
            refresh_token: Some("refresh".into()),
            scope: Some("openid profile".into()),
            id_token: Some("id".into()),
        };
        let value = serde_json::to_value(&response).unwrap();
        assert_eq!(value["access_token"], "access");
        assert_eq!(value["token_type"], "Bearer");
        assert_eq!(value["expires_in"], 300);
        assert_eq!(value["refresh_token"], "refresh");
        assert_eq!(value["id_token"], "id");
        let error = OAuth2ErrorResponse::from_error(
            &OAuth2Error::described("invalid_request", "bad").with_uri("https://example.test"),
        );
        let value = serde_json::to_value(&error).unwrap();
        assert_eq!(value["error"], "invalid_request");
        assert_eq!(value["error_description"], "bad");
        assert_eq!(value["error_uri"], "https://example.test");
    }
}
