use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::entity::account::UserEntity;
use brainid_core::context;
use brainid_core::error::CoreError;
use brainid_core::setting::SettingRepository;
use brainid_core::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use chrono::{NaiveDateTime, TimeDelta};

use crate::ports::AttemptCounter;

pub const LOGIN_FAILURE_KEY_PREFIX: &str = "brainid:auth:login_failure:";

#[async_trait]
pub trait LoginFailureRecorder: Send + Sync {
    async fn record(&self, keyword: &str, context: LoginFailureContext);
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct LoginFailureContext {
    pub session_id: Option<String>,
    pub client_ip: Option<String>,
    pub user_agent: Option<String>,
}

pub fn failure_message_key(user: &UserEntity) -> &'static str {
    if user.is_disabled() {
        "error.core.authentication.account_disabled"
    } else if user.is_locked() {
        "error.core.authentication.account_locked"
    } else {
        "error.core.authentication.invalid_password"
    }
}

#[async_trait]
pub trait LoginFailureUserStore: Send + Sync {
    async fn find_for_login(&self, keyword: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn lock_user(
        &self,
        user_id: &str,
        locked_until: NaiveDateTime,
    ) -> Result<(), BrainIdException>;
}

pub async fn record_login_failure(
    users: &Arc<dyn LoginFailureUserStore>,
    counter: &Arc<dyn AttemptCounter>,
    keyword: &str,
    settings: &dyn SettingRepository,
    now: NaiveDateTime,
) -> Result<(), BrainIdException> {
    if keyword.trim().is_empty() {
        return Ok(());
    }
    let Some(user) = users.find_for_login(keyword).await? else {
        tracing::warn!(
            "{}",
            Messages::get0("log.uc.authentication.unknown_account")
        );
        return Ok(());
    };
    if user.is_locked() {
        return Ok(());
    }
    let Some(user_id) = user.base.id.as_deref().filter(|id| !id.is_empty()) else {
        return Err(BrainIdException::new(
            "login failure user has no identifier",
        ));
    };
    let maximum =
        context::login_failure_count(settings).map_err(|error| error.into_brain_id_exception())?;
    let duration_minutes = context::login_failure_duration(settings)
        .map_err(|error| error.into_brain_id_exception())?;
    let auto_unlock_minutes =
        context::auto_unlock_time(settings).map_err(|error| error.into_brain_id_exception())?;
    let invalid_auto_unlock = || {
        CoreError::InvalidSetting {
            name: SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME.to_string(),
            value: auto_unlock_minutes.to_string(),
        }
        .into_brain_id_exception()
    };
    let delta = TimeDelta::try_minutes(auto_unlock_minutes).ok_or_else(invalid_auto_unlock)?;
    let locked_until = now
        .checked_add_signed(delta)
        .ok_or_else(invalid_auto_unlock)?;
    let key = format!("{LOGIN_FAILURE_KEY_PREFIX}{user_id}");
    let count = counter.increment(&key).await?;
    if count == 1 {
        let seconds = duration_minutes.max(0) as u64 * 60;
        counter.expire(&key, seconds).await?;
    }
    if count > maximum {
        users.lock_user(user_id, locked_until).await?;
        counter.delete(&key).await?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;
    use std::sync::Mutex;

    use brainid_communal::enums::UserStatus;
    use brainid_core::error::CoreError;
    use brainid_core::setting::security_setting_constants::{
        SECURITY_DEFENSE_POLICY_FAILURE_COUNT, SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION,
    };
    use brainid_support::repository::base::BaseEntity;
    use chrono::NaiveDate;

    use super::*;

    struct MemorySettings(HashMap<String, String>);

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.0.get(name).cloned())
        }
        fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeUsers {
        user: Mutex<Option<UserEntity>>,
        locked: Mutex<Vec<(String, NaiveDateTime)>>,
    }

    #[async_trait]
    impl LoginFailureUserStore for FakeUsers {
        async fn find_for_login(
            &self,
            _keyword: &str,
        ) -> Result<Option<UserEntity>, BrainIdException> {
            Ok(self.user.lock().unwrap().clone())
        }
        async fn lock_user(
            &self,
            user_id: &str,
            locked_until: NaiveDateTime,
        ) -> Result<(), BrainIdException> {
            self.locked
                .lock()
                .unwrap()
                .push((user_id.to_string(), locked_until));
            Ok(())
        }
    }

    #[derive(Default)]
    struct FakeCounter {
        counts: Mutex<HashMap<String, i64>>,
        expired: Mutex<Vec<(String, u64)>>,
        deleted: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl AttemptCounter for FakeCounter {
        async fn increment(&self, key: &str) -> Result<i64, BrainIdException> {
            let mut counts = self.counts.lock().unwrap();
            let count = counts.entry(key.to_string()).or_insert(0);
            *count += 1;
            Ok(*count)
        }
        async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
            self.expired
                .lock()
                .unwrap()
                .push((key.to_string(), ttl_seconds));
            Ok(())
        }
        async fn set(
            &self,
            _key: &str,
            _value: &str,
            _ttl_seconds: u64,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }
        async fn delete(&self, key: &str) -> Result<(), BrainIdException> {
            self.deleted.lock().unwrap().push(key.to_string());
            Ok(())
        }
    }

    fn now() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 1, 1)
            .unwrap()
            .and_hms_opt(12, 0, 0)
            .unwrap()
    }

    fn user() -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            ..Default::default()
        }
    }

    #[tokio::test]
    async fn increments_the_login_failure_counter_and_locks_after_the_threshold() {
        let users = Arc::new(FakeUsers {
            user: Mutex::new(Some(user())),
            locked: Mutex::new(Vec::new()),
        });
        let counter = Arc::new(FakeCounter::default());
        let users_store: Arc<dyn LoginFailureUserStore> = users.clone();
        let failure_counter: Arc<dyn AttemptCounter> = counter.clone();
        let settings = MemorySettings(HashMap::from([
            (
                SECURITY_DEFENSE_POLICY_FAILURE_COUNT.to_string(),
                "2".to_string(),
            ),
            (
                SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION.to_string(),
                "5".to_string(),
            ),
        ]));
        record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
            .await
            .unwrap();
        assert_eq!(
            counter.expired.lock().unwrap().as_slice(),
            [("brainid:auth:login_failure:user-1".to_string(), 300)]
        );
        assert!(users.locked.lock().unwrap().is_empty());

        record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
            .await
            .unwrap();
        assert!(users.locked.lock().unwrap().is_empty());
        assert!(counter.deleted.lock().unwrap().is_empty());

        record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
            .await
            .unwrap();
        assert_eq!(users.locked.lock().unwrap()[0].0, "user-1");
        assert_eq!(
            users.locked.lock().unwrap()[0].1,
            now() + TimeDelta::minutes(3)
        );
        assert_eq!(
            counter.deleted.lock().unwrap().as_slice(),
            ["brainid:auth:login_failure:user-1"]
        );

        assert_eq!(counter.expired.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn already_locked_account_failures_do_not_increment_the_counter_or_extend_the_lock() {
        let mut locked_user = user();
        locked_user.status = Some(UserStatus::Locked);
        let users = Arc::new(FakeUsers {
            user: Mutex::new(Some(locked_user)),
            locked: Mutex::new(Vec::new()),
        });
        let counter = Arc::new(FakeCounter::default());
        let users_store: Arc<dyn LoginFailureUserStore> = users.clone();
        let failure_counter: Arc<dyn AttemptCounter> = counter.clone();
        let settings = MemorySettings(HashMap::from([(
            SECURITY_DEFENSE_POLICY_FAILURE_COUNT.to_string(),
            "1".to_string(),
        )]));
        record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
            .await
            .unwrap();
        assert!(counter.counts.lock().unwrap().is_empty());
        assert!(users.locked.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn uses_defaults_and_ignores_unknown_or_blank_accounts() {
        let users = Arc::new(FakeUsers {
            user: Mutex::new(None),
            locked: Mutex::new(Vec::new()),
        });
        let counter = Arc::new(FakeCounter::default());
        let users_store: Arc<dyn LoginFailureUserStore> = users.clone();
        let failure_counter: Arc<dyn AttemptCounter> = counter.clone();
        let settings = MemorySettings(HashMap::new());
        record_login_failure(&users_store, &failure_counter, "nobody", &settings, now())
            .await
            .unwrap();
        record_login_failure(&users_store, &failure_counter, " ", &settings, now())
            .await
            .unwrap();
        assert!(counter.counts.lock().unwrap().is_empty());

        *users.user.lock().unwrap() = Some(user());
        for _ in 0..3 {
            record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
                .await
                .unwrap();
        }
        assert_eq!(
            counter
                .counts
                .lock()
                .unwrap()
                .get("brainid:auth:login_failure:user-1"),
            Some(&3)
        );
        assert!(users.locked.lock().unwrap().is_empty());

        record_login_failure(&users_store, &failure_counter, "alice", &settings, now())
            .await
            .unwrap();
        assert_eq!(users.locked.lock().unwrap().len(), 1);
    }
}
