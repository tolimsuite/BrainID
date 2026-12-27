use std::sync::Arc;

use async_trait::async_trait;
use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_communal::entity::app::AppAccountEntity;
use brainid_support::crypto;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::error::ApiError;

use super::model::{AppAccountRequest, AppAccountResponse, to_entity};

#[async_trait]
pub trait AppAccountStore: Send + Sync {
    async fn find_by_app_id_and_user_id_and_account(
        &self,
        app_id: &str,
        user_id: &str,
        account: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError>;
    async fn find_by_app_id_and_user_id_and_defaulted_is_true(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError>;
    async fn find_by_id_and_user_id(
        &self,
        id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, ApiError>;
    async fn find_by_app_id_and_user_id(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Vec<AppAccountEntity>, ApiError>;
    async fn save(&self, entity: AppAccountEntity, actor: &str) -> Result<(), ApiError>;
    async fn delete(&self, id: &str, actor: &str) -> Result<(), ApiError>;
    async fn aes_secret(&self) -> Result<String, ApiError>;
}

pub fn app_account_exist() -> BrainIdException {
    BrainIdException::detailed(
        "app_account_exist",
        Messages::get0("error.communal.app.account_exist"),
        500,
    )
}

pub fn app_account_not_exist() -> BrainIdException {
    BrainIdException::detailed(
        "app_account_not_exist",
        Messages::get0("error.communal.app.account_not_exist"),
        404,
    )
}

pub fn app_default_account_exist() -> BrainIdException {
    BrainIdException::detailed(
        "app_default_account_exist",
        Messages::get0("error.communal.app.default_account_exist"),
        500,
    )
}

pub struct AppAccountService {
    store: Arc<dyn AppAccountStore>,
}

impl AppAccountService {
    pub fn new(store: Arc<dyn AppAccountStore>) -> Self {
        Self { store }
    }

    pub async fn create_app_account(
        &self,
        user_id: &str,
        request: AppAccountRequest,
    ) -> Result<bool, ApiError> {
        let app_id = request.app_id.clone().unwrap_or_default();
        let account = request.account.clone().unwrap_or_default();
        if self
            .store
            .find_by_app_id_and_user_id_and_account(&app_id, user_id, &account)
            .await?
            .is_some()
        {
            return Err(app_account_exist().into());
        }
        if request.defaulted == Some(true)
            && self
                .store
                .find_by_app_id_and_user_id_and_defaulted_is_true(&app_id, user_id)
                .await?
                .is_some()
        {
            return Err(app_default_account_exist().into());
        }
        let mut entity = to_entity(&request);
        entity.user_id = Some(user_id.to_string());
        if let Some(raw_password) = request.password.as_deref()
            && !raw_password.trim().is_empty()
        {
            let decoded = STANDARD.decode(raw_password).map_err(|_| {
                ApiError::from(BrainIdException::new(Messages::get0(
                    "error.uc.userdetail.operation_failed",
                )))
            })?;
            let password = String::from_utf8(decoded).map_err(|_| {
                ApiError::from(BrainIdException::new(Messages::get0(
                    "error.uc.userdetail.operation_failed",
                )))
            })?;
            let secret = self.store.aes_secret().await?;
            let encrypted = crypto::aes_gcm_encrypt(&password, &secret)
                .map_err(|error| BrainIdException::new(error.to_string()))?;
            entity.password = Some(encrypted);
        }
        self.store.save(entity, user_id).await?;
        Ok(true)
    }

    pub async fn delete_app_account(&self, user_id: &str, id: &str) -> Result<bool, ApiError> {
        self.store
            .find_by_id_and_user_id(id, user_id)
            .await?
            .ok_or_else(|| ApiError::from(app_account_not_exist()))?;
        self.store.delete(id, user_id).await?;
        Ok(true)
    }

    pub async fn get_app_account_list(
        &self,
        user_id: &str,
        app_id: &str,
    ) -> Result<Vec<AppAccountResponse>, ApiError> {
        let entities = self
            .store
            .find_by_app_id_and_user_id(app_id, user_id)
            .await?;
        let needs_secret = entities.iter().any(|entity| {
            entity
                .password
                .as_deref()
                .is_some_and(|value| !value.trim().is_empty())
        });
        let secret = if needs_secret {
            Some(self.store.aes_secret().await?)
        } else {
            None
        };
        let mut responses = Vec::with_capacity(entities.len());
        for entity in entities {
            let password = match entity.password.as_deref() {
                Some(value) if !value.trim().is_empty() => {
                    let secret = secret.as_deref().unwrap_or_default();
                    Some(
                        crypto::aes_gcm_decrypt(value, secret)
                            .map_err(|error| BrainIdException::new(error.to_string()))?,
                    )
                }
                _ => None,
            };
            responses.push(AppAccountResponse {
                app_id: entity.app_id,
                user_id: None,
                account: entity.account,
                password,
                defaulted: entity.defaulted,
            });
        }
        Ok(responses)
    }

    pub async fn update_app_account_default(
        &self,
        user_id: &str,
        id: &str,
        defaulted: bool,
    ) -> Result<bool, ApiError> {
        let mut entity = self
            .store
            .find_by_id_and_user_id(id, user_id)
            .await?
            .ok_or_else(|| ApiError::from(app_account_not_exist()))?;
        if entity.defaulted == Some(defaulted) || (!defaulted && entity.defaulted.is_none()) {
            return Ok(true);
        }
        if defaulted
            && self
                .store
                .find_by_app_id_and_user_id_and_defaulted_is_true(
                    entity.app_id.as_deref().unwrap_or_default(),
                    user_id,
                )
                .await?
                .is_some()
        {
            return Err(app_default_account_exist().into());
        }
        entity.defaulted = if defaulted { Some(true) } else { None };
        self.store.save(entity, user_id).await?;
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_support::repository::base::BaseEntity;

    use super::*;

    const SECRET: &str = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    struct FakeStore {
        accounts: Mutex<Vec<AppAccountEntity>>,
        deleted: Mutex<Vec<String>>,
        saved: Mutex<Vec<AppAccountEntity>>,
        secret: String,
    }

    impl FakeStore {
        fn new(accounts: Vec<AppAccountEntity>) -> Self {
            Self {
                accounts: Mutex::new(accounts),
                deleted: Mutex::new(Vec::new()),
                saved: Mutex::new(Vec::new()),
                secret: SECRET.to_string(),
            }
        }
    }

    fn account(id: &str, app_id: &str, user_id: &str, account: &str) -> AppAccountEntity {
        AppAccountEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            app_id: Some(app_id.to_string()),
            user_id: Some(user_id.to_string()),
            account: Some(account.to_string()),
            password: None,
            defaulted: None,
        }
    }

    #[async_trait]
    impl AppAccountStore for FakeStore {
        async fn find_by_app_id_and_user_id_and_account(
            &self,
            app_id: &str,
            user_id: &str,
            account: &str,
        ) -> Result<Option<AppAccountEntity>, ApiError> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .find(|entity| {
                    entity.app_id.as_deref() == Some(app_id)
                        && entity.user_id.as_deref() == Some(user_id)
                        && entity.account.as_deref() == Some(account)
                })
                .cloned())
        }

        async fn find_by_app_id_and_user_id_and_defaulted_is_true(
            &self,
            app_id: &str,
            user_id: &str,
        ) -> Result<Option<AppAccountEntity>, ApiError> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .find(|entity| {
                    entity.app_id.as_deref() == Some(app_id)
                        && entity.user_id.as_deref() == Some(user_id)
                        && entity.defaulted == Some(true)
                })
                .cloned())
        }

        async fn find_by_id_and_user_id(
            &self,
            id: &str,
            user_id: &str,
        ) -> Result<Option<AppAccountEntity>, ApiError> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .find(|entity| {
                    entity.base.id.as_deref() == Some(id)
                        && entity.user_id.as_deref() == Some(user_id)
                })
                .cloned())
        }

        async fn find_by_app_id_and_user_id(
            &self,
            app_id: &str,
            user_id: &str,
        ) -> Result<Vec<AppAccountEntity>, ApiError> {
            Ok(self
                .accounts
                .lock()
                .unwrap()
                .iter()
                .filter(|entity| {
                    entity.app_id.as_deref() == Some(app_id)
                        && entity.user_id.as_deref() == Some(user_id)
                })
                .cloned()
                .collect())
        }

        async fn save(&self, entity: AppAccountEntity, _actor: &str) -> Result<(), ApiError> {
            self.saved.lock().unwrap().push(entity);
            Ok(())
        }

        async fn delete(&self, id: &str, _actor: &str) -> Result<(), ApiError> {
            self.deleted.lock().unwrap().push(id.to_string());
            Ok(())
        }

        async fn aes_secret(&self) -> Result<String, ApiError> {
            Ok(self.secret.clone())
        }
    }

    #[tokio::test]
    async fn creates_account_for_current_user() {
        let store = Arc::new(FakeStore::new(Vec::new()));
        let service = AppAccountService::new(store.clone());
        let created = service
            .create_app_account(
                "user-1",
                AppAccountRequest {
                    app_id: Some("app-1".to_string()),
                    account: Some("alice".to_string()),
                    password: None,
                    defaulted: None,
                },
            )
            .await
            .unwrap();
        assert!(created);
        let saved = store.saved.lock().unwrap();
        assert_eq!(saved[0].user_id.as_deref(), Some("user-1"));
        assert_eq!(saved[0].app_id.as_deref(), Some("app-1"));
    }

    #[tokio::test]
    async fn refuses_to_delete_another_users_account() {
        let store = Arc::new(FakeStore::new(Vec::new()));
        let service = AppAccountService::new(store.clone());
        let error = service
            .delete_app_account("user-1", "account-1")
            .await
            .unwrap_err();
        match error {
            ApiError::BrainId(exception) => {
                assert_eq!(exception.error_code(), "app_account_not_exist");
                assert_eq!(exception.http_status(), 404);
            }
            other => panic!("unexpected error: {other:?}"),
        }
        assert!(store.deleted.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn refuses_to_change_another_users_default_account() {
        let store = Arc::new(FakeStore::new(Vec::new()));
        let service = AppAccountService::new(store.clone());
        let error = service
            .update_app_account_default("user-1", "account-1", true)
            .await
            .unwrap_err();
        assert!(
            matches!(error, ApiError::BrainId(exception) if exception.error_code() == "app_account_not_exist")
        );
        assert!(store.saved.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn refuses_to_create_a_duplicate_account() {
        let store = Arc::new(FakeStore::new(vec![account(
            "account-1",
            "app-1",
            "user-1",
            "alice",
        )]));
        let service = AppAccountService::new(store.clone());
        let error = service
            .create_app_account(
                "user-1",
                AppAccountRequest {
                    app_id: Some("app-1".to_string()),
                    account: Some("alice".to_string()),
                    password: None,
                    defaulted: None,
                },
            )
            .await
            .unwrap_err();
        assert!(
            matches!(error, ApiError::BrainId(exception) if exception.error_code() == "app_account_exist")
        );
        assert!(store.saved.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn refuses_to_create_a_second_default_account() {
        let mut existing = account("account-1", "app-1", "user-1", "alice");
        existing.defaulted = Some(true);
        let store = Arc::new(FakeStore::new(vec![existing]));
        let service = AppAccountService::new(store.clone());
        let error = service
            .create_app_account(
                "user-1",
                AppAccountRequest {
                    app_id: Some("app-1".to_string()),
                    account: Some("bob".to_string()),
                    password: None,
                    defaulted: Some(true),
                },
            )
            .await
            .unwrap_err();
        assert!(
            matches!(error, ApiError::BrainId(exception) if exception.error_code() == "app_default_account_exist")
        );
    }

    #[tokio::test]
    async fn create_encrypts_base64_password_and_list_decrypts_it() {
        let store = Arc::new(FakeStore::new(Vec::new()));
        let service = AppAccountService::new(store.clone());
        let encoded = STANDARD.encode("secret-password".as_bytes());
        service
            .create_app_account(
                "user-1",
                AppAccountRequest {
                    app_id: Some("app-1".to_string()),
                    account: Some("alice".to_string()),
                    password: Some(encoded),
                    defaulted: None,
                },
            )
            .await
            .unwrap();
        let encrypted = store.saved.lock().unwrap()[0].password.clone().unwrap();
        assert_ne!(encrypted, "secret-password");
        assert!(crypto::aes_gcm_decrypt(&encrypted, SECRET).unwrap() == "secret-password");
        let mut persisted = store.saved.lock().unwrap()[0].clone();
        persisted.base.id = Some("account-1".to_string());
        store.accounts.lock().unwrap().push(persisted);
        let list = service
            .get_app_account_list("user-1", "app-1")
            .await
            .unwrap();
        assert_eq!(list[0].password.as_deref(), Some("secret-password"));
        assert!(list[0].user_id.is_none());
    }

    #[tokio::test]
    async fn deactivate_default_clears_the_flag() {
        let mut existing = account("account-1", "app-1", "user-1", "alice");
        existing.defaulted = Some(true);
        let store = Arc::new(FakeStore::new(vec![existing]));
        let service = AppAccountService::new(store.clone());
        assert!(
            service
                .update_app_account_default("user-1", "account-1", false)
                .await
                .unwrap()
        );
        assert_eq!(store.saved.lock().unwrap()[0].defaulted, None);
    }

    #[tokio::test]
    async fn deactivate_default_is_a_noop_when_already_unset() {
        let store = Arc::new(FakeStore::new(vec![account(
            "account-1",
            "app-1",
            "user-1",
            "alice",
        )]));
        let service = AppAccountService::new(store.clone());
        assert!(
            service
                .update_app_account_default("user-1", "account-1", false)
                .await
                .unwrap()
        );
        assert!(store.saved.lock().unwrap().is_empty());
    }
}
