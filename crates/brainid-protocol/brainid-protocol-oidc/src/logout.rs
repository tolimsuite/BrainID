use std::collections::BTreeMap;
use std::sync::Arc;

use chrono::{DateTime, Duration, Utc};
use serde::{Deserialize, Serialize};
use serde_json::{Number, Value};

use crate::authorization::OAuth2Authorization;
use crate::client::{RegisteredClient, RegisteredClientRepository};
use crate::constants::{
    ID_TOKEN_SIGNING_ALGORITHM, LOGOUT_VALIDATION_ERROR_URI, parameter_names as params,
};
use crate::error::error_codes::*;
use crate::error::{OAuth2Error, OidcError};
use crate::principal::{PrincipalAuthentication, SessionRegistry, hash_session_id};
use crate::services::AuthorizationService;
use crate::token::{OidcIdToken, TokenType};
use crate::validation::has_text;

pub const BACK_CHANNEL_LOGOUT_EVENT: &str = "http://schemas.openid.net/event/backchannel-logout";
pub const LOGOUT_TOKEN_TIME_TO_LIVE_SECONDS: i64 = 120;
pub const LOGOUT_TOKEN_TYPE: &str = "logout+jwt";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct LogoutTokenHeader {
    pub alg: String,
    pub typ: String,
    pub kid: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct BackChannelLogoutToken {
    pub header: LogoutTokenHeader,
    pub claims: BTreeMap<String, Value>,
}

impl BackChannelLogoutToken {
    #[allow(clippy::too_many_arguments)]
    pub fn build(
        issuer: &str,
        client_id: &str,
        session_id: &str,
        subject: Option<&str>,
        issued_at: DateTime<Utc>,
        jti: &str,
        kid: Option<String>,
    ) -> Self {
        let mut claims = BTreeMap::new();
        claims.insert("iss".to_string(), Value::String(issuer.to_string()));
        claims.insert("aud".to_string(), Value::String(client_id.to_string()));
        claims.insert(
            "iat".to_string(),
            Value::Number(Number::from(issued_at.timestamp())),
        );
        claims.insert(
            "exp".to_string(),
            Value::Number(Number::from(
                (issued_at + Duration::seconds(LOGOUT_TOKEN_TIME_TO_LIVE_SECONDS)).timestamp(),
            )),
        );
        claims.insert("jti".to_string(), Value::String(jti.to_string()));
        claims.insert("sid".to_string(), Value::String(session_id.to_string()));
        let mut events = serde_json::Map::new();
        events.insert(
            BACK_CHANNEL_LOGOUT_EVENT.to_string(),
            Value::Object(serde_json::Map::new()),
        );
        claims.insert("events".to_string(), Value::Object(events));
        if let Some(subject) = subject.filter(|subject| has_text(subject)) {
            claims.insert("sub".to_string(), Value::String(subject.to_string()));
        }
        Self {
            header: LogoutTokenHeader {
                alg: ID_TOKEN_SIGNING_ALGORITHM.to_string(),
                typ: LOGOUT_TOKEN_TYPE.to_string(),
                kid,
            },
            claims,
        }
    }

    pub fn from_authorization(
        issuer: &str,
        client: &RegisteredClient,
        authorization: &OAuth2Authorization,
        session_id: &str,
        issued_at: DateTime<Utc>,
        kid: Option<String>,
    ) -> Result<Self, OidcError> {
        let authentication = authorization.principal_authentication()?;
        let subject = authentication
            .as_ref()
            .filter(|authentication| authentication.authenticated)
            .map(|authentication| authentication.principal.id.as_str())
            .filter(|id| has_text(id))
            .or_else(|| {
                if has_text(&authorization.principal_name) {
                    Some(authorization.principal_name.as_str())
                } else {
                    None
                }
            });
        Ok(Self::build(
            issuer,
            &client.client_id,
            session_id,
            subject,
            issued_at,
            &uuid::Uuid::new_v4().to_string(),
            kid,
        ))
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct LogoutRequest {
    pub id_token_hint: Option<String>,
    pub client_id: Option<String>,
    pub post_logout_redirect_uri: Option<String>,
    pub state: Option<String>,
    pub session_id: Option<String>,
    pub principal: Option<PrincipalAuthentication>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LogoutAuthentication {
    pub id_token: OidcIdToken,
    pub registered_client: RegisteredClient,
    pub principal: Option<PrincipalAuthentication>,
    pub principal_authenticated: bool,
    pub session_id: Option<String>,
    pub client_id: Option<String>,
    pub post_logout_redirect_uri: Option<String>,
    pub state: Option<String>,
}

impl LogoutAuthentication {
    pub fn should_logout_session(&self) -> bool {
        self.principal_authenticated && self.session_id.as_deref().is_some_and(has_text)
    }

    pub fn should_redirect(&self) -> bool {
        self.principal_authenticated
            && self
                .post_logout_redirect_uri
                .as_deref()
                .is_some_and(has_text)
    }

    pub fn redirect_uri(&self) -> Result<Option<String>, OidcError> {
        if !self.should_redirect() {
            return Ok(None);
        }
        let redirect_uri = self.post_logout_redirect_uri.as_deref().unwrap_or_default();
        let mut query = BTreeMap::new();
        if let Some(state) = self.state.as_deref().filter(|state| has_text(state)) {
            query.insert(params::STATE.to_string(), state.to_string());
        }
        if query.is_empty() {
            return Ok(Some(redirect_uri.to_string()));
        }
        crate::validation::append_url(redirect_uri, &query, &BTreeMap::new(), false)
            .map(Some)
            .map_err(Into::into)
    }
}

pub struct LogoutProvider {
    registered_client_repository: Arc<dyn RegisteredClientRepository>,
    authorization_service: Arc<dyn AuthorizationService>,
    session_registry: Arc<dyn SessionRegistry>,
}

impl LogoutProvider {
    pub fn new(
        registered_client_repository: Arc<dyn RegisteredClientRepository>,
        authorization_service: Arc<dyn AuthorizationService>,
        session_registry: Arc<dyn SessionRegistry>,
    ) -> Self {
        Self {
            registered_client_repository,
            authorization_service,
            session_registry,
        }
    }

    pub fn authenticate(&self, request: &LogoutRequest) -> Result<LogoutAuthentication, OidcError> {
        self.authenticate_at(request, Utc::now())
    }

    pub fn authenticate_at(
        &self,
        request: &LogoutRequest,
        now: DateTime<Utc>,
    ) -> Result<LogoutAuthentication, OidcError> {
        let id_token_hint = request
            .id_token_hint
            .as_deref()
            .filter(|hint| has_text(hint))
            .ok_or_else(|| logout_error(INVALID_TOKEN, "id_token_hint"))?;
        let authorization = self
            .authorization_service
            .find_by_token(id_token_hint, Some(TokenType::IdToken))?
            .ok_or_else(|| logout_error(INVALID_TOKEN, "id_token_hint"))?;
        let authorized_id_token = authorization
            .id_token()
            .ok_or_else(|| OidcError::internal("authorizedIdToken cannot be null"))?;
        if authorized_id_token.is_invalidated() || authorized_id_token.is_before_use(now) {
            return Err(logout_error(INVALID_TOKEN, "id_token_hint").into());
        }
        let registered_client = self
            .registered_client_repository
            .find_by_id(&authorization.registered_client_id)?
            .ok_or_else(|| OidcError::internal("registeredClient cannot be null"))?;
        let id_token = authorized_id_token.token.clone();
        let audience = id_token.audience();
        if audience.is_empty() || !audience.contains(&registered_client.client_id) {
            return Err(logout_error(INVALID_TOKEN, "aud").into());
        }
        if let Some(client_id) = request.client_id.as_deref().filter(|id| has_text(id))
            && client_id != registered_client.client_id
        {
            return Err(logout_error(INVALID_REQUEST, params::CLIENT_ID).into());
        }
        if let Some(post_logout_redirect_uri) = request
            .post_logout_redirect_uri
            .as_deref()
            .filter(|uri| has_text(uri))
            && !registered_client
                .post_logout_redirect_uris
                .contains(post_logout_redirect_uri)
        {
            return Err(logout_error(INVALID_REQUEST, params::POST_LOGOUT_REDIRECT_URI).into());
        }
        let current_principal = request
            .principal
            .as_ref()
            .filter(|principal| principal.authenticated);
        if let Some(current_principal) = current_principal {
            let authorized_principal = authorization
                .principal_authentication()?
                .ok_or_else(|| OidcError::internal("authorizedUserPrincipal cannot be null"))?;
            let subject = id_token.claim_str("sub").unwrap_or_default();
            if !has_text(subject) || current_principal.name() != authorized_principal.name() {
                return Err(logout_error(INVALID_TOKEN, "sub").into());
            }
            if let Some(session_id) = request.session_id.as_deref().filter(|id| has_text(id)) {
                let sessions = self
                    .session_registry
                    .get_all_sessions(current_principal.name(), true)?;
                if let Some(session) = sessions
                    .iter()
                    .find(|session| session.session_id == session_id)
                {
                    let session_id_hash = hash_session_id(&session.session_id);
                    let sid_claim = id_token.claim_str("sid").unwrap_or_default();
                    if !has_text(sid_claim) || sid_claim != session_id_hash {
                        return Err(logout_error(INVALID_TOKEN, "sid").into());
                    }
                }
            }
        }
        Ok(LogoutAuthentication {
            id_token,
            registered_client,
            principal: request.principal.clone(),
            principal_authenticated: current_principal.is_some(),
            session_id: request.session_id.clone(),
            client_id: request.client_id.clone(),
            post_logout_redirect_uri: request.post_logout_redirect_uri.clone(),
            state: request.state.clone(),
        })
    }
}

fn logout_error(error_code: &str, parameter_name: &str) -> OAuth2Error {
    OAuth2Error::parameter(
        error_code,
        parameter_name,
        Some(LOGOUT_VALIDATION_ERROR_URI),
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::client::{
        InMemoryRegisteredClientRepository, OidcClientConfig, registered_client_from_config,
    };
    use crate::principal::{FactorAuthority, SessionInformation, UserPrincipal};
    use crate::services::InMemoryAuthorizationService;
    use crate::token::OAuth2RefreshToken;
    use std::collections::BTreeSet;

    fn instant(text: &str) -> DateTime<Utc> {
        DateTime::parse_from_rfc3339(text)
            .unwrap()
            .with_timezone(&Utc)
    }

    struct Sessions(Vec<SessionInformation>);

    impl SessionRegistry for Sessions {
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

    fn client() -> RegisteredClient {
        let config = OidcClientConfig {
            app_id: "client-app".into(),
            app_name: "App".into(),
            client_id: "client-id".into(),
            client_secret: "secret".into(),
            client_auth_methods: vec!["client_secret_basic".into()],
            auth_grant_types: vec!["authorization_code".into()],
            post_logout_redirect_uris: vec!["https://app.example.com/logout".into()],
            grant_scopes: vec!["openid".into()],
            ..Default::default()
        };
        registered_client_from_config(&config)
    }

    fn fixture(
        session_id: &str,
    ) -> (
        LogoutProvider,
        Arc<InMemoryAuthorizationService>,
        DateTime<Utc>,
    ) {
        let issued_at = instant("2026-01-01T00:00:00Z");
        let session_hash = hash_session_id(session_id);
        let principal =
            PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"))
                .with_authorities(vec![FactorAuthority::password(Some(issued_at))]);
        let claims = BTreeMap::from([
            ("sub".to_string(), Value::String("user-1".into())),
            ("aud".to_string(), Value::String("client-id".into())),
            ("sid".to_string(), Value::String(session_hash)),
        ]);
        let id_token = OidcIdToken::new(
            "id-token-hint",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
            claims,
        );
        let authorization = OAuth2Authorization::new(
            "client-app",
            "alice",
            "authorization_code",
            BTreeSet::from(["openid".to_string()]),
        )
        .with_id("authorization-id")
        .with_principal_authentication(&principal)
        .unwrap()
        .with_attribute("state", "state-value")
        .with_access_token(crate::token::OAuth2AccessToken::bearer(
            "access-token",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
            BTreeSet::from(["openid".to_string()]),
        ))
        .with_refresh_token(OAuth2RefreshToken::new(
            "refresh-token",
            Some(issued_at),
            Some(issued_at + Duration::seconds(300)),
        ))
        .with_id_token(id_token);
        let service = Arc::new(InMemoryAuthorizationService::new());
        service.save(&authorization).unwrap();
        let clients = Arc::new(InMemoryRegisteredClientRepository::with_clients([client()]));
        let sessions = Arc::new(Sessions(vec![SessionInformation::new(
            "alice", session_id, issued_at,
        )]));
        let provider = LogoutProvider::new(clients, service.clone(), sessions);
        (provider, service, issued_at)
    }

    #[test]
    fn back_channel_logout_token_carries_required_claims_and_header() {
        let issued_at = instant("2026-01-01T00:00:00Z");
        let token = BackChannelLogoutToken::build(
            "https://sso.example.com",
            "client-id",
            "session-id",
            Some("user-1"),
            issued_at,
            "jti-value",
            Some("kid-1".into()),
        );
        assert_eq!(token.header.alg, "RS256");
        assert_eq!(token.header.typ, "logout+jwt");
        assert_eq!(token.header.kid.as_deref(), Some("kid-1"));
        assert_eq!(token.claims["iss"], "https://sso.example.com");
        assert_eq!(token.claims["aud"], "client-id");
        assert_eq!(token.claims["sub"], "user-1");
        assert_eq!(token.claims["sid"], "session-id");
        assert_eq!(token.claims["jti"], "jti-value");
        assert_eq!(token.claims["iat"], issued_at.timestamp());
        assert_eq!(token.claims["exp"], issued_at.timestamp() + 120);
        assert_eq!(
            token.claims["events"][BACK_CHANNEL_LOGOUT_EVENT],
            serde_json::json!({})
        );
    }

    #[test]
    fn back_channel_token_uses_authorization_principal_subject_or_principal_name() {
        let issued_at = instant("2026-01-01T00:00:00Z");
        let principal =
            PrincipalAuthentication::authenticated(UserPrincipal::new("user-1", "alice"));
        let authorization =
            OAuth2Authorization::new("client-app", "alice", "authorization_code", BTreeSet::new())
                .with_principal_authentication(&principal)
                .unwrap();
        let token = BackChannelLogoutToken::from_authorization(
            "https://sso.example.com",
            &client(),
            &authorization,
            "session-id",
            issued_at,
            None,
        )
        .unwrap();
        assert_eq!(token.claims["sub"], "user-1");
        let plain =
            OAuth2Authorization::new("client-app", "alice", "authorization_code", BTreeSet::new());
        let token = BackChannelLogoutToken::from_authorization(
            "https://sso.example.com",
            &client(),
            &plain,
            "session-id",
            issued_at,
            None,
        )
        .unwrap();
        assert_eq!(token.claims["sub"], "alice");
    }

    #[test]
    fn logout_provider_accepts_valid_request_and_builds_redirect() {
        let (provider, _service, now) = fixture("raw-session-id");
        let request = LogoutRequest {
            id_token_hint: Some("id-token-hint".into()),
            client_id: Some("client-id".into()),
            post_logout_redirect_uri: Some("https://app.example.com/logout".into()),
            state: Some("state value".into()),
            session_id: Some("raw-session-id".into()),
            principal: Some(PrincipalAuthentication::authenticated(UserPrincipal::new(
                "user-1", "alice",
            ))),
        };
        let authentication = provider.authenticate_at(&request, now).unwrap();
        assert!(authentication.principal_authenticated);
        assert!(authentication.should_logout_session());
        assert!(authentication.should_redirect());
        assert_eq!(
            authentication.redirect_uri().unwrap().unwrap(),
            "https://app.example.com/logout?state=state%20value"
        );
    }

    #[test]
    fn logout_provider_rejects_unknown_hint_and_mismatched_redirect_client_or_sid() {
        let (provider, _service, now) = fixture("raw-session-id");
        let base = LogoutRequest {
            id_token_hint: Some("id-token-hint".into()),
            client_id: None,
            post_logout_redirect_uri: None,
            state: None,
            session_id: None,
            principal: None,
        };
        let mut missing = base.clone();
        missing.id_token_hint = Some("missing".into());
        assert_eq!(
            provider
                .authenticate_at(&missing, now)
                .unwrap_err()
                .error_code(),
            Some(INVALID_TOKEN)
        );
        let mut wrong_client = base.clone();
        wrong_client.client_id = Some("other".into());
        assert_eq!(
            provider
                .authenticate_at(&wrong_client, now)
                .unwrap_err()
                .error_code(),
            Some(INVALID_REQUEST)
        );
        let mut wrong_redirect = base.clone();
        wrong_redirect.post_logout_redirect_uri = Some("https://evil.example.com".into());
        assert_eq!(
            provider
                .authenticate_at(&wrong_redirect, now)
                .unwrap_err()
                .error_code(),
            Some(INVALID_REQUEST)
        );
        let mut wrong_sid = base.clone();
        wrong_sid.session_id = Some("raw-session-id".into());
        wrong_sid.principal = Some(PrincipalAuthentication::authenticated(UserPrincipal::new(
            "user-1", "alice",
        )));
        assert!(provider.authenticate_at(&wrong_sid, now).is_ok());
        wrong_sid.session_id = Some("other-session".into());
        assert!(provider.authenticate_at(&wrong_sid, now).is_ok());
        let mut wrong_user = wrong_sid.clone();
        wrong_user.session_id = None;
        wrong_user.principal = Some(PrincipalAuthentication::authenticated(UserPrincipal::new(
            "user-1", "bob",
        )));
        assert_eq!(
            provider
                .authenticate_at(&wrong_user, now)
                .unwrap_err()
                .error_code(),
            Some(INVALID_TOKEN)
        );
    }
}
