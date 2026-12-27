mod storage;

use async_trait::async_trait;

pub use storage::StorageStpInterface;

use crate::error::BdTokenResult;

#[async_trait]
pub trait StpInterface: Send + Sync {
    async fn get_permission_list(
        &self,
        login_id: &str,
        login_type: &str,
    ) -> BdTokenResult<Vec<String>>;

    async fn get_role_list(&self, login_id: &str, login_type: &str) -> BdTokenResult<Vec<String>>;

    async fn is_disabled(&self, login_id: &str, service: &str) -> BdTokenResult<Option<i32>> {
        let _ = (login_id, service);
        Ok(None)
    }

    fn is_writable(&self) -> bool {
        false
    }
}
