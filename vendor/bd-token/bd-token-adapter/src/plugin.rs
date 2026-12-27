use async_trait::async_trait;

#[async_trait]
pub trait BdTokenPlugin: Send + Sync {
    fn name(&self) -> &str;

    async fn on_init(&self) -> Result<(), String> {
        Ok(())
    }

    async fn on_shutdown(&self) -> Result<(), String> {
        Ok(())
    }
}
