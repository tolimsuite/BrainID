use std::sync::Arc;

use bd_token_core::BdTokenContext;
use bd_token_core::BdTokenManager;
use bd_token_core::config::BdTokenConfig;
use bd_token_storage_memory::MemoryStorage;

fn build_manager() -> BdTokenManager {
    let storage = Arc::new(MemoryStorage::new());
    BdTokenConfig::builder().storage(storage).build()
}

#[test]
fn ctx_survives_yield_and_thread_hop() {
    let rt = tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .enable_all()
        .build()
        .unwrap();

    rt.block_on(async {
        let manager = build_manager();
        let token = manager.login("u-1".to_string()).await.unwrap();
        let info = manager.get_token_info(&token).await.unwrap();

        let ctx = BdTokenContext::builder()
            .token(token.clone())
            .login_id(info.login_id.as_ref())
            .token_info(Arc::new(info))
            .build();

        let got: Option<String> = BdTokenContext::scope(ctx, async {
            for _ in 0..32 {
                tokio::task::yield_now().await;
            }
            BdTokenContext::try_current().and_then(|c| c.login_id())
        })
        .await;

        assert_eq!(got.as_deref(), Some("u-1"));
    });
}

#[test]
fn ctx_is_none_outside_scope() {
    let rt = tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .enable_all()
        .build()
        .unwrap();
    rt.block_on(async {
        assert!(BdTokenContext::try_current().is_none());
    });
}

#[test]
fn legacy_thread_local_still_works_same_thread() {
    let ctx = BdTokenContext::builder().login_id("legacy").build();
    BdTokenContext::set_current(ctx);
    assert_eq!(
        BdTokenContext::try_current().unwrap().login_id().as_deref(),
        Some("legacy")
    );
    BdTokenContext::clear();
    assert!(BdTokenContext::try_current().is_none());
}
