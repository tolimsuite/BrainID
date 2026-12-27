use crate::error::{BdTokenError, BdTokenResult};
use crate::manager::BdTokenManager;
use crate::session::BdSession;
use crate::token::TokenValue;

impl BdTokenManager {
    fn token_session_id(token: &str) -> String {
        format!("token-session:{token}")
    }

    pub async fn get_token_session(&self, token: &TokenValue) -> BdTokenResult<BdSession> {
        if self.config.token_session_check_login && !self.is_valid(token).await {
            return Err(BdTokenError::NotLogin);
        }

        if let Some(session) = self.session_repo().get_token_session(token).await? {
            return Ok(session);
        }

        let session = BdSession::new(Self::token_session_id(token.as_str()));
        if self.config.right_now_create_token_session {
            self.session_repo()
                .save_token_session(token, &session)
                .await?;
        }
        Ok(session)
    }

    pub async fn get_anon_token_session(&self, token: &TokenValue) -> BdTokenResult<BdSession> {
        if let Some(session) = self.session_repo().get_token_session(token).await? {
            return Ok(session);
        }
        Ok(BdSession::new(Self::token_session_id(token.as_str())))
    }

    pub async fn save_token_session(
        &self,
        token: &TokenValue,
        session: &BdSession,
    ) -> BdTokenResult<()> {
        self.session_repo().save_token_session(token, session).await
    }

    pub async fn delete_token_session(&self, token: &TokenValue) -> BdTokenResult<()> {
        self.session_repo().delete_token_session(token).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::config::BdTokenConfig;
    use bd_token_storage_memory::MemoryStorage;
    use std::sync::Arc;

    #[tokio::test]
    async fn test_token_session_create_and_delete() {
        let config = BdTokenConfig {
            right_now_create_token_session: true,
            ..Default::default()
        };
        let mgr = BdTokenManager::new(Arc::new(MemoryStorage::new()), config);
        let token = mgr.login("u1").await.unwrap();
        let mut session = mgr.get_token_session(&token).await.unwrap();
        assert!(session.id.starts_with("token-session:"));
        session.set("k", "v").unwrap();
        mgr.save_token_session(&token, &session).await.unwrap();
        let loaded = mgr.get_token_session(&token).await.unwrap();
        assert_eq!(loaded.get::<String>("k"), Some("v".to_string()));
        mgr.delete_token_session(&token).await.unwrap();

        let key = mgr.keys().token_session(token.as_str());
        let raw = mgr.storage().get(&key).await.unwrap();
        assert!(raw.is_none(), "token_session key must be deleted");
        let after = mgr.get_token_session(&token).await.unwrap();
        assert!(after.get::<String>("k").is_none());
    }
}
