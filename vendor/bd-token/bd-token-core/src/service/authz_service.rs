use std::sync::Arc;

use crate::config::{BdTokenConfig, GrantWritePolicy};
use crate::context::BdTokenContext;
use crate::error::{BdTokenError, BdTokenResult};
use crate::event::{BdTokenEvent, BdTokenEventBus};
use crate::permission::{AntPermissionMatcher, ExactMatcher, PermissionMatcher};
use crate::repository::GrantRepo;
use crate::service::grant_cache::{GrantCache, GrantKind};
use crate::stp_interface::{StorageStpInterface, StpInterface};

pub struct AuthzService {
    grant_repo: Arc<GrantRepo>,
    storage_iface: Arc<StorageStpInterface>,
    custom_iface: Option<Arc<dyn StpInterface>>,
    perm_matcher: Arc<dyn PermissionMatcher>,
    role_matcher: Arc<dyn PermissionMatcher>,
    cache: Option<Arc<GrantCache>>,
    write_policy: GrantWritePolicy,
    request_scope: bool,
    event_bus: BdTokenEventBus,
}

impl std::fmt::Debug for AuthzService {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("AuthzService")
            .field("has_custom_iface", &self.custom_iface.is_some())
            .field("write_policy", &self.write_policy)
            .field("request_scope", &self.request_scope)
            .finish()
    }
}

impl AuthzService {
    pub fn new(
        grant_repo: Arc<GrantRepo>,
        config: &BdTokenConfig,
        event_bus: BdTokenEventBus,
        custom_iface: Option<Arc<dyn StpInterface>>,
    ) -> Self {
        let storage_iface = Arc::new(StorageStpInterface::new(Arc::clone(&grant_repo)));

        let role_matcher: Arc<dyn PermissionMatcher> = if config.role_wildcard {
            Arc::new(AntPermissionMatcher)
        } else {
            Arc::new(ExactMatcher)
        };

        Self {
            grant_repo,
            storage_iface,
            custom_iface,
            perm_matcher: Arc::new(AntPermissionMatcher),
            role_matcher,
            cache: GrantCache::from_config(config),
            write_policy: config.grant_write_policy,
            request_scope: config.grant_request_scope,
            event_bus,
        }
    }

    pub fn with_permission_matcher(mut self, matcher: Arc<dyn PermissionMatcher>) -> Self {
        self.perm_matcher = matcher;
        self
    }

    pub fn with_role_matcher(mut self, matcher: Arc<dyn PermissionMatcher>) -> Self {
        self.role_matcher = matcher;
        self
    }

    pub fn permission_matcher(&self) -> &Arc<dyn PermissionMatcher> {
        &self.perm_matcher
    }

    pub fn role_matcher(&self) -> &Arc<dyn PermissionMatcher> {
        &self.role_matcher
    }

    pub fn has_custom_interface(&self) -> bool {
        self.custom_iface.is_some()
    }

    #[inline]
    fn iface(&self) -> &dyn StpInterface {
        match &self.custom_iface {
            Some(custom) => custom.as_ref(),
            None => self.storage_iface.as_ref() as &dyn StpInterface,
        }
    }

    async fn fetch(
        &self,
        kind: GrantKind,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        match kind {
            GrantKind::Permission => self.iface().get_permission_list(login_id, login_type).await,
            GrantKind::Role => self.iface().get_role_list(login_id, login_type).await,
        }
    }

    async fn load(
        &self,
        kind: GrantKind,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<Arc<[String]>> {
        let key = GrantCache::cache_key(kind, login_type, login_id);

        let scope = if self.request_scope {
            BdTokenContext::current_grant_scope()
        } else {
            None
        };
        if let Some(scope) = scope.as_ref() {
            if let Some(hit) = scope.get(&key) {
                return Ok(hit);
            }
        }

        let value: Arc<[String]> = match self.cache.as_ref() {
            Some(cache) => {
                cache
                    .get_or_load(key.clone(), || self.fetch(kind, login_type, login_id))
                    .await?
            }
            None => Arc::from(self.fetch(kind, login_type, login_id).await?),
        };

        if let Some(scope) = scope {
            scope.put(key, Arc::clone(&value));
        }

        Ok(value)
    }

    fn ensure_writable(&self, operation: &str) -> BdTokenResult<()> {
        let Some(custom) = self.custom_iface.as_ref() else {
            return Ok(());
        };
        if custom.is_writable() {
            return Ok(());
        }

        match self.write_policy {
            GrantWritePolicy::Allow => Ok(()),
            GrantWritePolicy::Warn => {
                tracing::warn!(
                    operation,
                    "grant write landed in storage, but the injected StpInterface is read-only \
                     (is_writable() == false), so reads will not observe it; implement \
                     is_writable() or set grant_write_policy = Reject"
                );
                Ok(())
            }
            GrantWritePolicy::Reject => Err(BdTokenError::ConfigError(format!(
                "{operation} rejected: the injected StpInterface is read-only \
                 (is_writable() == false) and grant_write_policy is Reject"
            ))),
        }
    }

    async fn after_write(&self, login_type: &str, login_id: &str) {
        if let Some(cache) = self.cache.as_ref() {
            cache.invalidate_account(login_type, login_id);
        }

        if self.request_scope {
            if let Some(scope) = BdTokenContext::current_grant_scope() {
                scope.remove(&GrantCache::cache_key(
                    GrantKind::Permission,
                    login_type,
                    login_id,
                ));
                scope.remove(&GrantCache::cache_key(
                    GrantKind::Role,
                    login_type,
                    login_id,
                ));
            }
        }

        self.event_bus
            .publish(BdTokenEvent::grant_changed(login_id, login_type))
            .await;
    }

    pub async fn get_permissions_arc(
        &self,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<Arc<[String]>> {
        self.load(GrantKind::Permission, login_type, login_id).await
    }

    pub async fn get_permissions(
        &self,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<Vec<String>> {
        Ok(self
            .get_permissions_arc(login_type, login_id)
            .await?
            .to_vec())
    }

    pub async fn get_roles_arc(
        &self,
        login_type: &str,
        login_id: &str,
    ) -> BdTokenResult<Arc<[String]>> {
        self.load(GrantKind::Role, login_type, login_id).await
    }

    pub async fn get_roles(&self, login_type: &str, login_id: &str) -> BdTokenResult<Vec<String>> {
        Ok(self.get_roles_arc(login_type, login_id).await?.to_vec())
    }

    pub async fn set_permissions(
        &self,
        login_type: &str,
        login_id: &str,
        permissions: &[String],
    ) -> BdTokenResult<()> {
        self.ensure_writable("set_permissions")?;
        self.grant_repo
            .set_permissions(login_type, login_id, permissions)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn add_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permission: String,
    ) -> BdTokenResult<()> {
        self.ensure_writable("add_permission")?;
        self.grant_repo
            .add_permission(login_type, login_id, permission)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn remove_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permission: &str,
    ) -> BdTokenResult<()> {
        self.ensure_writable("remove_permission")?;
        self.grant_repo
            .remove_permission(login_type, login_id, permission)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn clear_permissions(&self, login_type: &str, login_id: &str) -> BdTokenResult<()> {
        self.ensure_writable("clear_permissions")?;
        self.grant_repo
            .clear_permissions(login_type, login_id)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn set_roles(
        &self,
        login_type: &str,
        login_id: &str,
        roles: &[String],
    ) -> BdTokenResult<()> {
        self.ensure_writable("set_roles")?;
        self.grant_repo
            .set_roles(login_type, login_id, roles)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn add_role(
        &self,
        login_type: &str,
        login_id: &str,
        role: String,
    ) -> BdTokenResult<()> {
        self.ensure_writable("add_role")?;
        self.grant_repo.add_role(login_type, login_id, role).await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn remove_role(
        &self,
        login_type: &str,
        login_id: &str,
        role: &str,
    ) -> BdTokenResult<()> {
        self.ensure_writable("remove_role")?;
        self.grant_repo
            .remove_role(login_type, login_id, role)
            .await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn clear_roles(&self, login_type: &str, login_id: &str) -> BdTokenResult<()> {
        self.ensure_writable("clear_roles")?;
        self.grant_repo.clear_roles(login_type, login_id).await?;
        self.after_write(login_type, login_id).await;
        Ok(())
    }

    pub async fn has_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permission: &str,
    ) -> BdTokenResult<bool> {
        let owned = self.get_permissions_arc(login_type, login_id).await?;
        Ok(self.perm_matcher.matches(&owned, permission))
    }

    pub async fn has_all_permissions(
        &self,
        login_type: &str,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<bool> {
        let owned = self.get_permissions_arc(login_type, login_id).await?;
        Ok(self.perm_matcher.matches_all(&owned, permissions))
    }

    pub async fn has_any_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<bool> {
        let owned = self.get_permissions_arc(login_type, login_id).await?;
        Ok(self.perm_matcher.matches_any(&owned, permissions))
    }

    pub async fn check_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permission: &str,
    ) -> BdTokenResult<()> {
        if self
            .has_permission(login_type, login_id, permission)
            .await?
        {
            return Ok(());
        }
        tracing::debug!(login_type, login_id, permission, "permission check denied");
        Err(BdTokenError::PermissionDeniedDetail(permission.to_string()))
    }

    pub async fn check_all_permissions(
        &self,
        login_type: &str,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<()> {
        let owned = self.get_permissions_arc(login_type, login_id).await?;
        for required in permissions {
            if !self.perm_matcher.matches(&owned, required) {
                tracing::debug!(
                    login_type,
                    login_id,
                    permission = required,
                    "permission check denied (AND)"
                );
                return Err(BdTokenError::PermissionDeniedDetail(
                    (*required).to_string(),
                ));
            }
        }
        Ok(())
    }

    pub async fn check_any_permission(
        &self,
        login_type: &str,
        login_id: &str,
        permissions: &[&str],
    ) -> BdTokenResult<()> {
        if self
            .has_any_permission(login_type, login_id, permissions)
            .await?
        {
            return Ok(());
        }
        tracing::debug!(
            login_type,
            login_id,
            required = ?permissions,
            "permission check denied (OR)"
        );
        Err(BdTokenError::PermissionDeniedDetail(permissions.join(",")))
    }

    pub async fn has_role(
        &self,
        login_type: &str,
        login_id: &str,
        role: &str,
    ) -> BdTokenResult<bool> {
        let owned = self.get_roles_arc(login_type, login_id).await?;
        Ok(self.role_matcher.matches(&owned, role))
    }

    pub async fn has_all_roles(
        &self,
        login_type: &str,
        login_id: &str,
        roles: &[&str],
    ) -> BdTokenResult<bool> {
        let owned = self.get_roles_arc(login_type, login_id).await?;
        Ok(self.role_matcher.matches_all(&owned, roles))
    }

    pub async fn has_any_role(
        &self,
        login_type: &str,
        login_id: &str,
        roles: &[&str],
    ) -> BdTokenResult<bool> {
        let owned = self.get_roles_arc(login_type, login_id).await?;
        Ok(self.role_matcher.matches_any(&owned, roles))
    }

    pub async fn check_role(
        &self,
        login_type: &str,
        login_id: &str,
        role: &str,
    ) -> BdTokenResult<()> {
        if self.has_role(login_type, login_id, role).await? {
            return Ok(());
        }
        tracing::debug!(login_type, login_id, role, "role check denied");
        Err(BdTokenError::RoleDenied(role.to_string()))
    }

    pub async fn check_all_roles(
        &self,
        login_type: &str,
        login_id: &str,
        roles: &[&str],
    ) -> BdTokenResult<()> {
        let owned = self.get_roles_arc(login_type, login_id).await?;
        for required in roles {
            if !self.role_matcher.matches(&owned, required) {
                tracing::debug!(
                    login_type,
                    login_id,
                    role = required,
                    "role check denied (AND)"
                );
                return Err(BdTokenError::RoleDenied((*required).to_string()));
            }
        }
        Ok(())
    }

    pub async fn check_any_role(
        &self,
        login_type: &str,
        login_id: &str,
        roles: &[&str],
    ) -> BdTokenResult<()> {
        if self.has_any_role(login_type, login_id, roles).await? {
            return Ok(());
        }
        tracing::debug!(login_type, login_id, required = ?roles, "role check denied (OR)");
        Err(BdTokenError::RoleDenied(roles.join(",")))
    }

    pub async fn is_disabled(&self, login_id: &str, service: &str) -> BdTokenResult<Option<i32>> {
        match self.custom_iface.as_ref() {
            Some(custom) => custom.is_disabled(login_id, service).await,
            None => Ok(None),
        }
    }

    pub fn invalidate_account(&self, login_type: &str, login_id: &str) {
        if let Some(cache) = self.cache.as_ref() {
            cache.invalidate_account(login_type, login_id);
        }
        if self.request_scope {
            if let Some(scope) = BdTokenContext::current_grant_scope() {
                scope.remove(&GrantCache::cache_key(
                    GrantKind::Permission,
                    login_type,
                    login_id,
                ));
                scope.remove(&GrantCache::cache_key(
                    GrantKind::Role,
                    login_type,
                    login_id,
                ));
            }
        }
    }

    pub fn invalidate_all(&self) {
        if let Some(cache) = self.cache.as_ref() {
            cache.clear();
        }
        if self.request_scope {
            if let Some(scope) = BdTokenContext::current_grant_scope() {
                scope.clear();
            }
        }
    }

    pub fn cache_len(&self) -> usize {
        self.cache.as_ref().map_or(0, |c| c.len())
    }
}
