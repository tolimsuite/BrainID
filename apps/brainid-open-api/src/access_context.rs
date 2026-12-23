use std::collections::HashSet;

use async_trait::async_trait;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::enums::app::OpenApiScope;
use sqlx::PgPool;

#[cfg(test)]
use crate::error::ServiceError;
use crate::error::ServiceResult;
use crate::status::OpenApiStatus;

/// App loaded by the access-token authentication middleware and attached to the request.
#[derive(Debug, Clone)]
pub struct AuthenticatedApp(pub AppEntity);

#[async_trait]
pub trait AccessContext: Send + Sync {
    async fn current_app(&self) -> ServiceResult<AppEntity>;
    async fn allowed_organization_ids(&self) -> ServiceResult<HashSet<String>>;
    async fn is_user_allowed(&self, user_id: &str) -> ServiceResult<bool>;

    async fn require_scope(&self, scope: OpenApiScope) -> ServiceResult<()> {
        let app = self.current_app().await?;
        let code = scope.code_str();
        if app.open_api_scopes.iter().any(|value| value == code) {
            Ok(())
        } else {
            Err(OpenApiStatus::InsufficientScope.into())
        }
    }

    async fn require_organization_allowed(&self, organization_id: &str) -> ServiceResult<()> {
        if self
            .allowed_organization_ids()
            .await?
            .contains(organization_id)
        {
            Ok(())
        } else {
            Err(OpenApiStatus::OrganizationNotAllowed.into())
        }
    }
}

pub fn expand_allowed_organization_ids(
    selected: &[String],
    organizations: &[(String, Option<String>)],
) -> HashSet<String> {
    let mut allowed: HashSet<String> = selected.iter().cloned().collect();
    for (id, path) in organizations {
        let Some(path) = path else {
            continue;
        };
        let in_subtree = selected
            .iter()
            .any(|selected_id| selected_id == id || path.contains(&format!("/{selected_id}/")));
        if in_subtree {
            allowed.insert(id.clone());
        }
    }
    allowed
}

pub struct SqlxAccessContext {
    pool: PgPool,
    app: AppEntity,
}

impl SqlxAccessContext {
    pub fn new(pool: PgPool, app: AppEntity) -> Self {
        Self { pool, app }
    }

    pub fn app(&self) -> &AppEntity {
        &self.app
    }
}

#[async_trait]
impl AccessContext for SqlxAccessContext {
    async fn current_app(&self) -> ServiceResult<AppEntity> {
        Ok(self.app.clone())
    }

    async fn allowed_organization_ids(&self) -> ServiceResult<HashSet<String>> {
        let selected = &self.app.open_api_organization_ids;
        if selected.is_empty() {
            return Err(OpenApiStatus::OrganizationNotAllowed.into());
        }
        let rows: Vec<(String, Option<String>)> = sqlx::query_as(
            "SELECT id_, path_ FROM brainid_organization WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .fetch_all(&self.pool)
        .await?;
        Ok(expand_allowed_organization_ids(selected, &rows))
    }

    async fn is_user_allowed(&self, user_id: &str) -> ServiceResult<bool> {
        let allowed = self.allowed_organization_ids().await?;
        let rows: Vec<(String,)> = sqlx::query_as(
            "SELECT org_id FROM brainid_organization_member WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user_id)
        .fetch_all(&self.pool)
        .await?;
        Ok(rows.into_iter().any(|(org_id,)| allowed.contains(&org_id)))
    }
}

#[cfg(test)]
pub struct StaticAccessContext {
    pub authenticated: bool,
    pub app: AppEntity,
    pub allowed_organizations: HashSet<String>,
    pub user_organizations: std::collections::HashMap<String, Vec<String>>,
}

#[cfg(test)]
impl StaticAccessContext {
    pub fn authenticated(app: AppEntity) -> Self {
        Self {
            authenticated: true,
            app,
            allowed_organizations: HashSet::new(),
            user_organizations: std::collections::HashMap::new(),
        }
    }

    pub fn with_allowed(mut self, allowed: &[&str]) -> Self {
        self.allowed_organizations = allowed.iter().map(|value| (*value).to_string()).collect();
        self
    }

    pub fn with_user_organizations(mut self, user_id: &str, organizations: &[&str]) -> Self {
        self.user_organizations.insert(
            user_id.to_string(),
            organizations
                .iter()
                .map(|value| (*value).to_string())
                .collect(),
        );
        self
    }
}

#[cfg(test)]
#[async_trait]
impl AccessContext for StaticAccessContext {
    async fn current_app(&self) -> ServiceResult<AppEntity> {
        if self.authenticated {
            Ok(self.app.clone())
        } else {
            Err(OpenApiStatus::ClientUnauthorized.into())
        }
    }

    async fn allowed_organization_ids(&self) -> ServiceResult<HashSet<String>> {
        let _ = self.current_app().await?;
        if self.app.open_api_organization_ids.is_empty() {
            return Err(OpenApiStatus::OrganizationNotAllowed.into());
        }
        Ok(self.allowed_organizations.clone())
    }

    async fn is_user_allowed(&self, user_id: &str) -> ServiceResult<bool> {
        let allowed = self.allowed_organization_ids().await?;
        Ok(self
            .user_organizations
            .get(user_id)
            .is_some_and(|organizations| organizations.iter().any(|org| allowed.contains(org))))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn app(scopes: &[&str], organizations: &[&str]) -> AppEntity {
        AppEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("app-1".to_string()),
                ..Default::default()
            },
            client_id: Some("client-1".to_string()),
            open_api_scopes: scopes.iter().map(|value| (*value).to_string()).collect(),
            open_api_organization_ids: organizations
                .iter()
                .map(|value| (*value).to_string())
                .collect(),
            ..AppEntity::default()
        }
    }

    #[tokio::test]
    async fn accepts_configured_scope() {
        let context = StaticAccessContext::authenticated(app(&["user:read"], &["org-1"]));
        context.require_scope(OpenApiScope::UserRead).await.unwrap();
    }

    #[tokio::test]
    async fn rejects_missing_scope() {
        let context = StaticAccessContext::authenticated(app(&["user:write"], &["org-1"]));
        let error = context
            .require_scope(OpenApiScope::UserRead)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
    }

    #[tokio::test]
    async fn rejects_missing_authentication() {
        let context = StaticAccessContext {
            authenticated: false,
            app: app(&[], &[]),
            allowed_organizations: HashSet::new(),
            user_organizations: std::collections::HashMap::new(),
        };
        let error = context
            .require_scope(OpenApiScope::UserRead)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::ClientUnauthorized
        ));
    }

    #[tokio::test]
    async fn delegates_allowed_organizations() {
        let context = StaticAccessContext::authenticated(app(&["user:read"], &["org-1"]))
            .with_allowed(&["org-1", "org-2", "org-3"]);
        let allowed = context.allowed_organization_ids().await.unwrap();
        assert_eq!(allowed.len(), 3);
        assert!(allowed.contains("org-2"));
    }

    #[tokio::test]
    async fn rejects_organization_outside_allowed_subtree() {
        let context = StaticAccessContext::authenticated(app(&["organization:read"], &["org-1"]))
            .with_allowed(&["org-1"]);
        let error = context
            .require_organization_allowed("other")
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        context.require_organization_allowed("org-1").await.unwrap();
    }

    #[tokio::test]
    async fn rejects_access_when_no_organization_scope_is_configured() {
        let context = StaticAccessContext::authenticated(app(&["user:read"], &[]));
        let error = context.allowed_organization_ids().await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
    }

    #[tokio::test]
    async fn allows_user_belonging_to_allowed_organization() {
        let context = StaticAccessContext::authenticated(app(&["user:read"], &["org-1"]))
            .with_allowed(&["org-1"])
            .with_user_organizations("user-1", &["org-1"]);
        assert!(context.is_user_allowed("user-1").await.unwrap());
    }

    #[tokio::test]
    async fn rejects_user_outside_allowed_organizations() {
        let context = StaticAccessContext::authenticated(app(&["user:read"], &["org-1"]))
            .with_allowed(&["org-1"])
            .with_user_organizations("user-1", &["other"]);
        assert!(!context.is_user_allowed("user-1").await.unwrap());
    }

    #[test]
    fn expands_allowed_organization_subtree_by_path() {
        let organizations = vec![
            ("org-1".to_string(), Some("/root/org-1".to_string())),
            ("org-2".to_string(), Some("/root/org-1/org-2".to_string())),
            (
                "org-3".to_string(),
                Some("/root/org-1/org-2/org-3".to_string()),
            ),
            ("other".to_string(), Some("/root/other".to_string())),
            ("orphan".to_string(), None),
        ];
        let allowed = expand_allowed_organization_ids(&["org-1".to_string()], &organizations);
        assert!(allowed.contains("org-1"));
        assert!(allowed.contains("org-2"));
        assert!(allowed.contains("org-3"));
        assert!(!allowed.contains("other"));
        assert!(!allowed.contains("orphan"));
    }
}
