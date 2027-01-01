use brainid_application_jwt::JwtProtocolConfig;
use brainid_communal::constant::protocol_constants::{
    APP_CODE_VARIABLE, jwt_endpoint_constants::JWT_SSO_PATH,
};
use brainid_communal::enums::app::JwtIdTokenSubjectType;
use brainid_support::i18n::Messages;
use chrono::Duration;
use uuid::Uuid;

use crate::authorization::{JwtAuthentication, JwtAuthorizationService, JwtLoginAccount};
use crate::client::JwtRegisteredClient;
use crate::constant::{JWT_ERROR_URI, POST_LOGOUT_REDIRECT_URI};
use crate::error::{JwtAuthenticationException, JwtError, SERVER_ERROR};
use crate::principal::JwtPrincipal;
use crate::token::{IdToken, IdTokenContext, IdTokenGenerator, JwtIdTokenGenerator};

#[derive(Debug, Clone)]
pub struct JwtLoginAuthenticationToken {
    pub principal: JwtPrincipal,
    pub target_url: Option<String>,
    pub config: JwtProtocolConfig,
    pub nonce: Option<String>,
}

impl JwtLoginAuthenticationToken {
    pub fn new(
        principal: JwtPrincipal,
        target_url: Option<String>,
        config: JwtProtocolConfig,
    ) -> Self {
        Self {
            principal,
            target_url,
            config,
            nonce: None,
        }
    }

    pub fn with_nonce(mut self, nonce: Option<String>) -> Self {
        self.nonce = nonce;
        self
    }
}

pub fn sanitize_nonce(raw: Option<&str>) -> Result<Option<String>, JwtAuthenticationException> {
    let Some(value) = raw.map(str::trim).filter(|value| !value.is_empty()) else {
        return Ok(None);
    };
    if value.chars().count() > crate::constant::MAX_NONCE_LENGTH
        || value.chars().any(char::is_control)
    {
        return Err(JwtAuthenticationException::invalid_request(Messages::get0(
            "error.protocol.jwt.nonce_invalid",
        )));
    }
    Ok(Some(value.to_string()))
}

#[derive(Debug, Clone)]
pub struct JwtAuthenticationToken {
    pub id: String,
    pub principal: JwtPrincipal,
    pub id_token: IdToken,
    pub config: JwtProtocolConfig,
    pub target_url: Option<String>,
}

impl JwtAuthenticationToken {
    pub fn new(principal: JwtPrincipal, config: JwtProtocolConfig, id_token: IdToken) -> Self {
        Self {
            id: Uuid::new_v4().to_string(),
            principal,
            id_token,
            config,
            target_url: None,
        }
    }
}

#[derive(Debug, Clone)]
pub struct JwtLogoutAuthenticationToken {
    pub principal: JwtPrincipal,
    pub config: JwtProtocolConfig,
    pub post_logout_redirect_uri: Option<String>,
    pub session_id: Option<String>,
}

impl JwtLogoutAuthenticationToken {
    pub fn new(
        principal: JwtPrincipal,
        config: JwtProtocolConfig,
        post_logout_redirect_uri: Option<String>,
        session_id: Option<String>,
    ) -> Self {
        Self {
            principal,
            config,
            post_logout_redirect_uri,
            session_id,
        }
    }

    pub fn is_principal_authenticated(&self) -> bool {
        self.principal.is_authenticated()
    }

    pub fn requires_session_logout(&self) -> bool {
        self.is_principal_authenticated()
            && self
                .session_id
                .as_deref()
                .is_some_and(|session_id| !session_id.trim().is_empty())
    }
}

#[derive(Debug)]
pub enum JwtLoginOutcome {
    NotAuthenticated,
    Authenticated(Box<JwtAuthenticationToken>),
}

pub struct JwtLoginAuthenticationTokenProvider<'a> {
    authorization_service: &'a dyn JwtAuthorizationService,
}

impl<'a> JwtLoginAuthenticationTokenProvider<'a> {
    pub fn new(authorization_service: &'a dyn JwtAuthorizationService) -> Self {
        Self {
            authorization_service,
        }
    }

    pub fn authenticate(
        &self,
        token: JwtLoginAuthenticationToken,
        uc_public_base_url: &str,
        session_id: &str,
    ) -> Result<JwtLoginOutcome, JwtAuthenticationException> {
        if !token.principal.is_authenticated() {
            tracing::info!(
                "{}",
                Messages::get0("log.protocol.jwt.principal_not_authenticated")
            );
            return Ok(JwtLoginOutcome::NotAuthenticated);
        }
        let config = token.config;
        let issuer = format!(
            "{}{}",
            uc_public_base_url,
            JWT_SSO_PATH.replace(APP_CODE_VARIABLE, &config.app_code)
        );
        let subject = self.subject(&config, &token.principal)?;
        let time_to_live = config
            .id_token_time_to_live
            .as_deref()
            .and_then(|value| value.parse::<i64>().ok())
            .and_then(Duration::try_seconds)
            .ok_or_else(JwtAuthenticationException::server_error)?;
        let private_key = config
            .jwt_private_key
            .clone()
            .ok_or_else(JwtAuthenticationException::server_error)?;
        let context = IdTokenContext {
            issuer: issuer.clone(),
            subject: subject.clone(),
            audience: config.app_code.clone(),
            session_id: session_id.to_string(),
            id_token_time_to_live: time_to_live,
            private_key,
            nonce: token.nonce.clone(),
        };
        let id_token = JwtIdTokenGenerator.generate(&context)?;
        let authentication = JwtAuthentication::new(
            &id_token.token_value,
            issuer,
            subject,
            &config.app_code,
            &config.client_id,
            token.principal.clone(),
            id_token.issued_at,
            id_token.expires_at,
        );
        self.authorization_service
            .save(&authentication)
            .map_err(|_| JwtAuthenticationException::server_error())?;
        tracing::info!("{}", Messages::get0("log.protocol.jwt.authorization_saved"));
        let mut authentication_token =
            JwtAuthenticationToken::new(token.principal, config, id_token);
        authentication_token.target_url = token.target_url;
        Ok(JwtLoginOutcome::Authenticated(Box::new(
            authentication_token,
        )))
    }

    fn subject(
        &self,
        config: &JwtProtocolConfig,
        principal: &JwtPrincipal,
    ) -> Result<String, JwtAuthenticationException> {
        match config.id_token_subject_type {
            Some(JwtIdTokenSubjectType::UserId) => Ok(principal.id.clone()),
            Some(JwtIdTokenSubjectType::AppUser) => {
                let client = JwtRegisteredClient {
                    id: config.app_id.clone(),
                    code: config.app_code.clone(),
                    client_id: config.client_id.clone(),
                    client_name: config.app_name.clone(),
                    ..JwtRegisteredClient::default()
                };
                let account: Option<JwtLoginAccount> = self
                    .authorization_service
                    .get_default_login_account(&client, principal);
                account
                    .map(|account| account.username)
                    .ok_or_else(JwtAuthenticationException::app_account_not_exist)
            }
            None => Err(JwtAuthenticationException::config_error()),
        }
    }
}

#[derive(Debug, Default, Clone, Copy)]
pub struct JwtLogoutAuthenticationProvider;

impl JwtLogoutAuthenticationProvider {
    pub fn authenticate(
        &self,
        token: JwtLogoutAuthenticationToken,
    ) -> Result<JwtLogoutAuthenticationToken, JwtAuthenticationException> {
        if token.post_logout_redirect_uri != token.config.post_logout_redirect_uri {
            let supplied = token
                .post_logout_redirect_uri
                .clone()
                .unwrap_or_else(|| "null".to_string());
            let expected = token
                .config
                .post_logout_redirect_uri
                .clone()
                .unwrap_or_else(|| "null".to_string());
            tracing::info!(
                "{}",
                Messages::get(
                    "log.protocol.jwt.logout_redirect_uri_mismatch",
                    &[supplied, expected]
                )
            );
            return Err(JwtAuthenticationException::new(JwtError::new(
                SERVER_ERROR,
                Some(Messages::get0("error.protocol.jwt.invalid_logout_request")),
                Some(JWT_ERROR_URI.to_string()),
            )));
        }
        Ok(token)
    }
}

pub struct JwtRequestAuthenticationTokenConverter;

impl JwtRequestAuthenticationTokenConverter {
    pub fn convert(
        principal: Option<JwtPrincipal>,
        target_url: Option<String>,
        config: Option<JwtProtocolConfig>,
    ) -> Result<JwtLoginAuthenticationToken, JwtAuthenticationException> {
        let config = config.ok_or_else(|| {
            JwtAuthenticationException::new(JwtError::new(
                SERVER_ERROR,
                None,
                Some(JWT_ERROR_URI.to_string()),
            ))
        })?;
        Ok(JwtLoginAuthenticationToken::new(
            principal.unwrap_or_else(JwtPrincipal::anonymous),
            target_url,
            config,
        ))
    }
}

pub struct JwtLogoutAuthenticationConverter;

impl JwtLogoutAuthenticationConverter {
    pub fn convert(
        post_logout_redirect_values: &[String],
        config: Option<JwtProtocolConfig>,
        principal: Option<JwtPrincipal>,
        session_id: Option<String>,
    ) -> Result<JwtLogoutAuthenticationToken, JwtAuthenticationException> {
        if post_logout_redirect_values.len() != 1 {
            return Err(JwtAuthenticationException::invalid_request(Messages::get(
                "error.protocol.jwt.logout_parameter_invalid",
                &[POST_LOGOUT_REDIRECT_URI.to_string()],
            )));
        }
        let config = config.ok_or_else(|| {
            JwtAuthenticationException::invalid_request(Messages::get0(
                "error.protocol.jwt.config_unavailable",
            ))
        })?;
        Ok(JwtLogoutAuthenticationToken::new(
            principal.unwrap_or_else(JwtPrincipal::anonymous),
            config,
            Some(post_logout_redirect_values[0].clone()),
            session_id,
        ))
    }
}
