use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::Duration;

use async_trait::async_trait;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use tokio::sync::Notify;
use tokio::task::JoinHandle;
use uuid::Uuid;

use crate::task::{LockLease, SyncLock};

const RELEASE_SCRIPT: &str = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
const RENEW_SCRIPT: &str = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('pexpire', KEYS[1], ARGV[2]) else return 0 end";

pub struct RedisSyncLock {
    redis: ConnectionManager,
}

impl RedisSyncLock {
    pub fn new(redis: ConnectionManager) -> Self {
        Self { redis }
    }

    fn renewal_delay(lease: Duration) -> Duration {
        std::cmp::max(lease / 3, Duration::from_millis(1))
    }
}

fn redis_error(error: redis::RedisError) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

struct RedisLease {
    redis: ConnectionManager,
    key: String,
    token: String,
    closed: Arc<AtomicBool>,
    lost: Arc<Notify>,
    renewal: JoinHandle<()>,
}

#[async_trait]
impl LockLease for RedisLease {
    async fn release(&self) -> Result<(), BrainIdException> {
        self.closed.store(true, Ordering::SeqCst);
        self.lost.notify_waiters();
        self.renewal.abort();
        let mut connection = self.redis.clone();
        let _: i64 = redis::cmd("EVAL")
            .arg(RELEASE_SCRIPT)
            .arg(1)
            .arg(&self.key)
            .arg(&self.token)
            .query_async(&mut connection)
            .await
            .map_err(redis_error)?;
        Ok(())
    }

    async fn wait_until_lost(&self) {
        loop {
            let notified = self.lost.notified();
            if self.closed.load(Ordering::SeqCst) {
                return;
            }
            notified.await;
        }
    }
}

impl Drop for RedisLease {
    fn drop(&mut self) {
        self.closed.store(true, Ordering::SeqCst);
        self.lost.notify_waiters();
        self.renewal.abort();
    }
}

#[async_trait]
impl SyncLock for RedisSyncLock {
    async fn try_lock_with_renewal(
        &self,
        key: &str,
        lease: Duration,
    ) -> Result<Option<Box<dyn LockLease>>, BrainIdException> {
        let token = Uuid::new_v4().to_string();
        let ttl_millis = u64::try_from(lease.as_millis()).unwrap_or(u64::MAX).max(1);
        let mut connection = self.redis.clone();
        let acquired: Option<String> = redis::cmd("SET")
            .arg(key)
            .arg(&token)
            .arg("NX")
            .arg("PX")
            .arg(ttl_millis)
            .query_async(&mut connection)
            .await
            .map_err(redis_error)?;
        if acquired.is_none() {
            return Ok(None);
        }
        let closed = Arc::new(AtomicBool::new(false));
        let lost = Arc::new(Notify::new());
        let renewal = {
            let redis = self.redis.clone();
            let key = key.to_string();
            let token = token.clone();
            let closed = closed.clone();
            let lost = lost.clone();
            let delay = Self::renewal_delay(lease);
            tokio::spawn(async move {
                let mut interval =
                    tokio::time::interval_at(tokio::time::Instant::now() + delay, delay);
                interval.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
                loop {
                    interval.tick().await;
                    if closed.load(Ordering::SeqCst) {
                        break;
                    }
                    let mut connection = redis.clone();
                    let renewed: Result<i64, redis::RedisError> = redis::cmd("EVAL")
                        .arg(RENEW_SCRIPT)
                        .arg(1)
                        .arg(&key)
                        .arg(&token)
                        .arg(ttl_millis.to_string())
                        .query_async(&mut connection)
                        .await;
                    match renewed {
                        Ok(1) => {}
                        Ok(_) => {
                            closed.store(true, Ordering::SeqCst);
                            lost.notify_waiters();
                            break;
                        }
                        Err(error) => {
                            tracing::warn!(
                                error = %error,
                                "{}",
                                Messages::get("log.support.lock.renew_failed", std::slice::from_ref(&key))
                            );
                            closed.store(true, Ordering::SeqCst);
                            lost.notify_waiters();
                            break;
                        }
                    }
                }
            })
        };
        Ok(Some(Box::new(RedisLease {
            redis: self.redis.clone(),
            key: key.to_string(),
            token,
            closed,
            lost,
            renewal,
        })))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn renewal_delay_is_one_third_of_the_lease_with_a_floor() {
        assert_eq!(
            RedisSyncLock::renewal_delay(Duration::from_secs(30)),
            Duration::from_secs(10)
        );
        assert_eq!(
            RedisSyncLock::renewal_delay(Duration::from_millis(1)),
            Duration::from_millis(1)
        );
    }
}
