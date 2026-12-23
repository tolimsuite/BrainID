use async_trait::async_trait;
use brainid_identity_source_core::client::IdentitySourceClient;
use brainid_identity_source_core::domain::{Dept, User, UserDetail};
use brainid_support::exception::BrainIdException;
use serde::Deserialize;
use serde::de::DeserializeOwned;
use serde_json::Value;

use super::abstract_dingtalk_client::AbstractDingTalkClient;
use crate::config::DingTalkConfig;
use crate::constants::{
    CURSOR, SIZE, ZH_CN, department_get_url, department_list_url, get_user_url, user_list_url,
};

#[derive(Debug, Deserialize)]
#[serde(rename_all = "snake_case")]
struct DepartmentDetail {
    dept_id: i64,
    #[serde(default)]
    parent_id: Option<i64>,
    #[serde(default)]
    name: Option<String>,
    #[serde(default)]
    order: Option<i64>,
}

impl DepartmentDetail {
    fn into_dept(self) -> Dept {
        Dept {
            dept_id: self.dept_id.to_string(),
            parent_id: self.parent_id.map(|value| value.to_string()),
            name: self.name,
            order: self.order,
            children: Vec::new(),
        }
    }
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "snake_case")]
struct SubDepartment {
    dept_id: i64,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "snake_case")]
struct DingTalkUser {
    userid: String,
    #[serde(default)]
    active: Option<bool>,
    #[serde(default)]
    name: Option<String>,
    #[serde(default)]
    dept_id_list: Vec<i64>,
    #[serde(default)]
    avatar: Option<String>,
    #[serde(default)]
    email: Option<String>,
    #[serde(default)]
    org_email: Option<String>,
    #[serde(default)]
    mobile: Option<String>,
    #[serde(default)]
    state_code: Option<String>,
}

impl DingTalkUser {
    fn into_user(self) -> User {
        let name = self.name.clone();
        User {
            user_id: self.userid,
            avatar: self.avatar,
            phone_area_code: self.state_code,
            phone: self.mobile,
            email: self.email,
            org_email: self.org_email,
            dept_id_list: self
                .dept_id_list
                .into_iter()
                .map(|value| value.to_string())
                .collect(),
            active: self.active,
            user_detail: Some(UserDetail {
                name: name.clone(),
                nick_name: name,
            }),
        }
    }
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "snake_case")]
struct DingTalkUserListResult {
    #[serde(default)]
    has_more: bool,
    #[serde(default)]
    next_cursor: Option<i64>,
    #[serde(default)]
    list: Vec<DingTalkUser>,
}

pub struct DingTalkClient {
    base: AbstractDingTalkClient,
}

impl DingTalkClient {
    pub fn new(config: DingTalkConfig) -> Self {
        Self {
            base: AbstractDingTalkClient::new(config),
        }
    }

    pub fn with_http_client(config: DingTalkConfig, http: reqwest::Client) -> Self {
        Self {
            base: AbstractDingTalkClient::with_http_client(config, http),
        }
    }

    pub fn config(&self) -> &DingTalkConfig {
        self.base.config()
    }

    async fn request_top<T: DeserializeOwned>(
        &self,
        url: &str,
        body: &Value,
    ) -> Result<T, BrainIdException> {
        let token = self.base.get_access_token().await?;
        let response = self
            .base
            .http()
            .post(url)
            .query(&[("access_token", token.as_str())])
            .json(body)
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
        let payload: Value = serde_json::from_str(&text)
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let errcode = payload.get("errcode").and_then(Value::as_i64).unwrap_or(0);
        if errcode != 0 {
            let message = payload
                .get("errmsg")
                .and_then(Value::as_str)
                .unwrap_or_default()
                .to_string();
            return Err(BrainIdException::new(message));
        }
        let result = payload.get("result").cloned().unwrap_or(Value::Null);
        serde_json::from_value(result).map_err(|error| BrainIdException::new(error.to_string()))
    }

    async fn get_sub_dept_list(&self, dept_id: &str) -> Result<Vec<Dept>, BrainIdException> {
        let body = serde_json::json!({
            "dept_id": dept_id,
            "language": ZH_CN,
        });
        let url = department_list_url();
        let sub_departments: Vec<SubDepartment> = self.request_top(&url, &body).await?;
        let mut list = Vec::with_capacity(sub_departments.len());
        for sub_department in sub_departments {
            let child_id = sub_department.dept_id.to_string();
            let mut dept = self.get_dept(&child_id).await?;
            dept.children = self.get_dept_list_by_id(&child_id).await?;
            list.push(dept);
        }
        Ok(list)
    }

    async fn fetch_users(&self, dept_id: &str) -> Result<Vec<User>, BrainIdException> {
        let mut users = Vec::new();
        let mut cursor = CURSOR;
        loop {
            let body = serde_json::json!({
                "contain_access_limit": "false",
                "cursor": cursor.to_string(),
                "dept_id": dept_id,
                "language": ZH_CN,
                "size": SIZE.to_string(),
            });
            let url = user_list_url();
            let result: DingTalkUserListResult = self.request_top(&url, &body).await?;
            users.extend(result.list.into_iter().map(DingTalkUser::into_user));
            if !result.has_more {
                break;
            }
            let Some(next_cursor) = result.next_cursor else {
                break;
            };
            cursor = next_cursor;
        }
        Ok(users)
    }
}

#[async_trait]
impl IdentitySourceClient for DingTalkClient {
    async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException> {
        let body = serde_json::json!({
            "dept_id": id,
            "language": ZH_CN,
        });
        let url = department_get_url();
        let detail: DepartmentDetail = self.request_top(&url, &body).await?;
        Ok(detail.into_dept())
    }

    async fn get_dept_list_by_id(&self, id: &str) -> Result<Vec<Dept>, BrainIdException> {
        self.get_sub_dept_list(id).await
    }

    async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException> {
        let dept = self.get_dept("1").await?;
        let mut dept_list = self.get_dept_list_by_id("1").await?;
        dept_list.push(dept);
        Ok(dept_list)
    }

    async fn get_user(&self, id: &str) -> Result<User, BrainIdException> {
        let body = serde_json::json!({ "userid": id });
        let url = get_user_url();
        let user: DingTalkUser = self.request_top(&url, &body).await?;
        Ok(user.into_user())
    }

    async fn get_user_list_by_dept_id(&self, dept_id: &str) -> Result<Vec<User>, BrainIdException> {
        self.fetch_users(dept_id).await
    }

    async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException> {
        let dept_list = self.get_dept_list().await?;
        let mut users = Vec::new();
        for dept in dept_list {
            users.extend(self.get_user_list_for_dept(&dept).await?);
        }
        Ok(users)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn maps_department_detail_to_domain() {
        let detail: DepartmentDetail =
            serde_json::from_str(r#"{"dept_id":42,"parent_id":1,"name":"Engineering","order":7}"#)
                .unwrap();
        let dept = detail.into_dept();
        assert_eq!(dept.dept_id, "42");
        assert_eq!(dept.parent_id.as_deref(), Some("1"));
        assert_eq!(dept.name.as_deref(), Some("Engineering"));
        assert_eq!(dept.order, Some(7));
        assert!(dept.is_leaf());
    }

    #[test]
    fn maps_user_with_phone_area_and_department_ids() {
        let raw: DingTalkUser = serde_json::from_str(
            r#"{"userid":"u-1","active":true,"name":"Ada","dept_id_list":[2,3],"avatar":"a","email":"ada@example.com","org_email":"ada@corp.example.com","mobile":"13800138000","state_code":"86"}"#,
        )
        .unwrap();
        let user = raw.into_user();
        assert_eq!(user.user_id, "u-1");
        assert_eq!(user.active, Some(true));
        assert_eq!(user.dept_id_list, vec!["2".to_string(), "3".to_string()]);
        assert_eq!(user.phone.as_deref(), Some("13800138000"));
        assert_eq!(user.phone_area_code.as_deref(), Some("86"));
        assert_eq!(user.email.as_deref(), Some("ada@example.com"));
        assert_eq!(user.org_email.as_deref(), Some("ada@corp.example.com"));
        let detail = user.user_detail.unwrap();
        assert_eq!(detail.name.as_deref(), Some("Ada"));
        assert_eq!(detail.nick_name.as_deref(), Some("Ada"));
    }

    #[test]
    fn parses_paginated_user_list_response() {
        let result: DingTalkUserListResult = serde_json::from_str(
            r#"{"has_more":true,"next_cursor":100,"list":[{"userid":"u-1","dept_id_list":[1]}]}"#,
        )
        .unwrap();
        assert!(result.has_more);
        assert_eq!(result.next_cursor, Some(100));
        assert_eq!(result.list[0].userid, "u-1");
    }

    #[test]
    fn client_keeps_config() {
        let config = DingTalkConfig {
            app_key: Some("key".to_string()),
            ..Default::default()
        };
        let client = DingTalkClient::new(config.clone());
        assert_eq!(client.config(), &config);
    }
}
