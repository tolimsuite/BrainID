use brainid_support::exception::BrainIdException;

pub trait PasswordEncoder: Send + Sync {
    fn encode(&self, raw_password: &str) -> Result<String, BrainIdException>;
}
