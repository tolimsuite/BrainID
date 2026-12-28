mod common;

use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;

use brainid_oapi_sdk::{
    ClockFn, InMemoryLogoutStore, InMemoryPendingLoginStore, InMemorySessionStore, LogoutStore,
    PendingLogin, PendingLoginStore, Session, SessionStore,
};
use serde_json::Map;

fn fixed_clock(initial: u64) -> (Arc<AtomicU64>, ClockFn) {
    let cell = Arc::new(AtomicU64::new(initial));
    let cell_ref = cell.clone();
    let clock: ClockFn = Arc::new(move || cell_ref.load(Ordering::SeqCst));
    (cell, clock)
}

fn session(id: &str, subject: &str, sid: Option<&str>, expires_at: u64) -> Session {
    Session {
        session_id: id.to_string(),
        subject: subject.to_string(),
        sid: sid.map(str::to_string),
        id_token: format!("id-{id}"),
        access_token: format!("access-{id}"),
        refresh_token: None,
        claims: Map::new(),
        created_at: 100,
        last_accessed_at: 100,
        expires_at,
    }
}

#[tokio::test]
async fn session_store_indexes_deletes_and_ttl_cleanup() {
    let (clock, clock_fn) = fixed_clock(100);
    let store = InMemorySessionStore::with_clock(clock_fn);
    store.save_session(session("s1", "u1", Some("sid-1"), 200)).await.unwrap();
    store.save_session(session("s2", "u1", Some("sid-2"), 200)).await.unwrap();
    store.save_session(session("s3", "u2", Some("sid-1"), 200)).await.unwrap();
    store.save_session(session("s4", "u2", None, 200)).await.unwrap();
    assert_eq!(store.len().await.unwrap(), 4);

    // Re-saving same session id does not duplicate indexes.
    let mut updated = session("s1", "u1", Some("sid-1"), 300);
    updated.last_accessed_at = 150;
    store.save_session(updated.clone()).await.unwrap();
    assert_eq!(store.get_session("s1").await.unwrap(), Some(updated));
    assert_eq!(store.delete_sessions_by_sid("sid-1").await.unwrap(), 2);
    assert!(store.get_session("s1").await.unwrap().is_none());
    assert!(store.get_session("s3").await.unwrap().is_none());
    assert_eq!(store.len().await.unwrap(), 2);

    // Deleted via sid no longer appears under subject index.
    store.delete_sessions_by_subject("u2").await.unwrap();
    assert!(store.get_session("s4").await.unwrap().is_none());
    assert_eq!(store.len().await.unwrap(), 1);
    store.delete_sessions_by_subject("u1").await.unwrap();
    assert_eq!(store.len().await.unwrap(), 0);
    assert!(!store.delete_session("missing").await.unwrap());

    // TTL cleanup on access.
    store.save_session(session("exp", "u3", None, 200)).await.unwrap();
    clock.store(199, Ordering::SeqCst);
    assert!(store.get_session("exp").await.unwrap().is_some());
    clock.store(200, Ordering::SeqCst);
    assert!(store.get_session("exp").await.unwrap().is_none());
    assert_eq!(store.len().await.unwrap(), 0);

    store.save_session(session("del", "u4", None, 500)).await.unwrap();
    assert!(store.delete_session("del").await.unwrap());
    assert!(!store.delete_session("del").await.unwrap());
}

#[tokio::test]
async fn pending_login_store_concurrent_consume_is_atomic() {
    let (clock, clock_fn) = fixed_clock(100);
    let store = Arc::new(InMemoryPendingLoginStore::with_clock(clock_fn));
    let pending = PendingLogin {
        state: "state-race".to_string(),
        nonce: "nonce".to_string(),
        code_verifier: "verifier".to_string(),
        redirect_after: "/".to_string(),
        created_at: 100,
        request_id: String::new(),
    };
    store.save_pending_login(pending.clone(), 50).await.unwrap();
    assert_eq!(store.peek_pending_login("state-race").await.unwrap(), Some(pending.clone()));

    let mut handles = Vec::new();
    for _ in 0..12 {
        let store = store.clone();
        handles.push(tokio::spawn(async move {
            store
                .consume_pending_login("state-race")
                .await
                .unwrap()
                .is_some()
        }));
    }
    let mut winners = 0;
    for handle in handles {
        if handle.await.unwrap() {
            winners += 1;
        }
    }
    assert_eq!(winners, 1);

    store.save_pending_login(pending.clone(), 10).await.unwrap();
    clock.store(110, Ordering::SeqCst);
    assert!(store.consume_pending_login("state-race").await.unwrap().is_none());
    assert!(store.is_empty().await.unwrap());
}

#[tokio::test]
async fn logout_store_ttl_dedupe_and_revocation() {
    let (clock, clock_fn) = fixed_clock(1000);
    let store = InMemoryLogoutStore::with_clock(clock_fn);

    assert!(store.mark_jti_seen("jti-1", 10).await.unwrap());
    assert!(!store.mark_jti_seen("jti-1", 10).await.unwrap());
    assert!(store.revoked_jti("jti-1").await.unwrap());

    store.mark_revoked_sid("sid-1", 10).await.unwrap();
    store.mark_revoked_subject("sub-1", 10).await.unwrap();
    assert!(store.revoked_sid("sid-1").await.unwrap());
    assert!(store.revoked_subject("sub-1").await.unwrap());
    assert!(!store.revoked_sid("sid-other").await.unwrap());
    assert!(!store.revoked_subject("sub-other").await.unwrap());
    assert!(!store.revoked_jti("jti-other").await.unwrap());

    clock.store(1009, Ordering::SeqCst);
    assert!(store.revoked_jti("jti-1").await.unwrap());
    assert!(store.revoked_sid("sid-1").await.unwrap());
    assert!(store.revoked_subject("sub-1").await.unwrap());

    clock.store(1010, Ordering::SeqCst);
    assert!(!store.revoked_jti("jti-1").await.unwrap());
    assert!(!store.revoked_sid("sid-1").await.unwrap());
    assert!(!store.revoked_subject("sub-1").await.unwrap());
    // Expired jti can be seen as new again.
    assert!(store.mark_jti_seen("jti-1", 10).await.unwrap());
}

#[tokio::test]
async fn stores_are_thread_safe_under_concurrency() {
    let store = Arc::new(InMemorySessionStore::new());
    let mut handles = Vec::new();
    for index in 0..32 {
        let store = store.clone();
        handles.push(tokio::spawn(async move {
            let now = common::now_seconds();
            let item = Session {
                session_id: format!("concurrent-{index}"),
                subject: format!("user-{}", index % 4),
                sid: Some(format!("sid-{}", index % 8)),
                id_token: "id".to_string(),
                access_token: "access".to_string(),
                refresh_token: None,
                claims: Map::new(),
                created_at: now,
                last_accessed_at: now,
                expires_at: now + 3600,
            };
            store.save_session(item).await.unwrap();
            assert!(store.get_session(&format!("concurrent-{index}")).await.unwrap().is_some());
        }));
    }
    for handle in handles {
        handle.await.unwrap();
    }
    assert_eq!(store.len().await.unwrap(), 32);
    assert_eq!(
        store.delete_sessions_by_subject("user-0").await.unwrap(),
        8
    );
    assert_eq!(store.len().await.unwrap(), 24);
    // sid-1 groups indices 1, 9, 17, 25 (all subject user-1).
    assert_eq!(store.delete_sessions_by_sid("sid-1").await.unwrap(), 4);
    assert_eq!(store.len().await.unwrap(), 20);
}
