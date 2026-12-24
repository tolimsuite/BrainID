use async_trait::async_trait;
use brainid_identity_source_core::client::IdentitySourceClient;
use brainid_identity_source_core::domain::{Dept, User, UserDetail};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::util::phone::parse_phone;
use serde::de::DeserializeOwned;
use serde_json::Value;

use super::feishu_client_base::FeiShuClientBase;
use crate::config::FeiShuConfig;
use crate::constants::{department_get_url, department_list_url, get_user_url, user_list_url};
use crate::domain::BaseRequest;
use crate::domain::request::{GetDeptListRequest, GetUserListRequest};
use crate::domain::response::{
    GetDepartmentResponse, GetDetailsResponse, GetListResponse, GetUserResponse,
};

pub struct FeiShuClient {
    base: FeiShuClientBase,
}

impl FeiShuClient {
    pub fn new(config: FeiShuConfig) -> Self {
        Self {
            base: FeiShuClientBase::new(config),
        }
    }

    pub fn with_http_client(config: FeiShuConfig, http: reqwest::Client) -> Self {
        Self {
            base: FeiShuClientBase::with_http_client(config, http),
        }
    }

    pub fn config(&self) -> &FeiShuConfig {
        self.base.config()
    }

    async fn request<T: DeserializeOwned>(
        &self,
        url: &str,
        json: Option<&Value>,
    ) -> Result<T, BrainIdException> {
        let token = self.base.get_access_token().await?;
        let mut target =
            reqwest::Url::parse(url).map_err(|error| BrainIdException::new(error.to_string()))?;
        if let Some(Value::Object(params)) = json {
            let mut pairs = target.query_pairs_mut();
            for (key, value) in params {
                match value {
                    Value::Null => {}
                    Value::String(text) => {
                        pairs.append_pair(key, text);
                    }
                    other => {
                        pairs.append_pair(key, &other.to_string());
                    }
                }
            }
        }
        let response = self
            .base
            .http()
            .get(target)
            .bearer_auth(token)
            .send()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let status = response.status();
        let text = response
            .text()
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        if !status.is_success() {
            return Err(BrainIdException::new(status.to_string()));
        }
        serde_json::from_str(&text).map_err(|error| BrainIdException::new(error.to_string()))
    }

    async fn get_department_list(
        &self,
        dept_id: &str,
        department_list: &mut Vec<Dept>,
        page_token: Option<String>,
    ) -> Result<(), BrainIdException> {
        let url = department_list_url(dept_id);
        let request = GetDeptListRequest {
            page_token,
            ..Default::default()
        };
        let query = serde_json::to_value(&request)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let response: GetListResponse<GetDepartmentResponse> =
            self.request(&url, Some(&query)).await?;
        let msg = response.base.msg.clone().unwrap_or_default();
        if !response.base.is_success() {
            return Err(api_call(
                "error.identity_source.feishu.obtain_dept_list_failed",
                &msg,
            ));
        }
        let data = response.data.ok_or_else(|| {
            api_call("error.identity_source.feishu.obtain_dept_list_failed", &msg)
        })?;
        for item in data.items {
            let department_id = item.open_department_id.clone().unwrap_or_default();
            let order_text = item.order.clone().unwrap_or_default();
            let order = order_text.parse::<i64>().map_err(|_| {
                api_call(
                    "error.identity_source.feishu.obtain_dept_list_failed",
                    &order_text,
                )
            })?;
            let mut dept = Dept {
                dept_id: department_id.clone(),
                parent_id: item.parent_department_id,
                name: item.name,
                order: Some(order),
                children: Vec::new(),
            };
            let mut children = Vec::new();
            Box::pin(self.get_department_list(&department_id, &mut children, None)).await?;
            dept.children = children;
            department_list.push(dept);
        }
        if let Some(token) = data.page_token
            && !token.trim().is_empty()
        {
            Box::pin(self.get_department_list(dept_id, department_list, Some(token))).await?;
        }
        Ok(())
    }

    async fn get_user_responses(
        &self,
        dept_id: &str,
        page_token: Option<String>,
        user_list: &mut Vec<GetUserResponse>,
    ) -> Result<(), BrainIdException> {
        let request = GetUserListRequest {
            department_id: Some(dept_id.to_string()),
            page_token,
            ..Default::default()
        };
        let query = serde_json::to_value(&request)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let response: GetListResponse<GetUserResponse> =
            self.request(&user_list_url(), Some(&query)).await?;
        let msg = response.base.msg.clone().unwrap_or_default();
        if !response.base.is_success() {
            return Err(api_call(
                "error.identity_source.feishu.obtain_user_list_failed",
                &msg,
            ));
        }
        let data = response.data.ok_or_else(|| {
            api_call("error.identity_source.feishu.obtain_user_list_failed", &msg)
        })?;
        user_list.extend(data.items);
        if let Some(token) = data.page_token
            && !token.trim().is_empty()
        {
            Box::pin(self.get_user_responses(dept_id, Some(token), user_list)).await?;
        }
        Ok(())
    }

    fn build_user(&self, user: GetUserResponse) -> Result<User, BrainIdException> {
        let GetUserResponse {
            user_id,
            status,
            name,
            department_ids,
            avatar,
            email,
            enterprise_email,
            mobile,
            nickname,
            ..
        } = user;
        let preferred_email = select_preferred_email(email.as_deref(), enterprise_email.as_deref());
        let active = status.map(|value| value.is_active());
        let avatar = avatar.and_then(|value| value.avatar());
        let (phone, phone_area_code) = match mobile.filter(|value| !value.trim().is_empty()) {
            Some(mobile) => {
                let phone = parse_phone(&mobile).map_err(|_| parse_phone_error())?;
                (
                    Some(phone.national().to_string()),
                    Some(phone.country().code().to_string()),
                )
            }
            None => (None, None),
        };
        Ok(User {
            user_id: user_id.unwrap_or_default(),
            avatar,
            phone_area_code,
            phone,
            email: preferred_email,
            org_email: enterprise_email,
            dept_id_list: department_ids,
            active,
            user_detail: Some(UserDetail {
                name,
                nick_name: nickname,
            }),
        })
    }
}

#[async_trait]
impl IdentitySourceClient for FeiShuClient {
    async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException> {
        let query = serde_json::to_value(BaseRequest::default())
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let url = department_get_url(id);
        let response: GetDetailsResponse<GetDepartmentResponse> =
            self.request(&url, Some(&query)).await?;
        let msg = response.base.msg.clone().unwrap_or_default();
        if !response.base.is_success() {
            return Err(api_call(
                "error.identity_source.feishu.obtain_dept_failed",
                &msg,
            ));
        }
        let department = response
            .data
            .and_then(|data| data.department)
            .ok_or_else(|| api_call("error.identity_source.feishu.obtain_dept_failed", &msg))?;
        Ok(Dept {
            dept_id: department.open_department_id.unwrap_or_default(),
            parent_id: department.parent_department_id,
            name: department.name,
            order: None,
            children: Vec::new(),
        })
    }

    async fn get_dept_list_by_id(&self, id: &str) -> Result<Vec<Dept>, BrainIdException> {
        let mut department_list = Vec::new();
        self.get_department_list(id, &mut department_list, None)
            .await?;
        Ok(department_list)
    }

    async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException> {
        let dept = self.get_dept("0").await?;
        let mut dept_list = self.get_dept_list_by_id("0").await?;
        dept_list.push(dept);
        Ok(dept_list)
    }

    async fn get_user(&self, id: &str) -> Result<User, BrainIdException> {
        let query = serde_json::to_value(BaseRequest::default())
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let url = get_user_url(id);
        let response: GetDetailsResponse<GetUserResponse> =
            self.request(&url, Some(&query)).await?;
        let msg = response.base.msg.clone().unwrap_or_default();
        if !response.base.is_success() {
            return Err(api_call(
                "error.identity_source.feishu.obtain_user_failed",
                &msg,
            ));
        }
        let user = response
            .data
            .and_then(|data| data.user)
            .ok_or_else(|| api_call("error.identity_source.feishu.obtain_user_failed", &msg))?;
        self.build_user(user)
    }

    async fn get_user_list_by_dept_id(&self, dept_id: &str) -> Result<Vec<User>, BrainIdException> {
        let mut responses = Vec::new();
        self.get_user_responses(dept_id, None, &mut responses)
            .await?;
        responses
            .into_iter()
            .map(|user| self.build_user(user))
            .collect()
    }

    async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException> {
        let dept_list = self.get_dept_list().await?;
        let mut users = Vec::new();
        for dept in dept_list {
            users.extend(self.get_user_list_by_dept_id(&dept.dept_id).await?);
        }
        Ok(users)
    }
}

fn api_call(key: &str, message: &str) -> BrainIdException {
    BrainIdException::new(Messages::get(key, &[message.to_string()]))
}

fn parse_phone_error() -> BrainIdException {
    BrainIdException::new(Messages::get0(
        "error.identity_source.feishu.parse_phone_failed",
    ))
}

pub(crate) fn select_preferred_email(
    email: Option<&str>,
    enterprise_email: Option<&str>,
) -> Option<String> {
    if let Some(enterprise_email) = enterprise_email.filter(|value| !value.trim().is_empty()) {
        return Some(enterprise_email.to_string());
    }
    email
        .filter(|value| !value.trim().is_empty())
        .map(str::to_string)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::domain::response::get_user_response::{Avatar, Status};

    fn client() -> FeiShuClient {
        FeiShuClient::new(FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some("app-secret".to_string()),
            ..Default::default()
        })
    }

    #[test]
    fn prefers_enterprise_email_over_email() {
        assert_eq!(
            select_preferred_email(Some("work@example.com"), Some("enterprise@example.com")),
            Some("enterprise@example.com".to_string())
        );
    }

    #[test]
    fn falls_back_to_email_when_enterprise_email_is_missing() {
        assert_eq!(
            select_preferred_email(Some("work@example.com"), None),
            Some("work@example.com".to_string())
        );
        assert_eq!(
            select_preferred_email(Some("work@example.com"), Some("  ")),
            Some("work@example.com".to_string())
        );
    }

    #[test]
    fn returns_none_when_no_email_is_available() {
        assert_eq!(select_preferred_email(None, None), None);
        assert_eq!(select_preferred_email(Some(" "), Some("")), None);
    }

    #[test]
    fn maps_feishu_user_into_domain_user() {
        let raw = GetUserResponse {
            user_id: Some("u-1".to_string()),
            name: Some("Ada".to_string()),
            nickname: Some("Ada".to_string()),
            email: Some("work@example.com".to_string()),
            enterprise_email: Some("enterprise@example.com".to_string()),
            mobile: Some("13800138000".to_string()),
            department_ids: vec!["d-1".to_string()],
            avatar: Some(Avatar {
                avatar_72: Some(String::new()),
                avatar_240: Some("small".to_string()),
                ..Default::default()
            }),
            status: Some(Status {
                is_activated: true,
                ..Default::default()
            }),
            ..Default::default()
        };
        let user = client().build_user(raw).unwrap();
        assert_eq!(user.user_id, "u-1");
        assert_eq!(user.email.as_deref(), Some("enterprise@example.com"));
        assert_eq!(user.org_email.as_deref(), Some("enterprise@example.com"));
        assert_eq!(user.phone.as_deref(), Some("13800138000"));
        assert_eq!(user.phone_area_code.as_deref(), Some("86"));
        assert_eq!(user.avatar.as_deref(), Some("small"));
        assert_eq!(user.dept_id_list, vec!["d-1".to_string()]);
        assert_eq!(user.active, Some(true));
        let detail = user.user_detail.unwrap();
        assert_eq!(detail.name.as_deref(), Some("Ada"));
        assert_eq!(detail.nick_name.as_deref(), Some("Ada"));
    }

    #[test]
    fn rejects_invalid_non_blank_mobile_number() {
        let invalid = GetUserResponse {
            user_id: Some("u-1".to_string()),
            mobile: Some("12345".to_string()),
            ..Default::default()
        };
        let error = client().build_user(invalid).unwrap_err();
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.feishu.parse_phone_failed")
        );
    }

    #[test]
    fn keeps_user_when_mobile_number_is_missing_or_blank() {
        for mobile in [None, Some(String::new()), Some("   ".to_string())] {
            let missing = GetUserResponse {
                user_id: Some("u-1".to_string()),
                email: Some("ada@example.com".to_string()),
                mobile,
                ..Default::default()
            };
            let user = client().build_user(missing).unwrap();
            assert_eq!(user.user_id, "u-1");
            assert_eq!(user.email.as_deref(), Some("ada@example.com"));
            assert_eq!(user.phone, None);
            assert_eq!(user.phone_area_code, None);
        }
    }

    #[test]
    fn client_keeps_config() {
        let config = FeiShuConfig {
            app_id: Some("app-id".to_string()),
            ..Default::default()
        };
        let client = FeiShuClient::new(config.clone());
        assert_eq!(client.config(), &config);
        let _ = FeiShuClient::with_http_client(config, reqwest::Client::new());
    }
}
