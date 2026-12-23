use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct GetUserResponse {
    #[serde(rename = "union_id", default)]
    pub union_id: Option<String>,
    #[serde(rename = "user_id", default)]
    pub user_id: Option<String>,
    #[serde(rename = "open_id", default)]
    pub open_id: Option<String>,
    #[serde(default)]
    pub name: Option<String>,
    #[serde(rename = "en_name", default)]
    pub en_name: Option<String>,
    #[serde(default)]
    pub nickname: Option<String>,
    #[serde(default)]
    pub email: Option<String>,
    #[serde(default)]
    pub mobile: Option<String>,
    #[serde(rename = "mobile_visible", default)]
    pub mobile_visible: bool,
    #[serde(default)]
    pub gender: i32,
    #[serde(default)]
    pub avatar: Option<Avatar>,
    #[serde(default)]
    pub status: Option<Status>,
    #[serde(rename = "department_ids", default)]
    pub department_ids: Vec<String>,
    #[serde(rename = "leader_user_id", default)]
    pub leader_user_id: Option<String>,
    #[serde(default)]
    pub city: Option<String>,
    #[serde(default)]
    pub country: Option<String>,
    #[serde(rename = "work_station", default)]
    pub work_station: Option<String>,
    #[serde(rename = "join_time", default)]
    pub join_time: i64,
    #[serde(rename = "is_tenant_manager", default)]
    pub is_tenant_manager: bool,
    #[serde(rename = "employee_no", default)]
    pub employee_no: Option<String>,
    #[serde(rename = "employee_type", default)]
    pub employee_type: i32,
    #[serde(rename = "enterprise_email", default)]
    pub enterprise_email: Option<String>,
    #[serde(rename = "job_title", default)]
    pub job_title: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Avatar {
    #[serde(rename = "avatar_72", default)]
    pub avatar_72: Option<String>,
    #[serde(rename = "avatar_240", default)]
    pub avatar_240: Option<String>,
    #[serde(rename = "v", default)]
    pub avatar_640: Option<String>,
    #[serde(rename = "avatar_origin", default)]
    pub avatar_origin: Option<String>,
}

impl Avatar {
    pub fn avatar(&self) -> Option<String> {
        [
            self.avatar_72.as_deref(),
            self.avatar_240.as_deref(),
            self.avatar_640.as_deref(),
            self.avatar_origin.as_deref(),
        ]
        .into_iter()
        .flatten()
        .find(|value| !value.is_empty())
        .map(str::to_string)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Status {
    #[serde(rename = "is_frozen", default)]
    pub is_frozen: bool,
    #[serde(rename = "is_resigned", default)]
    pub is_resigned: bool,
    #[serde(rename = "is_activated", default)]
    pub is_activated: bool,
    #[serde(rename = "is_exited", alias = "exited", default)]
    pub is_exited: bool,
    #[serde(rename = "is_unjoin", default)]
    pub is_unjoin: bool,
}

impl Status {
    pub fn is_active(&self) -> bool {
        self.is_activated
            && !self.is_frozen
            && !self.is_resigned
            && !self.is_exited
            && !self.is_unjoin
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_user_fields_and_status_flags() {
        let decoded: GetUserResponse = serde_json::from_str(
            r#"{"user_id":"u-1","name":"Ada","nickname":"Ada","mobile":"13800138000","department_ids":["d-1"],"enterprise_email":"ada@corp.example.com","status":{"is_activated":true,"is_frozen":false,"is_resigned":false,"is_exited":false,"is_unjoin":false}}"#,
        )
        .unwrap();
        assert_eq!(decoded.user_id.as_deref(), Some("u-1"));
        assert_eq!(decoded.department_ids, vec!["d-1".to_string()]);
        assert!(decoded.status.as_ref().unwrap().is_active());
        let json = serde_json::to_value(&decoded).unwrap();
        assert_eq!(json["department_ids"][0], "d-1");
        assert_eq!(json["status"]["is_activated"], true);
    }

    #[test]
    fn status_is_inactive_when_any_negative_flag_is_set() {
        let active = Status {
            is_activated: true,
            ..Default::default()
        };
        assert!(active.is_active());
        assert!(
            !Status {
                is_frozen: true,
                ..active.clone()
            }
            .is_active()
        );
        assert!(
            !Status {
                is_resigned: true,
                ..active.clone()
            }
            .is_active()
        );
        assert!(
            !Status {
                is_exited: true,
                ..active.clone()
            }
            .is_active()
        );
        assert!(
            !Status {
                is_unjoin: true,
                ..active.clone()
            }
            .is_active()
        );
        assert!(!Status::default().is_active());
    }

    #[test]
    fn avatar_uses_the_first_non_empty_size() {
        let avatar = Avatar {
            avatar_72: Some(String::new()),
            avatar_240: Some("small".to_string()),
            avatar_640: Some("large".to_string()),
            avatar_origin: Some("origin".to_string()),
        };
        assert_eq!(avatar.avatar().as_deref(), Some("small"));
        assert_eq!(Avatar::default().avatar(), None);
    }
}
