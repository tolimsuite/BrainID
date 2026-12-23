pub mod app_account;
pub mod organization;
pub mod user;

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Paged<T> {
    pub items: Vec<T>,
    pub total: i64,
}
