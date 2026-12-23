pub const LOGGER_NAME: &str = "dingtalk-identity";
pub const ZH_CN: &str = "zh_CN";
pub const CURSOR: i64 = 0;
pub const SIZE: i64 = 100;
pub const DOMAIN: &str = "https://oapi.dingtalk.com";
pub const DEPARTMENT_LIST: &str = "https://oapi.dingtalk.com/topapi/v2/department/listsub";
pub const DEPARTMENT_GET: &str = "https://oapi.dingtalk.com/topapi/v2/department/get";
pub const USER_LIST: &str = "https://oapi.dingtalk.com/topapi/v2/user/list";
pub const GET_USER: &str = "https://oapi.dingtalk.com/topapi/v2/user/get";
pub const DING_TALK_ACCESS_TOKEN: &str = "ding_talk_access_token:";
pub const ACCESS_TOKEN_URL: &str = "https://api.dingtalk.com/v1.0/oauth2/accessToken";
pub const ORG_AUTH_INFO_URL: &str = "https://api.dingtalk.com/v1.0/contact/organizations/authInfos";

fn base_url() -> String {
    brainid_support::config::var("BRAINID_IDENTITY_SOURCE_DINGTALK_BASE_URL")
        .ok()
        .map(|value| value.trim().trim_end_matches('/').to_string())
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| DOMAIN.to_string())
}

pub fn department_list_url() -> String {
    format!("{}/topapi/v2/department/listsub", base_url())
}

pub fn department_get_url() -> String {
    format!("{}/topapi/v2/department/get", base_url())
}

pub fn user_list_url() -> String {
    format!("{}/topapi/v2/user/list", base_url())
}

pub fn get_user_url() -> String {
    format!("{}/topapi/v2/user/get", base_url())
}

pub fn access_token_url() -> String {
    format!("{}/v1.0/oauth2/accessToken", base_url())
}

pub fn org_auth_info_url() -> String {
    format!("{}/v1.0/contact/organizations/authInfos", base_url())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn exposes_dingtalk_endpoints() {
        assert_eq!(DEPARTMENT_GET, format!("{DOMAIN}/topapi/v2/department/get"));
        assert_eq!(USER_LIST, format!("{DOMAIN}/topapi/v2/user/list"));
        assert_eq!(DING_TALK_ACCESS_TOKEN, "ding_talk_access_token:");
        assert_eq!(SIZE, 100);
    }
}
