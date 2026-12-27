use std::sync::Arc;

use bd_token_storage_memory::MemoryStorage;
use brainid_bd_token::core::oauth2::{OAuth2Manager, OAuth2RefreshRecord, OAuth2TokenInfo};
use serde_json::json;

fn manager() -> OAuth2Manager {
    OAuth2Manager::new(Arc::new(MemoryStorage::new()))
}

fn access_info() -> OAuth2TokenInfo {
    serde_json::from_value(json!({
        "access_token": "eyJhbGciOiJSUzI1NiJ9.external-access.signature", // nosemgrep: generic.secrets.security.detected-jwt-token.detected-jwt-token
        "client_id": "uc",
        "user_id": "user-1",
        "scope": ["openid", "profile"],
        "created_at": "2026-12-25T00:00:00Z",
        "expires_at": "2099-01-01T00:00:00Z",
        "refresh_token": "external-refresh-token"
    }))
    .expect("access info")
}

fn refresh_record() -> OAuth2RefreshRecord {
    serde_json::from_value(json!({
        "user_id": "user-1",
        "client_id": "uc",
        "scope": ["openid", "profile"],
        "access_token": "eyJhbGciOiJSUzI1NiJ9.external-access.signature", // nosemgrep: generic.secrets.security.detected-jwt-token.detected-jwt-token
        "created_at": "2026-12-25T00:00:00Z"
    }))
    .expect("refresh record")
}

#[tokio::test]
async fn external_access_token_value_is_stored_and_verified_by_bd_token() {
    let manager = manager();
    let info = access_info();
    manager
        .store_oauth2_access_token(&info, 300)
        .await
        .expect("store access token");
    let verified = manager
        .verify_access_token("eyJhbGciOiJSUzI1NiJ9.external-access.signature") // nosemgrep: generic.secrets.security.detected-jwt-token.detected-jwt-token
        .await
        .expect("verify access token");
    assert_eq!(verified.client_id, "uc");
    assert_eq!(verified.user_id, "user-1");
    assert_eq!(
        verified.scope,
        vec!["openid".to_string(), "profile".to_string()]
    );
    manager
        .delete_oauth2_access_token("eyJhbGciOiJSUzI1NiJ9.external-access.signature") // nosemgrep: generic.secrets.security.detected-jwt-token.detected-jwt-token
        .await
        .expect("delete access token");
    assert!(
        manager
            .verify_access_token("eyJhbGciOiJSUzI1NiJ9.external-access.signature") // nosemgrep: generic.secrets.security.detected-jwt-token.detected-jwt-token
            .await
            .is_err()
    );
}

#[tokio::test]
async fn external_refresh_record_is_read_without_consuming_and_deleted_by_value() {
    let manager = manager();
    let record = refresh_record();
    manager
        .store_oauth2_refresh_record("external-refresh-token", &record, 300)
        .await
        .expect("store refresh record");
    assert_eq!(
        manager
            .load_oauth2_refresh_record("external-refresh-token")
            .await
            .expect("load refresh record first"),
        Some(record.clone())
    );
    assert_eq!(
        manager
            .load_oauth2_refresh_record("external-refresh-token")
            .await
            .expect("load refresh record second"),
        Some(record)
    );
    manager
        .delete_oauth2_refresh_token("external-refresh-token")
        .await
        .expect("delete refresh record");
    assert!(
        manager
            .load_oauth2_refresh_record("external-refresh-token")
            .await
            .expect("load after delete")
            .is_none()
    );
}

#[tokio::test]
async fn external_token_store_rejects_empty_values_and_non_positive_ttl() {
    let manager = manager();
    let info = access_info();
    assert!(manager.store_oauth2_access_token(&info, 0).await.is_err());
    assert!(
        manager
            .store_oauth2_refresh_record("", &refresh_record(), 100)
            .await
            .is_err()
    );
    assert!(
        manager
            .store_oauth2_refresh_record("refresh", &refresh_record(), -1)
            .await
            .is_err()
    );
}
