use std::sync::Arc;

use crate::error::BdTokenResult;
use crate::online::{MessagePusher, PushMessage};

pub async fn dispatch_to_pushers(
    pushers: &[Arc<dyn MessagePusher>],
    login_id: &str,
    message: PushMessage,
) -> BdTokenResult<()> {
    for pusher in pushers {
        pusher.push(login_id, message.clone()).await?;
    }
    Ok(())
}
