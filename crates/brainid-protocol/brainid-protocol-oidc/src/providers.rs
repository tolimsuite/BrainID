use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use brainid_support::i18n::Messages;
use chrono::{Duration, Utc};
use serde_json::Value;

use crate::authorization::OAuth2Authorization;
use crate::client::RegisteredClientRepository;
use crate::constants::{
    OIDC_PROTOCOL_CACHE_PREFIX, TOKEN_REQUEST_ERROR_URI, client_authentication_methods,
    grant_types, parameter_names as params, scopes, token_types,
};
use crate::error::error_codes::*;
use crate::error::{ImplicitAuthorizationError, ImplicitProviderError, OAuth2Error, OidcError};
use crate::principal::{
    PrincipalAuthentication, SessionInformation, SessionRegistry, hash_session_id, latest_session,
};
use crate::request::{
    AccessTokenAuthentication, AuthorizationCodeGrantRequest, ClientPrincipal,
    ImplicitAccessTokenAuthentication, ImplicitAuthenticationResult, ImplicitRequestToken,
    PasswordGrantRequest, RefreshTokenGrantRequest, TokenRevocationRequest,
};
use crate::services::AuthorizationService;
use crate::token::{
    AuthorizationToken, OAuth2AccessToken, OAuth2RefreshToken, OidcIdToken, TokenKind, TokenType,
};
use crate::token_generation::{
    ExchangeLock, GeneratedToken, PasswordAuthenticationError, PasswordAuthenticator,
    TokenGenerationContext, TokenGenerator, constant_time_token_equals,
};
use crate::validation::{ImplicitRequestValidator, PasswordGrantValidator, has_text};

fn require_client(
    client_principal: Option<&ClientPrincipal>,
) -> Result<&ClientPrincipal, OAuth2Error> {
    match client_principal {
        Some(client) if client.authenticated => Ok(client),
        _ => Err(OAuth2Error::new(INVALID_CLIENT)),
    }
}

fn token_error(error_code: &str, message_key: &str) -> OidcError {
    OAuth2Error::described(error_code, Messages::get0(message_key))
        .with_uri(TOKEN_REQUEST_ERROR_URI)
        .into()
}

fn authorization_code_invalid_error() -> OidcError {
    OAuth2Error::new(INVALID_GRANT).into()
}

fn refresh_token_invalid_error() -> OidcError {
    OAuth2Error::new(INVALID_GRANT).into()
}

fn access_token_generation_error() -> OidcError {
    token_error(
        SERVER_ERROR,
        "error.protocol.oidc.access_token_generation_failed",
    )
}

fn refresh_token_generation_error() -> OidcError {
    token_error(
        SERVER_ERROR,
        "error.protocol.oidc.refresh_token_generation_failed",
    )
}

fn id_token_generation_error() -> OidcError {
    token_error(
        SERVER_ERROR,
        "error.protocol.oidc.id_token_generation_failed",
    )
}

fn with_exchange_lock<T>(
    exchange_lock: &dyn ExchangeLock,
    key: &str,
    ttl: Duration,
    contended_error: OAuth2Error,
    action: impl FnOnce() -> Result<T, OidcError>,
) -> Result<T, OidcError> {
    let Some(lease_token) = exchange_lock.try_lock(key, ttl)? else {
        return Err(contended_error.into());
    };
    let result = action();
    let unlock_result = exchange_lock.unlock(key, &lease_token);
    match (result, unlock_result) {
        (Err(error), _) => Err(error),
        (Ok(_value), Err(error)) => Err(error),
        (Ok(value), Ok(())) => Ok(value),
    }
}

fn hashed_session_information(
    session_registry: Option<&Arc<dyn SessionRegistry>>,
    principal: Option<&PrincipalAuthentication>,
) -> Result<Option<SessionInformation>, OidcError> {
    let Some(principal) = principal else {
        return Ok(None);
    };
    if let Some(session_id) = principal
        .details
        .as_ref()
        .and_then(|details| details.session_id.as_deref())
        .filter(|session_id| !session_id.trim().is_empty())
    {
        return Ok(Some(SessionInformation::new(
            principal.name(),
            hash_session_id(session_id),
            Utc::now(),
        )));
    }
    let Some(registry) = session_registry else {
        return Ok(None);
    };
    let sessions = registry.get_all_sessions(principal.name(), false)?;
    Ok(latest_session(sessions).map(|mut session| {
        session.session_id = hash_session_id(&session.session_id);
        session
    }))
}

fn store_access_token(
    authorization: &mut OAuth2Authorization,
    token: OAuth2AccessToken,
    claims: Option<BTreeMap<String, Value>>,
) {
    authorization.tokens.access_token = Some(AuthorizationToken {
        token,
        invalidated: false,
        claims,
    });
}

fn access_token_from_generated(
    generated: &GeneratedToken,
    scopes: &BTreeSet<String>,
) -> (OAuth2AccessToken, Option<BTreeMap<String, Value>>) {
    let token = OAuth2AccessToken::bearer(
        generated.token_value(),
        generated.issued_at(),
        generated.expires_at(),
        scopes.clone(),
    );
    (token, generated.claims().cloned())
}

fn id_token_from_generated(generated: GeneratedToken) -> Result<OidcIdToken, OidcError> {
    match generated {
        GeneratedToken::IdToken {
            token_value,
            issued_at,
            expires_at,
            claims,
        } => Ok(OidcIdToken::new(token_value, issued_at, expires_at, claims)),
        _ => Err(id_token_generation_error()),
    }
}

pub struct AuthorizationCodeAuthenticationProvider {
    authorization_service: Arc<dyn AuthorizationService>,
    token_generator: Arc<dyn TokenGenerator>,
    exchange_lock: Arc<dyn ExchangeLock>,
    session_registry: Option<Arc<dyn SessionRegistry>>,
}

impl AuthorizationCodeAuthenticationProvider {
    pub fn new(
        authorization_service: Arc<dyn AuthorizationService>,
        token_generator: Arc<dyn TokenGenerator>,
        exchange_lock: Arc<dyn ExchangeLock>,
    ) -> Self {
        Self {
            authorization_service,
            token_generator,
            exchange_lock,
            session_registry: None,
        }
    }

    pub fn with_session_registry(mut self, session_registry: Arc<dyn SessionRegistry>) -> Self {
        self.session_registry = Some(session_registry);
        self
    }

    pub fn authenticate(
        &self,
        request: &AuthorizationCodeGrantRequest,
    ) -> Result<AccessTokenAuthentication, OidcError> {
        let client_principal = require_client(request.client_principal.as_ref())?.clone();
        let registered_client = client_principal.registered_client.clone();
        let lock_key = format!(
            "{OIDC_PROTOCOL_CACHE_PREFIX}authorization_code_exchange_lock:{}",
            crate::services::generate_key(&request.code)
        );
        with_exchange_lock(
            self.exchange_lock.as_ref(),
            &lock_key,
            Duration::seconds(30),
            authorization_code_invalid_error()
                .oauth_error()
                .cloned()
                .unwrap_or_else(|| OAuth2Error::new(INVALID_GRANT)),
            || self.exchange(request, &client_principal, &registered_client),
        )
    }

    fn exchange(
        &self,
        request: &AuthorizationCodeGrantRequest,
        client_principal: &ClientPrincipal,
        registered_client: &crate::client::RegisteredClient,
    ) -> Result<AccessTokenAuthentication, OidcError> {
        let Some(mut authorization) = self
            .authorization_service
            .find_by_token(&request.code, Some(TokenType::Code))?
        else {
            return Err(OAuth2Error::new(INVALID_GRANT).into());
        };
        let code_token = authorization
            .authorization_code()
            .cloned()
            .ok_or_else(|| OidcError::internal("authorizationCode cannot be null"))?;
        let authorization_request = authorization
            .authorization_request()?
            .ok_or_else(|| OidcError::internal("authorizationRequest cannot be null"))?;
        if registered_client.client_id != authorization_request.client_id {
            if !code_token.is_invalidated() {
                let mut updated = authorization.clone();
                updated.invalidate_token(TokenKind::AuthorizationCode);
                self.authorization_service.save(&updated)?;
            }
            return Err(authorization_code_invalid_error());
        }
        if authorization_request
            .redirect_uri
            .as_deref()
            .is_some_and(has_text)
            && authorization_request.redirect_uri.as_deref() != request.redirect_uri.as_deref()
        {
            return Err(token_error(
                INVALID_GRANT,
                "error.protocol.oidc.redirect_uri_mismatch",
            ));
        }
        let now = Utc::now();
        if !code_token.is_active(now) {
            if code_token.is_invalidated() {
                let token_kind = if authorization.refresh_token().is_some() {
                    Some(TokenKind::RefreshToken)
                } else if authorization.access_token().is_some() {
                    Some(TokenKind::AccessToken)
                } else {
                    None
                };
                if let Some(token_kind) = token_kind {
                    let mut updated = authorization.clone();
                    updated.invalidate_token(token_kind);
                    self.authorization_service.save(&updated)?;
                }
            }
            return Err(authorization_code_invalid_error());
        }
        let principal = authorization.principal_authentication()?;
        let authorized_scopes = authorization.authorized_scopes.clone();
        let context = TokenGenerationContext {
            token_type: token_types::ACCESS_TOKEN,
            registered_client,
            authorization: Some(&authorization),
            principal: principal.as_ref(),
            authorized_scopes: &authorized_scopes,
            authorization_grant_type: grant_types::AUTHORIZATION_CODE,
            session_information: None,
            implicit_request: None,
        };
        let generated_access_token = self
            .token_generator
            .generate(&context)?
            .ok_or_else(access_token_generation_error)?;
        let (access_token, access_claims) =
            access_token_from_generated(&generated_access_token, &authorized_scopes);
        store_access_token(&mut authorization, access_token.clone(), access_claims);
        let mut refresh_for_response = None;
        if registered_client.has_grant_type(grant_types::REFRESH_TOKEN) {
            let context = TokenGenerationContext {
                token_type: token_types::REFRESH_TOKEN,
                registered_client,
                authorization: Some(&authorization),
                principal: principal.as_ref(),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::AUTHORIZATION_CODE,
                session_information: None,
                implicit_request: None,
            };
            if let Some(generated_refresh) = self.token_generator.generate(&context)? {
                match generated_refresh {
                    GeneratedToken::Refresh {
                        token_value,
                        issued_at,
                        expires_at,
                    } => {
                        let refresh_token =
                            OAuth2RefreshToken::new(token_value, issued_at, expires_at);
                        authorization.tokens.refresh_token =
                            Some(AuthorizationToken::new(refresh_token.clone()));
                        refresh_for_response = Some(refresh_token);
                    }
                    _ => return Err(refresh_token_generation_error()),
                }
            }
        }
        let mut additional_parameters = BTreeMap::new();
        if authorization_request.scopes.contains(scopes::OPENID) {
            let session_information =
                hashed_session_information(self.session_registry.as_ref(), principal.as_ref())?;
            let context = TokenGenerationContext {
                token_type: token_types::ID_TOKEN,
                registered_client,
                authorization: Some(&authorization),
                principal: principal.as_ref(),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::AUTHORIZATION_CODE,
                session_information: session_information.as_ref(),
                implicit_request: None,
            };
            let generated_id_token = self
                .token_generator
                .generate(&context)?
                .ok_or_else(id_token_generation_error)?;
            let id_token = id_token_from_generated(generated_id_token)?;
            additional_parameters.insert(
                params::ID_TOKEN.to_string(),
                Value::String(id_token.token_value.clone()),
            );
            authorization.tokens.id_token = Some(AuthorizationToken::with_claims(
                id_token.clone(),
                id_token.claims.clone(),
            ));
        }
        authorization.invalidate_token(TokenKind::AuthorizationCode);
        self.authorization_service.save(&authorization)?;
        Ok(AccessTokenAuthentication {
            registered_client: registered_client.clone(),
            client_principal: client_principal.clone(),
            access_token,
            refresh_token: refresh_for_response,
            additional_parameters,
        })
    }
}

pub struct RefreshTokenAuthenticationProvider {
    authorization_service: Arc<dyn AuthorizationService>,
    token_generator: Arc<dyn TokenGenerator>,
    exchange_lock: Arc<dyn ExchangeLock>,
}

impl RefreshTokenAuthenticationProvider {
    pub fn new(
        authorization_service: Arc<dyn AuthorizationService>,
        token_generator: Arc<dyn TokenGenerator>,
        exchange_lock: Arc<dyn ExchangeLock>,
    ) -> Self {
        Self {
            authorization_service,
            token_generator,
            exchange_lock,
        }
    }

    pub fn authenticate(
        &self,
        request: &RefreshTokenGrantRequest,
    ) -> Result<AccessTokenAuthentication, OidcError> {
        let client_principal = require_client(request.client_principal.as_ref())?.clone();
        let registered_client = client_principal.registered_client.clone();
        let Some(authorization) = self
            .authorization_service
            .find_by_token(&request.refresh_token, Some(TokenType::RefreshToken))?
        else {
            return Err(refresh_token_invalid_error());
        };
        let lock_key = format!(
            "{OIDC_PROTOCOL_CACHE_PREFIX}refresh_token_exchange_lock:{}",
            crate::services::generate_key(&authorization.id)
        );
        with_exchange_lock(
            self.exchange_lock.as_ref(),
            &lock_key,
            Duration::seconds(30),
            OAuth2Error::new(INVALID_GRANT),
            || {
                self.exchange(
                    request,
                    &client_principal,
                    &registered_client,
                    &authorization.id,
                )
            },
        )
    }

    fn exchange(
        &self,
        request: &RefreshTokenGrantRequest,
        client_principal: &ClientPrincipal,
        registered_client: &crate::client::RegisteredClient,
        authorization_id: &str,
    ) -> Result<AccessTokenAuthentication, OidcError> {
        let Some(mut authorization) = self.authorization_service.find_by_id(authorization_id)?
        else {
            return Err(refresh_token_invalid_error());
        };
        if registered_client.id != authorization.registered_client_id {
            return Err(OAuth2Error::new(INVALID_GRANT).into());
        }
        if !registered_client.has_grant_type(grant_types::REFRESH_TOKEN) {
            return Err(OAuth2Error::new(UNAUTHORIZED_CLIENT).into());
        }
        if authorization.matches_retired_refresh_token(&request.refresh_token) {
            let mut revoked = authorization.clone();
            revoked.invalidate_token(TokenKind::RefreshToken);
            revoked.invalidate_token(TokenKind::IdToken);
            self.authorization_service.save(&revoked)?;
            return Err(refresh_token_invalid_error());
        }
        let stored_refresh = match authorization.refresh_token() {
            Some(stored)
                if constant_time_token_equals(
                    &request.refresh_token,
                    &stored.token.token_value,
                ) =>
            {
                stored.clone()
            }
            _ => {
                return Err(refresh_token_invalid_error());
            }
        };
        let now = Utc::now();
        if !stored_refresh.is_active(now) {
            return Err(refresh_token_invalid_error());
        }
        let authorized_scopes = authorization.authorized_scopes.clone();
        if !request.scopes.is_subset(&authorized_scopes) {
            return Err(OAuth2Error::new(INVALID_SCOPE).into());
        }
        let effective_scopes = if request.scopes.is_empty() {
            authorized_scopes.clone()
        } else {
            request.scopes.clone()
        };
        let principal = authorization.principal_authentication()?;
        let context = TokenGenerationContext {
            token_type: token_types::ACCESS_TOKEN,
            registered_client,
            authorization: Some(&authorization),
            principal: principal.as_ref(),
            authorized_scopes: &effective_scopes,
            authorization_grant_type: grant_types::REFRESH_TOKEN,
            session_information: None,
            implicit_request: None,
        };
        let generated_access_token = self
            .token_generator
            .generate(&context)?
            .ok_or_else(access_token_generation_error)?;
        let (access_token, access_claims) =
            access_token_from_generated(&generated_access_token, &effective_scopes);
        store_access_token(&mut authorization, access_token.clone(), access_claims);
        let mut current_refresh_token = stored_refresh.token.clone();
        if !registered_client.token_settings.reuse_refresh_tokens {
            let context = TokenGenerationContext {
                token_type: token_types::REFRESH_TOKEN,
                registered_client,
                authorization: Some(&authorization),
                principal: principal.as_ref(),
                authorized_scopes: &effective_scopes,
                authorization_grant_type: grant_types::REFRESH_TOKEN,
                session_information: None,
                implicit_request: None,
            };
            let generated_refresh = self
                .token_generator
                .generate(&context)?
                .ok_or_else(refresh_token_generation_error)?;
            match generated_refresh {
                GeneratedToken::Refresh {
                    token_value,
                    issued_at,
                    expires_at,
                } => {
                    let refresh_token = OAuth2RefreshToken::new(token_value, issued_at, expires_at);
                    current_refresh_token = refresh_token.clone();
                    authorization
                        .tokens
                        .previous_refresh_tokens
                        .push(stored_refresh.token.clone());
                    authorization.tokens.refresh_token =
                        Some(AuthorizationToken::new(refresh_token));
                }
                _ => return Err(refresh_token_generation_error()),
            }
        }
        let mut additional_parameters = BTreeMap::new();
        if authorized_scopes.contains(scopes::OPENID) {
            let context = TokenGenerationContext {
                token_type: token_types::ID_TOKEN,
                registered_client,
                authorization: Some(&authorization),
                principal: principal.as_ref(),
                authorized_scopes: &effective_scopes,
                authorization_grant_type: grant_types::REFRESH_TOKEN,
                session_information: None,
                implicit_request: None,
            };
            let generated_id_token = self
                .token_generator
                .generate(&context)?
                .ok_or_else(id_token_generation_error)?;
            let id_token = id_token_from_generated(generated_id_token)?;
            additional_parameters.insert(
                params::ID_TOKEN.to_string(),
                Value::String(id_token.token_value.clone()),
            );
            authorization.tokens.id_token = Some(AuthorizationToken::with_claims(
                id_token.clone(),
                id_token.claims.clone(),
            ));
        }
        self.authorization_service.save(&authorization)?;
        Ok(AccessTokenAuthentication {
            registered_client: registered_client.clone(),
            client_principal: client_principal.clone(),
            access_token,
            refresh_token: Some(current_refresh_token),
            additional_parameters,
        })
    }
}

pub struct ImplicitRequestAuthenticationProvider {
    registered_client_repository: Arc<dyn RegisteredClientRepository>,
    authorization_service: Arc<dyn AuthorizationService>,
    token_generator: Arc<dyn TokenGenerator>,
    session_registry: Option<Arc<dyn SessionRegistry>>,
}

impl ImplicitRequestAuthenticationProvider {
    pub fn new(
        registered_client_repository: Arc<dyn RegisteredClientRepository>,
        authorization_service: Arc<dyn AuthorizationService>,
        token_generator: Arc<dyn TokenGenerator>,
    ) -> Self {
        Self {
            registered_client_repository,
            authorization_service,
            token_generator,
            session_registry: None,
        }
    }

    pub fn with_session_registry(mut self, session_registry: Arc<dyn SessionRegistry>) -> Self {
        self.session_registry = Some(session_registry);
        self
    }

    pub fn authenticate(
        &self,
        request: &ImplicitRequestToken,
    ) -> Result<ImplicitAuthenticationResult, ImplicitProviderError> {
        let registered_client = self
            .registered_client_repository
            .find_by_client_id(&request.client_id)?
            .ok_or_else(|| {
                let error = OAuth2Error::parameter(
                    INVALID_REQUEST,
                    params::CLIENT_ID,
                    Some(TOKEN_REQUEST_ERROR_URI),
                );
                ImplicitProviderError::Authorization(ImplicitAuthorizationError::with_request(
                    error,
                    request.clone().with_redirect_uri(None),
                ))
            })?;
        ImplicitRequestValidator.validate(&registered_client, request)?;
        if !request.principal.authenticated {
            return Ok(ImplicitAuthenticationResult::AuthorizationRequired(
                Box::new(request.clone()),
            ));
        }
        let principal = request.principal.clone();
        let authorized_scopes = request.scopes.clone();
        let client_principal = ClientPrincipal::authenticated(
            registered_client.clone(),
            client_authentication_methods::NONE,
        );
        let mut authorization = OAuth2Authorization::new(
            &registered_client.id,
            principal.name(),
            grant_types::IMPLICIT,
            authorized_scopes.clone(),
        );
        authorization.set_principal_authentication(&principal)?;
        let mut access_token = None;
        if request
            .response_types
            .contains(crate::constants::response_types::TOKEN)
        {
            let context = TokenGenerationContext {
                token_type: token_types::ACCESS_TOKEN,
                registered_client: &registered_client,
                authorization: None,
                principal: Some(&principal),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::IMPLICIT,
                session_information: None,
                implicit_request: Some(request),
            };
            let generated_access_token = self
                .token_generator
                .generate(&context)?
                .ok_or_else(access_token_generation_error)?;
            let (token, claims) =
                access_token_from_generated(&generated_access_token, &authorized_scopes);
            store_access_token(&mut authorization, token.clone(), claims);
            access_token = Some(token);
        }
        let mut additional_parameters = BTreeMap::new();
        if authorized_scopes.contains(scopes::OPENID)
            && request
                .response_types
                .contains(crate::constants::response_types::ID_TOKEN)
        {
            let session_information =
                hashed_session_information(self.session_registry.as_ref(), Some(&principal))?;
            let context = TokenGenerationContext {
                token_type: token_types::ID_TOKEN,
                registered_client: &registered_client,
                authorization: Some(&authorization),
                principal: Some(&principal),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::IMPLICIT,
                session_information: session_information.as_ref(),
                implicit_request: Some(request),
            };
            let generated_id_token = self
                .token_generator
                .generate(&context)?
                .ok_or_else(id_token_generation_error)?;
            let id_token = id_token_from_generated(generated_id_token)?;
            additional_parameters.insert(
                params::ID_TOKEN.to_string(),
                Value::String(id_token.token_value.clone()),
            );
            authorization.tokens.id_token = Some(AuthorizationToken::with_claims(
                id_token.clone(),
                id_token.claims.clone(),
            ));
        }
        self.authorization_service.save(&authorization)?;
        let value_or_null = |value: &Option<String>| {
            value
                .as_ref()
                .map(|value| Value::String(value.clone()))
                .unwrap_or(Value::Null)
        };
        additional_parameters.insert(
            params::REDIRECT_URI.to_string(),
            value_or_null(&request.redirect_uri),
        );
        additional_parameters.insert(params::STATE.to_string(), value_or_null(&request.state));
        additional_parameters.insert(
            params::RESPONSE_MODE.to_string(),
            value_or_null(&request.response_mode),
        );
        additional_parameters.insert(
            params::RESPONSE_TYPE.to_string(),
            Value::String(
                request
                    .response_types
                    .iter()
                    .cloned()
                    .collect::<Vec<_>>()
                    .join(" "),
            ),
        );
        Ok(ImplicitAuthenticationResult::Authorized(Box::new(
            ImplicitAccessTokenAuthentication {
                registered_client,
                client_principal,
                access_token,
                additional_parameters,
            },
        )))
    }
}

pub struct ResourceOwnerPasswordAuthenticationProvider {
    authorization_service: Arc<dyn AuthorizationService>,
    token_generator: Arc<dyn TokenGenerator>,
    password_authenticator: Arc<dyn PasswordAuthenticator>,
    session_registry: Option<Arc<dyn SessionRegistry>>,
}

impl ResourceOwnerPasswordAuthenticationProvider {
    pub fn new(
        authorization_service: Arc<dyn AuthorizationService>,
        token_generator: Arc<dyn TokenGenerator>,
        password_authenticator: Arc<dyn PasswordAuthenticator>,
    ) -> Self {
        Self {
            authorization_service,
            token_generator,
            password_authenticator,
            session_registry: None,
        }
    }

    pub fn with_session_registry(mut self, session_registry: Arc<dyn SessionRegistry>) -> Self {
        self.session_registry = Some(session_registry);
        self
    }

    pub fn authenticate(
        &self,
        request: &PasswordGrantRequest,
    ) -> Result<AccessTokenAuthentication, OidcError> {
        let client_principal = require_client(request.client_principal.as_ref())?.clone();
        let registered_client = client_principal.registered_client.clone();
        PasswordGrantValidator.validate(&registered_client, request)?;
        let principal = self
            .password_authenticator
            .authenticate(&request.username, &request.password)
            .map_err(password_authentication_error)?;
        if !principal.authenticated {
            return Err(OidcError::internal(
                "password authenticator returned an unauthenticated principal",
            ));
        }
        let authorized_scopes = request.scopes.clone();
        let context = TokenGenerationContext {
            token_type: token_types::ACCESS_TOKEN,
            registered_client: &registered_client,
            authorization: None,
            principal: Some(&principal),
            authorized_scopes: &authorized_scopes,
            authorization_grant_type: grant_types::PASSWORD,
            session_information: None,
            implicit_request: None,
        };
        let generated_access_token = self
            .token_generator
            .generate(&context)?
            .ok_or_else(access_token_generation_error)?;
        let (access_token, access_claims) =
            access_token_from_generated(&generated_access_token, &authorized_scopes);
        let mut authorization = OAuth2Authorization::new(
            &registered_client.id,
            principal.name(),
            grant_types::PASSWORD,
            authorized_scopes.clone(),
        );
        authorization.set_principal_authentication(&principal)?;
        store_access_token(&mut authorization, access_token.clone(), access_claims);
        let mut refresh_token = None;
        if registered_client.has_grant_type(grant_types::REFRESH_TOKEN)
            && client_principal.authentication_method != client_authentication_methods::NONE
        {
            let context = TokenGenerationContext {
                token_type: token_types::REFRESH_TOKEN,
                registered_client: &registered_client,
                authorization: None,
                principal: Some(&principal),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::PASSWORD,
                session_information: None,
                implicit_request: None,
            };
            let generated_refresh = self
                .token_generator
                .generate(&context)?
                .ok_or_else(refresh_token_generation_error)?;
            match generated_refresh {
                GeneratedToken::Refresh {
                    token_value,
                    issued_at,
                    expires_at,
                } => {
                    let token = OAuth2RefreshToken::new(token_value, issued_at, expires_at);
                    authorization.tokens.refresh_token =
                        Some(AuthorizationToken::new(token.clone()));
                    refresh_token = Some(token);
                }
                _ => return Err(refresh_token_generation_error()),
            }
        }
        let mut additional_parameters = BTreeMap::new();
        if authorized_scopes.contains(scopes::OPENID) {
            let session_information =
                hashed_session_information(self.session_registry.as_ref(), Some(&principal))?;
            let context = TokenGenerationContext {
                token_type: token_types::ID_TOKEN,
                registered_client: &registered_client,
                authorization: Some(&authorization),
                principal: Some(&principal),
                authorized_scopes: &authorized_scopes,
                authorization_grant_type: grant_types::PASSWORD,
                session_information: session_information.as_ref(),
                implicit_request: None,
            };
            let generated_id_token = self
                .token_generator
                .generate(&context)?
                .ok_or_else(id_token_generation_error)?;
            let id_token = id_token_from_generated(generated_id_token)?;
            additional_parameters.insert(
                params::ID_TOKEN.to_string(),
                Value::String(id_token.token_value.clone()),
            );
            authorization.tokens.id_token = Some(AuthorizationToken::with_claims(
                id_token.clone(),
                id_token.claims.clone(),
            ));
        }
        self.authorization_service.save(&authorization)?;
        Ok(AccessTokenAuthentication {
            registered_client,
            client_principal,
            access_token,
            refresh_token,
            additional_parameters,
        })
    }
}

fn password_authentication_error(_error: PasswordAuthenticationError) -> OidcError {
    OAuth2Error::new(INVALID_GRANT)
        .with_uri(TOKEN_REQUEST_ERROR_URI)
        .into()
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TokenRevocationOutcome {
    NotFound,
    Revoked(TokenKind),
}

pub struct TokenRevocationProvider {
    authorization_service: Arc<dyn AuthorizationService>,
}

impl TokenRevocationProvider {
    pub fn new(authorization_service: Arc<dyn AuthorizationService>) -> Self {
        Self {
            authorization_service,
        }
    }

    pub fn authenticate(
        &self,
        request: &TokenRevocationRequest,
    ) -> Result<TokenRevocationOutcome, OidcError> {
        let client_principal = require_client(request.client_principal.as_ref())?;
        let registered_client = &client_principal.registered_client;
        let Some(authorization) = self
            .authorization_service
            .find_by_token(&request.token, None)?
        else {
            return Ok(TokenRevocationOutcome::NotFound);
        };
        if registered_client.id != authorization.registered_client_id {
            return Err(OAuth2Error::new(INVALID_CLIENT).into());
        }
        if authorization.matches_retired_refresh_token(&request.token) {
            return Ok(TokenRevocationOutcome::NotFound);
        }
        let Some(token_kind) = authorization.token_kind_by_value(&request.token) else {
            return Ok(TokenRevocationOutcome::NotFound);
        };
        let mut updated = authorization;
        updated.invalidate_token(token_kind);
        self.authorization_service.save(&updated)?;
        Ok(TokenRevocationOutcome::Revoked(token_kind))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn password_error_mapping_hides_account_existence() {
        for failure in [
            PasswordAuthenticationError::UsernameNotFound,
            PasswordAuthenticationError::BadCredentials {
                description: "bad".into(),
            },
            PasswordAuthenticationError::AccountStatus {
                description: "disabled".into(),
            },
        ] {
            let error = password_authentication_error(failure);
            assert_eq!(error.error_code(), Some(INVALID_GRANT));
            assert_eq!(
                error
                    .oauth_error()
                    .and_then(|error| error.description.as_deref()),
                None
            );
        }
    }
}
