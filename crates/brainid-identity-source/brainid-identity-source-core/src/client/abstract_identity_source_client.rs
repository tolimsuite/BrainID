use crate::config::IdentitySourceConfig;

pub struct AbstractIdentitySourceClient<C: IdentitySourceConfig> {
    config: C,
}

impl<C: IdentitySourceConfig> AbstractIdentitySourceClient<C> {
    pub const ACCESS_KEY: &'static str = "ACCESS_KEY";

    pub fn new(config: C) -> Self {
        Self { config }
    }

    pub fn config(&self) -> &C {
        &self.config
    }
}
