use brainid_bd_token::session::SessionStore;
use serde_json::json;

fn test_redis_url() -> Option<String> {
    std::env::var("BRAINID_TEST_REDIS_URL")
        .ok()
        .filter(|value| !value.trim().is_empty())
}

#[tokio::test]
async fn username_index_lists_active_sessions_and_tracks_activity() {
    let Some(url) = test_redis_url() else {
        return;
    };
    let client = redis::Client::open(url.clone()).expect("redis url");
    let connection = redis::aio::ConnectionManager::new(client)
        .await
        .expect("redis connection");
    let store = SessionStore::from_redis(connection);
    let username = format!("username-index-{}", uuid::Uuid::new_v4());
    let login_id = format!("user-{}", uuid::Uuid::new_v4());
    let first = uuid::Uuid::new_v4().to_string();
    let second = uuid::Uuid::new_v4().to_string();
    for session_id in [&first, &second] {
        store
            .establish_login(session_id, &login_id, Some(json!({ "username": username })))
            .await
            .expect("establish login");
    }
    let active = store
        .active_sessions_for_username(&username)
        .await
        .expect("list active sessions");
    assert_eq!(active.len(), 2);
    let first_before = active
        .iter()
        .find(|(session_id, _)| session_id == &first)
        .expect("first session")
        .1;
    tokio::time::sleep(std::time::Duration::from_millis(5)).await;
    store.touch_last_access(&first).await.expect("touch");
    let active = store
        .active_sessions_for_username(&username)
        .await
        .expect("list after touch");
    let first_after = active
        .iter()
        .find(|(session_id, _)| session_id == &first)
        .expect("first session after touch")
        .1;
    assert!(first_after > first_before);

    store
        .renew_session_timeout(&first, 7200)
        .await
        .expect("renew timeout");
    let mut check_connection =
        redis::aio::ConnectionManager::new(redis::Client::open(url.clone()).expect("redis url"))
            .await
            .expect("redis check connection");
    let index_key = format!(
        "{}{username}",
        brainid_bd_token::session::USERNAME_SESSION_INDEX_PREFIX
    );
    let ttl: i64 = redis::cmd("TTL")
        .arg(&index_key)
        .query_async(&mut check_connection)
        .await
        .expect("index ttl");
    assert!(ttl > 7000, "username index ttl was {ttl}");

    store.delete_session(&second).await.expect("delete second");
    let active = store
        .active_sessions_for_username(&username)
        .await
        .expect("list after delete");
    assert_eq!(active.len(), 1);
    assert_eq!(active[0].0, first);
    store.delete_session(&first).await.expect("delete first");
    assert!(
        store
            .active_sessions_for_username(&username)
            .await
            .expect("list after all deleted")
            .is_empty()
    );

    brainid_bd_token::session::configure_session_timeout(7200);
    let configured = SessionStore::from_redis(
        redis::aio::ConnectionManager::new(redis::Client::open(url.clone()).expect("redis url"))
            .await
            .expect("redis configured connection"),
    );
    let configured_username = format!("username-configured-{}", uuid::Uuid::new_v4());
    let configured_login = format!("user-configured-{}", uuid::Uuid::new_v4());
    let configured_session = uuid::Uuid::new_v4().to_string();
    configured
        .establish_login(
            &configured_session,
            &configured_login,
            Some(json!({ "username": configured_username })),
        )
        .await
        .expect("establish configured login");
    let token_ttl: i64 = redis::cmd("TTL")
        .arg(brainid_bd_token::session::token_info_storage_key(
            &configured_session,
        ))
        .query_async(&mut check_connection)
        .await
        .expect("configured token ttl");
    assert!(token_ttl > 7000, "configured token ttl was {token_ttl}");
    let configured_index_key = format!(
        "{}{configured_username}",
        brainid_bd_token::session::USERNAME_SESSION_INDEX_PREFIX
    );
    let configured_index_ttl: i64 = redis::cmd("TTL")
        .arg(&configured_index_key)
        .query_async(&mut check_connection)
        .await
        .expect("configured index ttl");
    assert!(
        configured_index_ttl > 7000,
        "configured username index ttl was {configured_index_ttl}"
    );
    configured
        .delete_session(&configured_session)
        .await
        .expect("delete configured session");
    brainid_bd_token::session::configure_session_timeout(
        brainid_bd_token::session::SESSION_TIMEOUT_SECONDS,
    );

    let client_store = SessionStore::from_redis_for_login_type_with_timeout(
        redis::aio::ConnectionManager::new(redis::Client::open(url.clone()).expect("redis url"))
            .await
            .expect("redis client connection"),
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        3600,
    );
    let client_username = format!("client-username-{}", uuid::Uuid::new_v4());
    let client_login = format!("client-login-{}", uuid::Uuid::new_v4());
    let client_session = uuid::Uuid::new_v4().to_string();
    client_store
        .establish_login(
            &client_session,
            &client_login,
            Some(json!({ "username": client_username, "service": "uc" })),
        )
        .await
        .expect("establish client login");
    let client_active = client_store
        .active_sessions_for_username(&client_username)
        .await
        .expect("client active sessions");
    assert_eq!(client_active.len(), 1);
    assert_eq!(client_active[0].0, client_session);
    assert!(
        store
            .active_sessions_for_username(&client_username)
            .await
            .expect("auth active sessions")
            .is_empty()
    );
    let mgt_login = format!("client-login-mgt-{}", uuid::Uuid::new_v4());
    let mgt_session = uuid::Uuid::new_v4().to_string();
    client_store
        .establish_login(
            &mgt_session,
            &mgt_login,
            Some(json!({ "username": client_username, "service": "mgt" })),
        )
        .await
        .expect("establish mgt client login");
    let uc_active = client_store
        .active_sessions_for_username_in_service(&client_username, "uc")
        .await
        .expect("uc active sessions");
    assert_eq!(uc_active.len(), 1);
    assert_eq!(uc_active[0].0, client_session);
    let mgt_active = client_store
        .active_sessions_for_username_in_service(&client_username, "mgt")
        .await
        .expect("mgt active sessions");
    assert_eq!(mgt_active.len(), 1);
    assert_eq!(mgt_active[0].0, mgt_session);
    assert!(
        client_store
            .active_sessions_for_username_in_service(&client_username, "unknown")
            .await
            .expect("unknown service sessions")
            .is_empty()
    );
    let client_index_key = SessionStore::username_session_index_key(
        brainid_bd_token::session::CLIENT_LOGIN_TYPE,
        &client_username,
    );
    let client_index_ttl: i64 = redis::cmd("TTL")
        .arg(&client_index_key)
        .query_async(&mut check_connection)
        .await
        .expect("client username index ttl");
    assert!(
        client_index_ttl > 3000 && client_index_ttl <= 3600,
        "client username index ttl was {client_index_ttl}"
    );
    let client_tokens = client_store
        .manager()
        .get_all_tokens_by_login_id(brainid_bd_token::session::CLIENT_LOGIN_TYPE, &client_login)
        .await
        .expect("client token list");
    let client_token_values: Vec<String> = client_tokens
        .iter()
        .map(|token| token.as_str().to_string())
        .collect();
    assert_eq!(client_token_values, vec![client_session.clone()]);
    assert!(
        client_store
            .manager()
            .get_all_tokens_by_login_id(brainid_bd_token::session::AUTH_LOGIN_TYPE, &client_login)
            .await
            .expect("auth token list")
            .is_empty()
    );
    client_store
        .delete_session(&client_session)
        .await
        .expect("delete client session");
    let remaining = client_store
        .active_sessions_for_username(&client_username)
        .await
        .expect("client active after delete");
    assert_eq!(remaining.len(), 1);
    assert_eq!(remaining[0].0, mgt_session);
    client_store
        .delete_session(&mgt_session)
        .await
        .expect("delete mgt client session");
    assert!(
        client_store
            .active_sessions_for_username(&client_username)
            .await
            .expect("client active after both deletes")
            .is_empty()
    );
}
