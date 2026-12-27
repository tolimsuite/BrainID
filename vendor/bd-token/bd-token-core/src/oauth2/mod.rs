mod password;
mod pkce;
mod secret;

pub use password::PasswordVerifier;
pub use pkce::{CodeChallengeMethod, PkceChallenge};
pub use secret::ClientSecretHasher;

use std::sync::Arc;
use std::time::Duration;

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::config::BdTokenConfig;
use crate::dao::BdTokenDao;
use crate::error::{BdTokenError, BdTokenResult};
use crate::manager::BdTokenManager;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OAuth2Client {
    pub client_id: String,

    #[serde(default, alias = "client_secret")]
    pub client_secret_hash: String,

    #[serde(default, skip_serializing, skip_deserializing)]
    pub client_secret: String,

    pub redirect_uris: Vec<String>,

    pub grant_types: Vec<String>,

    pub scope: Vec<String>,

    #[serde(default)]
    pub public_client: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AuthorizationCode {
    pub code: String,

    pub client_id: String,

    pub user_id: String,

    pub redirect_uri: String,

    pub scope: Vec<String>,

    pub created_at: DateTime<Utc>,

    pub expires_at: DateTime<Utc>,

    pub pkce: Option<PkceChallenge>,

    pub state: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AccessToken {
    pub access_token: String,

    pub token_type: String,

    pub expires_in: i64,

    pub refresh_token: Option<String>,

    pub scope: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OAuth2TokenInfo {
    pub access_token: String,

    pub client_id: String,

    pub user_id: String,

    pub scope: Vec<String>,

    pub created_at: DateTime<Utc>,

    pub expires_at: DateTime<Utc>,

    pub refresh_token: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ClientTokenInfo {
    pub client_token: String,

    pub client_id: String,

    pub scopes: Vec<String>,

    pub created_at: DateTime<Utc>,

    pub expires_at: DateTime<Utc>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct OAuth2RefreshRecord {
    pub user_id: String,

    pub client_id: String,

    pub scope: Vec<String>,

    pub access_token: String,

    pub created_at: DateTime<Utc>,
}

#[derive(Debug, Default)]
pub struct TokenIssueRequest {
    pub grant_type: String,

    pub client_id: String,

    pub client_secret: String,

    pub code: Option<String>,

    pub redirect_uri: Option<String>,

    pub refresh_token: Option<String>,

    pub username: Option<String>,

    pub password: Option<String>,

    pub scope: Vec<String>,

    pub code_verifier: Option<String>,
}

pub struct OAuth2Manager {
    dao: Arc<BdTokenDao>,
    code_ttl: i64,
    token_ttl: i64,
    refresh_token_ttl: i64,
    require_pkce: bool,
    allow_legacy_plain_secret: bool,
    password_verifier: Option<Arc<dyn PasswordVerifier>>,
}

impl std::fmt::Debug for OAuth2Manager {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("OAuth2Manager { .. }")
    }
}

impl OAuth2Manager {
    pub fn new(storage: Arc<dyn bd_token_adapter::storage::BdStorage>) -> Self {
        let dao = Arc::new(BdTokenDao::new(storage, Arc::new(BdTokenConfig::default())));
        Self::from_dao(dao)
    }

    pub fn from_dao(dao: Arc<BdTokenDao>) -> Self {
        Self {
            dao,
            code_ttl: 600,
            token_ttl: 3600,
            refresh_token_ttl: 2592000,
            require_pkce: false,
            allow_legacy_plain_secret: false,
            password_verifier: None,
        }
    }

    pub fn dao(&self) -> &Arc<BdTokenDao> {
        &self.dao
    }

    pub fn from_manager(manager: &BdTokenManager) -> Self {
        Self::from_dao(manager.dao().clone())
    }

    pub fn with_ttl(mut self, code_ttl: i64, token_ttl: i64, refresh_token_ttl: i64) -> Self {
        self.code_ttl = code_ttl;
        self.token_ttl = token_ttl;
        self.refresh_token_ttl = refresh_token_ttl;
        self
    }

    pub fn with_require_pkce(mut self, require: bool) -> Self {
        self.require_pkce = require;
        self
    }

    pub fn with_allow_legacy_plain_secret(mut self, allow: bool) -> Self {
        self.allow_legacy_plain_secret = allow;
        self
    }

    pub fn with_password_verifier(mut self, verifier: Arc<dyn PasswordVerifier>) -> Self {
        self.password_verifier = Some(verifier);
        self
    }

    pub async fn register_client_with_secret(
        &self,
        mut client: OAuth2Client,
        plain_secret: &str,
    ) -> BdTokenResult<()> {
        if client.public_client {
            client.client_secret_hash.clear();
        } else {
            client.client_secret_hash = ClientSecretHasher::hash_plain_secret(plain_secret)?;
        }
        client.client_secret.clear();
        let key = self.dao.keys().oauth2_client(&client.client_id);
        self.dao.set_object(&key, &client, None).await
    }

    pub async fn register_client(&self, client: &OAuth2Client) -> BdTokenResult<()> {
        self.register_client_with_secret(client.clone(), &client.client_secret)
            .await
    }

    pub async fn get_client(&self, client_id: &str) -> BdTokenResult<OAuth2Client> {
        let key = self.dao.keys().oauth2_client(client_id);
        self.dao
            .get_object(&key)
            .await?
            .ok_or(BdTokenError::OAuth2ClientNotFound)
    }

    pub async fn verify_client(&self, client_id: &str, client_secret: &str) -> BdTokenResult<bool> {
        let client = self.get_client(client_id).await?;
        if client.public_client {
            return Ok(true);
        }
        if ClientSecretHasher::is_hashed(&client.client_secret_hash) {
            return ClientSecretHasher::verify_plain_secret(
                client_secret,
                &client.client_secret_hash,
            );
        }
        if self.allow_legacy_plain_secret {
            return Ok(crate::http_basic::ct_eq(
                client_secret.as_bytes(),
                client.client_secret_hash.as_bytes(),
            ));
        }
        Ok(false)
    }

    pub fn generate_authorization_code(
        &self,
        client_id: String,
        user_id: String,
        redirect_uri: String,
        scope: Vec<String>,
        pkce: Option<PkceChallenge>,
        state: Option<String>,
    ) -> AuthorizationCode {
        let now = Utc::now();
        AuthorizationCode {
            code: format!("code_{}", Uuid::new_v4().simple()),
            client_id,
            user_id,
            redirect_uri,
            scope,
            created_at: now,
            expires_at: now + chrono::Duration::seconds(self.code_ttl),
            pkce,
            state,
        }
    }

    pub async fn store_authorization_code(
        &self,
        auth_code: &AuthorizationCode,
    ) -> BdTokenResult<()> {
        let key = self.dao.keys().oauth2_code(&auth_code.code);
        let ttl = Some(Duration::from_secs(self.code_ttl as u64));
        self.dao.set_object(&key, auth_code, ttl).await
    }

    pub async fn consume_authorization_code(&self, code: &str) -> BdTokenResult<AuthorizationCode> {
        let key = self.dao.keys().oauth2_code(code);
        let raw = self
            .dao
            .take_string(&key)
            .await?
            .ok_or(BdTokenError::OAuth2CodeNotFound)?;
        let auth_code: AuthorizationCode = self.dao.decode(&raw)?;
        if Utc::now() > auth_code.expires_at {
            return Err(BdTokenError::TokenExpired);
        }
        Ok(auth_code)
    }

    pub async fn exchange_code_for_token(
        &self,
        code: &str,
        client_id: &str,
        client_secret: &str,
        redirect_uri: &str,
        code_verifier: Option<&str>,
    ) -> BdTokenResult<AccessToken> {
        let client = self.get_client(client_id).await?;
        if !client.public_client && !self.verify_client(client_id, client_secret).await? {
            return Err(BdTokenError::OAuth2InvalidCredentials);
        }
        let auth_code = self.consume_authorization_code(code).await?;
        if auth_code.client_id != client_id {
            return Err(BdTokenError::OAuth2ClientIdMismatch);
        }
        if auth_code.redirect_uri != redirect_uri {
            return Err(BdTokenError::OAuth2RedirectUriMismatch);
        }
        let need_pkce = client.public_client || self.require_pkce || auth_code.pkce.is_some();
        if client.public_client {
            let pkce = auth_code
                .pkce
                .as_ref()
                .ok_or(BdTokenError::OAuth2PkceRequiredForPublicClient)?;
            if !matches!(pkce.code_challenge_method, CodeChallengeMethod::S256) {
                return Err(BdTokenError::OAuth2PkceRequiredForPublicClient);
            }
            let verifier = code_verifier.ok_or(BdTokenError::OAuth2PkceRequired)?;
            pkce.verify(verifier)?;
        } else if need_pkce {
            let pkce = auth_code
                .pkce
                .as_ref()
                .ok_or(BdTokenError::OAuth2PkceRequired)?;
            let verifier = code_verifier.ok_or(BdTokenError::OAuth2PkceRequired)?;
            pkce.verify(verifier)?;
        }
        self.generate_access_token(&auth_code.client_id, &auth_code.user_id, auth_code.scope)
            .await
    }

    pub async fn generate_access_token(
        &self,
        client_id: &str,
        user_id: &str,
        scope: Vec<String>,
    ) -> BdTokenResult<AccessToken> {
        let now = Utc::now();
        let access_token = format!("at_{}", Uuid::new_v4().simple());
        let refresh_token = format!("rt_{}", Uuid::new_v4().simple());
        let token_info = OAuth2TokenInfo {
            access_token: access_token.clone(),
            client_id: client_id.to_string(),
            user_id: user_id.to_string(),
            scope: scope.clone(),
            created_at: now,
            expires_at: now + chrono::Duration::seconds(self.token_ttl),
            refresh_token: Some(refresh_token.clone()),
        };
        let at_key = self.dao.keys().oauth2_token(&access_token);
        self.dao
            .set_object(
                &at_key,
                &token_info,
                Some(Duration::from_secs(self.token_ttl as u64)),
            )
            .await?;
        let record = OAuth2RefreshRecord {
            user_id: user_id.to_string(),
            client_id: client_id.to_string(),
            scope: scope.clone(),
            access_token: access_token.clone(),
            created_at: now,
        };
        let rt_key = self.dao.keys().oauth2_refresh(&refresh_token);
        self.dao
            .set_object(
                &rt_key,
                &record,
                Some(Duration::from_secs(self.refresh_token_ttl as u64)),
            )
            .await?;
        Ok(AccessToken {
            access_token,
            token_type: "Bearer".to_string(),
            expires_in: self.token_ttl,
            refresh_token: Some(refresh_token),
            scope,
        })
    }

    pub async fn verify_access_token(&self, access_token: &str) -> BdTokenResult<OAuth2TokenInfo> {
        let key = self.dao.keys().oauth2_token(access_token);
        let info: OAuth2TokenInfo = self
            .dao
            .get_object(&key)
            .await?
            .ok_or(BdTokenError::OAuth2AccessTokenNotFound)?;
        if Utc::now() > info.expires_at {
            let _ = self.dao.delete(&key).await;
            return Err(BdTokenError::TokenExpired);
        }
        Ok(info)
    }

    pub async fn store_client_token(
        &self,
        client_token: &str,
        client_id: &str,
        scopes: Vec<String>,
        ttl_seconds: i64,
    ) -> BdTokenResult<ClientTokenInfo> {
        if client_token.trim().is_empty() || client_id.trim().is_empty() || ttl_seconds <= 0 {
            return Err(BdTokenError::InvalidToken(
                "client token value, client id and lifetime are required".to_string(),
            ));
        }
        let now = Utc::now();
        let info = ClientTokenInfo {
            client_token: client_token.to_string(),
            client_id: client_id.to_string(),
            scopes,
            created_at: now,
            expires_at: now + chrono::Duration::seconds(ttl_seconds),
        };
        let ttl = Some(Duration::from_secs(ttl_seconds as u64));
        self.dao
            .set_object(
                &self.dao.keys().oauth2_client_token(client_token),
                &info,
                ttl,
            )
            .await?;
        self.dao
            .set_string(
                &self.dao.keys().oauth2_client_token_index(client_id),
                client_token,
                ttl,
            )
            .await?;
        Ok(info)
    }

    pub async fn verify_client_token(&self, client_token: &str) -> BdTokenResult<ClientTokenInfo> {
        let key = self.dao.keys().oauth2_client_token(client_token);
        let info: ClientTokenInfo = self
            .dao
            .get_object(&key)
            .await?
            .ok_or(BdTokenError::OAuth2ClientTokenNotFound)?;
        if Utc::now() > info.expires_at {
            let _ = self.dao.delete(&key).await;
            return Err(BdTokenError::TokenExpired);
        }
        Ok(info)
    }

    pub async fn get_client_token_by_client_id(
        &self,
        client_id: &str,
    ) -> BdTokenResult<Option<ClientTokenInfo>> {
        let index_key = self.dao.keys().oauth2_client_token_index(client_id);
        let Some(token) = self.dao.get_string(&index_key).await? else {
            return Ok(None);
        };
        if token.is_empty() {
            return Ok(None);
        }
        match self.verify_client_token(&token).await {
            Ok(info) => Ok(Some(info)),
            Err(BdTokenError::OAuth2ClientTokenNotFound | BdTokenError::TokenExpired) => {
                let _ = self.dao.delete(&index_key).await;
                Ok(None)
            }
            Err(error) => Err(error),
        }
    }

    pub async fn revoke_client_token(&self, client_token: &str) -> BdTokenResult<()> {
        let key = self.dao.keys().oauth2_client_token(client_token);
        if let Some(info) = self.dao.get_object::<ClientTokenInfo>(&key).await? {
            let index_key = self.dao.keys().oauth2_client_token_index(&info.client_id);
            if self.dao.get_string(&index_key).await?.as_deref() == Some(client_token) {
                self.dao.delete(&index_key).await?;
            }
        }
        self.dao.delete(&key).await?;
        Ok(())
    }

    pub async fn refresh_access_token(
        &self,
        refresh_token: &str,
        client_id: &str,
        client_secret: &str,
    ) -> BdTokenResult<AccessToken> {
        if !self.verify_client(client_id, client_secret).await? {
            return Err(BdTokenError::OAuth2InvalidCredentials);
        }
        let rt_key = self.dao.keys().oauth2_refresh(refresh_token);
        let raw = self
            .dao
            .take_string(&rt_key)
            .await?
            .ok_or(BdTokenError::OAuth2RefreshTokenNotFound)?;
        let record: OAuth2RefreshRecord = self.dao.decode(&raw)?;
        if record.client_id != client_id {
            let ttl = Some(Duration::from_secs(self.refresh_token_ttl as u64));
            let _ = self.dao.set_string(&rt_key, &raw, ttl).await;
            return Err(BdTokenError::OAuth2ClientIdMismatch);
        }
        match self
            .generate_access_token(&record.client_id, &record.user_id, record.scope.clone())
            .await
        {
            Ok(new_token) => {
                let old_at = self.dao.keys().oauth2_token(&record.access_token);
                self.dao.delete(&old_at).await?;
                Ok(new_token)
            }
            Err(e) => {
                let ttl = Some(Duration::from_secs(self.refresh_token_ttl as u64));
                self.dao.set_string(&rt_key, &raw, ttl).await?;
                Err(e)
            }
        }
    }

    pub async fn revoke_token(&self, token: &str) -> BdTokenResult<()> {
        let access_key = self.dao.keys().oauth2_token(token);
        let refresh_key = self.dao.keys().oauth2_refresh(token);
        self.dao.delete(&access_key).await?;
        self.dao.delete(&refresh_key).await?;
        Ok(())
    }

    pub async fn store_oauth2_access_token(
        &self,
        info: &OAuth2TokenInfo,
        ttl_seconds: i64,
    ) -> BdTokenResult<()> {
        if info.access_token.trim().is_empty() || ttl_seconds <= 0 {
            return Err(BdTokenError::InvalidToken(
                "access token value and lifetime are required".to_string(),
            ));
        }
        let key = self.dao.keys().oauth2_token(&info.access_token);
        self.dao
            .set_object(&key, info, Some(Duration::from_secs(ttl_seconds as u64)))
            .await
    }

    pub async fn store_oauth2_refresh_record(
        &self,
        refresh_token: &str,
        record: &OAuth2RefreshRecord,
        ttl_seconds: i64,
    ) -> BdTokenResult<()> {
        if refresh_token.trim().is_empty() || ttl_seconds <= 0 {
            return Err(BdTokenError::InvalidToken(
                "refresh token value and lifetime are required".to_string(),
            ));
        }
        let key = self.dao.keys().oauth2_refresh(refresh_token);
        self.dao
            .set_object(&key, record, Some(Duration::from_secs(ttl_seconds as u64)))
            .await
    }

    pub async fn load_oauth2_refresh_record(
        &self,
        refresh_token: &str,
    ) -> BdTokenResult<Option<OAuth2RefreshRecord>> {
        let key = self.dao.keys().oauth2_refresh(refresh_token);
        self.dao.get_object(&key).await
    }

    pub async fn delete_oauth2_access_token(&self, access_token: &str) -> BdTokenResult<()> {
        if access_token.is_empty() {
            return Ok(());
        }
        let key = self.dao.keys().oauth2_token(access_token);
        self.dao.delete(&key).await
    }

    pub async fn delete_oauth2_refresh_token(&self, refresh_token: &str) -> BdTokenResult<()> {
        if refresh_token.is_empty() {
            return Ok(());
        }
        let key = self.dao.keys().oauth2_refresh(refresh_token);
        self.dao.delete(&key).await
    }

    pub fn validate_redirect_uri(&self, client: &OAuth2Client, redirect_uri: &str) -> bool {
        if redirect_uri.is_empty() || redirect_uri.contains('#') {
            return false;
        }
        client.redirect_uris.iter().any(|uri| uri == redirect_uri)
    }

    pub fn validate_scope(&self, client: &OAuth2Client, requested_scope: &[String]) -> bool {
        requested_scope.iter().all(|s| client.scope.contains(s))
    }

    pub fn supports_grant_type(client: &OAuth2Client, grant_type: &str) -> bool {
        client.grant_types.iter().any(|g| g == grant_type)
    }

    pub async fn password_grant(
        &self,
        client_id: &str,
        client_secret: &str,
        username: &str,
        password: &str,
        scope: Vec<String>,
    ) -> BdTokenResult<AccessToken> {
        let verifier = self.password_verifier.as_ref().ok_or_else(|| {
            BdTokenError::ConfigError("password verifier is not configured".into())
        })?;
        let client = self.get_client(client_id).await?;
        if !Self::supports_grant_type(&client, "password") {
            return Err(BdTokenError::OAuth2UnsupportedGrant);
        }
        if !self.verify_client(client_id, client_secret).await? {
            return Err(BdTokenError::OAuth2InvalidCredentials);
        }
        if !self.validate_scope(&client, &scope) {
            return Err(BdTokenError::OAuth2InvalidScope);
        }
        verifier.verify_password(username, password).await?;
        self.generate_access_token(client_id, username, scope).await
    }

    pub async fn client_credentials_grant(
        &self,
        client_id: &str,
        client_secret: &str,
        scope: Vec<String>,
    ) -> BdTokenResult<AccessToken> {
        let client = self.get_client(client_id).await?;
        if !Self::supports_grant_type(&client, "client_credentials") {
            return Err(BdTokenError::OAuth2UnsupportedGrant);
        }
        if client.public_client {
            return Err(BdTokenError::OAuth2InvalidCredentials);
        }
        if !self.verify_client(client_id, client_secret).await? {
            return Err(BdTokenError::OAuth2InvalidCredentials);
        }
        if !self.validate_scope(&client, &scope) {
            return Err(BdTokenError::OAuth2InvalidScope);
        }
        let subject = format!("client:{client_id}");
        self.generate_access_token(client_id, &subject, scope).await
    }

    pub async fn issue_token(&self, req: TokenIssueRequest) -> BdTokenResult<AccessToken> {
        match req.grant_type.as_str() {
            "authorization_code" => {
                let code = req.code.ok_or(BdTokenError::OAuth2CodeNotFound)?;
                let redirect_uri = req
                    .redirect_uri
                    .ok_or(BdTokenError::OAuth2RedirectUriMismatch)?;
                self.exchange_code_for_token(
                    &code,
                    &req.client_id,
                    &req.client_secret,
                    &redirect_uri,
                    req.code_verifier.as_deref(),
                )
                .await
            }
            "refresh_token" => {
                let refresh = req
                    .refresh_token
                    .ok_or(BdTokenError::OAuth2RefreshTokenNotFound)?;
                self.refresh_access_token(&refresh, &req.client_id, &req.client_secret)
                    .await
            }
            "password" => {
                let username = req.username.ok_or(BdTokenError::OAuth2InvalidCredentials)?;
                let password = req.password.ok_or(BdTokenError::OAuth2InvalidCredentials)?;
                self.password_grant(
                    &req.client_id,
                    &req.client_secret,
                    &username,
                    &password,
                    req.scope,
                )
                .await
            }
            "client_credentials" => {
                self.client_credentials_grant(&req.client_id, &req.client_secret, req.scope)
                    .await
            }
            _ => Err(BdTokenError::OAuth2UnsupportedGrant),
        }
    }

    pub async fn issue_authorization_code(
        &self,
        client_id: String,
        user_id: String,
        redirect_uri: String,
        scope: Vec<String>,
        pkce: Option<PkceChallenge>,
        state: Option<String>,
    ) -> BdTokenResult<AuthorizationCode> {
        let client = self.get_client(&client_id).await?;
        if !self.validate_redirect_uri(&client, &redirect_uri) {
            return Err(BdTokenError::OAuth2RedirectUriMismatch);
        }
        if !self.validate_scope(&client, &scope) {
            return Err(BdTokenError::OAuth2InvalidScope);
        }
        if (client.public_client || self.require_pkce) && pkce.is_none() {
            return Err(if client.public_client {
                BdTokenError::OAuth2PkceRequiredForPublicClient
            } else {
                BdTokenError::OAuth2PkceRequired
            });
        }
        let code =
            self.generate_authorization_code(client_id, user_id, redirect_uri, scope, pkce, state);
        self.store_authorization_code(&code).await?;
        Ok(code)
    }
}
