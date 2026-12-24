use std::sync::Arc;

use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::entity::identitysource::IdentitySourceEntity;
use brainid_communal::entity::identitysource::config::StrategyConfig;
use brainid_communal::enums::MailType;
use brainid_communal::enums::UserStatus;
use brainid_communal::enums::ViewContentType;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_core::message::mail::MailPublisher;
use brainid_core::message::{MessageParameters, msg_variable};
use brainid_identity_source_all::brainid_identity_source_core::domain::User;
use brainid_identity_source_all::brainid_identity_source_core::exception::identity_source_not_exist_exception;
use brainid_support::constant::SYSTEM_DEFAULT_USER_NAME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::password::PasswordGenerator;
use brainid_support::security::userdetails::{DataOrigin, UserType};
use chrono::NaiveDate;
use uuid::Uuid;

use crate::password::PasswordEncoder;
use crate::repository::{
    IdentitySourceRepository, IdentitySourceSyncHistoryRepository,
    IdentitySourceSyncRecordRepository,
};
use crate::session::UserSessionTerminator;
use crate::storage::{AvatarFetcher, Storage};
use crate::transaction::TransactionManager;

#[derive(Clone)]
pub struct ProcessorDependencies {
    pub mail_publisher: Arc<dyn MailPublisher>,
    pub password_encoder: Arc<dyn PasswordEncoder>,
    pub password_generator: Arc<dyn PasswordGenerator + Send + Sync>,
    pub transaction_manager: Arc<dyn TransactionManager>,
    pub identity_source_repository: Arc<dyn IdentitySourceRepository>,
    pub sync_history_repository: Arc<dyn IdentitySourceSyncHistoryRepository>,
    pub sync_record_repository: Arc<dyn IdentitySourceSyncRecordRepository>,
    pub storage: Arc<dyn Storage>,
    pub avatar_fetcher: Arc<dyn AvatarFetcher>,
    pub session_terminators: Vec<Arc<dyn UserSessionTerminator>>,
}

#[derive(Clone)]
pub struct IdentitySourcePostProcessorBase {
    pub(crate) password_encoder: Arc<dyn PasswordEncoder>,
    pub(crate) password_generator: Arc<dyn PasswordGenerator + Send + Sync>,
    pub(crate) mail_publisher: Arc<dyn MailPublisher>,
    pub(crate) storage: Arc<dyn Storage>,
    pub(crate) avatar_fetcher: Arc<dyn AvatarFetcher>,
    pub(crate) transaction_manager: Arc<dyn TransactionManager>,
    pub(crate) identity_source_repository: Arc<dyn IdentitySourceRepository>,
    pub(crate) sync_history_repository: Arc<dyn IdentitySourceSyncHistoryRepository>,
    pub(crate) sync_record_repository: Arc<dyn IdentitySourceSyncRecordRepository>,
    pub(crate) session_terminators: Vec<Arc<dyn UserSessionTerminator>>,
}

impl IdentitySourcePostProcessorBase {
    pub fn new(dependencies: ProcessorDependencies) -> Self {
        Self {
            password_encoder: dependencies.password_encoder,
            password_generator: dependencies.password_generator,
            mail_publisher: dependencies.mail_publisher,
            storage: dependencies.storage,
            avatar_fetcher: dependencies.avatar_fetcher,
            transaction_manager: dependencies.transaction_manager,
            identity_source_repository: dependencies.identity_source_repository,
            sync_history_repository: dependencies.sync_history_repository,
            sync_record_repository: dependencies.sync_record_repository,
            session_terminators: dependencies.session_terminators,
        }
    }

    pub fn equals_user(&self, user: &User, entity: &UserEntity, identity_source_id: &str) -> bool {
        let Some(detail) = user.user_detail.as_ref() else {
            return false;
        };
        let entity_email = entity.email.as_deref().filter(|value| !is_blank(value));
        let user_email = user.email.as_deref().filter(|value| !is_blank(value));
        let entity_phone = entity.phone.as_deref().filter(|value| !is_blank(value));
        let user_phone = user.phone.as_deref().filter(|value| !is_blank(value));
        entity.external_id.as_deref() == Some(user.user_id.as_str())
            && entity.identity_source_id.as_deref() == Some(identity_source_id)
            && entity.phone_area_code == user.phone_area_code
            && entity_email == user_email
            && entity_phone == user_phone
            && (entity.status == Some(UserStatus::Enabled)) == user.active.unwrap_or(false)
            && entity.full_name == detail.name
            && entity.nick_name == detail.nick_name
            && entity.email_verified.unwrap_or(false)
                == user.email.as_deref().is_some_and(|value| !is_blank(value))
            && entity.phone_verified.unwrap_or(false)
                == user.phone.as_deref().is_some_and(|value| !is_blank(value))
    }

    pub async fn set_update_user(
        &self,
        user: &User,
        entity: &mut UserEntity,
        identity_source: &IdentitySourceEntity,
    ) {
        if entity.avatar.as_deref().is_none_or(str::is_empty)
            && let Some(avatar) = user.avatar.as_deref().filter(|value| !value.is_empty())
            && let Err(error) = self.convert_avatar(avatar, entity).await
        {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.avatar_sync_failed_on_update",
                    &[user.user_id.clone(), error.description().to_string()]
                )
            );
        }
        let strategy_user = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.user.as_ref());
        let enabled = strategy_user
            .map(|config| config.enabled == Some(true))
            .unwrap_or(false);
        entity.status = Some(if enabled || user.active.unwrap_or(false) {
            UserStatus::Enabled
        } else {
            UserStatus::Disabled
        });
        let phone = user.phone.clone().filter(|value| !value.is_empty());
        let email = user.email.clone().filter(|value| !value.is_empty());
        entity.phone_verified = Some(phone.is_some());
        entity.email_verified = Some(email.is_some());
        entity.phone = phone;
        entity.email = email;
        entity.phone_area_code = user.phone_area_code.clone();
        if let Some(detail) = user.user_detail.as_ref() {
            entity.nick_name = detail.nick_name.clone();
            entity.full_name = detail.name.clone();
        } else {
            entity.nick_name = None;
            entity.full_name = None;
        }
        entity.identity_source_id = identity_source.base.id.clone();
    }

    pub async fn third_party_user_to_user_entity(
        &self,
        user: &User,
        identity_source: &IdentitySourceEntity,
    ) -> Result<UserEntity, BrainIdException> {
        let data_origin = Self::get_data_origin(identity_source.provider)?;
        let strategy_user = identity_source
            .strategy_config
            .as_ref()
            .and_then(|config| config.user.as_ref());
        let enabled = strategy_user.is_some_and(|config| config.enabled == Some(true));
        let default_password = strategy_user
            .and_then(|config| config.default_password.as_deref())
            .filter(|value| !is_blank(value))
            .map(str::to_string)
            .unwrap_or_else(|| self.password_generator.generate_password());
        let mut entity = UserEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some(Uuid::new_v4().to_string()),
                create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                create_time: Some(chrono::Local::now().naive_local()),
                update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                update_time: Some(chrono::Local::now().naive_local()),
                ..Default::default()
            },
            external_id: Some(user.user_id.clone()),
            ..Default::default()
        };
        if let Some(avatar) = user.avatar.as_deref().filter(|value| !value.is_empty())
            && let Err(error) = self.convert_avatar(avatar, &mut entity).await
        {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.avatar_sync_failed_on_create",
                    &[user.user_id.clone(), error.description().to_string()]
                )
            );
        }
        let email = user.email.clone().filter(|value| !value.is_empty());
        let phone = user.phone.clone().filter(|value| !value.is_empty());
        entity.email_verified = Some(email.is_some());
        entity.phone_verified = Some(phone.is_some());
        entity.email = email;
        entity.phone = phone;
        entity.full_name = user
            .user_detail
            .as_ref()
            .and_then(|detail| detail.name.clone());
        entity.nick_name = user
            .user_detail
            .as_ref()
            .and_then(|detail| detail.nick_name.clone());
        entity.expire_date = NaiveDate::from_ymd_opt(2116, 12, 31);
        entity.phone_area_code = user.phone_area_code.clone();
        entity.status = Some(if enabled || user.active.unwrap_or(false) {
            UserStatus::Enabled
        } else {
            UserStatus::Disabled
        });
        entity.username = Some(user.user_id.clone());
        entity.user_type = Some(UserType::user());
        entity.data_origin = Some(data_origin.get_type().to_string());
        entity.identity_source_id = identity_source.base.id.clone();
        entity.password = Some(self.password_encoder.encode(&default_password)?);
        entity.password_plain_text = Some(default_password);
        Ok(entity)
    }

    async fn convert_avatar(
        &self,
        avatar: &str,
        entity: &mut UserEntity,
    ) -> Result<(), BrainIdException> {
        let downloaded = self.avatar_fetcher.fetch(avatar).await?;
        let suffix = ViewContentType::suffix_for_content_type(&downloaded.content_type);
        let file_name = format!("{}.{suffix}", avatar_file_base_name(avatar));
        let path = self.storage.upload(&file_name, &downloaded.content).await?;
        entity.avatar = Some(path);
        Ok(())
    }

    pub fn create_organization_member(
        &self,
        create_set: &mut Vec<OrganizationMemberEntity>,
        current_user: &UserEntity,
        organization: &OrganizationEntity,
    ) {
        let entity = OrganizationMemberEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some(Uuid::new_v4().to_string()),
                create_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                create_time: Some(chrono::Local::now().naive_local()),
                update_by: Some(SYSTEM_DEFAULT_USER_NAME.to_string()),
                update_time: Some(chrono::Local::now().naive_local()),
                ..Default::default()
            },
            org_id: organization.base.id.clone(),
            user_id: current_user.base.id.clone(),
        };
        create_set.push(entity);
    }

    pub async fn get_identity_source(
        &self,
        id: &str,
    ) -> Result<IdentitySourceEntity, BrainIdException> {
        match self.identity_source_repository.find_by_id(id).await? {
            Some(entity) => Ok(entity),
            None => Err(identity_source_not_exist_exception()),
        }
    }

    pub async fn get_strategy_config(&self, id: &str) -> Result<StrategyConfig, BrainIdException> {
        let entity = self.get_identity_source(id).await?;
        Ok(entity.strategy_config.unwrap_or_default())
    }

    pub fn get_root_external_id(
        provider: Option<IdentitySourceProvider>,
    ) -> Result<&'static str, BrainIdException> {
        match provider {
            Some(IdentitySourceProvider::Dingtalk) => Ok("1"),
            Some(IdentitySourceProvider::Feishu) => Ok("0"),
            None => Err(identity_source_not_exist_exception()),
        }
    }

    pub fn get_data_origin(
        provider: Option<IdentitySourceProvider>,
    ) -> Result<DataOrigin, BrainIdException> {
        match provider {
            Some(IdentitySourceProvider::Dingtalk) => Ok(DataOrigin::DingTalk),
            Some(IdentitySourceProvider::Feishu) => Ok(DataOrigin::FeiShu),
            None => Err(identity_source_not_exist_exception()),
        }
    }

    pub async fn publish_message(&self, users: &[UserEntity]) {
        if let Err(error) = self.publish_messages(users).await {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.welcome_email_failed",
                    &[error.description().to_string()]
                )
            );
        }
    }

    async fn publish_messages(&self, users: &[UserEntity]) -> Result<(), BrainIdException> {
        for user in users {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.synchronizer.user.welcome_email_sending",
                    &[
                        user.username.clone().unwrap_or_else(|| "null".to_string()),
                        user.email.clone().unwrap_or_else(|| "null".to_string()),
                        user.phone.clone().unwrap_or_else(|| "null".to_string()),
                    ]
                )
            );
            if let Some(email) = user.email.as_deref().filter(|value| !value.is_empty()) {
                let mut parameters = MessageParameters::new();
                parameters.insert(
                    msg_variable::PASSWORD.to_string(),
                    user.password_plain_text.clone().unwrap_or_default(),
                );
                self.mail_publisher
                    .publish(MailType::ResetPasswordConfirm, email, parameters)
                    .map_err(|error| BrainIdException::new(error.to_string()))?;
            }
        }
        Ok(())
    }

    pub(crate) async fn terminate_sessions(
        &self,
        username: Option<&str>,
    ) -> Result<(), BrainIdException> {
        let Some(username) = username.filter(|value| !is_blank(value)) else {
            return Ok(());
        };
        for terminator in &self.session_terminators {
            terminator.terminate_user_sessions(username).await?;
        }
        Ok(())
    }

    pub(crate) fn root_external_id(
        &self,
        identity_source: &IdentitySourceEntity,
    ) -> Result<&'static str, BrainIdException> {
        Self::get_root_external_id(identity_source.provider)
    }

    pub(crate) fn data_origin(
        &self,
        identity_source: &IdentitySourceEntity,
    ) -> Result<DataOrigin, BrainIdException> {
        Self::get_data_origin(identity_source.provider)
    }
}

pub(crate) fn is_blank(value: &str) -> bool {
    value.trim().is_empty()
}

pub(crate) fn log_safe_user(user: &UserEntity) -> String {
    serde_json::json!({
        "id": user.base.id,
        "username": user.username,
        "externalId": user.external_id,
        "identitySourceId": user.identity_source_id,
        "status": user.status,
        "userType": user.user_type,
        "dataOrigin": user.data_origin,
    })
    .to_string()
}

fn avatar_file_base_name(avatar: &str) -> String {
    let file_name = avatar.rsplit(['/', '\\']).next().unwrap_or(avatar);
    match file_name.rfind('.') {
        Some(index) => file_name[..index].to_string(),
        None => file_name.to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_communal::enums::identitysource::IdentitySourceProvider;
    use brainid_identity_source_all::brainid_identity_source_core::domain::UserDetail;
    use brainid_support::constant::SYSTEM_DEFAULT_USER_NAME;

    use brainid_support::repository::base::BaseEntity;

    use crate::test_support::{
        FailingAvatarFetcher, TestServices, TestStore, organization, test_source,
    };

    fn user() -> User {
        User {
            user_id: "feishu-user-id".to_string(),
            active: Some(true),
            user_detail: Some(UserDetail {
                name: Some("刘城霖".to_string()),
                nick_name: Some("城霖".to_string()),
            }),
            ..Default::default()
        }
    }

    fn source() -> IdentitySourceEntity {
        let mut source = test_source("source-id", IdentitySourceProvider::Feishu);
        source.strategy_config.as_mut().unwrap().organization = None;
        source
    }

    #[tokio::test]
    async fn marks_email_and_phone_from_the_identity_source_as_verified() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        let mut user = user();
        user.email = Some("user@example.com".to_string());
        user.phone = Some("19144734743".to_string());
        user.phone_area_code = Some("86".to_string());

        let entity = base
            .third_party_user_to_user_entity(&user, &source())
            .await
            .unwrap();

        assert_eq!(entity.email_verified, Some(true));
        assert_eq!(entity.phone_verified, Some(true));
        assert_eq!(entity.email.as_deref(), Some("user@example.com"));
        assert_eq!(entity.phone.as_deref(), Some("19144734743"));
        assert_eq!(entity.phone_area_code.as_deref(), Some("86"));
        assert_eq!(entity.full_name.as_deref(), Some("刘城霖"));
        assert_eq!(entity.nick_name.as_deref(), Some("城霖"));
        assert_eq!(entity.external_id.as_deref(), Some("feishu-user-id"));
        assert_eq!(entity.username.as_deref(), Some("feishu-user-id"));
        assert_eq!(entity.data_origin.as_deref(), Some("feishu"));
        assert_eq!(entity.user_type, Some(UserType::user()));
        assert_eq!(entity.status, Some(UserStatus::Enabled));
        assert_eq!(entity.password_plain_text.as_deref(), Some("welcome"));
        assert_eq!(entity.password.as_deref(), Some("encoded:welcome"));
        assert_eq!(entity.expire_date, NaiveDate::from_ymd_opt(2116, 12, 31));
        assert!(entity.base.id.is_some());
        assert_eq!(
            entity.base.create_by.as_deref(),
            Some(SYSTEM_DEFAULT_USER_NAME)
        );
        assert_eq!(
            services.encoder.passwords.lock().unwrap().clone(),
            vec!["welcome".to_string()]
        );
    }

    #[tokio::test]
    async fn updating_an_imported_user_verifies_contact_fields_and_clears_removed_values() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        let mut entity = UserEntity {
            avatar: Some("existing-avatar".to_string()),
            email: Some("old@example.com".to_string()),
            email_verified: Some(false),
            phone: Some("13800000000".to_string()),
            phone_verified: Some(false),
            ..Default::default()
        };
        let mut user = user();
        user.email = Some("new@example.com".to_string());
        user.phone = Some("13800000000".to_string());
        user.phone_area_code = Some("86".to_string());

        base.set_update_user(&user, &mut entity, &source()).await;

        assert_eq!(entity.email.as_deref(), Some("new@example.com"));
        assert_eq!(entity.email_verified, Some(true));
        assert_eq!(entity.phone_verified, Some(true));
        assert_eq!(entity.avatar.as_deref(), Some("existing-avatar"));
        assert!(services.storage.uploads.lock().unwrap().is_empty());

        user.email = None;
        user.phone = None;
        base.set_update_user(&user, &mut entity, &source()).await;
        assert_eq!(entity.email, None);
        assert_eq!(entity.email_verified, Some(false));
        assert_eq!(entity.phone, None);
        assert_eq!(entity.phone_verified, Some(false));
        assert_eq!(entity.status, Some(UserStatus::Enabled));
        assert_eq!(entity.identity_source_id.as_deref(), Some("source-id"));
    }

    #[tokio::test]
    async fn update_downloads_and_stores_an_empty_avatar() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        let mut entity = UserEntity::default();
        let mut user = user();
        user.avatar = Some("https://example.com/avatars/avatar.png?x=1".to_string());

        base.set_update_user(&user, &mut entity, &source()).await;

        assert_eq!(entity.avatar.as_deref(), Some("stored/avatar.png"));
        let uploads = services.storage.uploads.lock().unwrap();
        assert_eq!(uploads.len(), 1);
        assert_eq!(uploads[0].0, "avatar.png");
        assert_eq!(uploads[0].1, b"avatar".to_vec());
    }

    #[tokio::test]
    async fn avatar_failures_do_not_prevent_user_creation_or_update() {
        let store = TestStore::new();
        let services = TestServices::new(store).with_avatar(Arc::new(FailingAvatarFetcher));
        let base = services.base();
        let mut user = user();
        user.avatar = Some("https://example.com/avatar.png".to_string());

        let entity = base
            .third_party_user_to_user_entity(&user, &source())
            .await
            .unwrap();
        assert_eq!(entity.avatar, None);

        let mut current = UserEntity::default();
        base.set_update_user(&user, &mut current, &source()).await;
        assert_eq!(current.avatar, None);
    }

    #[tokio::test]
    async fn blank_default_password_generates_random_password() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        for configured in [None, Some(String::new()), Some("   ".to_string())] {
            let mut source_without_password = source();
            source_without_password
                .strategy_config
                .as_mut()
                .unwrap()
                .user
                .as_mut()
                .unwrap()
                .default_password = configured;
            let entity = base
                .third_party_user_to_user_entity(&user(), &source_without_password)
                .await
                .unwrap();
            assert_eq!(
                entity.password_plain_text.as_deref(),
                Some("generated-password")
            );
            assert_eq!(
                entity.password.as_deref(),
                Some("encoded:generated-password")
            );
        }

        let mut source_without_strategy_user = source();
        source_without_strategy_user
            .strategy_config
            .as_mut()
            .unwrap()
            .user = None;
        let entity = base
            .third_party_user_to_user_entity(&user(), &source_without_strategy_user)
            .await
            .unwrap();
        assert_eq!(
            entity.password_plain_text.as_deref(),
            Some("generated-password")
        );
        assert_eq!(entity.status, Some(UserStatus::Enabled));
    }

    #[test]
    fn log_safe_user_exposes_only_whitelisted_identity_fields() {
        let user = UserEntity {
            base: BaseEntity {
                id: Some("user-1".to_string()),
                ..Default::default()
            },
            username: Some("alice".to_string()),
            external_id: Some("ext-1".to_string()),
            identity_source_id: Some("source-id".to_string()),
            password: Some("stored-hash".to_string()),
            password_plain_text: Some("plain-secret".to_string()),
            email: Some("alice@example.com".to_string()),
            phone: Some("13800138000".to_string()),
            full_name: Some("Alice Example".to_string()),
            nick_name: Some("Ali".to_string()),
            last_auth_ip: Some("192.0.2.10".to_string()),
            ..UserEntity::default()
        };

        let logged = log_safe_user(&user);

        let value: serde_json::Value = serde_json::from_str(&logged).unwrap();
        assert_eq!(value["id"], "user-1");
        assert_eq!(value["username"], "alice");
        assert_eq!(value["externalId"], "ext-1");
        assert_eq!(value["identitySourceId"], "source-id");
        for forbidden in [
            "stored-hash",
            "plain-secret",
            "alice@example.com",
            "13800138000",
            "Alice Example",
            "Ali",
            "192.0.2.10",
            "password",
            "email",
            "phone",
        ] {
            assert!(
                !logged.contains(forbidden),
                "log payload leaked {forbidden}"
            );
        }
    }

    #[tokio::test]
    async fn compares_users_only_when_every_audited_field_matches() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        let user = user();
        let mut entity = UserEntity {
            base: BaseEntity {
                id: Some("user-id".to_string()),
                ..Default::default()
            },
            external_id: Some("feishu-user-id".to_string()),
            identity_source_id: Some("source-id".to_string()),
            status: Some(UserStatus::Enabled),
            full_name: Some("刘城霖".to_string()),
            nick_name: Some("城霖".to_string()),
            ..Default::default()
        };
        assert!(base.equals_user(&user, &entity, "source-id"));
        entity.email = Some(" ".to_string());
        assert!(base.equals_user(&user, &entity, "source-id"));
        entity.email = Some("changed@example.com".to_string());
        assert!(!base.equals_user(&user, &entity, "source-id"));
        entity.email = None;
        entity.full_name = Some("Other".to_string());
        assert!(!base.equals_user(&user, &entity, "source-id"));
        let mut missing_detail = user.clone();
        missing_detail.user_detail = None;
        assert!(!base.equals_user(&missing_detail, &entity, "source-id"));
    }

    #[tokio::test]
    async fn resolves_provider_roots_and_data_origins() {
        assert_eq!(
            IdentitySourcePostProcessorBase::get_root_external_id(Some(
                IdentitySourceProvider::Dingtalk
            ))
            .unwrap(),
            "1"
        );
        assert_eq!(
            IdentitySourcePostProcessorBase::get_root_external_id(Some(
                IdentitySourceProvider::Feishu
            ))
            .unwrap(),
            "0"
        );
        assert_eq!(
            IdentitySourcePostProcessorBase::get_data_origin(Some(
                IdentitySourceProvider::Dingtalk
            ))
            .unwrap(),
            DataOrigin::DingTalk
        );
        assert_eq!(
            IdentitySourcePostProcessorBase::get_data_origin(Some(IdentitySourceProvider::Feishu))
                .unwrap(),
            DataOrigin::FeiShu
        );
        assert_eq!(
            IdentitySourcePostProcessorBase::get_root_external_id(None)
                .unwrap_err()
                .error_code(),
            "identity_source_not_exist"
        );
        assert_eq!(
            IdentitySourcePostProcessorBase::get_data_origin(None)
                .unwrap_err()
                .error_code(),
            "identity_source_not_exist"
        );
    }

    #[tokio::test]
    async fn reads_identity_source_and_reports_missing_sources() {
        let store = TestStore::new();
        let services = TestServices::new(store.clone());
        let base = services.base();
        store.alter(|state| {
            state.identity_sources =
                vec![test_source("source-id", IdentitySourceProvider::Dingtalk)];
        });
        assert_eq!(
            base.get_identity_source("source-id")
                .await
                .unwrap()
                .base
                .id
                .as_deref(),
            Some("source-id")
        );
        assert_eq!(
            base.get_strategy_config("source-id")
                .await
                .unwrap()
                .organization
                .unwrap()
                .target_id
                .as_deref(),
            Some("target-id")
        );
        assert_eq!(
            base.get_identity_source("missing")
                .await
                .unwrap_err()
                .error_code(),
            "identity_source_not_exist"
        );
    }

    #[tokio::test]
    async fn creates_organization_members_and_publishes_welcome_mail() {
        let store = TestStore::new();
        let services = TestServices::new(store);
        let base = services.base();
        let user = UserEntity {
            base: BaseEntity {
                id: Some("user-id".to_string()),
                ..Default::default()
            },
            username: Some("alice".to_string()),
            email: Some("alice@example.com".to_string()),
            phone: None,
            password_plain_text: Some("secret".to_string()),
            ..Default::default()
        };
        let organization = organization("org-id", "1", "Root", true);
        let mut members = Vec::new();
        base.create_organization_member(&mut members, &user, &organization);
        assert_eq!(members.len(), 1);
        assert_eq!(members[0].org_id.as_deref(), Some("org-id"));
        assert_eq!(members[0].user_id.as_deref(), Some("user-id"));
        assert_eq!(
            members[0].base.create_by.as_deref(),
            Some(SYSTEM_DEFAULT_USER_NAME)
        );
        assert!(members[0].base.id.is_some());

        base.publish_message(&[user]).await;
        let messages = services.mail.messages.lock().unwrap();
        assert_eq!(messages.len(), 1);
        assert_eq!(messages[0].0, MailType::ResetPasswordConfirm);
        assert_eq!(messages[0].1, "alice@example.com");
        assert_eq!(
            messages[0]
                .2
                .get(msg_variable::PASSWORD)
                .map(String::as_str),
            Some("secret")
        );
    }
}
