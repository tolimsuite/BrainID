use std::collections::BTreeMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::account::row::UserIdpBindRow;
use brainid_communal::entity::account::{ThirdPartyUserEntity, UserEntity, UserIdpBindEntity};
use brainid_communal::entity::authn::IdentityProviderEntity;
use brainid_protocol_oidc::principal::{FactorAuthority, PrincipalAuthentication, UserPrincipal};
use brainid_protocol_oidc::token_generation::PasswordAuthenticationError;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::userdetails::UserType;
use chrono::{NaiveDateTime, Utc};

use crate::login_failure::{LoginFailureContext, LoginFailureRecorder};
use crate::password::{DUMMY_PASSWORD_HASH, encode_blocking, matches_blocking};
use crate::ports::PasswordEncoder;

#[derive(Debug, Clone, Default, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IdentityProviderUserDetails {
    pub email: Option<String>,
    pub state_code: Option<String>,
    pub mobile: Option<String>,
    pub nick_name: Option<String>,
    pub union_id: Option<String>,
    pub open_id: String,
    pub avatar_url: Option<String>,
    pub provider_id: String,
    pub provider_type: String,
    pub additional_info: BTreeMap<String, String>,
}

pub fn to_third_party_user(
    details: &IdentityProviderUserDetails,
    current_user_id: Option<&str>,
    now: NaiveDateTime,
) -> ThirdPartyUserEntity {
    let addition_info = if details.additional_info.is_empty() {
        None
    } else {
        serde_json::to_string(&details.additional_info).ok()
    };
    ThirdPartyUserEntity {
        base: BaseEntity {
            create_by: current_user_id.map(str::to_string),
            create_time: Some(now),
            update_by: current_user_id.map(str::to_string),
            update_time: Some(now),
            ..BaseEntity::default()
        },
        email: details.email.clone(),
        state_code: details.state_code.clone(),
        mobile: details.mobile.clone(),
        nick_name: details.nick_name.clone(),
        union_id: details.union_id.clone(),
        open_id: Some(details.open_id.clone()),
        avatar_url: details.avatar_url.clone(),
        idp_id: Some(details.provider_id.clone()),
        idp_type: Some(details.provider_type.clone()),
        addition_info,
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PasswordGrantPolicyDecision {
    pub allowed: bool,
    pub mfa_required: bool,
}

#[async_trait]
pub trait PasswordGrantPolicyEvaluator: Send + Sync {
    async fn evaluate(
        &self,
        user_id: &str,
        client_ip: Option<&str>,
    ) -> Result<PasswordGrantPolicyDecision, BrainIdException>;
}

pub struct PgPasswordGrantPolicy {
    pool: sqlx::PgPool,
}

impl PgPasswordGrantPolicy {
    pub fn new(pool: sqlx::PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl PasswordGrantPolicyEvaluator for PgPasswordGrantPolicy {
    async fn evaluate(
        &self,
        user_id: &str,
        client_ip: Option<&str>,
    ) -> Result<PasswordGrantPolicyDecision, BrainIdException> {
        let snapshot = crate::infra::load_policy_snapshot(&self.pool, user_id).await?;
        let settings = crate::infra::load_all_settings_map(&self.pool)
            .await
            .unwrap_or_default();
        let geo = client_ip.and_then(|ip| {
            let setting = settings
                .get(brainid_communal::geo::GEOIP_SETTING_NAME)
                .map(String::as_str);
            serde_json::from_value(brainid_communal::geo::geo_location_for_setting(ip, setting))
                .ok()
        });
        let decision = crate::policy::AuthenticationPolicyEvaluator::new(&snapshot).evaluate(
            user_id,
            geo.as_ref(),
            Utc::now(),
        )?;
        Ok(PasswordGrantPolicyDecision {
            allowed: decision.allowed(),
            mfa_required: decision.mfa_required(),
        })
    }
}

pub struct PasswordGrantAuthenticator {
    users: Arc<dyn SsoUserLookup>,
    encoder: Arc<dyn PasswordEncoder>,
    failure_recorder: Option<Arc<dyn LoginFailureRecorder>>,
    policy: Option<Arc<dyn PasswordGrantPolicyEvaluator>>,
}

impl PasswordGrantAuthenticator {
    pub fn new(users: Arc<dyn SsoUserLookup>, encoder: Arc<dyn PasswordEncoder>) -> Self {
        Self {
            users,
            encoder,
            failure_recorder: None,
            policy: None,
        }
    }

    pub fn with_failure_recorder(mut self, recorder: Arc<dyn LoginFailureRecorder>) -> Self {
        self.failure_recorder = Some(recorder);
        self
    }

    pub fn with_policy(mut self, policy: Arc<dyn PasswordGrantPolicyEvaluator>) -> Self {
        self.policy = Some(policy);
        self
    }

    async fn upgrade_password_hash(&self, user_id: &str, password: &str, encoded: &str) {
        if !self.encoder.needs_rehash(encoded) {
            return;
        }
        match encode_blocking(self.encoder.clone(), password.to_string()).await {
            Ok(new_hash) => {
                if let Err(error) = self.users.update_password_hash(user_id, &new_hash).await {
                    tracing::warn!(
                        %error,
                        "{}",
                        Messages::get0("log.auth.password.rehash_failed")
                    );
                }
            }
            Err(error) => {
                tracing::warn!(%error, "{}", Messages::get0("log.auth.password.rehash_failed"));
            }
        }
    }
}

#[async_trait]
impl crate::oidc_http::OidcPasswordAuthenticator for PasswordGrantAuthenticator {
    async fn authenticate_password(
        &self,
        username: &str,
        password: &str,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        self.authenticate_password_from(username, password, None)
            .await
    }

    async fn authenticate_password_from(
        &self,
        username: &str,
        password: &str,
        client_ip: Option<&str>,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        let result = self
            .authenticate_password_inner(username, password, client_ip)
            .await;
        if result.is_err()
            && let Some(recorder) = &self.failure_recorder
        {
            recorder
                .record(
                    username,
                    LoginFailureContext {
                        client_ip: client_ip.map(str::to_string),
                        ..Default::default()
                    },
                )
                .await;
        }
        result
    }
}

impl PasswordGrantAuthenticator {
    async fn authenticate_password_inner(
        &self,
        username: &str,
        password: &str,
        client_ip: Option<&str>,
    ) -> Result<PrincipalAuthentication, PasswordAuthenticationError> {
        let invalid_credentials = || PasswordAuthenticationError::BadCredentials {
            description: Messages::get0("error.uc.userdetail.invalid_credentials"),
        };
        let user = self
            .users
            .find_user(username)
            .await
            .map_err(|_| invalid_credentials())?;
        let Some(user) = user else {
            let _ = matches_blocking(
                self.encoder.clone(),
                password.to_string(),
                DUMMY_PASSWORD_HASH.to_string(),
            )
            .await;
            return Err(invalid_credentials());
        };
        let details = SsoUserDetails::from_user(&user, Vec::new());
        if !details.enabled {
            return Err(PasswordAuthenticationError::AccountStatus {
                description: Messages::get0("error.core.authentication.account_disabled"),
            });
        }
        if !details.account_non_locked {
            return Err(PasswordAuthenticationError::AccountStatus {
                description: Messages::get0("error.core.authentication.account_locked"),
            });
        }
        let stored_password = details
            .password
            .as_deref()
            .filter(|value| !value.trim().is_empty());
        let password_matches = match stored_password {
            Some(encoded) => {
                matches_blocking(
                    self.encoder.clone(),
                    password.to_string(),
                    encoded.to_string(),
                )
                .await
            }
            None => {
                let _ = matches_blocking(
                    self.encoder.clone(),
                    password.to_string(),
                    DUMMY_PASSWORD_HASH.to_string(),
                )
                .await;
                false
            }
        };
        if !password_matches {
            return Err(invalid_credentials());
        }
        if details.need_change_password {
            return Err(PasswordAuthenticationError::AccountStatus {
                description: Messages::get0("error.core.authentication.password_expired"),
            });
        }
        if let Some(encoded) = stored_password {
            self.upgrade_password_hash(&details.id, password, encoded)
                .await;
        }
        if let Some(policy) = &self.policy {
            match policy.evaluate(&details.id, client_ip).await {
                Ok(decision) if !decision.allowed => {
                    return Err(PasswordAuthenticationError::AccountStatus {
                        description: Messages::get0("error.auth.mfa.policy_denied"),
                    });
                }
                Ok(decision) if decision.mfa_required => {
                    return Err(PasswordAuthenticationError::AccountStatus {
                        description: Messages::get0("error.auth.mfa.policy_denied"),
                    });
                }
                Ok(_) => {}
                Err(error) => {
                    tracing::warn!(
                        %error,
                        "{}",
                        Messages::get0("log.auth.password_grant.policy_evaluation_failed")
                    );
                    return Err(invalid_credentials());
                }
            }
        }
        let principal = UserPrincipal {
            id: details.id.clone(),
            username: details.username.clone(),
            email: details.email.clone(),
            email_verified: details.email_verified,
            phone: details.phone.clone(),
            phone_verified: details.phone_verified,
            nick_name: details.nick_name.clone(),
            avatar: details.avatar.clone(),
            update_time: user.base.update_time.map(|value| value.and_utc()),
            user_type: Some(details.user_type.r#type.clone()),
        };
        Ok(PrincipalAuthentication::authenticated(principal)
            .with_authorities(vec![FactorAuthority::password(Some(chrono::Utc::now()))]))
    }
}

#[derive(Clone, PartialEq, Eq)]
pub struct SsoUserDetails {
    pub id: String,
    pub username: String,
    pub password: Option<String>,
    pub user_type: UserType,
    pub enabled: bool,
    pub account_non_expired: bool,
    pub credentials_non_expired: bool,
    pub account_non_locked: bool,
    pub need_change_password: bool,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub phone_area_code: Option<String>,
    pub nick_name: Option<String>,
    pub full_name: Option<String>,
    pub avatar: Option<String>,
    pub email_verified: Option<bool>,
    pub phone_verified: Option<bool>,
    pub authorities: Vec<String>,
}

impl std::fmt::Debug for SsoUserDetails {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter
            .debug_struct("SsoUserDetails")
            .field("id", &self.id)
            .field("username", &self.username)
            .field("password", &self.password.as_ref().map(|_| "[redacted]"))
            .field("user_type", &self.user_type)
            .field("enabled", &self.enabled)
            .field("account_non_locked", &self.account_non_locked)
            .field("email", &self.email)
            .field("phone", &self.phone)
            .finish_non_exhaustive()
    }
}

impl SsoUserDetails {
    pub fn from_user(user: &UserEntity, authorities: Vec<String>) -> Self {
        Self {
            id: user.base.id.clone().unwrap_or_default(),
            username: user.username.clone().unwrap_or_default(),
            password: user.password.clone(),
            user_type: user.user_type.clone().unwrap_or_else(UserType::user),
            enabled: !user.is_disabled(),
            account_non_expired: true,
            credentials_non_expired: true,
            account_non_locked: !user.is_locked(),
            need_change_password: user.need_change_password.unwrap_or(false),
            email: user.email.clone(),
            phone: user.phone.clone(),
            phone_area_code: user.phone_area_code.clone(),
            nick_name: user.nick_name.clone(),
            full_name: user.full_name.clone(),
            avatar: user.avatar.clone(),
            email_verified: user.email_verified,
            phone_verified: user.phone_verified,
            authorities,
        }
    }
}

#[async_trait]
pub trait SsoUserLookup: Send + Sync {
    async fn find_user(&self, keyword: &str) -> Result<Option<UserEntity>, BrainIdException>;

    async fn update_password_hash(
        &self,
        _user_id: &str,
        _encoded_password: &str,
    ) -> Result<(), BrainIdException> {
        Ok(())
    }
}

pub struct SsoUserDetailsService {
    users: Arc<dyn SsoUserLookup>,
}

impl SsoUserDetailsService {
    pub fn new(users: Arc<dyn SsoUserLookup>) -> Self {
        Self { users }
    }

    pub async fn load_user_by_username(
        &self,
        username: &str,
    ) -> Result<SsoUserDetails, BrainIdException> {
        let Some(user) = self.users.find_user(username).await? else {
            tracing::info!("{}", Messages::get0("log.uc.userdetail.account_not_found"));
            return Err(BrainIdException::detailed(
                "username_not_found",
                Messages::get0("error.uc.userdetail.invalid_credentials"),
                401,
            ));
        };
        if user.is_locked() {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.uc.userdetail.user_locked",
                    &[user.base.id.clone().unwrap_or_default()]
                )
            );
        }
        if user.is_disabled() {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.uc.userdetail.user_disabled",
                    &[user.base.id.clone().unwrap_or_default()]
                )
            );
        }
        Ok(SsoUserDetails::from_user(&user, Vec::new()))
    }
}

#[async_trait]
pub trait IdentityProviderStore: Send + Sync {
    async fn find_provider(
        &self,
        provider_id: &str,
    ) -> Result<Option<IdentityProviderEntity>, BrainIdException>;
    async fn find_idp_bind(
        &self,
        provider_id: &str,
        open_id: &str,
    ) -> Result<Option<UserIdpBindRow>, BrainIdException>;
    async fn find_third_party_user(
        &self,
        open_id: &str,
        provider_id: &str,
    ) -> Result<Option<ThirdPartyUserEntity>, BrainIdException>;
    async fn count_binds_for_third_party_user(
        &self,
        third_party_user_id: &str,
    ) -> Result<i64, BrainIdException>;
    async fn save_third_party_user(
        &self,
        user: &ThirdPartyUserEntity,
    ) -> Result<ThirdPartyUserEntity, BrainIdException>;
    async fn save_idp_bind(&self, bind: &UserIdpBindEntity) -> Result<(), BrainIdException>;
    async fn find_user_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn find_user_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<UserEntity>, BrainIdException>;
}

pub struct IdentityProviderBindService {
    store: Arc<dyn IdentityProviderStore>,
}

impl IdentityProviderBindService {
    pub fn new(store: Arc<dyn IdentityProviderStore>) -> Self {
        Self { store }
    }

    pub async fn check_idp_user_is_exist_bind(
        &self,
        open_id: &str,
        provider_id: &str,
    ) -> Result<bool, BrainIdException> {
        let Some(provider) = self.store.find_provider(provider_id).await? else {
            return Err(idp_not_exist());
        };
        if provider.enabled != Some(true) {
            return Err(BrainIdException::new(Messages::get0(
                "error.uc.idp.disabled",
            )));
        }
        Ok(self
            .store
            .find_idp_bind(provider_id, open_id)
            .await?
            .is_some())
    }

    pub async fn bind_user_idp(
        &self,
        account_id: &str,
        details: &IdentityProviderUserDetails,
        current_user_id: Option<&str>,
        now: NaiveDateTime,
    ) -> Result<bool, BrainIdException> {
        let existing = self
            .store
            .find_third_party_user(&details.open_id, &details.provider_id)
            .await?;
        let mut save = to_third_party_user(details, current_user_id, now);
        if let Some(existing) = existing {
            let existing_id = existing.base.id.clone().unwrap_or_default();
            let count = self
                .store
                .count_binds_for_third_party_user(&existing_id)
                .await?;
            if count > 0 {
                return Err(BrainIdException::detailed(
                    "user_bind_idp_error",
                    Messages::get0("error.uc.idp.third_party_account_bound"),
                    500,
                ));
            }
            save.base.id = existing.base.id.clone();
            if existing != save {
                self.store.save_third_party_user(&save).await?;
            }
        } else {
            save = self.store.save_third_party_user(&save).await?;
        }
        let bind = UserIdpBindEntity {
            base: BaseEntity {
                create_by: current_user_id.map(str::to_string),
                update_by: current_user_id.map(str::to_string),
                ..BaseEntity::default()
            },
            user_id: Some(account_id.to_string()),
            third_party_user: Some(save),
            bind_time: Some(now),
        };
        self.store.save_idp_bind(&bind).await?;
        Ok(true)
    }

    pub async fn update_third_party_user(
        &self,
        details: &IdentityProviderUserDetails,
        provider_id: &str,
        current_user_id: Option<&str>,
        now: NaiveDateTime,
    ) -> Result<bool, BrainIdException> {
        let Some(existing) = self
            .store
            .find_third_party_user(&details.open_id, provider_id)
            .await?
        else {
            tracing::error!(
                "{}",
                Messages::get(
                    "log.uc.idp.third_party_account_not_found",
                    &[provider_id.to_string()]
                )
            );
            return Ok(false);
        };
        let mut updated = to_third_party_user(details, current_user_id, now);
        updated.base.id = existing.base.id.clone();
        if existing != updated {
            self.store.save_third_party_user(&updated).await?;
        }
        Ok(true)
    }

    pub async fn get_user_details(
        &self,
        open_id: &str,
        provider_id: &str,
    ) -> Result<SsoUserDetails, BrainIdException> {
        let Some(bind) = self.store.find_idp_bind(provider_id, open_id).await? else {
            return Err(BrainIdException::new(Messages::get0(
                "error.uc.idp.user_not_bound",
            )));
        };
        let Some(user) = self
            .store
            .find_user_by_id(bind.user_id.as_deref().unwrap_or_default())
            .await?
        else {
            return Err(BrainIdException::detailed(
                "user_not_found_error",
                Messages::get0("error.communal.user.not_found"),
                401,
            ));
        };
        Ok(SsoUserDetails::from_user(&user, Vec::new()))
    }
}

fn idp_not_exist() -> BrainIdException {
    BrainIdException::detailed(
        "idp_not_exist",
        Messages::get0("error.authentication.idp.not_exist"),
        400,
    )
}

#[cfg(test)]
mod tests {
    use std::collections::{BTreeMap, HashMap};
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use chrono::NaiveDate;

    use super::*;

    fn now() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 1, 1)
            .unwrap()
            .and_hms_opt(12, 0, 0)
            .unwrap()
    }

    fn details(open_id: &str) -> IdentityProviderUserDetails {
        IdentityProviderUserDetails {
            email: Some("alice@example.com".into()),
            state_code: Some("86".into()),
            mobile: Some("13800138000".into()),
            nick_name: Some("Alice".into()),
            union_id: Some("union-1".into()),
            open_id: open_id.into(),
            avatar_url: Some("https://avatar".into()),
            provider_id: "idp-1".into(),
            provider_type: "dingtalk_oauth".into(),
            additional_info: BTreeMap::from([("dept".into(), "d1".into())]),
        }
    }

    #[derive(Default)]
    struct FakeIdentityStore {
        providers: Mutex<HashMap<String, IdentityProviderEntity>>,
        binds: Mutex<HashMap<(String, String), UserIdpBindRow>>,
        third_party: Mutex<HashMap<(String, String), ThirdPartyUserEntity>>,
        bind_counts: Mutex<HashMap<String, i64>>,
        saved_binds: Mutex<Vec<UserIdpBindEntity>>,
        users: Mutex<HashMap<String, UserEntity>>,
    }

    #[async_trait]
    impl IdentityProviderStore for FakeIdentityStore {
        async fn find_provider(
            &self,
            provider_id: &str,
        ) -> Result<Option<IdentityProviderEntity>, BrainIdException> {
            Ok(self.providers.lock().unwrap().get(provider_id).cloned())
        }
        async fn find_idp_bind(
            &self,
            provider_id: &str,
            open_id: &str,
        ) -> Result<Option<UserIdpBindRow>, BrainIdException> {
            Ok(self
                .binds
                .lock()
                .unwrap()
                .get(&(provider_id.to_string(), open_id.to_string()))
                .cloned())
        }
        async fn find_third_party_user(
            &self,
            open_id: &str,
            provider_id: &str,
        ) -> Result<Option<ThirdPartyUserEntity>, BrainIdException> {
            Ok(self
                .third_party
                .lock()
                .unwrap()
                .get(&(open_id.to_string(), provider_id.to_string()))
                .cloned())
        }
        async fn count_binds_for_third_party_user(
            &self,
            third_party_user_id: &str,
        ) -> Result<i64, BrainIdException> {
            Ok(*self
                .bind_counts
                .lock()
                .unwrap()
                .get(third_party_user_id)
                .unwrap_or(&0))
        }
        async fn save_third_party_user(
            &self,
            user: &ThirdPartyUserEntity,
        ) -> Result<ThirdPartyUserEntity, BrainIdException> {
            let mut saved = user.clone();
            if saved.base.id.is_none() {
                saved.base.id = Some("third-party-1".into());
            }
            self.third_party.lock().unwrap().insert(
                (
                    saved.open_id.clone().unwrap_or_default(),
                    saved.idp_id.clone().unwrap_or_default(),
                ),
                saved.clone(),
            );
            Ok(saved)
        }
        async fn save_idp_bind(&self, bind: &UserIdpBindEntity) -> Result<(), BrainIdException> {
            self.saved_binds.lock().unwrap().push(bind.clone());
            Ok(())
        }
        async fn find_user_by_id(
            &self,
            user_id: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.users.lock().unwrap().get(user_id).cloned())
        }
        async fn find_user_by_external_id(
            &self,
            external_id: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self
                .users
                .lock()
                .unwrap()
                .values()
                .find(|user| user.external_id.as_deref() == Some(external_id))
                .cloned())
        }
    }

    fn fixture() -> (Arc<FakeIdentityStore>, IdentityProviderBindService) {
        let store = Arc::new(FakeIdentityStore::default());
        store.providers.lock().unwrap().insert(
            "idp-1".into(),
            IdentityProviderEntity {
                base: BaseEntity {
                    id: Some("idp-1".into()),
                    ..Default::default()
                },
                enabled: Some(true),
                ..Default::default()
            },
        );
        let service = IdentityProviderBindService::new(store.clone());
        (store, service)
    }

    #[test]
    fn converts_identity_provider_details_to_a_third_party_user() {
        let entity = to_third_party_user(&details("open-1"), Some("user-1"), now());
        assert_eq!(entity.open_id.as_deref(), Some("open-1"));
        assert_eq!(entity.idp_id.as_deref(), Some("idp-1"));
        assert_eq!(entity.idp_type.as_deref(), Some("dingtalk_oauth"));
        assert_eq!(entity.base.create_by.as_deref(), Some("user-1"));
        assert_eq!(entity.base.create_time, Some(now()));
        assert_eq!(entity.addition_info.as_deref(), Some(r#"{"dept":"d1"}"#));
        let mut empty = details("open-1");
        empty.additional_info.clear();
        assert!(
            to_third_party_user(&empty, None, now())
                .addition_info
                .is_none()
        );
    }

    #[tokio::test]
    async fn checks_that_an_enabled_provider_and_binding_exist() {
        let (store, service) = fixture();
        assert!(
            !service
                .check_idp_user_is_exist_bind("open-1", "idp-1")
                .await
                .unwrap()
        );
        store
            .binds
            .lock()
            .unwrap()
            .insert(("idp-1".into(), "open-1".into()), UserIdpBindRow::default());
        assert!(
            service
                .check_idp_user_is_exist_bind("open-1", "idp-1")
                .await
                .unwrap()
        );
        let error = service
            .check_idp_user_is_exist_bind("open-1", "missing")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "idp_not_exist");
        assert_eq!(error.http_status(), 400);
        store
            .providers
            .lock()
            .unwrap()
            .get_mut("idp-1")
            .unwrap()
            .enabled = Some(false);
        assert!(
            service
                .check_idp_user_is_exist_bind("open-1", "idp-1")
                .await
                .is_err()
        );
    }

    #[tokio::test]
    async fn binds_a_new_third_party_user_and_rejects_one_already_bound() {
        let (store, service) = fixture();
        assert!(
            service
                .bind_user_idp("user-1", &details("open-1"), Some("user-1"), now())
                .await
                .unwrap()
        );
        {
            let saved = store.saved_binds.lock().unwrap();
            assert_eq!(saved.len(), 1);
            assert_eq!(saved[0].user_id.as_deref(), Some("user-1"));
            assert_eq!(
                saved[0]
                    .third_party_user
                    .as_ref()
                    .and_then(|user| user.base.id.as_deref()),
                Some("third-party-1")
            );
            assert_eq!(saved[0].bind_time, Some(now()));
        }
        store
            .bind_counts
            .lock()
            .unwrap()
            .insert("third-party-1".into(), 1);
        let error = service
            .bind_user_idp("user-2", &details("open-1"), Some("user-2"), now())
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "user_bind_idp_error");
        assert_eq!(error.http_status(), 500);
    }

    #[tokio::test]
    async fn returns_bound_user_details_or_a_not_bound_error() {
        let (store, service) = fixture();
        store.users.lock().unwrap().insert(
            "user-1".into(),
            UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                email: Some("alice@example.com".into()),
                ..Default::default()
            },
        );
        let error = service
            .get_user_details("open-1", "idp-1")
            .await
            .unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.uc.idp.user_not_bound")
        );
        store.binds.lock().unwrap().insert(
            ("idp-1".into(), "open-1".into()),
            UserIdpBindRow {
                user_id: Some("user-1".into()),
                ..Default::default()
            },
        );
        let details = service.get_user_details("open-1", "idp-1").await.unwrap();
        assert_eq!(details.id, "user-1");
        assert_eq!(details.username, "alice");
    }

    #[tokio::test]
    async fn updates_an_existing_third_party_user_or_returns_false_when_missing() {
        let (_, service) = fixture();
        assert!(
            !service
                .update_third_party_user(&details("missing"), "idp-1", Some("user-1"), now())
                .await
                .unwrap()
        );
        assert!(
            service
                .bind_user_idp("user-1", &details("open-1"), Some("user-1"), now())
                .await
                .unwrap()
        );
        assert!(
            service
                .update_third_party_user(&details("open-1"), "idp-1", Some("user-1"), now())
                .await
                .unwrap()
        );
    }

    struct FakeLookup {
        user: Mutex<Option<UserEntity>>,
    }

    #[async_trait]
    impl SsoUserLookup for FakeLookup {
        async fn find_user(&self, _keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.lock().unwrap().clone())
        }
    }

    #[tokio::test]
    async fn user_details_service_loads_by_keyword_and_rejects_unknown_account() {
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some("encoded".into()),
                ..Default::default()
            })),
        });
        let service = SsoUserDetailsService::new(lookup.clone());
        let details = service.load_user_by_username("alice").await.unwrap();
        assert_eq!(details.id, "user-1");
        assert_eq!(details.username, "alice");
        assert!(details.enabled);
        assert!(details.authorities.is_empty());
        *lookup.user.lock().unwrap() = None;
        let error = service.load_user_by_username("nobody").await.unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.uc.userdetail.invalid_credentials")
        );
    }

    #[tokio::test]
    async fn password_grant_rejects_user_when_password_change_is_required() {
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                status: Some(brainid_communal::enums::UserStatus::Enabled),
                need_change_password: Some(true),
                ..Default::default()
            })),
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup,
            Arc::new(crate::password::Argon2PasswordEncoder),
        );
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "secret",
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::AccountStatus { .. }
        ));
    }

    #[tokio::test]
    async fn password_grant_principal_keeps_the_full_user_profile_fields() {
        let update_time = now();
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    update_time: Some(update_time),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                email: Some("alice@example.com".into()),
                email_verified: Some(true),
                phone: Some("13800138000".into()),
                phone_verified: Some(true),
                nick_name: Some("Alice".into()),
                avatar: Some("https://avatar".into()),
                user_type: Some(
                    brainid_support::security::userdetails::UserType::get_user_type("admin"),
                ),
                ..Default::default()
            })),
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup,
            Arc::new(crate::password::Argon2PasswordEncoder),
        );
        let principal = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "secret",
        )
        .await
        .unwrap();
        assert_eq!(principal.principal.update_time, Some(update_time.and_utc()));
        assert_eq!(principal.principal.email_verified, Some(true));
        assert_eq!(principal.principal.phone_verified, Some(true));
        assert_eq!(principal.principal.nick_name.as_deref(), Some("Alice"));
        assert_eq!(principal.principal.user_type.as_deref(), Some("admin"));
        assert_eq!(
            principal.principal.avatar.as_deref(),
            Some("https://avatar")
        );
    }

    struct RecordingFailureRecorder {
        calls: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl LoginFailureRecorder for RecordingFailureRecorder {
        async fn record(&self, keyword: &str, _context: LoginFailureContext) {
            self.calls.lock().unwrap().push(keyword.to_string());
        }
    }

    #[tokio::test]
    async fn password_grant_records_failed_credentials_for_lockout() {
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                ..Default::default()
            })),
        });
        let recorder = Arc::new(RecordingFailureRecorder {
            calls: Mutex::new(Vec::new()),
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup,
            Arc::new(crate::password::Argon2PasswordEncoder),
        )
        .with_failure_recorder(recorder.clone());
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "wrong",
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
        assert_eq!(recorder.calls.lock().unwrap().as_slice(), ["alice"]);
        crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "secret",
        )
        .await
        .unwrap();
        assert_eq!(recorder.calls.lock().unwrap().as_slice(), ["alice"]);
    }

    #[tokio::test]
    async fn password_grant_rejects_unknown_users_like_wrong_passwords() {
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                ..Default::default()
            })),
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup.clone(),
            Arc::new(crate::password::Argon2PasswordEncoder),
        );
        let known = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "wrong",
        )
        .await
        .unwrap_err();
        *lookup.user.lock().unwrap() = None;
        let unknown = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "nobody",
            "wrong",
        )
        .await
        .unwrap_err();
        let description = |error: PasswordAuthenticationError| match error {
            PasswordAuthenticationError::BadCredentials { description } => description,
            other => panic!("unexpected password grant error: {other:?}"),
        };
        assert_eq!(description(known), description(unknown));
    }

    struct CountingEncoder {
        inner: crate::password::Argon2PasswordEncoder,
        calls: Arc<AtomicUsize>,
    }

    impl PasswordEncoder for CountingEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            self.calls.fetch_add(1, Ordering::SeqCst);
            self.inner.matches(raw_password, encoded_password)
        }

        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            self.inner.encode(raw_password)
        }
    }

    #[tokio::test]
    async fn password_grant_hashes_once_on_every_credential_failure_path() {
        assert!(
            crate::password::Argon2PasswordEncoder
                .matches("brainid-dummy-password", DUMMY_PASSWORD_HASH)
        );
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let base_user = UserEntity {
            base: BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            password: Some(password),
            ..Default::default()
        };
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(base_user.clone())),
        });
        let calls = Arc::new(AtomicUsize::new(0));
        let authenticator = PasswordGrantAuthenticator::new(
            lookup.clone(),
            Arc::new(CountingEncoder {
                inner: crate::password::Argon2PasswordEncoder,
                calls: calls.clone(),
            }),
        );
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "wrong",
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
        assert_eq!(calls.load(Ordering::SeqCst), 1);

        calls.store(0, Ordering::SeqCst);
        *lookup.user.lock().unwrap() = None;
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "nobody",
            "wrong",
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
        assert_eq!(calls.load(Ordering::SeqCst), 1);

        for status in [
            brainid_communal::enums::UserStatus::Disabled,
            brainid_communal::enums::UserStatus::Locked,
        ] {
            calls.store(0, Ordering::SeqCst);
            *lookup.user.lock().unwrap() = Some(UserEntity {
                status: Some(status),
                ..base_user.clone()
            });
            let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
                &authenticator,
                "alice",
                "secret",
            )
            .await
            .unwrap_err();
            assert!(matches!(
                error,
                PasswordAuthenticationError::AccountStatus { .. }
            ));
            assert_eq!(calls.load(Ordering::SeqCst), 0);
        }

        calls.store(0, Ordering::SeqCst);
        *lookup.user.lock().unwrap() = Some(UserEntity {
            password: None,
            ..base_user.clone()
        });
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "secret",
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
        assert_eq!(calls.load(Ordering::SeqCst), 1);
    }

    struct RecordingPolicy {
        ip: Mutex<Option<String>>,
        allowed: bool,
        mfa_required: bool,
        fail: bool,
    }

    #[async_trait]
    impl PasswordGrantPolicyEvaluator for RecordingPolicy {
        async fn evaluate(
            &self,
            _user_id: &str,
            client_ip: Option<&str>,
        ) -> Result<PasswordGrantPolicyDecision, BrainIdException> {
            *self.ip.lock().unwrap() = client_ip.map(str::to_string);
            if self.fail {
                return Err(BrainIdException::new("policy snapshot unavailable"));
            }
            Ok(PasswordGrantPolicyDecision {
                allowed: self.allowed,
                mfa_required: self.mfa_required,
            })
        }
    }

    #[tokio::test]
    async fn password_grant_evaluates_the_authentication_policy_with_the_client_ip() {
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                status: Some(brainid_communal::enums::UserStatus::Enabled),
                ..Default::default()
            })),
        });
        for (allowed, mfa_required, expect_status) in [
            (false, false, true),
            (true, true, true),
            (true, false, false),
        ] {
            let policy = Arc::new(RecordingPolicy {
                ip: Mutex::new(None),
                allowed,
                mfa_required,
                fail: false,
            });
            let authenticator = PasswordGrantAuthenticator::new(
                lookup.clone(),
                Arc::new(crate::password::Argon2PasswordEncoder),
            )
            .with_policy(policy.clone());
            let result = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password_from(
                &authenticator,
                "alice",
                "secret",
                Some("203.0.113.10"),
            )
            .await;
            assert_eq!(result.is_err(), expect_status);
            assert_eq!(policy.ip.lock().unwrap().as_deref(), Some("203.0.113.10"));
            if expect_status {
                assert!(matches!(
                    result.unwrap_err(),
                    PasswordAuthenticationError::AccountStatus { .. }
                ));
            }
        }

        let failing = Arc::new(RecordingPolicy {
            ip: Mutex::new(None),
            allowed: true,
            mfa_required: false,
            fail: true,
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup,
            Arc::new(crate::password::Argon2PasswordEncoder),
        )
        .with_policy(failing);
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password_from(
            &authenticator,
            "alice",
            "secret",
            None,
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
    }

    #[tokio::test]
    async fn password_grant_records_the_client_ip_on_failures() {
        let password = crate::password::Argon2PasswordEncoder
            .encode("secret")
            .unwrap();
        let lookup = Arc::new(FakeLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some(password),
                ..Default::default()
            })),
        });
        struct RecordingContext {
            contexts: Mutex<Vec<LoginFailureContext>>,
        }
        #[async_trait]
        impl LoginFailureRecorder for RecordingContext {
            async fn record(&self, _keyword: &str, context: LoginFailureContext) {
                self.contexts.lock().unwrap().push(context);
            }
        }
        let recorder = Arc::new(RecordingContext {
            contexts: Mutex::new(Vec::new()),
        });
        let authenticator = PasswordGrantAuthenticator::new(
            lookup,
            Arc::new(crate::password::Argon2PasswordEncoder),
        )
        .with_failure_recorder(recorder.clone());
        let error = crate::oidc_http::OidcPasswordAuthenticator::authenticate_password_from(
            &authenticator,
            "alice",
            "wrong",
            Some("198.51.100.7"),
        )
        .await
        .unwrap_err();
        assert!(matches!(
            error,
            PasswordAuthenticationError::BadCredentials { .. }
        ));
        let contexts = recorder.contexts.lock().unwrap();
        assert_eq!(contexts.len(), 1);
        assert_eq!(contexts[0].client_ip.as_deref(), Some("198.51.100.7"));
    }

    struct RehashLookup {
        user: Mutex<Option<UserEntity>>,
        updates: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl SsoUserLookup for RehashLookup {
        async fn find_user(&self, _keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.lock().unwrap().clone())
        }

        async fn update_password_hash(
            &self,
            _user_id: &str,
            encoded_password: &str,
        ) -> Result<(), BrainIdException> {
            self.updates
                .lock()
                .unwrap()
                .push(encoded_password.to_string());
            Ok(())
        }
    }

    struct UpgradingEncoder;

    impl PasswordEncoder for UpgradingEncoder {
        fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
            raw_password == "secret" && encoded_password == "legacy-hash"
        }

        fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
            Ok(format!("new-hash:{raw_password}"))
        }

        fn needs_rehash(&self, encoded_password: &str) -> bool {
            encoded_password != "new-hash:secret"
        }
    }

    #[tokio::test]
    async fn password_grant_upgrades_legacy_hashes_after_successful_authentication() {
        let lookup = Arc::new(RehashLookup {
            user: Mutex::new(Some(UserEntity {
                base: BaseEntity {
                    id: Some("user-1".into()),
                    ..Default::default()
                },
                username: Some("alice".into()),
                password: Some("legacy-hash".into()),
                ..Default::default()
            })),
            updates: Mutex::new(Vec::new()),
        });
        let authenticator =
            PasswordGrantAuthenticator::new(lookup.clone(), Arc::new(UpgradingEncoder));
        crate::oidc_http::OidcPasswordAuthenticator::authenticate_password(
            &authenticator,
            "alice",
            "secret",
        )
        .await
        .unwrap();
        assert_eq!(
            lookup.updates.lock().unwrap().as_slice(),
            ["new-hash:secret".to_string()]
        );
    }
}
