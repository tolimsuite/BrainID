use std::sync::Arc;

use async_trait::async_trait;
use brainid_core::security::session::{SessionRegistry, SsoSessionManager};
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait UserSessionTerminator: Send + Sync {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
impl UserSessionTerminator for SsoSessionManager {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), BrainIdException> {
        SsoSessionManager::terminate_user_sessions(self, username)
            .map_err(|error| BrainIdException::new(error.to_string()))
    }
}

pub struct SessionRegistryTerminator {
    registry: Arc<dyn SessionRegistry>,
}

impl SessionRegistryTerminator {
    pub fn new(registry: Arc<dyn SessionRegistry>) -> Self {
        Self { registry }
    }
}

#[async_trait]
impl UserSessionTerminator for SessionRegistryTerminator {
    async fn terminate_user_sessions(&self, username: &str) -> Result<(), BrainIdException> {
        let sessions = self
            .registry
            .get_all_sessions(username, false)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        for session in sessions {
            self.registry
                .remove_session_information(&session.session_id)
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        }
        Ok(())
    }
}
