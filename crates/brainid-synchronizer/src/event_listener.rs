use std::sync::Arc;
use std::time::Duration;

use brainid_identity_source_all::brainid_identity_source_core::event::{
    IDENTITY_SOURCE_EVENT, IdentitySourceEventListener, IdentitySourceEventListenerRunner,
};
use brainid_support::i18n::Messages;
use futures::StreamExt;

pub async fn listen_for_identity_source_events<L: IdentitySourceEventListener + 'static>(
    redis_url: &str,
    runner: Arc<IdentitySourceEventListenerRunner<L>>,
) {
    loop {
        match subscribe(redis_url, runner.clone()).await {
            Ok(()) => {}
            Err(error) => {
                tracing::error!(
                    error = %error,
                    "{}",
                    Messages::get0("log.identity_source.event.process_failed")
                );
            }
        }
        tokio::time::sleep(Duration::from_secs(1)).await;
    }
}

async fn subscribe<L: IdentitySourceEventListener + 'static>(
    redis_url: &str,
    runner: Arc<IdentitySourceEventListenerRunner<L>>,
) -> Result<(), redis::RedisError> {
    let client = redis::Client::open(redis_url)?;
    let mut pubsub = client.get_async_pubsub().await?;
    pubsub.subscribe(IDENTITY_SOURCE_EVENT).await?;
    let mut messages = pubsub.on_message();
    while let Some(message) = messages.next().await {
        match message.get_payload::<String>() {
            Ok(payload) => runner.dispatch_detached(payload),
            Err(error) => {
                tracing::error!(
                    error = %error,
                    "{}",
                    Messages::get0("log.identity_source.event.process_failed")
                );
            }
        }
    }
    Ok(())
}
