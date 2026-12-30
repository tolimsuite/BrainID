use std::sync::Arc;

use bd_token_core::{BdTokenConfig, BdTokenManager, TokenValue};
use bd_token_storage_memory::MemoryStorage;
use brainid_bd_token::session::SessionStore;
use serde_json::json;

fn memory_store() -> (Arc<BdTokenManager>, SessionStore) {
    let manager = Arc::new(
        BdTokenConfig::builder()
            .storage(Arc::new(MemoryStorage::new()))
            .storage_key_prefix(brainid_bd_token::session::STORAGE_KEY_PREFIX)
            .timeout(brainid_bd_token::session::SESSION_TIMEOUT_SECONDS)
            .build(),
    );
    (manager.clone(), SessionStore::from_manager(manager))
}

#[tokio::test]
async fn attributes_survive_login_and_are_removed_on_logout() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    store
        .set_attribute(
            &session_id,
            "brainid.auth.authentication",
            json!({ "authenticated": true }),
        )
        .await
        .expect("set attribute");
    assert_eq!(
        store
            .get_attribute(&session_id, "brainid.auth.authentication")
            .await
            .expect("get attribute"),
        Some(json!({ "authenticated": true }))
    );
    assert!(!store.is_logged_in(&session_id).await);

    store
        .establish_login(
            &session_id,
            "user-1",
            Some(json!({ "provider": "password" })),
        )
        .await
        .expect("establish login");
    assert!(store.is_logged_in(&session_id).await);
    let info = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .expect("token info");
    assert_eq!(info.login_id.as_ref(), "user-1");
    assert_eq!(info.login_type.as_ref(), "sso");
    assert_eq!(
        store
            .get_attribute(&session_id, "brainid.auth.authentication")
            .await
            .expect("get attribute"),
        Some(json!({ "authenticated": true }))
    );

    store
        .delete_session(&session_id)
        .await
        .expect("delete session");
    assert!(!store.is_logged_in(&session_id).await);
    assert_eq!(
        store
            .get_attribute(&session_id, "brainid.auth.authentication")
            .await
            .expect("get attribute"),
        None
    );
}

#[tokio::test]
async fn rotation_moves_attributes_to_a_new_session_id() {
    let (_manager, store) = memory_store();
    let old_session_id = uuid::Uuid::new_v4().to_string();
    store
        .set_attribute(&old_session_id, "saved_request", json!({ "url": "/next" }))
        .await
        .expect("set attribute");

    let new_session_id = store
        .rotate_session_id(&old_session_id)
        .await
        .expect("rotate");
    assert_ne!(new_session_id, old_session_id);
    assert_eq!(
        store
            .get_attribute(&old_session_id, "saved_request")
            .await
            .expect("old"),
        None
    );
    assert_eq!(
        store
            .get_attribute(&new_session_id, "saved_request")
            .await
            .expect("new"),
        Some(json!({ "url": "/next" }))
    );
}

#[tokio::test]
async fn concurrent_limit_logs_out_least_recently_used_tokens_except_current() {
    let (manager, store) = memory_store();
    let current = uuid::Uuid::new_v4().to_string();
    let older = uuid::Uuid::new_v4().to_string();
    let oldest = uuid::Uuid::new_v4().to_string();
    for session_id in [&oldest, &older, &current] {
        store
            .establish_login(session_id, "user-limit", None)
            .await
            .expect("establish login");
    }

    let expired = store
        .enforce_session_limit("user-limit", &current, 2)
        .await
        .expect("enforce session limit");
    assert_eq!(expired.len(), 1);
    assert!(store.is_logged_in(&current).await);
    assert_eq!(
        manager
            .get_all_tokens_by_login_id("sso", "user-limit")
            .await
            .expect("list tokens")
            .len(),
        2
    );
    assert!(
        store
            .enforce_session_limit("user-limit", &current, 2)
            .await
            .expect("check again")
            .is_empty()
    );
    assert!(store.is_logged_in(&current).await);
}

#[tokio::test]
async fn active_session_ids_excludes_logged_out_tokens() {
    let (_manager, store) = memory_store();
    let first = uuid::Uuid::new_v4().to_string();
    let second = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(&first, "user-list", None)
        .await
        .expect("first login");
    store
        .establish_login(&second, "user-list", None)
        .await
        .expect("second login");
    let mut active = store
        .active_session_ids("user-list")
        .await
        .expect("list sessions");
    active.sort();
    let mut expected = vec![first.clone(), second.clone()];
    expected.sort();
    assert_eq!(active, expected);
    store.delete_session(&first).await.expect("delete first");
    assert_eq!(
        store
            .active_session_ids("user-list")
            .await
            .expect("list again"),
        vec![second]
    );
    assert!(
        store
            .active_session_ids(" ")
            .await
            .expect("blank login")
            .is_empty()
    );
}

#[tokio::test]
async fn touch_extends_sliding_expiry_and_updates_last_active_time() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(&session_id, "user-touch", None)
        .await
        .unwrap();
    let before = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    let key = manager.keys().token_info(&session_id);
    let before_ttl = manager.dao().ttl(&key).await.unwrap().unwrap();
    let timeout =
        std::time::Duration::from_secs(brainid_bd_token::session::SESSION_TIMEOUT_SECONDS as u64);
    assert!(before_ttl <= timeout);
    tokio::time::sleep(std::time::Duration::from_millis(20)).await;
    store.touch_last_access(&session_id).await.unwrap();
    let after = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    assert!(after.last_active_time > before.last_active_time);
    assert!(after.expire_time > before.expire_time);
    let after_ttl = manager.dao().ttl(&key).await.unwrap().unwrap();
    assert!(after_ttl <= timeout);
    assert!(after_ttl >= timeout - std::time::Duration::from_secs(5));
}

#[tokio::test]
async fn touch_preserves_remember_me_expiry() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(
            &session_id,
            "user-remember-touch",
            Some(json!({ "rememberMe": true, "username": "remember-touch" })),
        )
        .await
        .unwrap();
    let before = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    let key = manager.keys().token_info(&session_id);
    let before_ttl = manager.dao().ttl(&key).await.unwrap().unwrap();
    tokio::time::sleep(std::time::Duration::from_millis(20)).await;
    store.touch_last_access(&session_id).await.unwrap();
    let after = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    assert!(after.last_active_time > before.last_active_time);
    assert_eq!(after.expire_time, before.expire_time);
    let after_ttl = manager.dao().ttl(&key).await.unwrap().unwrap();
    assert!(after_ttl <= before_ttl);
    assert!(after_ttl >= before_ttl - std::time::Duration::from_secs(2));
}

#[tokio::test]
async fn attribute_updates_preserve_token_session_ttl() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(&session_id, "user-attr-ttl", None)
        .await
        .unwrap();
    store
        .set_attribute(&session_id, "profile", json!({ "name": "a" }))
        .await
        .unwrap();
    store
        .renew_session_timeout(&session_id, 7200)
        .await
        .unwrap();
    let session_key = manager.keys().token_session(&session_id);
    let before = manager
        .dao()
        .ttl(&session_key)
        .await
        .unwrap()
        .expect("token session ttl");
    assert!(before > std::time::Duration::from_secs(7000));
    store
        .set_attribute(&session_id, "profile", json!({ "name": "b" }))
        .await
        .unwrap();
    let after = manager
        .dao()
        .ttl(&session_key)
        .await
        .unwrap()
        .expect("token session ttl after attribute update");
    assert!(
        after > std::time::Duration::from_secs(7000),
        "attribute update shrank token-session ttl to {after:?}"
    );
    assert_eq!(
        store.get_attribute(&session_id, "profile").await.unwrap(),
        Some(json!({ "name": "b" }))
    );
}

#[tokio::test]
async fn touch_changes_which_token_the_concurrent_limit_expires() {
    let (_manager, store) = memory_store();
    let oldest = uuid::Uuid::new_v4().to_string();
    let other = uuid::Uuid::new_v4().to_string();
    let current = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(&oldest, "user-touch-limit", None)
        .await
        .unwrap();
    tokio::time::sleep(std::time::Duration::from_millis(5)).await;
    store
        .establish_login(&other, "user-touch-limit", None)
        .await
        .unwrap();
    tokio::time::sleep(std::time::Duration::from_millis(5)).await;
    store
        .establish_login(&current, "user-touch-limit", None)
        .await
        .unwrap();
    tokio::time::sleep(std::time::Duration::from_millis(5)).await;
    store.touch_last_access(&oldest).await.unwrap();
    let expired = store
        .enforce_session_limit("user-touch-limit", &current, 2)
        .await
        .unwrap();
    assert_eq!(expired, vec![other]);
    assert!(store.is_logged_in(&oldest).await);
}

#[test]
fn token_info_storage_key_matches_bd_token_key_layout() {
    let (manager, _store) = memory_store();
    assert_eq!(
        brainid_bd_token::session::token_info_storage_key("session-layout-check"),
        manager.keys().token_info("session-layout-check")
    );
}

#[tokio::test]
async fn renew_session_timeout_extends_token_and_index_ttls() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    let login_id = "user-remember";
    store
        .set_attribute(
            &session_id,
            "remember-test",
            json!({ "authenticated": true }),
        )
        .await
        .unwrap();
    store
        .establish_login(
            &session_id,
            login_id,
            Some(json!({ "username": "remember-me-user" })),
        )
        .await
        .unwrap();
    let before = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    store
        .renew_session_timeout(&session_id, 7200)
        .await
        .unwrap();
    let after = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    let before_expiry = before.expire_time.unwrap().timestamp();
    let after_expiry = after.expire_time.unwrap().timestamp();
    assert!(after_expiry - before_expiry > 5000);
    let login_type = brainid_bd_token::session::AUTH_LOGIN_TYPE;
    for key in [
        manager.keys().token_info(&session_id),
        manager.keys().token_session(&session_id),
        manager.keys().token_id_mapping(&session_id),
        manager.keys().login_token_index(login_type, login_id),
    ] {
        let ttl = manager
            .dao()
            .ttl(&key)
            .await
            .unwrap()
            .unwrap_or_else(|| panic!("missing ttl for {key}"));
        assert!(
            ttl > std::time::Duration::from_secs(7000),
            "ttl for {key} was {ttl:?}"
        );
    }
    assert_eq!(
        manager
            .get_all_tokens_by_login_id(login_type, login_id)
            .await
            .unwrap()
            .len(),
        1
    );
}

#[tokio::test]
async fn sso_client_login_type_is_isolated_from_auth_sessions() {
    let (manager, auth_store) = memory_store();
    let client_store = SessionStore::from_manager_for_login_type(
        manager.clone(),
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
    );
    let session_id = uuid::Uuid::new_v4().to_string();
    client_store
        .set_attribute(
            &session_id,
            "brainid.client.session",
            json!({ "id": "client" }),
        )
        .await
        .unwrap();
    client_store
        .establish_login(
            &session_id,
            "user-client",
            Some(json!({ "username": "client-user" })),
        )
        .await
        .unwrap();
    let info = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .unwrap();
    assert_eq!(info.login_type.as_ref(), "sso_client");
    assert_eq!(
        client_store
            .active_session_ids("user-client")
            .await
            .unwrap(),
        vec![session_id.clone()]
    );
    assert!(
        auth_store
            .active_session_ids("user-client")
            .await
            .unwrap()
            .is_empty()
    );
    client_store.delete_session(&session_id).await.unwrap();
    assert!(
        client_store
            .active_session_ids("user-client")
            .await
            .unwrap()
            .is_empty()
    );
}

#[tokio::test]
async fn sso_client_renew_extends_client_login_indexes() {
    let (manager, _) = memory_store();
    let client_store = SessionStore::from_manager_for_login_type(
        manager.clone(),
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
    );
    let session_id = uuid::Uuid::new_v4().to_string();
    let login_id = "user-client-renew";
    client_store
        .set_attribute(
            &session_id,
            "brainid.client.session",
            json!({ "id": "client" }),
        )
        .await
        .unwrap();
    client_store
        .establish_login(&session_id, login_id, None)
        .await
        .unwrap();
    client_store
        .renew_session_timeout(&session_id, 7200)
        .await
        .unwrap();
    let login_type = brainid_bd_token::session::CLIENT_LOGIN_TYPE;
    for key in [
        manager.keys().token_info(&session_id),
        manager.keys().token_session(&session_id),
        manager.keys().login_token_index(login_type, login_id),
        manager.keys().login_token(login_type, login_id),
        manager.keys().account_session(login_type, login_id),
    ] {
        let ttl = manager
            .dao()
            .ttl(&key)
            .await
            .unwrap()
            .unwrap_or_else(|| panic!("missing ttl for {key}"));
        assert!(
            ttl > std::time::Duration::from_secs(7000),
            "ttl for {key} was {ttl:?}"
        );
    }
}

#[tokio::test]
async fn establish_login_with_device_records_the_device_id_on_the_token() {
    let (manager, store) = memory_store();
    let session_id = uuid::Uuid::new_v4().to_string();
    store
        .establish_login_with_device(
            &session_id,
            "user-device",
            Some(json!({ "username": "alice" })),
            Some("  browser-device-1  "),
        )
        .await
        .expect("establish device login");
    let info = manager
        .get_token_info(&TokenValue::new(&session_id))
        .await
        .expect("token info");
    assert_eq!(info.device.as_deref(), Some("browser-device-1"));
    assert_eq!(info.login_id.as_ref(), "user-device");
    assert!(store.is_logged_in(&session_id).await);

    let without_device = uuid::Uuid::new_v4().to_string();
    store
        .establish_login(&without_device, "user-device", None)
        .await
        .expect("establish login without device");
    let info = manager
        .get_token_info(&TokenValue::new(&without_device))
        .await
        .expect("token info");
    assert_eq!(info.device, None);

    store.delete_session(&session_id).await.expect("cleanup");
    store
        .delete_session(&without_device)
        .await
        .expect("cleanup");
}

#[tokio::test]
async fn lists_sessions_across_login_types_with_metadata_and_filters() {
    let (manager, auth_store) = memory_store();
    let client_store = SessionStore::from_manager_for_login_type(
        manager.clone(),
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
    );
    let auth_session = uuid::Uuid::new_v4().to_string();
    let client_session = uuid::Uuid::new_v4().to_string();
    let other_session = uuid::Uuid::new_v4().to_string();
    auth_store
        .establish_login_with_device(
            &auth_session,
            "user-1",
            Some(json!({
                "username": "alice",
                "service": "auth",
                "providerType": "password",
                "deviceId": "device-1"
            })),
            Some("device-1"),
        )
        .await
        .expect("auth login");
    auth_store
        .set_attribute(
            &auth_session,
            "brainid.auth.authentication",
            json!({
                "authenticated": true,
                "username": "alice",
                "userType": {"type": "user", "name": "User"},
                "providerType": "password"
            }),
        )
        .await
        .expect("auth attribute");
    client_store
        .establish_login_with_device(
            &client_session,
            "user-1",
            Some(json!({
                "username": "alice",
                "service": "mgt",
                "serviceUrl": "http://mgt",
                "deviceId": "device-1"
            })),
            Some("device-1"),
        )
        .await
        .expect("client login");
    client_store
        .set_attribute(
            &client_session,
            "brainid.client.session",
            json!({
                "id": client_session,
                "service": "mgt",
                "creationTime": 1_700_000_000_000_i64,
                "lastAccessedTime": 1_700_000_001_000_i64,
                "maxInactiveIntervalSeconds": 3600,
                "attributes": {
                    "BRAINID_SECURITY_CONTEXT": {
                        "authentication": {
                            "authenticated": true,
                            "principal": {
                                "id": "user-1",
                                "username": "alice",
                                "userType": {"type": "admin", "name": "Administrator"}
                            },
                            "details": {
                                "authenticationProvider": {"type": "oidc", "name": "OIDC"},
                                "geoLocation": {"ip": "127.0.0.1"},
                                "userAgent": {"browser": "Chrome"}
                            }
                        }
                    }
                }
            }),
        )
        .await
        .expect("client attribute");
    auth_store
        .establish_login_with_device(
            &other_session,
            "user-2",
            Some(json!({"username": "bob", "service": "uc"})),
            Some("device-2"),
        )
        .await
        .expect("other login");

    let store = SessionStore::from_manager(manager.clone());
    let all = store
        .list_active_sessions(&brainid_bd_token::session::SessionFilter::default())
        .await
        .expect("list sessions");
    assert_eq!(all.len(), 3);
    let auth = all
        .iter()
        .find(|session| session.session_id == auth_session)
        .expect("auth session listed");
    assert_eq!(auth.user_id, "user-1");
    assert_eq!(auth.username.as_deref(), Some("alice"));
    assert_eq!(auth.app_code.as_deref(), Some("auth"));
    assert_eq!(auth.login_type, brainid_bd_token::session::AUTH_LOGIN_TYPE);
    assert_eq!(auth.device_id.as_deref(), Some("device-1"));
    assert_eq!(auth.user_type.as_deref(), Some("user"));
    assert_eq!(auth.auth_type.as_deref(), Some("password"));
    let client = all
        .iter()
        .find(|session| session.session_id == client_session)
        .expect("client session listed");
    assert_eq!(client.app_code.as_deref(), Some("mgt"));
    assert_eq!(
        client.login_type,
        brainid_bd_token::session::CLIENT_LOGIN_TYPE
    );
    assert_eq!(client.device_id.as_deref(), Some("device-1"));
    assert_eq!(client.user_type.as_deref(), Some("admin"));
    assert_eq!(
        client
            .geo_location
            .as_ref()
            .and_then(|value| value.get("ip")),
        Some(&json!("127.0.0.1"))
    );
    assert_eq!(
        client
            .user_agent
            .as_ref()
            .and_then(|value| value.get("browser")),
        Some(&json!("Chrome"))
    );
    assert_eq!(
        client.last_accessed_time.timestamp_millis(),
        1_700_000_001_000
    );

    let filtered = store
        .list_active_sessions(&brainid_bd_token::session::SessionFilter {
            username: Some("alice".to_string()),
            user_type: Some("admin".to_string()),
            app_code: Some("mgt".to_string()),
            login_type: Some(brainid_bd_token::session::CLIENT_LOGIN_TYPE.to_string()),
            device_id: Some("device-1".to_string()),
            ..brainid_bd_token::session::SessionFilter::default()
        })
        .await
        .expect("filtered sessions");
    assert_eq!(filtered.len(), 1);
    assert_eq!(filtered[0].session_id, client_session);
    assert_eq!(
        store
            .active_session(&auth_session)
            .await
            .expect("active auth")
            .and_then(|session| session.username),
        Some("alice".to_string())
    );
}

#[tokio::test]
async fn terminates_single_session_and_device_scoped_sessions() {
    let (manager, auth_store) = memory_store();
    let client_store = SessionStore::from_manager_for_login_type(
        manager.clone(),
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
    );
    let auth_a = uuid::Uuid::new_v4().to_string();
    let uc_a = uuid::Uuid::new_v4().to_string();
    let auth_b = uuid::Uuid::new_v4().to_string();
    let mgt_b = uuid::Uuid::new_v4().to_string();
    for (store, session_id, service) in [
        (&auth_store, &auth_a, "auth"),
        (&auth_store, &auth_b, "auth"),
    ] {
        store
            .establish_login_with_device(
                session_id,
                "user-1",
                Some(json!({"username": "alice", "service": service})),
                Some(if session_id == &auth_a {
                    "device-a"
                } else {
                    "device-b"
                }),
            )
            .await
            .expect("auth login");
    }
    for (session_id, service, device) in [(&uc_a, "uc", "device-a"), (&mgt_b, "mgt", "device-b")] {
        client_store
            .establish_login_with_device(
                session_id,
                "user-1",
                Some(json!({"username": "alice", "service": service})),
                Some(device),
            )
            .await
            .expect("client login");
    }
    let store = SessionStore::from_manager(manager.clone());
    let terminated = store
        .terminate_session(&auth_a)
        .await
        .expect("terminate single")
        .expect("summary");
    assert_eq!(terminated.session_id, auth_a);
    assert!(!auth_store.is_logged_in(&auth_a).await);
    assert!(auth_store.is_logged_in(&auth_b).await);
    assert!(client_store.is_logged_in(&uc_a).await);

    let revoked = store
        .terminate_device_sessions("user-1", "device-b")
        .await
        .expect("terminate device");
    let mut expected = vec![auth_b.clone(), mgt_b.clone()];
    expected.sort();
    assert_eq!(revoked, expected);
    assert!(!auth_store.is_logged_in(&auth_b).await);
    assert!(!client_store.is_logged_in(&mgt_b).await);
    assert!(client_store.is_logged_in(&uc_a).await);

    let revoked = store
        .terminate_device_sessions("user-1", "device-a")
        .await
        .expect("terminate remaining device");
    assert_eq!(revoked, vec![uc_a.clone()]);
    assert!(!client_store.is_logged_in(&uc_a).await);
    assert!(
        store
            .list_active_sessions(&brainid_bd_token::session::SessionFilter::default())
            .await
            .expect("remaining sessions")
            .is_empty()
    );
}
