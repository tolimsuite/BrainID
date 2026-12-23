pub mod payload;

use brainid_support::constant::API_PATH;
use brainid_support::security::userdetails::UserType;

pub use payload::{AuditListQuery, AuditListResult, DictResult};

pub struct AuditEndpoint;

impl AuditEndpoint {
    pub const REQUIRED_USER_TYPE: &'static str = UserType::ADMIN_TYPE;

    pub fn audit_path() -> String {
        format!("{API_PATH}/audit")
    }
}

#[cfg(test)]
mod tests {
    use super::AuditEndpoint;

    #[test]
    fn audit_endpoints_require_administrator_authority() {
        assert_eq!(AuditEndpoint::REQUIRED_USER_TYPE, "admin");
        assert_eq!(
            AuditEndpoint::audit_path(),
            "/apis/brainid.tolim.cn/v1/audit"
        );
    }
}
