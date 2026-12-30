use std::sync::Arc;
use std::time::Instant;

use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use brainid_communal::entity::app::row::AppRow;
use brainid_communal::enums::UserStatus;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::userdetails::{Application, ApplicationGroup, UserType};
use chrono::{NaiveDate, NaiveDateTime};
use serde::{Deserialize, Serialize};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

use crate::error::ApiError;

const USER_COLUMNS: &str = "id_, username_, user_type, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, lock_expired_time, need_change_password, status_, auth_total, last_auth_ip, last_auth_time, expand_, last_update_password_time, create_by, create_time, update_by, update_time, remark_";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct UserDetails {
    pub id: String,
    pub username: String,
    #[serde(skip)]
    pub password: Option<String>,
    pub user_type: UserType,
    pub enabled: bool,
    pub account_non_expired: bool,
    pub credentials_non_expired: bool,
    pub account_non_locked: bool,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub phone_area_code: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub avatar: Option<String>,
    pub external_id: Option<String>,
    pub email_verified: Option<bool>,
    pub phone_verified: Option<bool>,
    pub need_change_password: Option<bool>,
    pub expire_date: Option<NaiveDate>,
    pub last_update_password_time: Option<NaiveDateTime>,
    pub update_time: Option<NaiveDateTime>,
    pub applications: Vec<Application>,
}

impl UserDetails {
    pub fn is_active(&self) -> bool {
        self.enabled
            && self.account_non_locked
            && self.account_non_expired
            && self.credentials_non_expired
    }

    pub fn to_protocol_user(&self) -> brainid_protocol_core::ProtocolUser {
        brainid_protocol_core::ProtocolUser {
            id: self.id.clone(),
            username: self.username.clone(),
            email: self.email.clone(),
            phone: self.phone.clone(),
            full_name: self.full_name.clone(),
            nick_name: self.nick_name.clone(),
            applications: self.applications.clone(),
        }
    }
}

#[async_trait]
pub trait UserStore: Send + Sync {
    async fn find_by_id(&self, id: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn find_by_username(&self, username: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, ApiError>;
    async fn user_group_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError>;
    async fn organization_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError>;
    async fn position_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError>;
    async fn accessible_apps(
        &self,
        user_id: &str,
        group_ids: &[String],
        organization_ids: &[String],
    ) -> Result<Vec<AppRow>, ApiError>;
}

pub struct UserService {
    store: Arc<dyn UserStore>,
}

impl UserService {
    pub fn new(store: Arc<dyn UserStore>) -> Self {
        Self { store }
    }

    pub async fn get_user_details(&self, user_id: &str) -> Result<Option<UserDetails>, ApiError> {
        let Some(user) = self.store.find_by_id(user_id).await? else {
            return Ok(None);
        };
        let group_ids = self.store.user_group_ids(user_id).await?;
        let organization_ids = self.store.organization_ids(user_id).await?;
        let app_list = self
            .store
            .accessible_apps(user_id, &group_ids, &organization_ids)
            .await?;
        let applications = app_list.iter().map(application_from_app_po).collect();
        Ok(Some(user_details_from_entity(user, applications)))
    }

    pub async fn get_active_user_details(
        &self,
        user_id: &str,
    ) -> Result<Option<UserDetails>, ApiError> {
        Ok(self
            .get_user_details(user_id)
            .await?
            .filter(UserDetails::is_active))
    }

    pub async fn subject_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError> {
        let mut subject_ids = Vec::new();
        subject_ids.extend(self.store.user_group_ids(user_id).await?);
        subject_ids.extend(self.store.organization_ids(user_id).await?);
        subject_ids.extend(self.store.position_ids(user_id).await?);
        subject_ids.push(user_id.to_string());
        Ok(subject_ids)
    }

    pub async fn find_by_username_or_phone_or_email(
        &self,
        keyword: &str,
    ) -> Result<Option<UserEntity>, ApiError> {
        let started = Instant::now();
        let mut user = self.store.find_by_username(keyword).await?;
        if user.is_none() {
            user = self.store.find_by_phone(keyword).await?;
        }
        if user.is_none() {
            user = self.store.find_by_email(keyword).await?;
        }
        tracing::info!(
            "{}",
            Messages::get(
                "log.uc.user.lookup_time",
                &[started.elapsed().as_millis().to_string()],
            )
        );
        Ok(user)
    }
}

pub fn user_details_from_entity(user: UserEntity, applications: Vec<Application>) -> UserDetails {
    let enabled = !user.is_disabled();
    let account_non_locked = !user.is_locked();
    UserDetails {
        id: user.base.id.unwrap_or_default(),
        username: user.username.unwrap_or_default(),
        password: user.password,
        user_type: user.user_type.unwrap_or_else(UserType::user),
        enabled,
        account_non_expired: true,
        credentials_non_expired: true,
        account_non_locked,
        email: user.email,
        phone: user.phone,
        phone_area_code: user.phone_area_code,
        full_name: user.full_name,
        nick_name: user.nick_name,
        avatar: user.avatar,
        external_id: user.external_id,
        email_verified: user.email_verified,
        phone_verified: user.phone_verified,
        need_change_password: user.need_change_password,
        expire_date: user.expire_date,
        last_update_password_time: user.last_update_password_time,
        update_time: user.base.update_time,
        applications,
    }
}

pub fn application_from_app_po(po: &AppRow) -> Application {
    Application::new(
        po.entity.base.id.clone().unwrap_or_default(),
        po.entity.code.clone().unwrap_or_default(),
        po.entity.name.clone().unwrap_or_default(),
        po.group.clone(),
    )
}

pub fn decode_user_status(value: Option<String>) -> Option<UserStatus> {
    value.and_then(|code| UserStatus::from_code(&code))
}

pub fn user_from_row(row: &PgRow) -> Result<UserEntity, sqlx::Error> {
    let status = row.try_get::<Option<String>, _>("status_")?;
    let user_type = row.try_get::<Option<String>, _>("user_type")?;
    let data_origin = row.try_get::<Option<String>, _>("data_origin")?;
    Ok(UserEntity {
        base: BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        username: row.try_get("username_")?,
        user_type: user_type.map(|value| UserType::get_user_type(&value)),
        password: row.try_get("password_")?,
        email: row.try_get("email_")?,
        phone: row.try_get("phone_")?,
        phone_area_code: row.try_get("phone_area_code")?,
        full_name: row.try_get("full_name")?,
        nick_name: row.try_get("nick_name")?,
        avatar: row.try_get("avatar_")?,
        status: decode_user_status(status),
        data_origin,
        identity_source_id: row.try_get("identity_source_id")?,
        email_verified: row.try_get("email_verified")?,
        phone_verified: row.try_get("phone_verified")?,
        auth_total: row.try_get("auth_total")?,
        last_auth_ip: row.try_get("last_auth_ip")?,
        last_auth_time: row.try_get("last_auth_time")?,
        lock_expired_time: row.try_get("lock_expired_time")?,
        need_change_password: row.try_get("need_change_password")?,
        expand: row.try_get("expand_")?,
        external_id: row.try_get("external_id")?,
        expire_date: row.try_get("expire_date")?,
        last_update_password_time: row.try_get("last_update_password_time")?,
        password_plain_text: None,
    })
}

pub struct PostgresUserStore {
    pool: PgPool,
}

impl PostgresUserStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn find_one(&self, clause: &str, value: &str) -> Result<Option<UserEntity>, ApiError> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE {clause} = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(value)
            .fetch_optional(&self.pool)
            .await?;
        row.as_ref()
            .map(user_from_row)
            .transpose()
            .map_err(ApiError::from)
    }
}

#[async_trait]
impl UserStore for PostgresUserStore {
    async fn find_by_id(&self, id: &str) -> Result<Option<UserEntity>, ApiError> {
        self.find_one("id_", id).await
    }

    async fn find_by_username(&self, username: &str) -> Result<Option<UserEntity>, ApiError> {
        self.find_one("username_", username).await
    }

    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, ApiError> {
        self.find_one("phone_", phone).await
    }

    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, ApiError> {
        self.find_one("email_", email).await
    }

    async fn user_group_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError> {
        let rows: Vec<(String,)> = sqlx::query_as(
            "SELECT m.group_id FROM brainid_user_group_member m INNER JOIN brainid_user_group g ON g.id_ = m.group_id WHERE m.user_id = $1 AND (m.is_deleted IS NULL OR m.is_deleted = FALSE) AND (g.is_deleted IS NULL OR g.is_deleted = FALSE) AND g.is_enabled = TRUE",
        )
        .bind(user_id)
        .fetch_all(&self.pool)
        .await?;
        Ok(rows.into_iter().map(|(group_id,)| group_id).collect())
    }

    async fn organization_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError> {
        let rows: Vec<(String,)> = sqlx::query_as(
            "SELECT o.id_ FROM brainid_organization o JOIN brainid_organization_member om ON om.org_id = o.id_ WHERE om.user_id = $1 AND o.is_enabled = TRUE AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) AND (om.is_deleted IS NULL OR om.is_deleted = FALSE)",
        )
        .bind(user_id)
        .fetch_all(&self.pool)
        .await?;
        Ok(rows.into_iter().map(|(org_id,)| org_id).collect())
    }

    async fn position_ids(&self, user_id: &str) -> Result<Vec<String>, ApiError> {
        let rows: Vec<(String,)> = sqlx::query_as(
            "SELECT p.id_ FROM brainid_position p JOIN brainid_position_member pm ON pm.position_id = p.id_ WHERE pm.user_id = $1 AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE)",
        )
        .bind(user_id)
        .fetch_all(&self.pool)
        .await?;
        Ok(rows.into_iter().map(|(position_id,)| position_id).collect())
    }

    async fn accessible_apps(
        &self,
        user_id: &str,
        group_ids: &[String],
        organization_ids: &[String],
    ) -> Result<Vec<AppRow>, ApiError> {
        let rows = sqlx::query(
            "SELECT a.id_, a.name_, a.code_, a.template_, a.protocol_, a.type_, a.icon_, a.init_login_url, a.authorization_type, a.is_enabled, COALESCE(array_agg(DISTINCT aga.group_id) FILTER (WHERE aga.group_id IS NOT NULL), '{}'::text[]) AS group_ids FROM brainid_app a LEFT JOIN brainid_app_group_association aga ON aga.app_id = a.id_ AND (aga.is_deleted IS NULL OR aga.is_deleted = FALSE) WHERE a.is_enabled = TRUE AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) AND (a.authorization_type = 'all_access' OR EXISTS (SELECT 1 FROM brainid_app_access_policy p WHERE p.app_id = a.id_ AND p.is_enabled = TRUE AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND ((p.subject_type = 'USER' AND p.subject_id = $1) OR (p.subject_type = 'USER_GROUP' AND p.subject_id = ANY($2)) OR (p.subject_type = 'ORGANIZATION' AND p.subject_id = ANY($3)) OR (p.subject_type = 'POSITION' AND EXISTS (SELECT 1 FROM brainid_position_member pm JOIN brainid_position po ON po.id_ = pm.position_id WHERE pm.user_id = $1 AND pm.position_id = p.subject_id AND (pm.is_deleted IS NULL OR pm.is_deleted = FALSE) AND (po.is_deleted IS NULL OR po.is_deleted = FALSE) AND po.is_enabled = TRUE))))) GROUP BY a.id_",
        )
        .bind(user_id)
        .bind(group_ids)
        .bind(organization_ids)
        .fetch_all(&self.pool)
        .await?;
        let mut apps = Vec::with_capacity(rows.len());
        for row in rows {
            let protocol: Option<String> = row.try_get("protocol_")?;
            let app_type: Option<String> = row.try_get("type_")?;
            let group_ids: Vec<String> = row.try_get("group_ids")?;
            let base = BaseEntity {
                id: row.try_get("id_")?,
                ..BaseEntity::default()
            };
            apps.push(AppRow {
                entity: brainid_communal::entity::app::AppEntity {
                    base,
                    name: row.try_get("name_")?,
                    code: row.try_get("code_")?,
                    template: row.try_get("template_")?,
                    protocol: protocol
                        .as_deref()
                        .and_then(brainid_communal::enums::app::AppProtocol::from_code),
                    r#type: app_type.as_deref().and_then(|value| {
                        brainid_communal::enums::app::AppType::from_code(
                            &value.to_ascii_lowercase(),
                        )
                    }),
                    icon: row.try_get("icon_")?,
                    init_login_url: row.try_get("init_login_url")?,
                    authorization_type: row
                        .try_get::<Option<String>, _>("authorization_type")?
                        .as_deref()
                        .and_then(brainid_communal::enums::app::AuthorizationType::from_code),
                    enabled: row.try_get("is_enabled")?,
                    ..brainid_communal::entity::app::AppEntity::default()
                },
                group: group_ids
                    .into_iter()
                    .map(|group_id| ApplicationGroup::new(group_id, "", ""))
                    .collect(),
            });
        }
        Ok(apps)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::enums::app::{AppProtocol, AppType};
    use brainid_support::exception::BrainIdException;

    use super::*;

    type AccessibleCall = (String, Vec<String>, Vec<String>);

    #[derive(Default)]
    struct FakeStore {
        user: Mutex<Option<UserEntity>>,
        groups: Vec<String>,
        organizations: Vec<String>,
        positions: Vec<String>,
        apps: Vec<AppRow>,
        lookups: Mutex<Vec<String>>,
        accessible_calls: Mutex<Vec<AccessibleCall>>,
        fail_username: bool,
        by_username: Option<UserEntity>,
        by_phone: Option<UserEntity>,
        by_email: Option<UserEntity>,
    }

    #[async_trait]
    impl UserStore for FakeStore {
        async fn find_by_id(&self, _id: &str) -> Result<Option<UserEntity>, ApiError> {
            Ok(self.user.lock().unwrap().clone())
        }

        async fn find_by_username(&self, _username: &str) -> Result<Option<UserEntity>, ApiError> {
            self.lookups.lock().unwrap().push("username".to_string());
            if self.fail_username {
                return Err(ApiError::BrainId(BrainIdException::new(
                    "database unavailable",
                )));
            }
            Ok(self.by_username.clone())
        }

        async fn find_by_phone(&self, _phone: &str) -> Result<Option<UserEntity>, ApiError> {
            self.lookups.lock().unwrap().push("phone".to_string());
            Ok(self.by_phone.clone())
        }

        async fn find_by_email(&self, _email: &str) -> Result<Option<UserEntity>, ApiError> {
            self.lookups.lock().unwrap().push("email".to_string());
            Ok(self.by_email.clone())
        }

        async fn user_group_ids(&self, _user_id: &str) -> Result<Vec<String>, ApiError> {
            Ok(self.groups.clone())
        }

        async fn organization_ids(&self, _user_id: &str) -> Result<Vec<String>, ApiError> {
            Ok(self.organizations.clone())
        }

        async fn position_ids(&self, _user_id: &str) -> Result<Vec<String>, ApiError> {
            Ok(self.positions.clone())
        }

        async fn accessible_apps(
            &self,
            user_id: &str,
            group_ids: &[String],
            organization_ids: &[String],
        ) -> Result<Vec<AppRow>, ApiError> {
            self.accessible_calls.lock().unwrap().push((
                user_id.to_string(),
                group_ids.to_vec(),
                organization_ids.to_vec(),
            ));
            Ok(self.apps.clone())
        }
    }

    fn user(id: &str, username: &str) -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            username: Some(username.to_string()),
            status: Some(UserStatus::Enabled),
            ..UserEntity::default()
        }
    }

    fn app(id: &str, code: &str) -> AppRow {
        AppRow {
            entity: brainid_communal::entity::app::AppEntity {
                base: BaseEntity {
                    id: Some(id.to_string()),
                    ..BaseEntity::default()
                },
                name: Some(code.to_string()),
                code: Some(code.to_string()),
                protocol: Some(AppProtocol::Oidc),
                r#type: Some(AppType::Standard),
                ..Default::default()
            },
            group: vec![ApplicationGroup::new("group-1", "", "")],
        }
    }

    #[tokio::test]
    async fn user_details_include_memberships_and_accessible_apps() {
        let store = Arc::new(FakeStore {
            user: Mutex::new(Some(user("user-1", "alice"))),
            groups: vec!["group-1".to_string()],
            organizations: vec!["org-1".to_string()],
            positions: vec!["position-1".to_string()],
            apps: vec![app("app-1", "console")],
            ..FakeStore::default()
        });
        let service = UserService::new(store.clone());
        let details = service.get_user_details("user-1").await.unwrap().unwrap();
        assert_eq!(details.id, "user-1");
        assert_eq!(details.applications.len(), 1);
        assert_eq!(details.applications[0].code, "console");
        assert_eq!(details.applications[0].groups[0].id, "group-1");
        assert_eq!(
            service.subject_ids("user-1").await.unwrap(),
            vec!["group-1", "org-1", "position-1", "user-1"]
        );
        assert_eq!(
            *store.accessible_calls.lock().unwrap(),
            vec![(
                "user-1".to_string(),
                vec!["group-1".to_string()],
                vec!["org-1".to_string()]
            )]
        );
    }

    #[test]
    fn disabled_or_locked_user_details_are_not_active() {
        assert!(user_details_from_entity(user("user-1", "alice"), Vec::new()).is_active());
        let disabled = UserEntity {
            status: Some(UserStatus::Disabled),
            ..user("user-2", "bob")
        };
        assert!(!user_details_from_entity(disabled, Vec::new()).is_active());
        for status in [
            UserStatus::Locked,
            UserStatus::ExpiredLocked,
            UserStatus::PasswordExpiredLocked,
        ] {
            let locked = UserEntity {
                status: Some(status),
                ..user("user-3", "carol")
            };
            assert!(!user_details_from_entity(locked, Vec::new()).is_active());
        }
    }

    #[tokio::test]
    async fn missing_user_has_no_details() {
        let store = Arc::new(FakeStore::default());
        let service = UserService::new(store);
        assert!(service.get_user_details("missing").await.unwrap().is_none());
    }

    #[tokio::test]
    async fn active_user_lookup_filters_disabled_and_locked_accounts() {
        for status in [
            UserStatus::Disabled,
            UserStatus::Locked,
            UserStatus::ExpiredLocked,
            UserStatus::PasswordExpiredLocked,
        ] {
            let mut account = user("user-1", "alice");
            account.status = Some(status);
            let store = Arc::new(FakeStore {
                user: Mutex::new(Some(account)),
                ..FakeStore::default()
            });
            let service = UserService::new(store);
            assert!(
                service
                    .get_active_user_details("user-1")
                    .await
                    .unwrap()
                    .is_none()
            );
        }
        let store = Arc::new(FakeStore {
            user: Mutex::new(Some(user("user-1", "alice"))),
            ..FakeStore::default()
        });
        let service = UserService::new(store);
        assert!(
            service
                .get_active_user_details("user-1")
                .await
                .unwrap()
                .is_some()
        );
    }

    #[tokio::test]
    async fn lookup_falls_back_through_username_phone_and_email() {
        let store = Arc::new(FakeStore {
            by_email: Some(user("user-3", "bob")),
            ..FakeStore::default()
        });
        let service = UserService::new(store.clone());
        let found = service
            .find_by_username_or_phone_or_email("bob@example.com")
            .await
            .unwrap()
            .unwrap();
        assert_eq!(found.username.as_deref(), Some("bob"));
        assert_eq!(
            *store.lookups.lock().unwrap(),
            ["username", "phone", "email"]
        );
    }

    #[tokio::test]
    async fn lookup_stops_at_the_first_match() {
        let store = Arc::new(FakeStore {
            by_phone: Some(user("user-2", "carol")),
            ..FakeStore::default()
        });
        let service = UserService::new(store.clone());
        assert!(
            service
                .find_by_username_or_phone_or_email("138")
                .await
                .unwrap()
                .is_some()
        );
        assert_eq!(*store.lookups.lock().unwrap(), ["username", "phone"]);
    }

    #[tokio::test]
    async fn lookup_failures_are_propagated() {
        let store = Arc::new(FakeStore {
            fail_username: true,
            ..FakeStore::default()
        });
        let service = UserService::new(store);
        let error = service
            .find_by_username_or_phone_or_email("alice")
            .await
            .expect_err("lookup failure surfaces");
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(exception.description(), "database unavailable")
            }
            other => panic!("unexpected error: {other:?}"),
        }
    }
}
