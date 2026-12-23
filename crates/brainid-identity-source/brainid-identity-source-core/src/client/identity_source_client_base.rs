use crate::config::IdentitySourceConfig;

pub struct IdentitySourceClientBase<C: IdentitySourceConfig> {
    config: C,
}

impl<C: IdentitySourceConfig> IdentitySourceClientBase<C> {
    pub const ACCESS_KEY: &'static str = "ACCESS_KEY";

    pub fn new(config: C) -> Self {
        Self { config }
    }

    pub fn config(&self) -> &C {
        &self.config
    }
}
