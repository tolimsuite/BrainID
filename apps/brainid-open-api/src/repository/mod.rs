pub mod app;
pub mod app_account;
pub mod organization;
pub mod user;

pub const AUDIT_USER: &str = "anonymousUser";
pub fn now() -> chrono::NaiveDateTime {
    chrono::Local::now().naive_local()
}
