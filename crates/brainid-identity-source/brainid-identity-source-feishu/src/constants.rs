pub const LOGGER_NAME: &str = "feishu-identity";
pub const PAGE_SIZE: i32 = 50;
pub const DOMAIN: &str = "https://open.feishu.cn";
pub const APP_ACCESS_TOKEN_URL: &str =
    "https://open.feishu.cn/open-apis/auth/v3/app_access_token/internal";
pub const ACCESS_TOKEN_URL: &str =
    "https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal";
pub const DEPARTMENT_LIST: &str =
    "https://open.feishu.cn/open-apis/contact/v3/departments/%s/children";
pub const DEPARTMENT_GET: &str = "https://open.feishu.cn/open-apis/contact/v3/departments/";
pub const USER_LIST: &str = "https://open.feishu.cn/open-apis/contact/v3/users/find_by_department";
pub const GET_USER: &str = "https://open.feishu.cn/open-apis/contact/v3/users/";
pub const FEI_SHU_ACCESS_TOKEN: &str = "fei_shu_access_token:";

fn base_url() -> String {
    brainid_support::config::var("BRAINID_IDENTITY_SOURCE_FEISHU_BASE_URL")
        .ok()
        .map(|value| value.trim().trim_end_matches('/').to_string())
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| DOMAIN.to_string())
}

pub fn access_token_url() -> String {
    format!(
        "{}/open-apis/auth/v3/tenant_access_token/internal",
        base_url()
    )
}

pub fn department_list_url(department_id: &str) -> String {
    format!(
        "{}/open-apis/contact/v3/departments/{department_id}/children",
        base_url()
    )
}

pub fn department_get_url(department_id: &str) -> String {
    format!(
        "{}/open-apis/contact/v3/departments/{department_id}",
        base_url()
    )
}

pub fn user_list_url() -> String {
    format!(
        "{}/open-apis/contact/v3/users/find_by_department",
        base_url()
    )
}

pub fn get_user_url(user_id: &str) -> String {
    format!("{}/open-apis/contact/v3/users/{user_id}", base_url())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn exposes_feishu_endpoints() {
        assert_eq!(PAGE_SIZE, 50);
        assert!(DEPARTMENT_LIST.ends_with("/departments/%s/children"));
        assert!(DEPARTMENT_GET.ends_with("/contact/v3/departments/"));
        assert!(GET_USER.ends_with("/contact/v3/users/"));
        assert_eq!(FEI_SHU_ACCESS_TOKEN, "fei_shu_access_token:");
        assert!(APP_ACCESS_TOKEN_URL.ends_with("/auth/v3/app_access_token/internal"));
        assert!(ACCESS_TOKEN_URL.ends_with("/auth/v3/tenant_access_token/internal"));
    }
}
