use async_trait::async_trait;
use brainid_communal::entity::account::query::UserListQuery;
use brainid_communal::entity::account::row::UserRow;
use brainid_communal::entity::account::{UserDetailEntity, UserEntity};
use brainid_communal::enums::account::CustomFieldScope;
use brainid_communal::enums::app::OpenApiScope;
use brainid_communal::enums::{CheckValidityType, MessageNoticeChannel, UserStatus};
use brainid_communal::validation::ValidationViolation;
use brainid_core::custom_field::{
    CustomFieldDefinition, serialize_custom_fields, validate_and_merge_custom_fields,
};
use brainid_core::user_group::DynamicGroupError;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::PageModel;
use brainid_support::util::phone::{get_phone_area_code, get_phone_number, is_phone_validate};
use chrono::Local;
use uuid::Uuid;

use crate::access_context::AccessContext;
use crate::api_models::page::OpenApiPage;
use crate::api_models::user::{UserCreateParam, UserListResult, UserResult, UserUpdateParam};
use crate::converters::{
    user_create_param_to_detail_entity, user_create_param_to_user_entity, user_page_to_list_result,
    user_to_result, user_update_param_to_detail_entity, user_update_param_to_user_entity,
};
use crate::error::{ServiceError, ServiceResult};
use crate::password::{PasswordEncoder, PasswordPolicy};
use crate::service::Paged;
use crate::status::OpenApiStatus;

#[async_trait]
pub trait UserStore: Send + Sync {
    async fn get_user_list(
        &self,
        query: &UserListQuery,
        offset: i64,
        limit: i64,
    ) -> Result<Paged<UserRow>, sqlx::Error>;
    async fn find_by_id(&self, id: &str) -> Result<Option<UserEntity>, sqlx::Error>;
    async fn find_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<UserEntity>, sqlx::Error>;
    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, sqlx::Error>;
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, sqlx::Error>;
    async fn find_by_username(&self, username: &str) -> Result<Option<UserEntity>, sqlx::Error>;
    async fn find_detail_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<Option<UserDetailEntity>, sqlx::Error>;
    async fn organization_exists(&self, id: &str) -> Result<bool, sqlx::Error>;
    async fn exists_phone(&self, phone_area_code: &str, phone: &str) -> Result<bool, sqlx::Error>;
    async fn exists_email(&self, email: &str) -> Result<bool, sqlx::Error>;
    async fn exists_username(&self, username: &str) -> Result<bool, sqlx::Error>;
    async fn insert_user(&self, user: &UserEntity) -> Result<(), sqlx::Error>;
    async fn update_user(&self, user: &UserEntity) -> Result<(), sqlx::Error>;
    async fn update_status(&self, id: &str, status: UserStatus) -> Result<(), sqlx::Error>;
    async fn insert_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error>;
    async fn update_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error>;
    async fn update_user_with_detail(
        &self,
        user: &UserEntity,
        detail: &UserDetailEntity,
        insert_detail: bool,
    ) -> Result<(), sqlx::Error> {
        self.update_user(user).await?;
        if insert_detail {
            self.insert_detail(detail).await
        } else {
            self.update_detail(detail).await
        }
    }
    async fn add_organization_member(&self, org_id: &str, user_id: &str)
    -> Result<(), sqlx::Error>;
    async fn create_user_with_detail_and_membership(
        &self,
        user: &UserEntity,
        detail: &UserDetailEntity,
        org_id: &str,
    ) -> Result<(), sqlx::Error>;
    async fn soft_delete_user(&self, id: &str) -> Result<(), sqlx::Error>;
    async fn soft_delete_details_by_user_id(&self, user_id: &str) -> Result<(), sqlx::Error>;
    async fn soft_delete_organization_members_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<(), sqlx::Error>;
    async fn soft_delete_group_members_by_user_id(&self, user_id: &str) -> Result<(), sqlx::Error>;
    async fn soft_delete_user_with_relations(&self, id: &str) -> Result<(), sqlx::Error>;
    async fn load_custom_field_definitions(
        &self,
        scope: CustomFieldScope,
    ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error>;
}

#[async_trait]
pub trait DynamicGroupRefresher: Send + Sync {
    async fn refresh_all(&self) -> Result<(), DynamicGroupError>;
}

pub struct PgDynamicGroupRefresher<'a> {
    pool: &'a sqlx::PgPool,
}

impl<'a> PgDynamicGroupRefresher<'a> {
    pub fn new(pool: &'a sqlx::PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl DynamicGroupRefresher for PgDynamicGroupRefresher<'_> {
    async fn refresh_all(&self) -> Result<(), DynamicGroupError> {
        brainid_core::user_group::request_refresh_all(self.pool).await
    }
}

#[async_trait]
pub trait UserSessionTerminator: Send + Sync {
    async fn terminate_user_sessions(&self, username: &str) -> ServiceResult<()>;
}

pub struct MgtUserSessionTerminator<'a> {
    pub state: &'a brainid_mgt::state::AppState,
}

#[async_trait]
impl UserSessionTerminator for MgtUserSessionTerminator<'_> {
    async fn terminate_user_sessions(&self, username: &str) -> ServiceResult<()> {
        brainid_mgt::session_termination::terminate_auth_and_mgt_sessions(self.state, username)
            .await
            .map_err(|error| ServiceError::Internal(error.0.description().to_string()))
    }
}

pub struct UserService<'a> {
    pub store: &'a dyn UserStore,
    pub access: &'a dyn AccessContext,
    pub password_encoder: &'a dyn PasswordEncoder,
    pub password_policy: &'a dyn PasswordPolicy,
    pub dynamic_groups: &'a dyn DynamicGroupRefresher,
    pub session_terminator: &'a dyn UserSessionTerminator,
}

fn custom_fields_validation_error() -> ServiceError {
    ServiceError::Validation(vec![ValidationViolation::new(
        "customFields",
        "validation.open_api.custom_fields_invalid",
    )])
}

impl UserService<'_> {
    pub async fn get_user_list(
        &self,
        page: &PageModel,
        mut query: UserListQuery,
    ) -> ServiceResult<OpenApiPage<UserListResult>> {
        self.access.require_scope(OpenApiScope::UserRead).await?;
        query.include_administrator = Some(false);
        query.allowed_organization_ids = self
            .access
            .allowed_organization_ids()
            .await?
            .into_iter()
            .collect();
        let offset = i64::from(page.current_index()) * i64::from(page.page_size);
        let paged = self
            .store
            .get_user_list(&query, offset, i64::from(page.page_size))
            .await?;
        Ok(user_page_to_list_result(paged, page))
    }

    pub async fn change_user_status(&self, id: &str, status: UserStatus) -> ServiceResult<()> {
        self.access.require_scope(OpenApiScope::UserWrite).await?;
        let Some(user) = self.store.find_by_id(id).await? else {
            return Err(OpenApiStatus::UserNotExist.into());
        };
        self.ensure_user_is_not_administrator(&user)?;
        self.ensure_user_is_allowed(&user).await?;
        self.store.update_status(id, status).await?;
        if status == UserStatus::Disabled {
            self.session_terminator
                .terminate_user_sessions(user.username.as_deref().unwrap_or_default())
                .await?;
        }
        self.refresh_dynamic_groups().await;
        Ok(())
    }

    pub async fn create_user(&self, param: &UserCreateParam) -> ServiceResult<()> {
        self.access.require_scope(OpenApiScope::UserWrite).await?;
        let phone = param.phone.as_deref();
        let email = param.email.as_deref();
        if is_blank(phone) && is_blank(email) {
            return Err(OpenApiStatus::NoMobileOrEmail.into());
        }
        let organization_id = param.organization_id.clone().unwrap_or_default();
        if !self.store.organization_exists(&organization_id).await? {
            return Err(OpenApiStatus::DepartmentNotExist.into());
        }
        self.access
            .require_organization_allowed(&organization_id)
            .await?;
        if let Some(phone) = phone.filter(|value| !value.is_empty()) {
            if !is_phone_validate(phone) {
                return Err(OpenApiStatus::MobileNotValid.into());
            }
            if !self
                .user_param_check(CheckValidityType::Phone, phone, None)
                .await?
            {
                return Err(OpenApiStatus::MobileAlreadyExist.into());
            }
        }
        if let Some(email) = email.filter(|value| !value.is_empty())
            && !self
                .user_param_check(CheckValidityType::Email, email, None)
                .await?
        {
            return Err(OpenApiStatus::EmailAlreadyExist.into());
        }
        let username = param.username.clone().unwrap_or_default();
        if !self
            .user_param_check(CheckValidityType::Username, &username, None)
            .await?
        {
            return Err(OpenApiStatus::UsernameAlreadyExist.into());
        }
        let mut user = user_create_param_to_user_entity(param, self.password_encoder)?;
        let definitions = self
            .store
            .load_custom_field_definitions(CustomFieldScope::User)
            .await?;
        let custom_fields = validate_and_merge_custom_fields(
            None,
            param.custom_fields.as_ref(),
            &definitions,
            true,
        )
        .map_err(|_| custom_fields_validation_error())?;
        if !custom_fields.is_empty() {
            user.expand = Some(serialize_custom_fields(&custom_fields));
        }
        self.password_policy
            .validate_new_user(
                param.organization_id.as_deref(),
                &user,
                param.password.as_deref().unwrap_or_default(),
            )
            .await?;
        let user_id = Uuid::new_v4().to_string();
        user.base.id = Some(user_id.clone());
        let mut detail = user_create_param_to_detail_entity(param);
        detail.user_id = Some(user_id.clone());
        detail.base.id = Some(Uuid::new_v4().to_string());
        self.store
            .create_user_with_detail_and_membership(&user, &detail, &organization_id)
            .await?;
        self.refresh_dynamic_groups().await;
        Ok(())
    }

    pub async fn get_user(&self, id: &str) -> ServiceResult<Option<UserResult>> {
        self.access.require_scope(OpenApiScope::UserRead).await?;
        let user = self.store.find_by_id(id).await?;
        let detail = self.store.find_detail_by_user_id(id).await?;
        if let Some(user) = &user {
            self.ensure_user_is_not_administrator(user)?;
            self.ensure_user_is_allowed(user).await?;
        }
        let mut result = user_to_result(user.as_ref(), detail.as_ref());
        if let (Some(user), Some(result)) = (&user, &mut result)
            && let Some(phone) = user.phone.as_deref().filter(|value| !value.is_empty())
        {
            let area_code = user
                .phone_area_code
                .clone()
                .unwrap_or_default()
                .replace('+', "");
            result.phone = Some(format!("+{area_code}{phone}"));
        }
        Ok(result)
    }

    pub async fn update_user(&self, param: &UserUpdateParam) -> ServiceResult<()> {
        self.access.require_scope(OpenApiScope::UserWrite).await?;
        let id = param.id.clone().unwrap_or_default();
        let mut user = self
            .store
            .find_by_id(&id)
            .await?
            .ok_or(OpenApiStatus::UserNotExist)?;
        self.ensure_user_is_not_administrator(&user)?;
        self.ensure_user_is_allowed(&user).await?;
        let was_disabled = user.status == Some(UserStatus::Disabled);
        if let Some(phone) = param
            .phone
            .as_deref()
            .filter(|value| !value.trim().is_empty())
        {
            get_phone_number(phone)
                .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?;
            if !is_phone_validate(phone) {
                return Err(OpenApiStatus::MobileNotValid.into());
            }
            if !self
                .user_param_check(CheckValidityType::Phone, phone, Some(&id))
                .await?
            {
                return Err(OpenApiStatus::MobileAlreadyExist.into());
            }
        }
        if let Some(email) = param
            .email
            .as_deref()
            .filter(|value| !value.trim().is_empty())
            && !self
                .user_param_check(CheckValidityType::Email, email, Some(&id))
                .await?
        {
            return Err(OpenApiStatus::EmailAlreadyExist.into());
        }
        let source = user_update_param_to_user_entity(param)?;
        merge_user_entity(&mut user, &source);
        if param.custom_fields.is_some() {
            let definitions = self
                .store
                .load_custom_field_definitions(CustomFieldScope::User)
                .await?;
            let merged_fields = validate_and_merge_custom_fields(
                user.expand.as_deref(),
                param.custom_fields.as_ref(),
                &definitions,
                true,
            )
            .map_err(|_| custom_fields_validation_error())?;
            user.expand = if merged_fields.is_empty() {
                None
            } else {
                Some(serialize_custom_fields(&merged_fields))
            };
        }
        if user.status == Some(UserStatus::ExpiredLocked)
            && user
                .expire_date
                .is_some_and(|date| date > Local::now().date_naive())
        {
            user.status = Some(UserStatus::Enabled);
        }
        let mut detail = match self.store.find_detail_by_user_id(&id).await? {
            Some(detail) => detail,
            None => UserDetailEntity {
                user_id: Some(id.clone()),
                ..UserDetailEntity::default()
            },
        };
        let source = user_update_param_to_detail_entity(param);
        if source.id_card.is_some() {
            detail.id_card = source.id_card;
        }
        if source.address.is_some() {
            detail.address = source.address;
        }
        if detail.user_id.is_none() {
            detail.user_id = Some(id);
        }
        let insert_detail = detail.base.id.is_none();
        if insert_detail {
            detail.base.id = Some(Uuid::new_v4().to_string());
        }
        self.store
            .update_user_with_detail(&user, &detail, insert_detail)
            .await?;
        if !was_disabled && user.status == Some(UserStatus::Disabled) {
            self.session_terminator
                .terminate_user_sessions(user.username.as_deref().unwrap_or_default())
                .await?;
        }
        self.refresh_dynamic_groups().await;
        Ok(())
    }

    pub async fn delete_user(&self, id: &str) -> ServiceResult<()> {
        self.access.require_scope(OpenApiScope::UserWrite).await?;
        let Some(user) = self.store.find_by_id(id).await? else {
            return Err(OpenApiStatus::UserNotExist.into());
        };
        self.ensure_user_is_not_administrator(&user)?;
        self.ensure_user_is_allowed(&user).await?;
        self.store.soft_delete_user_with_relations(id).await?;
        self.session_terminator
            .terminate_user_sessions(user.username.as_deref().unwrap_or_default())
            .await?;
        self.refresh_dynamic_groups().await;
        Ok(())
    }

    async fn refresh_dynamic_groups(&self) {
        if let Err(error) = self.dynamic_groups.refresh_all().await {
            tracing::warn!(
                error = %error,
                "{}",
                Messages::get0("log.open_api.dynamic_group_refresh_failed")
            );
        }
    }

    pub async fn get_user_id_by_params(
        &self,
        external_id: Option<&str>,
        phone_number: Option<&str>,
        email: Option<&str>,
        username: Option<&str>,
    ) -> ServiceResult<String> {
        self.access.require_scope(OpenApiScope::UserRead).await?;
        let user = if external_id.is_some() {
            self.store
                .find_by_external_id(external_id.unwrap_or_default())
                .await?
        } else if phone_number.is_some() {
            self.store
                .find_by_phone(phone_number.unwrap_or_default())
                .await?
        } else if email.is_some() {
            self.store.find_by_email(email.unwrap_or_default()).await?
        } else if username.is_some() {
            self.store
                .find_by_username(username.unwrap_or_default())
                .await?
        } else {
            return Err(OpenApiStatus::InvalidParameter.into());
        };
        let Some(user) = user else {
            return Err(OpenApiStatus::UserNotExist.into());
        };
        self.ensure_user_is_not_administrator(&user)?;
        self.ensure_user_is_allowed(&user).await?;
        Ok(user.base.id.unwrap_or_default())
    }

    pub async fn user_param_check(
        &self,
        validity_type: CheckValidityType,
        value: &str,
        id: Option<&str>,
    ) -> ServiceResult<bool> {
        if value.is_empty() {
            return Ok(true);
        }
        let entity = if let Some(id) = id {
            self.store.find_by_id(id).await?.unwrap_or_default()
        } else {
            UserEntity::default()
        };
        match validity_type {
            CheckValidityType::Phone => {
                if let (Some(area_code), Some(phone)) = (&entity.phone_area_code, &entity.phone)
                    && value.replace('+', "") == format!("{area_code}{phone}")
                {
                    return Ok(true);
                }
                let national = get_phone_number(value)
                    .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?;
                let area_code = get_phone_area_code(value)
                    .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?;
                Ok(!self.store.exists_phone(&area_code, &national).await?)
            }
            CheckValidityType::Email => {
                if entity.email.as_deref() == Some(value) {
                    return Ok(true);
                }
                Ok(!self.store.exists_email(value).await?)
            }
            CheckValidityType::Username => {
                if entity.username.as_deref() == Some(value) {
                    return Ok(true);
                }
                Ok(!self.store.exists_username(value).await?)
            }
            CheckValidityType::Name | CheckValidityType::Code => Ok(false),
        }
    }

    fn ensure_user_is_not_administrator(&self, user: &UserEntity) -> ServiceResult<()> {
        if user
            .user_type
            .as_ref()
            .is_some_and(|user_type| user_type.is_admin())
        {
            return Err(OpenApiStatus::UserNotExist.into());
        }
        Ok(())
    }

    async fn ensure_user_is_allowed(&self, user: &UserEntity) -> ServiceResult<()> {
        if !self
            .access
            .is_user_allowed(user.base.id.as_deref().unwrap_or_default())
            .await?
        {
            return Err(OpenApiStatus::UserNotAllowed.into());
        }
        Ok(())
    }
}

pub fn merge_user_entity(target: &mut UserEntity, source: &UserEntity) {
    macro_rules! copy_if_some {
        ($($field:ident),+ $(,)?) => {
            $(
                if source.$field.is_some() {
                    target.$field = source.$field.clone();
                }
            )+
        };
    }
    copy_if_some!(
        username,
        user_type,
        password,
        email,
        phone,
        phone_area_code,
        full_name,
        nick_name,
        avatar,
        status,
        data_origin,
        identity_source_id,
        email_verified,
        phone_verified,
        auth_total,
        last_auth_ip,
        last_auth_time,
        lock_expired_time,
        need_change_password,
        expand,
        external_id,
        expire_date,
        last_update_password_time,
    );
    if source.base.remark.is_some() {
        target.base.remark = source.base.remark.clone();
    }
}

fn is_blank(value: Option<&str>) -> bool {
    value.is_none_or(|text| text.trim().is_empty())
}

pub fn requested_notice_channels(param: &UserCreateParam) -> Vec<MessageNoticeChannel> {
    match &param.password_initialize_config {
        Some(config) if config.notice_enabled() => {
            config.notice_channels.clone().unwrap_or_default()
        }
        _ => Vec::new(),
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::app::AppEntity;
    use brainid_support::repository::base::BaseEntity;
    use brainid_support::security::userdetails::UserType;

    use super::*;
    use crate::access_context::StaticAccessContext;
    use crate::api_models::user::PasswordInitializeConfig;

    struct FixedEncoder;

    impl PasswordEncoder for FixedEncoder {
        fn encode(&self, raw_password: &str) -> Result<String, String> {
            Ok(format!("encoded-{raw_password}"))
        }
    }

    struct AllowPolicy;

    #[async_trait]
    impl PasswordPolicy for AllowPolicy {
        async fn validate(&self, _user: &UserEntity, _password: &str) -> ServiceResult<()> {
            Ok(())
        }
    }

    struct DenyPolicy;

    #[async_trait]
    impl PasswordPolicy for DenyPolicy {
        async fn validate(&self, _user: &UserEntity, _password: &str) -> ServiceResult<()> {
            Err(ServiceError::PasswordPolicy)
        }
    }

    struct NoopDynamicGroupRefresher;

    #[async_trait]
    impl DynamicGroupRefresher for NoopDynamicGroupRefresher {
        async fn refresh_all(&self) -> Result<(), DynamicGroupError> {
            Ok(())
        }
    }

    struct NoopSessionTerminator;

    #[async_trait]
    impl UserSessionTerminator for NoopSessionTerminator {
        async fn terminate_user_sessions(&self, _username: &str) -> ServiceResult<()> {
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingSessionTerminator {
        usernames: Mutex<Vec<String>>,
        fail: bool,
    }

    #[async_trait]
    impl UserSessionTerminator for RecordingSessionTerminator {
        async fn terminate_user_sessions(&self, username: &str) -> ServiceResult<()> {
            self.usernames.lock().unwrap().push(username.to_string());
            if self.fail {
                return Err(ServiceError::Internal(
                    "session termination failed".to_string(),
                ));
            }
            Ok(())
        }
    }

    type NewUserValidationCall = (Option<String>, Option<String>, String);

    #[derive(Default)]
    struct RecordingPolicy {
        validate_calls: Mutex<Vec<Option<String>>>,
        new_user_calls: Mutex<Vec<NewUserValidationCall>>,
    }

    #[async_trait]
    impl PasswordPolicy for RecordingPolicy {
        async fn validate(&self, user: &UserEntity, _password: &str) -> ServiceResult<()> {
            self.validate_calls
                .lock()
                .unwrap()
                .push(user.base.id.clone());
            Ok(())
        }

        async fn validate_new_user(
            &self,
            organization_id: Option<&str>,
            user: &UserEntity,
            password: &str,
        ) -> ServiceResult<()> {
            self.new_user_calls.lock().unwrap().push((
                organization_id.map(str::to_string),
                user.base.id.clone(),
                password.to_string(),
            ));
            Ok(())
        }
    }

    #[derive(Default)]
    struct RecordingDynamicGroupRefresher {
        calls: Mutex<u32>,
        fail: bool,
    }

    impl RecordingDynamicGroupRefresher {
        fn calls(&self) -> u32 {
            *self.calls.lock().unwrap()
        }
    }

    #[async_trait]
    impl DynamicGroupRefresher for RecordingDynamicGroupRefresher {
        async fn refresh_all(&self) -> Result<(), DynamicGroupError> {
            *self.calls.lock().unwrap() += 1;
            if self.fail {
                return Err(DynamicGroupError::InvalidRule(
                    "invalid dynamic group rule".to_string(),
                ));
            }
            Ok(())
        }
    }

    fn app(scopes: &[&str]) -> AppEntity {
        AppEntity {
            base: BaseEntity {
                id: Some("app-1".to_string()),
                ..BaseEntity::default()
            },
            client_id: Some("client-1".to_string()),
            open_api_scopes: scopes.iter().map(|value| (*value).to_string()).collect(),
            open_api_organization_ids: vec!["org-1".to_string()],
            ..AppEntity::default()
        }
    }

    fn read_access() -> StaticAccessContext {
        StaticAccessContext::authenticated(app(&["user:read", "user:write"]))
            .with_allowed(&["org-1"])
    }

    #[derive(Default)]
    struct FakeState {
        users: Vec<UserEntity>,
        details: Vec<UserDetailEntity>,
        organizations: Vec<String>,
        members: Vec<(String, String)>,
        group_members: Vec<(String, String)>,
        inserted_users: Vec<UserEntity>,
        updated_users: Vec<UserEntity>,
        inserted_details: Vec<UserDetailEntity>,
        updated_details: Vec<UserDetailEntity>,
        status_updates: Vec<(String, UserStatus)>,
        deleted_users: Vec<String>,
        deleted_details: Vec<String>,
        deleted_members: Vec<String>,
        deleted_group_members: Vec<String>,
        list_query: Option<UserListQuery>,
        list_result: Option<Paged<UserRow>>,
        find_calls: Vec<String>,
        fail_atomic_write: bool,
        custom_field_definitions: Vec<CustomFieldDefinition>,
    }

    #[derive(Default)]
    struct FakeStore {
        state: Mutex<FakeState>,
    }

    #[async_trait]
    impl UserStore for FakeStore {
        async fn get_user_list(
            &self,
            query: &UserListQuery,
            _offset: i64,
            _limit: i64,
        ) -> Result<Paged<UserRow>, sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.list_query = Some(query.clone());
            Ok(state.list_result.clone().unwrap_or_else(|| Paged {
                items: Vec::new(),
                total: 0,
            }))
        }

        async fn find_by_id(&self, id: &str) -> Result<Option<UserEntity>, sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.find_calls.push(id.to_string());
            Ok(state
                .users
                .iter()
                .find(|user| user.base.id.as_deref() == Some(id))
                .cloned())
        }

        async fn find_by_external_id(
            &self,
            external_id: &str,
        ) -> Result<Option<UserEntity>, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .find(|user| user.external_id.as_deref() == Some(external_id))
                .cloned())
        }

        async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .find(|user| user.phone.as_deref() == Some(phone))
                .cloned())
        }

        async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .find(|user| user.email.as_deref() == Some(email))
                .cloned())
        }

        async fn find_by_username(
            &self,
            username: &str,
        ) -> Result<Option<UserEntity>, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .find(|user| user.username.as_deref() == Some(username))
                .cloned())
        }

        async fn find_detail_by_user_id(
            &self,
            user_id: &str,
        ) -> Result<Option<UserDetailEntity>, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .details
                .iter()
                .find(|detail| detail.user_id.as_deref() == Some(user_id))
                .cloned())
        }

        async fn organization_exists(&self, id: &str) -> Result<bool, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .organizations
                .iter()
                .any(|organization| organization == id))
        }

        async fn exists_phone(
            &self,
            phone_area_code: &str,
            phone: &str,
        ) -> Result<bool, sqlx::Error> {
            Ok(self.state.lock().unwrap().users.iter().any(|user| {
                user.phone.as_deref() == Some(phone)
                    && user.phone_area_code.as_deref() == Some(phone_area_code)
            }))
        }

        async fn exists_email(&self, email: &str) -> Result<bool, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .any(|user| user.email.as_deref() == Some(email)))
        }

        async fn exists_username(&self, username: &str) -> Result<bool, sqlx::Error> {
            Ok(self
                .state
                .lock()
                .unwrap()
                .users
                .iter()
                .any(|user| user.username.as_deref() == Some(username)))
        }

        async fn insert_user(&self, user: &UserEntity) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.inserted_users.push(user.clone());
            state.users.push(user.clone());
            Ok(())
        }

        async fn update_user(&self, user: &UserEntity) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.updated_users.push(user.clone());
            if let Some(existing) = state
                .users
                .iter_mut()
                .find(|existing| existing.base.id == user.base.id)
            {
                *existing = user.clone();
            }
            Ok(())
        }

        async fn update_status(&self, id: &str, status: UserStatus) -> Result<(), sqlx::Error> {
            self.state
                .lock()
                .unwrap()
                .status_updates
                .push((id.to_string(), status));
            Ok(())
        }

        async fn insert_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.inserted_details.push(detail.clone());
            state.details.push(detail.clone());
            Ok(())
        }

        async fn update_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.updated_details.push(detail.clone());
            if let Some(existing) = state
                .details
                .iter_mut()
                .find(|existing| existing.base.id == detail.base.id)
            {
                *existing = detail.clone();
            }
            Ok(())
        }

        async fn add_organization_member(
            &self,
            org_id: &str,
            user_id: &str,
        ) -> Result<(), sqlx::Error> {
            self.state
                .lock()
                .unwrap()
                .members
                .push((org_id.to_string(), user_id.to_string()));
            Ok(())
        }

        async fn create_user_with_detail_and_membership(
            &self,
            user: &UserEntity,
            detail: &UserDetailEntity,
            org_id: &str,
        ) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            if state.fail_atomic_write {
                return Err(sqlx::Error::RowNotFound);
            }
            state.inserted_users.push(user.clone());
            state.users.push(user.clone());
            state.inserted_details.push(detail.clone());
            state.details.push(detail.clone());
            state
                .members
                .push((org_id.to_string(), user.base.id.clone().unwrap_or_default()));
            Ok(())
        }

        async fn soft_delete_user(&self, id: &str) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.deleted_users.push(id.to_string());
            state
                .users
                .retain(|user| user.base.id.as_deref() != Some(id));
            Ok(())
        }

        async fn soft_delete_details_by_user_id(&self, user_id: &str) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.deleted_details.push(user_id.to_string());
            state
                .details
                .retain(|detail| detail.user_id.as_deref() != Some(user_id));
            Ok(())
        }

        async fn soft_delete_organization_members_by_user_id(
            &self,
            user_id: &str,
        ) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.deleted_members.push(user_id.to_string());
            state
                .members
                .retain(|(_, member_user)| member_user != user_id);
            Ok(())
        }

        async fn soft_delete_group_members_by_user_id(
            &self,
            user_id: &str,
        ) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            state.deleted_group_members.push(user_id.to_string());
            state
                .group_members
                .retain(|(_, member_user)| member_user != user_id);
            Ok(())
        }

        async fn soft_delete_user_with_relations(&self, id: &str) -> Result<(), sqlx::Error> {
            let mut state = self.state.lock().unwrap();
            if state.fail_atomic_write {
                return Err(sqlx::Error::RowNotFound);
            }
            state.deleted_users.push(id.to_string());
            state.deleted_details.push(id.to_string());
            state.deleted_members.push(id.to_string());
            state.deleted_group_members.push(id.to_string());
            state
                .users
                .retain(|user| user.base.id.as_deref() != Some(id));
            state
                .details
                .retain(|detail| detail.user_id.as_deref() != Some(id));
            state.members.retain(|(_, member_user)| member_user != id);
            state
                .group_members
                .retain(|(_, member_user)| member_user != id);
            Ok(())
        }

        async fn load_custom_field_definitions(
            &self,
            _scope: CustomFieldScope,
        ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error> {
            Ok(self.state.lock().unwrap().custom_field_definitions.clone())
        }
    }

    fn user(id: &str, user_type: UserType) -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            username: Some("alice".to_string()),
            user_type: Some(user_type),
            ..UserEntity::default()
        }
    }

    fn create_param(organization_id: &str, email: Option<&str>) -> UserCreateParam {
        UserCreateParam {
            organization_id: Some(organization_id.to_string()),
            username: Some("alice".to_string()),
            password: Some("Abcd1234!".to_string()),
            email: email.map(str::to_string),
            phone: None,
            full_name: Some("Alice".to_string()),
            nick_name: None,
            remark: None,
            expire_date: None,
            custom_fields: None,
            password_initialize_config: None,
        }
    }

    fn service<'a>(
        store: &'a FakeStore,
        access: &'a StaticAccessContext,
        encoder: &'a FixedEncoder,
        policy: &'a AllowPolicy,
    ) -> UserService<'a> {
        service_with_refresher(store, access, encoder, policy, &NoopDynamicGroupRefresher)
    }

    fn service_with_refresher<'a>(
        store: &'a FakeStore,
        access: &'a StaticAccessContext,
        encoder: &'a FixedEncoder,
        policy: &'a dyn PasswordPolicy,
        dynamic_groups: &'a dyn DynamicGroupRefresher,
    ) -> UserService<'a> {
        service_full(
            store,
            access,
            encoder,
            policy,
            dynamic_groups,
            &NoopSessionTerminator,
        )
    }

    fn service_full<'a>(
        store: &'a FakeStore,
        access: &'a StaticAccessContext,
        encoder: &'a FixedEncoder,
        policy: &'a dyn PasswordPolicy,
        dynamic_groups: &'a dyn DynamicGroupRefresher,
        session_terminator: &'a dyn UserSessionTerminator,
    ) -> UserService<'a> {
        UserService {
            store,
            access,
            password_encoder: encoder,
            password_policy: policy,
            dynamic_groups,
            session_terminator,
        }
    }

    #[tokio::test]
    async fn create_user_rejects_unknown_organization() {
        let store = FakeStore::default();
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service
            .create_user(&create_param("missing-org", Some("alice@example.com")))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::DepartmentNotExist
        ));
        assert!(store.state.lock().unwrap().inserted_users.is_empty());
    }

    #[tokio::test]
    async fn get_user_requires_user_read_scope() {
        let store = FakeStore::default();
        let access =
            StaticAccessContext::authenticated(app(&["user:write"])).with_allowed(&["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service.get_user("user-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        assert!(store.state.lock().unwrap().find_calls.is_empty());
    }

    #[tokio::test]
    async fn get_user_rejects_user_outside_allowed_organization() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["other"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service.get_user("user-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotAllowed
        ));
    }

    #[tokio::test]
    async fn get_user_still_rejects_administrator() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("admin-1", UserType::admin()));
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service.get_user("admin-1").await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
    }

    #[tokio::test]
    async fn get_user_list_forces_allowed_organization_scope() {
        let store = FakeStore::default();
        let access = read_access().with_allowed(&["org-1", "org-2"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let query = UserListQuery {
            include_administrator: Some(true),
            allowed_organization_ids: vec!["forged-org".to_string()],
            ..UserListQuery::default()
        };
        service
            .get_user_list(&PageModel::default(), query)
            .await
            .unwrap();
        let state = store.state.lock().unwrap();
        let captured = state.list_query.as_ref().unwrap();
        assert_eq!(captured.include_administrator, Some(false));
        let mut allowed = captured.allowed_organization_ids.clone();
        allowed.sort();
        assert_eq!(allowed, vec!["org-1".to_string(), "org-2".to_string()]);
    }

    #[tokio::test]
    async fn create_user_rejects_organization_outside_allowed_scope() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-other".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service
            .create_user(&create_param("org-other", Some("alice@example.com")))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::OrganizationNotAllowed
        ));
        assert!(store.state.lock().unwrap().inserted_users.is_empty());
    }

    #[tokio::test]
    async fn change_user_status_requires_user_write_scope() {
        let store = FakeStore::default();
        let access =
            StaticAccessContext::authenticated(app(&["user:read"])).with_allowed(&["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service
            .change_user_status("user-1", UserStatus::Enabled)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InsufficientScope
        ));
        assert!(store.state.lock().unwrap().find_calls.is_empty());
    }

    #[tokio::test]
    async fn create_user_hashes_password_and_creates_detail_and_membership() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-1".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let mut param = create_param("org-1", Some("alice@example.com"));
        param.phone = Some("+8613800138000".to_string());
        service.create_user(&param).await.unwrap();
        let state = store.state.lock().unwrap();
        let inserted = state.inserted_users[0].clone();
        let id = inserted.base.id.clone().unwrap();
        assert_eq!(inserted.password.as_deref(), Some("encoded-Abcd1234!"));
        assert_eq!(inserted.phone.as_deref(), Some("13800138000"));
        assert_eq!(inserted.phone_area_code.as_deref(), Some("86"));
        assert_eq!(inserted.status, Some(UserStatus::Enabled));
        assert_eq!(
            state.inserted_details[0].user_id.as_deref(),
            Some(id.as_str())
        );
        assert_eq!(state.members, vec![("org-1".to_string(), id)]);
    }

    #[tokio::test]
    async fn create_user_rejects_missing_mobile_and_email() {
        let store = FakeStore::default();
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service
            .create_user(&create_param("org-1", None))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::NoMobileOrEmail
        ));
    }

    #[tokio::test]
    async fn create_user_rejects_duplicate_phone_email_and_username() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.organizations.push("org-1".to_string());
            let mut existing = user("user-1", UserType::user());
            existing.email = Some("alice@example.com".to_string());
            existing.phone = Some("13800138000".to_string());
            existing.phone_area_code = Some("86".to_string());
            state.users.push(existing);
        }
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let mut param = create_param("org-1", Some("alice@example.com"));
        let error = service.create_user(&param).await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::EmailAlreadyExist
        ));
        param.email = None;
        param.phone = Some("+8613800138000".to_string());
        let error = service.create_user(&param).await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::MobileAlreadyExist
        ));
        param.phone = Some("+8613900139000".to_string());
        param.username = Some("alice".to_string());
        let error = service.create_user(&param).await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UsernameAlreadyExist
        ));
        assert!(store.state.lock().unwrap().inserted_users.is_empty());
    }

    #[tokio::test]
    async fn password_policy_failure_prevents_user_insert() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-1".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = DenyPolicy;
        let service = UserService {
            store: &store,
            access: &access,
            password_encoder: &encoder,
            password_policy: &policy,
            dynamic_groups: &NoopDynamicGroupRefresher,
            session_terminator: &NoopSessionTerminator,
        };
        let error = service
            .create_user(&create_param("org-1", Some("alice@example.com")))
            .await
            .unwrap_err();
        assert!(matches!(error, ServiceError::PasswordPolicy));
        assert!(store.state.lock().unwrap().inserted_users.is_empty());
    }

    #[tokio::test]
    async fn get_user_formats_phone_with_area_code() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            let mut existing = user("user-1", UserType::user());
            existing.phone = Some("13800138000".to_string());
            existing.phone_area_code = Some("86".to_string());
            state.users.push(existing);
            state.details.push(UserDetailEntity {
                user_id: Some("user-1".to_string()),
                id_card: Some("id-card".to_string()),
                address: Some("address".to_string()),
                ..UserDetailEntity::default()
            });
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let result = service.get_user("user-1").await.unwrap().unwrap();
        assert_eq!(result.phone.as_deref(), Some("+8613800138000"));
        assert_eq!(result.id_card.as_deref(), Some("id-card"));
        assert_eq!(result.address.as_deref(), Some("address"));
    }

    #[tokio::test]
    async fn get_user_returns_none_when_missing() {
        let store = FakeStore::default();
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        assert!(service.get_user("missing").await.unwrap().is_none());
    }

    #[tokio::test]
    async fn update_user_reenables_expired_locked_account_with_future_expiry() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            let mut existing = user("user-1", UserType::user());
            existing.status = Some(UserStatus::ExpiredLocked);
            state.users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let param = UserUpdateParam {
            id: Some("user-1".to_string()),
            full_name: Some("New Name".to_string()),
            expire_date: chrono::NaiveDate::from_ymd_opt(2110, 1, 1),
            id_card: Some("id-card".to_string()),
            ..UserUpdateParam::default()
        };
        service.update_user(&param).await.unwrap();
        let state = store.state.lock().unwrap();
        let updated = &state.updated_users[0];
        assert_eq!(updated.status, Some(UserStatus::Enabled));
        assert_eq!(updated.full_name.as_deref(), Some("New Name"));
        assert_eq!(state.inserted_details.len(), 1);
        assert_eq!(
            state.inserted_details[0].id_card.as_deref(),
            Some("id-card")
        );
    }

    #[tokio::test]
    async fn get_user_id_by_params_resolves_priority_and_rejects_missing_parameters() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            let mut existing = user("user-1", UserType::user());
            existing.external_id = Some("ext-1".to_string());
            existing.email = Some("alice@example.com".to_string());
            existing.phone = Some("13800138000".to_string());
            state.users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        assert_eq!(
            service
                .get_user_id_by_params(Some("ext-1"), Some("wrong"), Some("wrong"), Some("wrong"))
                .await
                .unwrap(),
            "user-1"
        );
        assert_eq!(
            service
                .get_user_id_by_params(None, None, None, Some("alice"))
                .await
                .unwrap(),
            "user-1"
        );
        let error = service
            .get_user_id_by_params(None, None, None, None)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::InvalidParameter
        ));
        let error = service
            .get_user_id_by_params(Some("missing"), None, None, None)
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
    }

    #[tokio::test]
    async fn delete_user_soft_deletes_all_related_rows() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.users.push(user("user-1", UserType::user()));
            state
                .members
                .push(("org-1".to_string(), "user-1".to_string()));
            state
                .group_members
                .push(("group-1".to_string(), "user-1".to_string()));
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        service.delete_user("user-1").await.unwrap();
        let state = store.state.lock().unwrap();
        assert_eq!(state.deleted_users.as_slice(), &["user-1"]);
        assert_eq!(state.deleted_details.as_slice(), &["user-1"]);
        assert_eq!(state.deleted_members.as_slice(), &["user-1"]);
        assert_eq!(state.deleted_group_members.as_slice(), &["user-1"]);
    }

    #[tokio::test]
    async fn create_user_failure_leaves_no_partial_rows() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.organizations.push("org-1".to_string());
            state.fail_atomic_write = true;
        }
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service
            .create_user(&create_param("org-1", Some("alice@example.com")))
            .await
            .unwrap_err();
        assert!(matches!(error, ServiceError::Internal(_)));
        let state = store.state.lock().unwrap();
        assert!(state.inserted_users.is_empty());
        assert!(state.inserted_details.is_empty());
        assert!(state.members.is_empty());
    }

    #[tokio::test]
    async fn delete_user_failure_leaves_related_rows_untouched() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.users.push(user("user-1", UserType::user()));
            state
                .members
                .push(("org-1".to_string(), "user-1".to_string()));
            state.fail_atomic_write = true;
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let error = service.delete_user("user-1").await.unwrap_err();
        assert!(matches!(error, ServiceError::Internal(_)));
        let state = store.state.lock().unwrap();
        assert!(state.deleted_users.is_empty());
        assert!(state.deleted_details.is_empty());
        assert!(state.deleted_members.is_empty());
        assert!(state.deleted_group_members.is_empty());
        assert_eq!(state.users.len(), 1);
    }

    #[tokio::test]
    async fn change_user_status_updates_existing_non_admin_user() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        service
            .change_user_status("user-1", UserStatus::Disabled)
            .await
            .unwrap();
        assert_eq!(
            store.state.lock().unwrap().status_updates,
            vec![("user-1".to_string(), UserStatus::Disabled)]
        );
    }

    #[tokio::test]
    async fn user_param_check_allows_unchanged_phone_and_reports_duplicates() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            let mut existing = user("user-1", UserType::user());
            existing.phone = Some("13800138000".to_string());
            existing.phone_area_code = Some("86".to_string());
            existing.email = Some("alice@example.com".to_string());
            state.users.push(existing);
        }
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        assert!(
            service
                .user_param_check(CheckValidityType::Phone, "+8613800138000", Some("user-1"))
                .await
                .unwrap()
        );
        assert!(
            !service
                .user_param_check(CheckValidityType::Phone, "+8613800138000", None)
                .await
                .unwrap()
        );
        assert!(
            service
                .user_param_check(
                    CheckValidityType::Email,
                    "alice@example.com",
                    Some("user-1")
                )
                .await
                .unwrap()
        );
        assert!(
            !service
                .user_param_check(CheckValidityType::Email, "alice@example.com", None)
                .await
                .unwrap()
        );
        assert!(
            service
                .user_param_check(CheckValidityType::Phone, "", None)
                .await
                .unwrap()
        );
    }

    #[test]
    fn requested_notice_channels_require_the_enabled_flag() {
        let mut param = create_param("org-1", Some("alice@example.com"));
        param.password_initialize_config = Some(PasswordInitializeConfig {
            enable_notice: Some(false),
            notice_channels: Some(vec![MessageNoticeChannel::Mail]),
        });
        assert!(requested_notice_channels(&param).is_empty());
        param.password_initialize_config = Some(PasswordInitializeConfig {
            enable_notice: Some(true),
            notice_channels: Some(vec![MessageNoticeChannel::Mail, MessageNoticeChannel::Sms]),
        });
        assert_eq!(
            requested_notice_channels(&param),
            vec![MessageNoticeChannel::Mail, MessageNoticeChannel::Sms]
        );
    }

    #[tokio::test]
    async fn successful_create_user_refreshes_dynamic_groups() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-1".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher::default();
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        service
            .create_user(&create_param("org-1", Some("alice@example.com")))
            .await
            .unwrap();
        assert_eq!(refresher.calls(), 1);
    }

    #[tokio::test]
    async fn successful_update_user_refreshes_dynamic_groups() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher::default();
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        let param = UserUpdateParam {
            id: Some("user-1".to_string()),
            full_name: Some("New Name".to_string()),
            ..UserUpdateParam::default()
        };
        service.update_user(&param).await.unwrap();
        assert_eq!(refresher.calls(), 1);
    }

    #[tokio::test]
    async fn successful_delete_user_refreshes_dynamic_groups() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher::default();
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        service.delete_user("user-1").await.unwrap();
        assert_eq!(refresher.calls(), 1);
    }

    #[tokio::test]
    async fn successful_user_status_change_refreshes_dynamic_groups() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher::default();
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        service
            .change_user_status("user-1", UserStatus::Disabled)
            .await
            .unwrap();
        assert_eq!(refresher.calls(), 1);
    }

    #[tokio::test]
    async fn failed_user_write_does_not_refresh_dynamic_groups() {
        let store = FakeStore::default();
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher::default();
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        let error = service
            .create_user(&create_param("org-1", None))
            .await
            .unwrap_err();
        assert!(matches!(
            error,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::NoMobileOrEmail
        ));
        assert_eq!(refresher.calls(), 0);
    }

    #[tokio::test]
    async fn create_user_validates_and_persists_custom_fields() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.organizations.push("org-1".to_string());
            state.custom_field_definitions = vec![CustomFieldDefinition {
                key: "employee_no".to_string(),
                label: "Employee number".to_string(),
                field_type: brainid_communal::enums::account::CustomFieldType::Text,
                required: true,
                options: Vec::new(),
                enabled: true,
            }];
        }
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let mut param = create_param("org-1", Some("alice@example.com"));
        param.custom_fields = Some(
            serde_json::json!({"employee_no": "E-1"})
                .as_object()
                .unwrap()
                .clone(),
        );
        service.create_user(&param).await.unwrap();
        let state = store.state.lock().unwrap();
        let expand = state.inserted_users[0].expand.as_deref();
        assert_eq!(
            brainid_core::custom_field::parse_custom_fields(expand).get("employee_no"),
            Some(&serde_json::json!("E-1"))
        );
    }

    #[tokio::test]
    async fn update_user_merges_custom_fields_and_rejects_unknown_keys() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            let mut existing = user("user-1", UserType::user());
            existing.expand = Some(r#"{"legacy":"keep"}"#.to_string());
            state.users.push(existing);
            state.custom_field_definitions = vec![CustomFieldDefinition {
                key: "employee_no".to_string(),
                label: "Employee number".to_string(),
                field_type: brainid_communal::enums::account::CustomFieldType::Text,
                required: false,
                options: Vec::new(),
                enabled: true,
            }];
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let service = service(&store, &access, &encoder, &policy);
        let invalid = UserUpdateParam {
            id: Some("user-1".to_string()),
            full_name: Some("Alice".to_string()),
            custom_fields: Some(
                serde_json::json!({"unknown": "x"})
                    .as_object()
                    .unwrap()
                    .clone(),
            ),
            ..UserUpdateParam::default()
        };
        let error = service.update_user(&invalid).await.unwrap_err();
        assert!(matches!(
            error,
            ServiceError::Validation(violations)
                if violations.len() == 1
                    && violations[0].message_key() == "validation.open_api.custom_fields_invalid"
        ));
        let valid = UserUpdateParam {
            id: Some("user-1".to_string()),
            full_name: Some("Alice".to_string()),
            custom_fields: Some(
                serde_json::json!({"employee_no": "E-2"})
                    .as_object()
                    .unwrap()
                    .clone(),
            ),
            ..UserUpdateParam::default()
        };
        service.update_user(&valid).await.unwrap();
        let state = store.state.lock().unwrap();
        let fields = brainid_core::custom_field::parse_custom_fields(
            state.updated_users[0].expand.as_deref(),
        );
        assert_eq!(fields.get("legacy"), Some(&serde_json::json!("keep")));
        assert_eq!(fields.get("employee_no"), Some(&serde_json::json!("E-2")));
    }

    #[tokio::test]
    async fn dynamic_group_refresh_failure_does_not_fail_a_successful_user_write() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-1".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let refresher = RecordingDynamicGroupRefresher {
            fail: true,
            ..RecordingDynamicGroupRefresher::default()
        };
        let service = service_with_refresher(&store, &access, &encoder, &policy, &refresher);
        service
            .create_user(&create_param("org-1", Some("alice@example.com")))
            .await
            .unwrap();
        assert_eq!(refresher.calls(), 1);
    }

    #[tokio::test]
    async fn change_user_status_disabled_terminates_user_sessions() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        service
            .change_user_status("user-1", UserStatus::Disabled)
            .await
            .unwrap();

        assert_eq!(
            terminator.usernames.lock().unwrap().as_slice(),
            &["alice".to_string()]
        );
    }

    #[tokio::test]
    async fn change_user_status_enabled_does_not_terminate_user_sessions() {
        let store = FakeStore::default();
        {
            let mut existing = user("user-1", UserType::user());
            existing.status = Some(UserStatus::Disabled);
            store.state.lock().unwrap().users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        service
            .change_user_status("user-1", UserStatus::Enabled)
            .await
            .unwrap();

        assert!(terminator.usernames.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn update_user_disabling_enabled_user_terminates_user_sessions() {
        let store = FakeStore::default();
        {
            let mut existing = user("user-1", UserType::user());
            existing.status = Some(UserStatus::Enabled);
            store.state.lock().unwrap().users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        let disable = UserUpdateParam {
            id: Some("user-1".to_string()),
            status: Some(UserStatus::Disabled),
            ..UserUpdateParam::default()
        };
        service.update_user(&disable).await.unwrap();
        assert_eq!(
            terminator.usernames.lock().unwrap().as_slice(),
            &["alice".to_string()]
        );

        // Already disabled: keeping Disabled must not terminate again.
        service.update_user(&disable).await.unwrap();
        assert_eq!(terminator.usernames.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn update_user_non_disabling_update_does_not_terminate_user_sessions() {
        let store = FakeStore::default();
        {
            let mut existing = user("user-1", UserType::user());
            existing.status = Some(UserStatus::Enabled);
            store.state.lock().unwrap().users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        let update = UserUpdateParam {
            id: Some("user-1".to_string()),
            full_name: Some("Updated Name".to_string()),
            ..UserUpdateParam::default()
        };
        service.update_user(&update).await.unwrap();

        assert!(terminator.usernames.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn delete_user_terminates_user_sessions() {
        let store = FakeStore::default();
        {
            let mut existing = user("user-1", UserType::user());
            existing.username = Some("deleted.user".to_string());
            store.state.lock().unwrap().users.push(existing);
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        service.delete_user("user-1").await.unwrap();

        assert_eq!(
            terminator.usernames.lock().unwrap().as_slice(),
            &["deleted.user".to_string()]
        );
    }

    #[tokio::test]
    async fn out_of_scope_and_admin_targets_never_trigger_session_termination() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.users.push(user("user-1", UserType::user()));
            state.users.push(user("admin-1", UserType::admin()));
        }
        let access = read_access().with_user_organizations("user-1", &["other-org"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        let status_out_of_scope = service
            .change_user_status("user-1", UserStatus::Disabled)
            .await
            .unwrap_err();
        assert!(matches!(
            status_out_of_scope,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotAllowed
        ));
        let delete_out_of_scope = service.delete_user("user-1").await.unwrap_err();
        assert!(matches!(
            delete_out_of_scope,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotAllowed
        ));
        let update_out_of_scope = service
            .update_user(&UserUpdateParam {
                id: Some("user-1".to_string()),
                status: Some(UserStatus::Disabled),
                ..UserUpdateParam::default()
            })
            .await
            .unwrap_err();
        assert!(matches!(
            update_out_of_scope,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotAllowed
        ));

        // Admins stay hidden even when organization scope is widened.
        let admin_access = StaticAccessContext::authenticated(app(&["user:read", "user:write"]));
        let admin_service = service_full(
            &store,
            &admin_access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );
        let admin_status = admin_service
            .change_user_status("admin-1", UserStatus::Disabled)
            .await
            .unwrap_err();
        assert!(matches!(
            admin_status,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
        let admin_delete = admin_service.delete_user("admin-1").await.unwrap_err();
        assert!(matches!(
            admin_delete,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));
        let admin_update = admin_service
            .update_user(&UserUpdateParam {
                id: Some("admin-1".to_string()),
                status: Some(UserStatus::Disabled),
                ..UserUpdateParam::default()
            })
            .await
            .unwrap_err();
        assert!(matches!(
            admin_update,
            ServiceError::OpenApi(exception) if exception.status() == OpenApiStatus::UserNotExist
        ));

        assert!(terminator.usernames.lock().unwrap().is_empty());
        assert!(
            store.state.lock().unwrap().status_updates.is_empty(),
            "status must not change when scope check rejects"
        );
    }

    #[tokio::test]
    async fn failed_soft_delete_does_not_trigger_session_termination() {
        let store = FakeStore::default();
        {
            let mut state = store.state.lock().unwrap();
            state.users.push(user("user-1", UserType::user()));
            state.fail_atomic_write = true;
        }
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator::default();
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        let error = service.delete_user("user-1").await.unwrap_err();
        assert!(matches!(error, ServiceError::Internal(_)));
        assert!(terminator.usernames.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn session_termination_failure_propagates_after_status_update() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .users
            .push(user("user-1", UserType::user()));
        let access = read_access().with_user_organizations("user-1", &["org-1"]);
        let encoder = FixedEncoder;
        let policy = AllowPolicy;
        let terminator = RecordingSessionTerminator {
            fail: true,
            ..RecordingSessionTerminator::default()
        };
        let service = service_full(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
            &terminator,
        );

        let error = service
            .change_user_status("user-1", UserStatus::Disabled)
            .await
            .unwrap_err();
        assert!(matches!(error, ServiceError::Internal(_)));
        assert_eq!(
            terminator.usernames.lock().unwrap().as_slice(),
            &["alice".to_string()]
        );
    }

    #[tokio::test]
    async fn create_user_validates_password_with_target_organization_membership() {
        let store = FakeStore::default();
        store
            .state
            .lock()
            .unwrap()
            .organizations
            .push("org-1".to_string());
        let access = read_access();
        let encoder = FixedEncoder;
        let policy = RecordingPolicy::default();
        let service = service_with_refresher(
            &store,
            &access,
            &encoder,
            &policy,
            &NoopDynamicGroupRefresher,
        );

        service
            .create_user(&create_param("org-1", Some("alice@example.com")))
            .await
            .unwrap();

        assert!(policy.validate_calls.lock().unwrap().is_empty());
        assert_eq!(
            policy.new_user_calls.lock().unwrap().as_slice(),
            &[(Some("org-1".to_string()), None, "Abcd1234!".to_string())]
        );
    }
}
