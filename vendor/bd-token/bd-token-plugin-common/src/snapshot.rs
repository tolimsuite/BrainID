use bd_token_adapter::context::BdRequest;

pub trait CapturedRequest: BdRequest + Send + Sync {}

impl<T> CapturedRequest for T where T: BdRequest + Send + Sync {}
