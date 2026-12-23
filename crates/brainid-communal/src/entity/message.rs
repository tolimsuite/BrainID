use brainid_support::repository::base::BaseEntity;
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::enums::{MailType, MessageCategory, SmsType};
use crate::message::enums::{MailProvider, SmsProvider};

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct MailSendRecordEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub subject: Option<String>,
    pub sender: Option<String>,
    pub receiver: Option<String>,
    pub content: Option<String>,
    pub r#type: Option<MailType>,
    pub provider: Option<MailProvider>,
    pub success: Option<bool>,
    pub send_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct SmsSendRecordEntity {
    #[serde(flatten)]
    pub base: BaseEntity,
    pub phone: Option<String>,
    pub content: Option<String>,
    pub r#type: Option<SmsType>,
    pub category: Option<MessageCategory>,
    pub provider: Option<SmsProvider>,
    pub success: Option<bool>,
    pub result: Option<String>,
    pub send_time: Option<NaiveDateTime>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mail_send_record_serializes_enum_and_camel_case_fields() {
        let record = MailSendRecordEntity {
            subject: Some("Welcome".to_string()),
            r#type: Some(MailType::WelcomeMail),
            provider: Some(MailProvider::Aliyun),
            success: Some(true),
            send_time: Some(NaiveDateTime::new(
                chrono::NaiveDate::from_ymd_opt(2026, 12, 22).expect("valid date"),
                chrono::NaiveTime::from_hms_opt(10, 30, 15).expect("valid time"),
            )),
            ..MailSendRecordEntity::default()
        };
        let json = serde_json::to_value(&record).expect("mail record serializes");
        assert_eq!(json["type"], "welcome_mail");
        assert_eq!(json["provider"], "aliyun");
        assert_eq!(json["success"], true);
        assert_eq!(json["sendTime"], "2026-12-22T10:30:15");
        let decoded: MailSendRecordEntity =
            serde_json::from_value(json).expect("mail record deserializes");
        assert_eq!(decoded, record);
    }

    #[test]
    fn sms_send_record_serializes_enum_and_camel_case_fields() {
        let record = SmsSendRecordEntity {
            phone: Some("13800000000".to_string()),
            content: Some("code".to_string()),
            r#type: Some(SmsType::Login),
            category: Some(MessageCategory::Code),
            provider: Some(SmsProvider::Tencent),
            success: Some(false),
            result: Some("failed".to_string()),
            ..SmsSendRecordEntity::default()
        };
        let json = serde_json::to_value(&record).expect("sms record serializes");
        assert_eq!(json["type"], "login");
        assert_eq!(json["category"], "code");
        assert_eq!(json["provider"], "tencent");
        assert_eq!(json["success"], false);
        assert_eq!(json["result"], "failed");
    }
}
