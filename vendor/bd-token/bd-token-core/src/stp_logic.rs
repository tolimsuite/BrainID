use std::sync::Arc;

use crate::disable;
use crate::error::BdTokenResult;
use crate::keys::BdKeys;
use crate::manager::BdTokenManager;
use crate::session::{BdSession, BdTerminalInfo};
use crate::token::TokenValue;

#[derive(Clone)]
pub struct BdLogic {
    login_type: Arc<str>,
    manager: BdTokenManager,
}

impl std::fmt::Debug for BdLogic {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("BdLogic { .. }")
    }
}

impl BdLogic {
    pub fn new(login_type: impl AsRef<str>, manager: BdTokenManager) -> Self {
        Self {
            login_type: Arc::from(login_type.as_ref()),
            manager,
        }
    }

    pub fn login_type(&self) -> &str {
        &self.login_type
    }

    pub fn manager(&self) -> &BdTokenManager {
        &self.manager
    }

    pub fn keys(&self) -> &BdKeys {
        self.manager.keys()
    }

    pub async fn login(&self, login_id: impl Into<String>) -> BdTokenResult<TokenValue> {
        self.manager
            .login_with_options(
                login_id,
                Some(self.login_type.to_string()),
                None,
                None,
                None,
                None,
            )
            .await
    }

    pub async fn login_with_device(
        &self,
        login_id: impl Into<String>,
        device: Option<String>,
        extra: Option<serde_json::Value>,
    ) -> BdTokenResult<TokenValue> {
        self.manager
            .login_with_options(
                login_id,
                Some(self.login_type.to_string()),
                device,
                extra,
                None,
                None,
            )
            .await
    }

    pub async fn logout(&self, token: &TokenValue) -> BdTokenResult<()> {
        self.manager.logout(token).await
    }

    pub async fn logout_by_login_id(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager
            .logout_by_login_id(&self.login_type, login_id)
            .await
    }

    pub async fn kick_out(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager.kick_out(&self.login_type, login_id).await
    }

    pub async fn get_login_id(&self, token: &TokenValue) -> BdTokenResult<String> {
        Ok(self
            .manager
            .get_token_info(token)
            .await?
            .login_id
            .to_string())
    }

    pub async fn is_valid(&self, token: &TokenValue) -> bool {
        self.manager.is_valid(token).await
    }

    pub async fn get_session(&self, login_id: &str) -> BdTokenResult<BdSession> {
        self.manager
            .get_session_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn save_session(&self, login_id: &str, session: &BdSession) -> BdTokenResult<()> {
        self.manager
            .save_session_with_type(&self.login_type, login_id, session)
            .await
    }

    pub async fn delete_session(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager
            .delete_session_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn get_terminal_list(
        &self,
        login_id: &str,
        device_type: Option<&str>,
    ) -> BdTokenResult<Vec<BdTerminalInfo>> {
        self.manager
            .get_terminal_list(&self.login_type, login_id, device_type)
            .await
    }

    pub async fn get_terminal_info_by_token(
        &self,
        token: &TokenValue,
    ) -> BdTokenResult<Option<BdTerminalInfo>> {
        self.manager.get_terminal_info_by_token(token).await
    }

    pub async fn get_permissions(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        self.manager
            .get_permissions_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn set_permissions(&self, login_id: &str, perms: Vec<String>) -> BdTokenResult<()> {
        self.manager
            .set_permissions_with_type(&self.login_type, login_id, perms)
            .await
    }

    pub async fn add_permission(
        &self,
        login_id: &str,
        permission: impl Into<String>,
    ) -> BdTokenResult<()> {
        self.manager
            .add_permission_with_type(&self.login_type, login_id, permission.into())
            .await
    }

    pub async fn remove_permission(&self, login_id: &str, permission: &str) -> BdTokenResult<()> {
        self.manager
            .remove_permission_with_type(&self.login_type, login_id, permission)
            .await
    }

    pub async fn clear_permissions(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager
            .clear_permissions_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn has_permission(&self, login_id: &str, permission: &str) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_permission(&self.login_type, login_id, permission)
            .await
    }

    pub async fn check_permission(&self, login_id: &str, permission: &str) -> BdTokenResult<()> {
        self.manager
            .authz_service()
            .check_permission(&self.login_type, login_id, permission)
            .await
    }

    pub async fn has_all_permissions(
        &self,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_all_permissions(&self.login_type, login_id, permissions)
            .await
    }

    pub async fn has_any_permission(
        &self,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_any_permission(&self.login_type, login_id, permissions)
            .await
    }

    pub async fn get_roles(&self, login_id: &str) -> BdTokenResult<Vec<String>> {
        self.manager
            .get_roles_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn set_roles(&self, login_id: &str, roles: Vec<String>) -> BdTokenResult<()> {
        self.manager
            .set_roles_with_type(&self.login_type, login_id, roles)
            .await
    }

    pub async fn add_role(&self, login_id: &str, role: impl Into<String>) -> BdTokenResult<()> {
        self.manager
            .add_role_with_type(&self.login_type, login_id, role.into())
            .await
    }

    pub async fn remove_role(&self, login_id: &str, role: &str) -> BdTokenResult<()> {
        self.manager
            .remove_role_with_type(&self.login_type, login_id, role)
            .await
    }

    pub async fn clear_roles(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager
            .clear_roles_with_type(&self.login_type, login_id)
            .await
    }

    pub async fn has_role(&self, login_id: &str, role: &str) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_role(&self.login_type, login_id, role)
            .await
    }

    pub async fn check_role(&self, login_id: &str, role: &str) -> BdTokenResult<()> {
        self.manager
            .authz_service()
            .check_role(&self.login_type, login_id, role)
            .await
    }

    pub async fn has_all_roles(&self, login_id: &str, roles: &[&str]) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_all_roles(&self.login_type, login_id, roles)
            .await
    }

    pub async fn has_any_role(&self, login_id: &str, roles: &[&str]) -> BdTokenResult<bool> {
        self.manager
            .authz_service()
            .has_any_role(&self.login_type, login_id, roles)
            .await
    }

    pub async fn disable(&self, login_id: &str, time: i64) -> BdTokenResult<()> {
        self.manager
            .disable_with_type(&self.login_type, login_id, time)
            .await
    }

    pub async fn disable_level(
        &self,
        login_id: &str,
        service: &str,
        level: i32,
        time: i64,
    ) -> BdTokenResult<()> {
        self.manager
            .disable_level_with_type(&self.login_type, login_id, service, level, time)
            .await
    }

    pub async fn check_disable(&self, login_id: &str) -> BdTokenResult<()> {
        self.manager
            .check_disable_level_with_type(
                &self.login_type,
                login_id,
                disable::DEFAULT_DISABLE_SERVICE,
                disable::MIN_DISABLE_LEVEL,
            )
            .await
    }

    pub async fn get_disable_level(&self, login_id: &str, service: &str) -> BdTokenResult<i32> {
        self.manager
            .get_disable_level_with_type(&self.login_type, login_id, service)
            .await
    }

    pub async fn untie_disable(&self, login_id: &str, service: &str) -> BdTokenResult<()> {
        self.manager
            .untie_disable_with_type(&self.login_type, login_id, service)
            .await
    }

    pub async fn open_safe(
        &self,
        token: &TokenValue,
        service: &str,
        safe_time: i64,
    ) -> BdTokenResult<()> {
        self.manager.open_safe(token, service, safe_time).await
    }

    pub async fn check_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<()> {
        self.manager.check_safe(token, service).await
    }

    pub async fn is_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<bool> {
        self.manager.is_safe(token, service).await
    }

    pub async fn close_safe(&self, token: &TokenValue, service: &str) -> BdTokenResult<()> {
        self.manager.close_safe(token, service).await
    }

    pub async fn get_token_session(&self, token: &TokenValue) -> BdTokenResult<BdSession> {
        self.manager.get_token_session(token).await
    }

    pub async fn get_anon_token_session(&self, token: &TokenValue) -> BdTokenResult<BdSession> {
        self.manager.get_anon_token_session(token).await
    }

    pub async fn save_token_session(
        &self,
        token: &TokenValue,
        session: &BdSession,
    ) -> BdTokenResult<()> {
        self.manager.save_token_session(token, session).await
    }

    pub async fn delete_token_session(&self, token: &TokenValue) -> BdTokenResult<()> {
        self.manager.delete_token_session(token).await
    }

    pub fn switch_to(&self, login_id: impl Into<String>) {
        let target = login_id.into();
        crate::context::BdTokenContext::with_current_mut(|inner| {
            inner.switch_login_id = Some(target);
        });
    }

    pub fn end_switch(&self) {
        crate::context::BdTokenContext::with_current_mut(|inner| {
            inner.switch_login_id = None;
        });
    }

    pub fn is_switch(&self) -> bool {
        crate::context::BdTokenContext::get_current()
            .and_then(|c| c.switch_login_id())
            .is_some()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use bd_token_storage_memory::MemoryStorage;

    fn make_manager() -> BdTokenManager {
        BdTokenManager::new(
            Arc::new(MemoryStorage::new()),
            crate::BdTokenConfig::default(),
        )
    }

    #[tokio::test]
    async fn test_sa_logic_permission_isolation() {
        let mgr = make_manager();
        let admin = BdLogic::new("admin", mgr.clone());
        let user = BdLogic::new("user", mgr);

        admin
            .set_permissions("10001", vec!["admin:read".to_string()])
            .await
            .unwrap();
        user.set_permissions("10001", vec!["user:read".to_string()])
            .await
            .unwrap();

        assert_eq!(
            admin.get_permissions("10001").await.unwrap(),
            vec!["admin:read".to_string()]
        );
        assert_eq!(
            user.get_permissions("10001").await.unwrap(),
            vec!["user:read".to_string()]
        );
    }

    #[tokio::test]
    async fn test_sa_logic_clone_is_independent_facade() {
        let mgr = make_manager();
        let a = BdLogic::new("shared", mgr.clone());
        let b = BdLogic::new("shared", mgr);
        assert_eq!(a.login_type(), b.login_type());
        assert_eq!(a.login_type(), "shared");
    }
}
