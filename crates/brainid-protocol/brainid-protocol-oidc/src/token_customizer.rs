use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

use chrono::{DateTime, Duration, Utc};
use serde_json::{Number, Value};

use crate::authorization::OAuth2Authorization;
use crate::constants::{parameter_names, scopes, token_types};
use crate::error::OidcError;
use crate::principal::{PrincipalAuthentication, SessionInformation, UserPrincipal};
use crate::request::ImplicitRequestToken;

pub trait UserPrincipalRepository: Send + Sync {
    fn find_by_id(&self, user_id: &str) -> Result<Option<UserPrincipal>, OidcError>;
}

pub struct TokenCustomizationContext<'a> {
    pub token_type: &'a str,
    pub authorized_scopes: &'a BTreeSet<String>,
    pub principal: Option<&'a PrincipalAuthentication>,
    pub authorization: Option<&'a OAuth2Authorization>,
    pub implicit_request: Option<&'a ImplicitRequestToken>,
    pub session_information: Option<&'a SessionInformation>,
    pub issued_at: Option<DateTime<Utc>>,
}

#[derive(Default)]
pub struct TokenCustomizer {
    id_token_time_to_live: Option<Duration>,
    user_repository: Option<Arc<dyn UserPrincipalRepository>>,
}

impl TokenCustomizer {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn with_id_token_time_to_live(mut self, time_to_live: Option<Duration>) -> Self {
        self.id_token_time_to_live = time_to_live;
        self
    }

    pub fn with_user_repository(mut self, repository: Arc<dyn UserPrincipalRepository>) -> Self {
        self.user_repository = Some(repository);
        self
    }

    pub fn customize(
        &self,
        context: &TokenCustomizationContext<'_>,
        claims: &mut BTreeMap<String, Value>,
    ) -> Result<(), OidcError> {
        let authorization_principal = match context.authorization {
            Some(authorization) => authorization.principal_authentication()?,
            None => None,
        };
        let authentication = authorization_principal
            .as_ref()
            .or(context.principal)
            .cloned();
        if let Some(authentication) = authentication.as_ref().filter(|auth| auth.authenticated) {
            let user_type = authentication.principal.user_type_claim().to_string();
            claims.insert("user_type".to_string(), Value::String(user_type));
        }
        if context.token_type != token_types::ID_TOKEN {
            return Ok(());
        }
        if let Some(time_to_live) = self
            .id_token_time_to_live
            .filter(|ttl| !ttl.is_zero() && *ttl > Duration::zero())
            && let Some(issued_at) = context.issued_at
        {
            let expires_at = issued_at + time_to_live;
            claims.insert(
                "exp".to_string(),
                Value::Number(Number::from(expires_at.timestamp())),
            );
        }
        if let Some(implicit_request) = context.implicit_request {
            self.add_implicit_id_token_claims(
                implicit_request,
                context.session_information,
                authentication.as_ref(),
                claims,
            )?;
        }
        if let Some(authentication) = authentication.as_ref() {
            self.add_user_claims(authentication, context.authorized_scopes, claims)?;
        }
        Ok(())
    }

    fn add_implicit_id_token_claims(
        &self,
        implicit_request: &ImplicitRequestToken,
        session_information: Option<&SessionInformation>,
        authentication: Option<&PrincipalAuthentication>,
        claims: &mut BTreeMap<String, Value>,
    ) -> Result<(), OidcError> {
        if let Some(nonce) = implicit_request
            .additional_parameter_str(parameter_names::NONCE)
            .filter(|nonce| crate::validation::has_text(nonce))
        {
            claims.insert("nonce".to_string(), Value::String(nonce.to_string()));
        }
        if let Some(session_information) = session_information {
            claims.insert(
                "sid".to_string(),
                Value::String(session_information.session_id.clone()),
            );
            let authentication = authentication
                .ok_or_else(|| OidcError::internal("authenticationTime cannot be null"))?;
            let authentication_time = authentication
                .latest_factor_issued_at()
                .ok_or_else(|| OidcError::internal("authenticationTime cannot be null"))?;
            claims.insert(
                "auth_time".to_string(),
                Value::Number(Number::from(authentication_time.timestamp())),
            );
        }
        Ok(())
    }

    fn add_user_claims(
        &self,
        authentication: &PrincipalAuthentication,
        authorized_scopes: &BTreeSet<String>,
        claims: &mut BTreeMap<String, Value>,
    ) -> Result<(), OidcError> {
        let mut user = authentication.principal.clone();
        if let Some(repository) = &self.user_repository
            && let Some(latest) = repository.find_by_id(&user.id)?
        {
            user.merge_from(&latest);
        }
        let mut has_custom_claims = false;
        let mut user_claims = BTreeMap::new();
        if authorized_scopes.contains(scopes::EMAIL) {
            has_custom_claims = true;
            user_claims.insert(
                "email".to_string(),
                Value::String(user.email.clone().unwrap_or_default()),
            );
            user_claims.insert(
                "email_verified".to_string(),
                Value::Bool(user.email_verified.unwrap_or(false)),
            );
        }
        if authorized_scopes.contains(scopes::PHONE) {
            has_custom_claims = true;
            user_claims.insert(
                "phone_number".to_string(),
                Value::String(user.phone.clone().unwrap_or_default()),
            );
            user_claims.insert(
                "phone_number_verified".to_string(),
                Value::Bool(user.phone_verified.unwrap_or(false)),
            );
        }
        if authorized_scopes.contains(scopes::PROFILE) {
            has_custom_claims = true;
            user_claims.insert(
                "preferred_username".to_string(),
                Value::String(user.username.clone()),
            );
            user_claims.insert(
                "nickname".to_string(),
                Value::String(user.nick_name.clone().unwrap_or_default()),
            );
            if let Some(avatar) = &user.avatar {
                user_claims.insert("picture".to_string(), Value::String(avatar.clone()));
            }
            let update_time = user
                .update_time
                .ok_or_else(|| OidcError::internal("updateTime cannot be null"))?;
            user_claims.insert(
                "updated_at".to_string(),
                Value::String(update_time.format("%Y-%m-%d %H:%M:%S").to_string()),
            );
        }
        if has_custom_claims {
            if !user.id.trim().is_empty() {
                claims.insert("sub".to_string(), Value::String(user.id.clone()));
            }
            claims.extend(user_claims);
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::principal::{FactorAuthority, UserPrincipal};

    fn instant(text: &str) -> DateTime<Utc> {
        DateTime::parse_from_rfc3339(text)
            .unwrap()
            .with_timezone(&Utc)
    }

    fn user_principal() -> UserPrincipal {
        UserPrincipal {
            id: "user-1".into(),
            username: "alice".into(),
            email: Some("alice@example.com".into()),
            email_verified: Some(true),
            phone: Some("13800000000".into()),
            phone_verified: Some(true),
            nick_name: Some("Alice".into()),
            avatar: Some("https://example.com/a.png".into()),
            update_time: Some(instant("2026-01-01T12:34:56Z")),
            user_type: Some("admin".into()),
        }
    }

    #[test]
    fn applies_configured_id_token_time_to_live() {
        let issued_at = instant("2026-01-01T00:00:00Z");
        let mut claims = BTreeMap::from([(
            "exp".to_string(),
            Value::Number(Number::from(
                (issued_at + Duration::seconds(1800)).timestamp(),
            )),
        )]);
        let customizer =
            TokenCustomizer::new().with_id_token_time_to_live(Some(Duration::minutes(5)));
        let scopes = BTreeSet::from(["openid".to_string()]);
        let principal = PrincipalAuthentication::authenticated(user_principal());
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: None,
            session_information: None,
            issued_at: Some(issued_at),
        };
        customizer.customize(&context, &mut claims).unwrap();
        assert_eq!(
            claims["exp"],
            Value::Number(Number::from((issued_at + Duration::minutes(5)).timestamp()))
        );
        assert_eq!(claims["user_type"], "admin");
    }

    #[test]
    fn keeps_generator_expiry_when_no_id_token_time_to_live_is_configured() {
        let issued_at = instant("2026-01-01T00:00:00Z");
        let mut claims = BTreeMap::from([(
            "exp".to_string(),
            Value::Number(Number::from(
                (issued_at + Duration::seconds(1800)).timestamp(),
            )),
        )]);
        let customizer = TokenCustomizer::new();
        let scopes = BTreeSet::from(["openid".to_string()]);
        let principal = PrincipalAuthentication::authenticated(user_principal());
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: None,
            session_information: None,
            issued_at: Some(issued_at),
        };
        customizer.customize(&context, &mut claims).unwrap();
        assert_eq!(
            claims["exp"],
            Value::Number(Number::from(
                (issued_at + Duration::seconds(1800)).timestamp()
            ))
        );
    }

    #[test]
    fn adds_implicit_id_token_nonce_sid_and_auth_time() {
        let authenticated_at = instant("2025-12-31T23:59:00Z");
        let principal = PrincipalAuthentication::authenticated(user_principal())
            .with_authorities(vec![FactorAuthority::password(Some(authenticated_at))]);
        let implicit_request = ImplicitRequestToken::new(
            "https://sso.example.com/oauth2/authorize",
            "client-id",
            principal.clone(),
            Some("https://app.example.com/callback".into()),
            Some("state".into()),
            Some(BTreeSet::from(["openid".to_string()])),
            BTreeSet::from(["id_token".to_string()]),
            None,
            Some(BTreeMap::from([(
                "nonce".to_string(),
                Value::String("nonce-value".into()),
            )])),
        );
        let session = SessionInformation::new(
            "alice",
            "hashed-session-id",
            instant("2026-01-01T00:00:00Z"),
        );
        let mut claims = BTreeMap::new();
        let customizer = TokenCustomizer::new();
        let scopes = BTreeSet::from(["openid".to_string()]);
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: Some(&implicit_request),
            session_information: Some(&session),
            issued_at: None,
        };
        customizer.customize(&context, &mut claims).unwrap();
        assert_eq!(claims["nonce"], "nonce-value");
        assert_eq!(claims["sid"], "hashed-session-id");
        assert_eq!(
            claims["auth_time"],
            Value::Number(Number::from(authenticated_at.timestamp()))
        );
    }

    #[test]
    fn adds_scoped_user_claims_and_subject() {
        let principal = PrincipalAuthentication::authenticated(user_principal());
        let scopes = BTreeSet::from([
            "openid".to_string(),
            "email".to_string(),
            "phone".to_string(),
            "profile".to_string(),
        ]);
        let mut claims = BTreeMap::new();
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: None,
            session_information: None,
            issued_at: None,
        };
        TokenCustomizer::new()
            .customize(&context, &mut claims)
            .unwrap();
        assert_eq!(claims["sub"], "user-1");
        assert_eq!(claims["email"], "alice@example.com");
        assert_eq!(claims["email_verified"], true);
        assert_eq!(claims["phone_number"], "13800000000");
        assert_eq!(claims["phone_number_verified"], true);
        assert_eq!(claims["preferred_username"], "alice");
        assert_eq!(claims["nickname"], "Alice");
        assert_eq!(claims["picture"], "https://example.com/a.png");
        assert_eq!(claims["updated_at"], "2026-01-01 12:34:56");
    }

    #[test]
    fn keeps_generator_subject_for_openid_only_id_tokens() {
        let principal = PrincipalAuthentication::authenticated(user_principal());
        let scopes = BTreeSet::from(["openid".to_string()]);
        let mut claims = BTreeMap::from([("sub".to_string(), Value::String("user-1".to_string()))]);
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: None,
            session_information: None,
            issued_at: None,
        };
        TokenCustomizer::new()
            .customize(&context, &mut claims)
            .unwrap();
        assert_eq!(claims["sub"], "user-1");
        assert!(!claims.contains_key("email"));
        assert!(!claims.contains_key("preferred_username"));
    }

    struct Repository(UserPrincipal);

    impl UserPrincipalRepository for Repository {
        fn find_by_id(&self, _user_id: &str) -> Result<Option<UserPrincipal>, OidcError> {
            Ok(Some(self.0.clone()))
        }
    }

    #[test]
    fn merges_latest_user_details_before_building_scope_claims() {
        let principal = PrincipalAuthentication::authenticated(user_principal());
        let mut latest = user_principal();
        latest.nick_name = Some("Updated".into());
        latest.email = Some("new@example.com".into());
        let customizer = TokenCustomizer::new().with_user_repository(Arc::new(Repository(latest)));
        let scopes = BTreeSet::from([
            "openid".to_string(),
            "email".to_string(),
            "profile".to_string(),
        ]);
        let mut claims = BTreeMap::new();
        let context = TokenCustomizationContext {
            token_type: token_types::ID_TOKEN,
            authorized_scopes: &scopes,
            principal: Some(&principal),
            authorization: None,
            implicit_request: None,
            session_information: None,
            issued_at: None,
        };
        customizer.customize(&context, &mut claims).unwrap();
        assert_eq!(claims["email"], "new@example.com");
        assert_eq!(claims["nickname"], "Updated");
    }
}
