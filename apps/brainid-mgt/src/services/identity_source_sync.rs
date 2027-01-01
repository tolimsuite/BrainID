use std::collections::HashSet;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_core::message::mail::MailPublisher;
use brainid_core::message::rabbitmq::RabbitMqPublisherFactory;
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, expire_session_with_notifier, find_sessions_for_username,
    terminate_indexed_sessions_for_username,
};
use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use brainid_identity_source_all::brainid_identity_source_core::event::IdentitySourceEventListenerRunner;
use brainid_support::exception::BrainIdException;
use brainid_support::security::password::DefaultPasswordGenerator;
use brainid_synchronizer::configuration::{
    DefaultIdentitySourceFactory, IdentitySourceBeanRegistry, InMemoryIdentitySourceBeanContainer,
};
use brainid_synchronizer::cron_scheduler::CronSyncTaskScheduler;
use brainid_synchronizer::event_listener::listen_for_identity_source_events;
use brainid_synchronizer::password::PasswordEncoder;
use brainid_synchronizer::processor::{
    DefaultIdentitySourceDeptPostProcessor, DefaultIdentitySourceEventPostProcessor,
    DefaultIdentitySourceUserPostProcessor, EventProcessorRepositories,
    IdentitySourcePostProcessorBase, ProcessorDependencies,
};
use brainid_synchronizer::redis_lock::RedisSyncLock;
use brainid_synchronizer::session::UserSessionTerminator;
use brainid_synchronizer::storage::{HttpAvatarFetcher, Storage as SyncStorage};
use chrono::Utc;
use sqlx::PgPool;

use crate::handlers::session::{AUTH_SESSION_NAMESPACE, MGT_SESSION_NAMESPACE};
use crate::repository::SqlIdentitySourceStore;
use crate::state::AppState;

struct SyncPasswordEncoder;

impl PasswordEncoder for SyncPasswordEncoder {
    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException> {
        crate::password::Argon2PasswordEncoder.encode(raw_password)
    }
}

struct SettingStorage {
    pool: PgPool,
}

#[async_trait]
impl SyncStorage for SettingStorage {
    async fn upload(&self, file_name: &str, content: &[u8]) -> Result<String, BrainIdException> {
        let value: Option<Option<String>> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(STORAGE_PROVIDER_KEY)
        .fetch_optional(&self.pool)
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?;
        let aes_secret: Option<String> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(brainid_communal::constant::setting_constants::AES_SECRET)
        .fetch_optional(&self.pool)
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?;
        let storage = brainid_communal::storage::storage_from_setting_value(
            value.flatten().as_deref(),
            aes_secret.as_deref(),
        );
        storage
            .upload(file_name, content)
            .await
            .map_err(BrainIdException::from)
    }
}

struct MgtSessionTerminator {
    redis: redis::aio::ConnectionManager,
    rabbitmq: Option<RabbitMqPublisherFactory>,
    pool: PgPool,
}

#[async_trait]
impl UserSessionTerminator for MgtSessionTerminator {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), BrainIdException> {
        if username.trim().is_empty() {
            return Ok(());
        }
        let store = RedisSessionNamespaceStore::new(self.redis.clone());
        let now = Utc::now();
        let notifier = self
            .rabbitmq
            .as_ref()
            .map(|factory| factory.session_revoked_notifier());
        let auth_session_ids =
            find_sessions_for_username(&store, AUTH_SESSION_NAMESPACE, username, now)
                .await
                .map_err(|error| error.into_brain_id_exception())?;
        for session_id in &auth_session_ids {
            expire_session_with_notifier(
                &store,
                AUTH_SESSION_NAMESPACE,
                username,
                session_id,
                notifier.as_deref(),
            )
            .await
            .map_err(|error| error.into_brain_id_exception())?;
        }
        let already_notified: HashSet<String> = auth_session_ids.iter().cloned().collect();
        let token_session_ids = crate::session_termination::revoke_auth_token_sessions(
            &self.pool,
            &self.redis,
            username,
            notifier.as_deref(),
            &already_notified,
            &HashSet::new(),
        )
        .await
        .map_err(|error| error.0)?;
        terminate_indexed_sessions_for_username(&store, MGT_SESSION_NAMESPACE, username, now)
            .await
            .map_err(|error| error.into_brain_id_exception())?;
        crate::session_termination::revoke_mgt_token_sessions(&self.redis, username)
            .await
            .map_err(|error| error.0)?;
        crate::session_termination::revoke_uc_token_sessions(&self.redis, username)
            .await
            .map_err(|error| error.0)?;
        let mut all_sessions: HashSet<String> = auth_session_ids.into_iter().collect();
        all_sessions.extend(token_session_ids);
        let all_sessions: Vec<String> = all_sessions.into_iter().collect();
        crate::session_termination::enqueue_logout_notifications(&self.pool, &all_sessions).await;
        Ok(())
    }
}

fn processor_dependencies(
    state: &AppState,
    store: Arc<SqlIdentitySourceStore>,
) -> ProcessorDependencies {
    let mail_publisher: Arc<dyn MailPublisher> = match state.rabbitmq.as_ref() {
        Some(factory) => factory.mail_publisher(None),
        None => Arc::new(crate::otp::LoggingMailPublisher),
    };
    ProcessorDependencies {
        mail_publisher,
        password_encoder: Arc::new(SyncPasswordEncoder),
        password_generator: Arc::new(DefaultPasswordGenerator::new()),
        transaction_manager: store.clone(),
        identity_source_repository: store.clone(),
        sync_history_repository: store.clone(),
        sync_record_repository: store.clone(),
        storage: Arc::new(SettingStorage {
            pool: state.pool.clone(),
        }),
        avatar_fetcher: Arc::new(HttpAvatarFetcher::new()),
        session_terminators: vec![Arc::new(MgtSessionTerminator {
            redis: state.redis.clone(),
            rabbitmq: state.rabbitmq.clone(),
            pool: state.pool.clone(),
        })],
    }
}

fn build_factory_with_store(
    state: &AppState,
    store: Arc<SqlIdentitySourceStore>,
) -> DefaultIdentitySourceFactory {
    let base = IdentitySourcePostProcessorBase::new(processor_dependencies(state, store.clone()));
    let user_processor = DefaultIdentitySourceUserPostProcessor::new(
        base.clone(),
        store.clone(),
        store.clone(),
        store.clone(),
        store.clone(),
        store.clone(),
    );
    let dept_processor = DefaultIdentitySourceDeptPostProcessor::new(
        base.clone(),
        store.clone(),
        store.clone(),
        store.clone(),
    );
    let event_processor = DefaultIdentitySourceEventPostProcessor::new(
        base,
        EventProcessorRepositories {
            user_repository: store.clone(),
            organization_repository: store.clone(),
            organization_member_repository: store.clone(),
            app_access_policy_repository: store.clone(),
            event_record_repository: store.clone(),
            user_detail_repository: store.clone(),
            user_group_member_repository: store,
        },
    );
    DefaultIdentitySourceFactory::plain(
        Arc::new(user_processor),
        Arc::new(dept_processor),
        Arc::new(event_processor),
    )
}

pub fn build_identity_source_factory(state: &AppState) -> DefaultIdentitySourceFactory {
    let store = Arc::new(SqlIdentitySourceStore::new(state.pool.clone()));
    build_factory_with_store(state, store)
}

pub struct IdentitySourceSyncRuntime {
    pub registry: Arc<IdentitySourceBeanRegistry>,
    pub listener: Arc<IdentitySourceEventListenerRunner<IdentitySourceBeanRegistry>>,
    pub redis_url: String,
}

impl IdentitySourceSyncRuntime {
    pub async fn start(state: &AppState) -> Result<Arc<Self>, BrainIdException> {
        let aes_secret = crate::handlers::db::aes_secret(&state.pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let store =
            Arc::new(SqlIdentitySourceStore::new(state.pool.clone()).with_aes_secret(aes_secret));
        let factory = Arc::new(build_factory_with_store(state, store.clone()));
        let container = Arc::new(InMemoryIdentitySourceBeanContainer::new());
        let scheduler = Arc::new(CronSyncTaskScheduler::new());
        let lock = Arc::new(RedisSyncLock::new(state.redis.clone()));
        let registry = Arc::new(
            IdentitySourceBeanRegistry::start(
                store,
                factory,
                container,
                scheduler,
                lock,
                brainid_synchronizer::task::DEFAULT_LOCK_KEY_PREFIX,
            )
            .await?,
        );
        let listener = Arc::new(IdentitySourceEventListenerRunner::new(registry.clone()));
        Ok(Arc::new(Self {
            registry,
            listener,
            redis_url: brainid_core::config::redis_url(),
        }))
    }

    pub fn spawn(self: &Arc<Self>) {
        let listener = self.listener.clone();
        let redis_url = self.redis_url.clone();
        tokio::spawn(async move {
            listen_for_identity_source_events(&redis_url, listener).await;
        });
    }
}
