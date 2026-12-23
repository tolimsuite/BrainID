pub trait CasServiceRegistry: Send + Sync {
    fn is_registered_service(&self, service_url: &str) -> bool;
}

impl<F> CasServiceRegistry for F
where
    F: Fn(&str) -> bool + Send + Sync,
{
    fn is_registered_service(&self, service_url: &str) -> bool {
        self(service_url)
    }
}
