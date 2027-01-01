use async_trait::async_trait;
use base64::Engine;
use brainid_communal::entity::app::AppEntity;
use brainid_support::i18n::Messages;

use crate::access_token::{ACCESS_TOKEN_EXPIRES_IN, AccessTokenStore};
use crate::api_models::access_token::{AccessToken, GetAccessTokenRequest, GetAccessTokenResponse};
use crate::error::ServiceResult;
use crate::password::Argon2PasswordEncoder;
use crate::status::OpenApiStatus;

#[async_trait]
pub trait AppLookup: Send + Sync {
    async fn find_by_client_id(&self, client_id: &str) -> Result<Option<AppEntity>, sqlx::Error>;
}

pub fn generate_access_token() -> String {
    let bytes = brainid_support::crypto::random_bytes(96);
    base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(bytes)
}

fn is_blank(value: Option<&str>) -> bool {
    value.is_none_or(|text| text.trim().is_empty())
}

fn stored_secret_matches(stored: &str, presented: &str) -> bool {
    let encoder = Argon2PasswordEncoder::new();
    if let Some((hash, _)) = brainid_support::crypto::parse_client_secret_envelope(stored) {
        return encoder.matches(presented, hash);
    }
    let encoded_hash = stored.starts_with("$argon2")
        || stored.starts_with("{argon2}")
        || stored.starts_with("{bcrypt}")
        || stored.starts_with("{pbkdf2}");
    if encoded_hash {
        return encoder.matches(presented, stored);
    }
    let presented_digest = brainid_support::crypto::sha256(presented.as_bytes());
    let stored_digest = brainid_support::crypto::sha256(stored.as_bytes());
    brainid_support::crypto::constant_time_equals(&presented_digest, &stored_digest)
}

fn error_response(status: OpenApiStatus) -> GetAccessTokenResponse {
    GetAccessTokenResponse {
        code: status.code().to_string(),
        msg: status.desc(),
        ..GetAccessTokenResponse::default()
    }
}

pub struct AuthorizationService<'a> {
    pub apps: &'a dyn AppLookup,
    pub tokens: &'a dyn AccessTokenStore,
}

impl AuthorizationService<'_> {
    pub async fn get_access_token(
        &self,
        request: Option<GetAccessTokenRequest>,
    ) -> ServiceResult<GetAccessTokenResponse> {
        let request = request.unwrap_or_default();
        let client_id = request.client_id.clone().unwrap_or_default();
        if is_blank(request.client_id.as_deref()) {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.client_id_blank",
                    std::slice::from_ref(&client_id)
                )
            );
            return Ok(error_response(OpenApiStatus::InvalidClientIdOrSecret));
        }
        if is_blank(request.client_secret.as_deref()) {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.client_secret_blank",
                    std::slice::from_ref(&client_id)
                )
            );
            return Ok(error_response(OpenApiStatus::InvalidClientIdOrSecret));
        }
        let Some(app) = self.apps.find_by_client_id(&client_id).await? else {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.application_not_found",
                    std::slice::from_ref(&client_id)
                )
            );
            return Ok(error_response(OpenApiStatus::InvalidClientIdOrSecret));
        };
        let supplied_secret = request.client_secret.clone().unwrap_or_default();
        let stored_secret = app.client_secret.clone().unwrap_or_default();
        if !stored_secret_matches(&stored_secret, &supplied_secret) {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.invalid_client_secret",
                    std::slice::from_ref(&client_id)
                )
            );
            return Ok(error_response(OpenApiStatus::InvalidClientIdOrSecret));
        }
        if app.enabled != Some(true) {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.open_api.authorization.application_disabled",
                    std::slice::from_ref(&client_id)
                )
            );
            return Ok(error_response(OpenApiStatus::ClientUnauthorized));
        }
        let existing = self.tokens.find_by_client_id(&client_id).await?;
        let mut response = GetAccessTokenResponse {
            code: OpenApiStatus::Success.code().to_string(),
            msg: OpenApiStatus::Success.desc(),
            ..GetAccessTokenResponse::default()
        };
        let remaining = match &existing {
            Some(token) => Some(self.tokens.find_remaining_expires_in(&token.value).await?),
            None => None,
        };
        if let (Some(token), Some(remaining)) = (&existing, remaining)
            && remaining > 0
        {
            response.access_token = Some(token.value.clone());
            response.expires_in = Some(remaining as i32);
        } else {
            let value = generate_access_token();
            self.tokens
                .save(&AccessToken::new(
                    client_id.clone(),
                    value.clone(),
                    ACCESS_TOKEN_EXPIRES_IN,
                ))
                .await?;
            response.access_token = Some(value);
            response.expires_in = Some(ACCESS_TOKEN_EXPIRES_IN);
        }
        tracing::info!(
            "{}",
            Messages::get("log.open_api.authorization.token_issued", &[client_id])
        );
        Ok(response)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use super::*;

    struct FakeApps {
        app: Option<AppEntity>,
    }

    #[async_trait]
    impl AppLookup for FakeApps {
        async fn find_by_client_id(
            &self,
            _client_id: &str,
        ) -> Result<Option<AppEntity>, sqlx::Error> {
            Ok(self.app.clone())
        }
    }

    #[derive(Default)]
    struct FakeTokenState {
        existing: Option<AccessToken>,
        remaining: i64,
        saved: Vec<AccessToken>,
    }

    #[derive(Default)]
    struct FakeTokens {
        state: Mutex<FakeTokenState>,
    }

    #[async_trait]
    impl AccessTokenStore for FakeTokens {
        async fn save(
            &self,
            token: &AccessToken,
        ) -> Result<(), crate::access_token::AccessTokenStoreError> {
            self.state.lock().unwrap().saved.push(token.clone());
            Ok(())
        }

        async fn delete_by_token(
            &self,
            _token: &str,
        ) -> Result<(), crate::access_token::AccessTokenStoreError> {
            Ok(())
        }

        async fn find_by_token(
            &self,
            _token: &str,
        ) -> Result<Option<AccessToken>, crate::access_token::AccessTokenStoreError> {
            Ok(None)
        }

        async fn find_by_client_id(
            &self,
            _client_id: &str,
        ) -> Result<Option<AccessToken>, crate::access_token::AccessTokenStoreError> {
            Ok(self.state.lock().unwrap().existing.clone())
        }

        async fn find_remaining_expires_in(
            &self,
            _token: &str,
        ) -> Result<i64, crate::access_token::AccessTokenStoreError> {
            Ok(self.state.lock().unwrap().remaining)
        }
    }

    fn app() -> AppEntity {
        AppEntity {
            client_id: Some("client-id".to_string()),
            client_secret: Some("client-secret".to_string()),
            enabled: Some(true),
            ..AppEntity::default()
        }
    }

    fn request(client_id: &str, client_secret: &str) -> Option<GetAccessTokenRequest> {
        Some(GetAccessTokenRequest {
            client_id: Some(client_id.to_string()),
            client_secret: Some(client_secret.to_string()),
        })
    }

    #[tokio::test]
    async fn issues_access_token_for_valid_client() {
        let apps = FakeApps { app: Some(app()) };
        let tokens = FakeTokens::default();
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("client-id", "client-secret"))
            .await
            .unwrap();
        assert_eq!(response.code, OpenApiStatus::Success.code());
        assert!(
            response
                .access_token
                .as_deref()
                .is_some_and(|v| !v.is_empty())
        );
        assert_eq!(response.expires_in, Some(7200));
        let saved = &tokens.state.lock().unwrap().saved;
        assert_eq!(saved.len(), 1);
        assert_eq!(saved[0].client_id, "client-id");
        assert_eq!(saved[0].value, response.access_token.clone().unwrap());
    }

    #[tokio::test]
    async fn rejects_invalid_client_secret() {
        let apps = FakeApps { app: Some(app()) };
        let tokens = FakeTokens::default();
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("client-id", "wrong-secret"))
            .await
            .unwrap();
        assert_eq!(response.code, OpenApiStatus::InvalidClientIdOrSecret.code());
        assert!(tokens.state.lock().unwrap().saved.is_empty());
    }

    #[tokio::test]
    async fn verifies_argon2_envelope_client_secrets() {
        use crate::password::PasswordEncoder as _;

        let hash = Argon2PasswordEncoder::new()
            .encode("client-secret")
            .unwrap();
        let envelope =
            brainid_support::crypto::encode_client_secret_envelope(&hash, "v1:encrypted-copy");
        let mut stored = app();
        stored.client_secret = Some(envelope);
        let apps = FakeApps { app: Some(stored) };
        let tokens = FakeTokens::default();
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let accepted = service
            .get_access_token(request("client-id", "client-secret"))
            .await
            .unwrap();
        assert_eq!(accepted.code, OpenApiStatus::Success.code());
        let rejected = service
            .get_access_token(request("client-id", "wrong-secret"))
            .await
            .unwrap();
        assert_eq!(rejected.code, OpenApiStatus::InvalidClientIdOrSecret.code());
    }

    #[tokio::test]
    async fn returns_remaining_lifetime_for_existing_token() {
        let apps = FakeApps { app: Some(app()) };
        let tokens = FakeTokens::default();
        {
            let mut state = tokens.state.lock().unwrap();
            state.existing = Some(AccessToken::new("client-id", "existing-token", 7200));
            state.remaining = 42;
        }
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("client-id", "client-secret"))
            .await
            .unwrap();
        assert_eq!(response.code, "0");
        assert_eq!(response.access_token.as_deref(), Some("existing-token"));
        assert_eq!(response.expires_in, Some(42));
        assert!(tokens.state.lock().unwrap().saved.is_empty());
    }

    #[tokio::test]
    async fn issues_new_token_when_existing_token_has_no_remaining_lifetime() {
        let apps = FakeApps { app: Some(app()) };
        let tokens = FakeTokens::default();
        {
            let mut state = tokens.state.lock().unwrap();
            state.existing = Some(AccessToken::new("client-id", "expired-token", 7200));
            state.remaining = 0;
        }
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("client-id", "client-secret"))
            .await
            .unwrap();
        let issued = response.access_token.unwrap();
        assert!(!issued.is_empty());
        assert_ne!(issued, "expired-token");
        assert!(response.expires_in.is_some_and(|v| v > 0));
        assert_eq!(tokens.state.lock().unwrap().saved.len(), 1);
    }

    #[tokio::test]
    async fn rejects_unknown_client() {
        let apps = FakeApps { app: None };
        let tokens = FakeTokens::default();
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("unknown", "client-secret"))
            .await
            .unwrap();
        assert_eq!(response.code, OpenApiStatus::InvalidClientIdOrSecret.code());
    }

    #[tokio::test]
    async fn rejects_blank_client_credentials_and_disabled_application() {
        let apps = FakeApps { app: Some(app()) };
        let tokens = FakeTokens::default();
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service.get_access_token(None).await.unwrap();
        assert_eq!(response.code, "10003");
        let response = service
            .get_access_token(request("client-id", "   "))
            .await
            .unwrap();
        assert_eq!(response.code, "10003");

        let apps = FakeApps {
            app: Some(AppEntity {
                enabled: Some(false),
                ..app()
            }),
        };
        let service = AuthorizationService {
            apps: &apps,
            tokens: &tokens,
        };
        let response = service
            .get_access_token(request("client-id", "client-secret"))
            .await
            .unwrap();
        assert_eq!(response.code, "10004");
    }

    #[test]
    fn generated_tokens_are_128_url_safe_base64_characters() {
        let token = generate_access_token();
        let other = generate_access_token();
        assert_eq!(token.len(), 128);
        assert_ne!(token, other);
        assert!(
            token
                .chars()
                .all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_')
        );
    }
}
