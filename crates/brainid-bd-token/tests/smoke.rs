use std::sync::Arc;

use bd_token_core::{BdTokenConfig, BdTokenManager};
use bd_token_storage_memory::MemoryStorage;

fn manager() -> BdTokenManager {
    BdTokenConfig::builder()
        .storage(Arc::new(MemoryStorage::new()))
        .timeout(1800)
        .build()
}

#[tokio::test]
async fn vendor_spike_logs_in_and_revokes_a_token() {
    let manager = manager();
    let token = manager.login("user-1").await.expect("login");
    assert!(manager.is_valid(&token).await);

    let info = manager.get_token_info(&token).await.expect("token info");
    assert_eq!(info.login_id.as_ref(), "user-1");

    manager.logout(&token).await.expect("logout");
    assert!(!manager.is_valid(&token).await);
}
