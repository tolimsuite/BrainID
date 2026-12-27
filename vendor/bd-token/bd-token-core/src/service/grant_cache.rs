use std::collections::HashMap;
use std::future::Future;
use std::sync::{Arc, RwLock};
use std::time::{Duration, Instant};

use crate::config::BdTokenConfig;
use crate::error::BdTokenResult;

const SHARD_COUNT: usize = 8;

const SHARD_MASK: usize = SHARD_COUNT - 1;

const KEY_SEP: char = '\u{1}';

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GrantKind {
    Permission,

    Role,
}

impl GrantKind {
    #[inline]
    fn tag(self) -> char {
        match self {
            Self::Permission => 'p',
            Self::Role => 'r',
        }
    }
}

struct CacheEntry {
    value: Arc<[String]>,
    expires_at: Instant,
}

type FlightMap = HashMap<String, Arc<tokio::sync::Mutex<()>>>;
type FlightShards = Box<[tokio::sync::Mutex<FlightMap>]>;

pub struct GrantCache {
    shards: Box<[RwLock<HashMap<String, CacheEntry>>]>,

    flights: FlightShards,
    ttl: Duration,
    max_per_shard: usize,
    single_flight: bool,
}

impl std::fmt::Debug for GrantCache {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("GrantCache")
            .field("ttl", &self.ttl)
            .field("max_per_shard", &self.max_per_shard)
            .field("single_flight", &self.single_flight)
            .finish()
    }
}

impl GrantCache {
    pub fn new(ttl: Duration, max_entries: usize, single_flight: bool) -> Self {
        let max_per_shard = (max_entries / SHARD_COUNT).max(1);
        let shards = (0..SHARD_COUNT)
            .map(|_| RwLock::new(HashMap::new()))
            .collect::<Vec<_>>()
            .into_boxed_slice();
        let flights = (0..SHARD_COUNT)
            .map(|_| tokio::sync::Mutex::new(HashMap::new()))
            .collect::<Vec<_>>()
            .into_boxed_slice();
        Self {
            shards,
            flights,
            ttl,
            max_per_shard,
            single_flight,
        }
    }

    pub fn from_config(config: &BdTokenConfig) -> Option<Arc<Self>> {
        config.grant_cache_duration().map(|ttl| {
            Arc::new(Self::new(
                ttl,
                config.grant_cache_max_entries,
                config.grant_cache_single_flight,
            ))
        })
    }

    pub fn cache_key(kind: GrantKind, login_type: &str, login_id: &str) -> String {
        let mut key = String::with_capacity(2 + login_type.len() + 1 + login_id.len());
        key.push(kind.tag());
        key.push(KEY_SEP);
        key.push_str(login_type);
        key.push(KEY_SEP);
        key.push_str(login_id);
        key
    }

    #[inline]
    fn fnv1a(key: &str) -> usize {
        let mut hash = 0xcbf29ce484222325u64;
        for byte in key.as_bytes() {
            hash ^= u64::from(*byte);
            hash = hash.wrapping_mul(0x100000001b3);
        }
        hash as usize
    }

    #[inline]
    fn shard_of(&self, key: &str) -> &RwLock<HashMap<String, CacheEntry>> {
        match self.shards.get(Self::fnv1a(key) & SHARD_MASK) {
            Some(s) => s,
            None => unreachable!("fnv1a masked to SHARD_COUNT"),
        }
    }

    #[inline]
    fn flight_shard(&self, key: &str) -> &tokio::sync::Mutex<FlightMap> {
        match self.flights.get(Self::fnv1a(key) & SHARD_MASK) {
            Some(s) => s,
            None => unreachable!("fnv1a masked to SHARD_COUNT"),
        }
    }

    fn peek(&self, key: &str) -> Option<Arc<[String]>> {
        let guard = self.shard_of(key).read().ok()?;
        let entry = guard.get(key)?;
        if entry.expires_at > Instant::now() {
            Some(Arc::clone(&entry.value))
        } else {
            None
        }
    }

    fn put(&self, key: String, value: Arc<[String]>) {
        let Ok(mut guard) = self.shard_of(&key).write() else {
            return;
        };
        let now = Instant::now();

        if guard.len() >= self.max_per_shard && !guard.contains_key(&key) {
            guard.retain(|_, entry| entry.expires_at > now);

            if guard.len() >= self.max_per_shard {
                let victim = guard
                    .iter()
                    .min_by_key(|(_, entry)| entry.expires_at)
                    .map(|(k, _)| k.clone());
                if let Some(victim) = victim {
                    guard.remove(&victim);
                }
            }
        }

        guard.insert(
            key,
            CacheEntry {
                value,
                expires_at: now + self.ttl,
            },
        );
    }

    pub async fn get_or_load<F, Fut>(&self, key: String, loader: F) -> BdTokenResult<Arc<[String]>>
    where
        F: FnOnce() -> Fut,
        Fut: Future<Output = BdTokenResult<Vec<String>>>,
    {
        if let Some(hit) = self.peek(&key) {
            return Ok(hit);
        }

        if !self.single_flight {
            let value: Arc<[String]> = loader().await?.into();
            self.put(key, Arc::clone(&value));
            return Ok(value);
        }

        let gate = {
            let mut flights = self.flight_shard(&key).lock().await;
            Arc::clone(
                flights
                    .entry(key.clone())
                    .or_insert_with(|| Arc::new(tokio::sync::Mutex::new(()))),
            )
        };
        let _permit = gate.lock().await;

        if let Some(hit) = self.peek(&key) {
            self.release_flight(&key).await;
            return Ok(hit);
        }

        match loader().await {
            Ok(list) => {
                let value: Arc<[String]> = list.into();
                self.put(key.clone(), Arc::clone(&value));
                self.release_flight(&key).await;
                Ok(value)
            }
            Err(err) => {
                self.release_flight(&key).await;
                Err(err)
            }
        }
    }

    async fn release_flight(&self, key: &str) {
        self.flight_shard(key).lock().await.remove(key);
    }

    pub fn invalidate(&self, key: &str) {
        if let Ok(mut guard) = self.shard_of(key).write() {
            guard.remove(key);
        }
    }

    pub fn invalidate_account(&self, login_type: &str, login_id: &str) {
        self.invalidate(&Self::cache_key(
            GrantKind::Permission,
            login_type,
            login_id,
        ));
        self.invalidate(&Self::cache_key(GrantKind::Role, login_type, login_id));
    }

    pub fn clear(&self) {
        for shard in self.shards.iter() {
            if let Ok(mut guard) = shard.write() {
                guard.clear();
            }
        }
    }

    pub fn len(&self) -> usize {
        self.shards
            .iter()
            .filter_map(|shard| shard.read().ok().map(|g| g.len()))
            .sum()
    }

    pub fn is_empty(&self) -> bool {
        self.len() == 0
    }
}
