use std::collections::HashMap;
use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_identity_source_core::client::IdentitySourceClient;
use brainid_identity_source_core::domain::{Dept, User};
use brainid_identity_source_core::enums::IdentitySourceEventReceiveType;
use brainid_identity_source_core::event::EventRequest;
use brainid_identity_source_core::processor::modal::{
    IdentitySourceEventPayload, IdentitySourceEventProcessData,
};
use brainid_identity_source_core::processor::{
    IdentitySourceEventPostProcessor, IdentitySourceSyncDeptPostProcessor,
    IdentitySourceSyncUserPostProcessor,
};
use brainid_identity_source_core::{AbstractDefaultIdentitySource, IdentitySource};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::config::DingTalkConfig;
use crate::crypto::DingTalkEventCryptoUtils;
use crate::enums::DingTalkEventType;

pub const ENCRYPT: &str = "encrypt";
pub const MSG_SIGNATURE: &str = "msg_signature";
pub const TIMESTAMP: &str = "timestamp";
pub const NONCE: &str = "nonce";
pub const SUCCESS: &str = "success";

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct DingTalkEventRequest {
    #[serde(alias = "CorpId", skip_serializing_if = "Option::is_none")]
    pub corp_id: Option<String>,
    #[serde(alias = "EventType", skip_serializing_if = "Option::is_none")]
    pub event_type: Option<DingTalkEventType>,
    #[serde(alias = "TimeStamp", skip_serializing_if = "Option::is_none")]
    pub time_stamp: Option<String>,
    #[serde(alias = "UserId", alias = "DeptId")]
    pub id_list: Vec<String>,
    #[serde(alias = "OptStaffId", skip_serializing_if = "Option::is_none")]
    pub opt_staff_id: Option<String>,
}

pub struct DingTalkIdentitySource {
    base: AbstractDefaultIdentitySource<DingTalkConfig>,
}

impl DingTalkIdentitySource {
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        config: DingTalkConfig,
        identity_source_client: Arc<dyn IdentitySourceClient>,
        identity_source_sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
        identity_source_sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
        identity_source_event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
    ) -> Self {
        Self {
            base: AbstractDefaultIdentitySource::new(
                id,
                name,
                config,
                identity_source_client,
                identity_source_sync_user_post_processor,
                identity_source_sync_dept_post_processor,
                identity_source_event_post_processor,
            ),
        }
    }

    pub async fn handle_event(
        &self,
        request: &EventRequest,
        body: &str,
    ) -> Result<Value, BrainIdException> {
        let event_time = chrono::Utc::now();
        let encrypt = get_encrypted_payload(body)?;
        let config = self.base.config();
        let crypto = DingTalkEventCryptoUtils::new(
            config.token.clone().unwrap_or_default(),
            config.aes_key.as_deref().unwrap_or_default(),
            config.app_key.clone().unwrap_or_default(),
        )
        .map_err(|_| invalid_callback())?;
        let (Some(signature), Some(timestamp), Some(nonce)) = (
            request.parameter(MSG_SIGNATURE),
            request.parameter(TIMESTAMP),
            request.parameter(NONCE),
        ) else {
            return Err(invalid_callback());
        };
        let decrypted = crypto
            .get_decrypt_msg(signature, timestamp, nonce, &encrypt)
            .map_err(|_| invalid_callback())?;
        let callback_request: DingTalkEventRequest =
            serde_json::from_str(&decrypted).map_err(|_| invalid_callback())?;
        let Some(event_type) = callback_request.event_type else {
            return Err(invalid_callback());
        };
        let processed = match event_type {
            DingTalkEventType::CheckUrl => None,
            DingTalkEventType::UserAddOrg => Some((
                IdentitySourceEventReceiveType::UserAdd,
                IdentitySourceEventPayload::Users(self.get_users(&callback_request.id_list).await?),
            )),
            DingTalkEventType::UserModifyOrg | DingTalkEventType::UserActiveOrg => Some((
                IdentitySourceEventReceiveType::UserModify,
                IdentitySourceEventPayload::Users(self.get_users(&callback_request.id_list).await?),
            )),
            DingTalkEventType::UserLeaveOrg => Some((
                IdentitySourceEventReceiveType::UserLeave,
                IdentitySourceEventPayload::Ids(callback_request.id_list.clone()),
            )),
            DingTalkEventType::OrgDeptCreate => Some((
                IdentitySourceEventReceiveType::DeptCreate,
                IdentitySourceEventPayload::Depts(self.get_depts(&callback_request.id_list).await?),
            )),
            DingTalkEventType::OrgDeptModify => Some((
                IdentitySourceEventReceiveType::DeptModify,
                IdentitySourceEventPayload::Depts(self.get_depts(&callback_request.id_list).await?),
            )),
            DingTalkEventType::OrgDeptRemove => Some((
                IdentitySourceEventReceiveType::DeptRemove,
                IdentitySourceEventPayload::Ids(callback_request.id_list.clone()),
            )),
        };
        if let Some((receive_type, data)) = processed {
            let process_data = IdentitySourceEventProcessData {
                id: self.base.id().to_string(),
                data,
                provider: IdentitySourceProvider::Dingtalk,
                event_time,
                event_type: receive_type,
            };
            self.base.process_event(&process_data).await?;
        }
        let encrypted_response = crypto
            .get_encrypted_map(SUCCESS)
            .map_err(|_| invalid_callback())?;
        Ok(encrypted_map_to_value(encrypted_response))
    }

    async fn get_users(&self, id_list: &[String]) -> Result<Vec<User>, BrainIdException> {
        let mut users = Vec::with_capacity(id_list.len());
        for id in id_list {
            users.push(self.base.identity_source_client().get_user(id).await?);
        }
        Ok(users)
    }

    async fn get_depts(&self, id_list: &[String]) -> Result<Vec<Dept>, BrainIdException> {
        let mut depts = Vec::with_capacity(id_list.len());
        for id in id_list {
            depts.push(self.base.identity_source_client().get_dept(id).await?);
        }
        Ok(depts)
    }
}

#[async_trait]
impl IdentitySource<DingTalkConfig> for DingTalkIdentitySource {
    fn id(&self) -> &str {
        self.base.id()
    }

    fn name(&self) -> &str {
        self.base.name()
    }

    fn config(&self) -> &DingTalkConfig {
        self.base.config()
    }

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        self.base.sync(trigger_type).await
    }

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException> {
        self.handle_event(request, body).await
    }
}

fn get_encrypted_payload(body: &str) -> Result<String, BrainIdException> {
    if body.trim().is_empty() {
        return Err(invalid_callback());
    }
    let root: Value = serde_json::from_str(body).map_err(|_| invalid_callback())?;
    let encrypt = root
        .get(ENCRYPT)
        .and_then(Value::as_str)
        .unwrap_or_default();
    if encrypt.trim().is_empty() {
        return Err(invalid_callback());
    }
    Ok(encrypt.to_string())
}

fn invalid_callback() -> BrainIdException {
    BrainIdException::detailed(
        "dingtalk_invalid_callback",
        Messages::get0("error.identity_source.dingtalk.invalid_callback"),
        400,
    )
}

fn encrypted_map_to_value(map: HashMap<String, String>) -> Value {
    let object: serde_json::Map<String, Value> = map
        .into_iter()
        .map(|(key, value)| (key, Value::String(value)))
        .collect();
    Value::Object(object)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    use base64::Engine;
    use base64::engine::general_purpose::STANDARD_NO_PAD;
    use chrono::DateTime;
    use chrono::Utc;

    #[derive(Default)]
    struct FakeClient;

    #[async_trait]
    impl IdentitySourceClient for FakeClient {
        async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException> {
            Ok(Dept {
                dept_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_dept_list_by_id(&self, _id: &str) -> Result<Vec<Dept>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_user(&self, id: &str) -> Result<User, BrainIdException> {
            Ok(User {
                user_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_user_list_by_dept_id(
            &self,
            _dept_id: &str,
        ) -> Result<Vec<User>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException> {
            Ok(Vec::new())
        }
    }

    #[derive(Default)]
    struct RecordingEventProcessor {
        received: Mutex<Vec<IdentitySourceEventProcessData>>,
        fail: bool,
    }

    #[async_trait]
    impl IdentitySourceEventPostProcessor for RecordingEventProcessor {
        async fn process(
            &self,
            data: &IdentitySourceEventProcessData,
        ) -> Result<(), BrainIdException> {
            self.received.lock().unwrap().push(data.clone());
            if self.fail {
                return Err(BrainIdException::new("database down"));
            }
            Ok(())
        }
    }

    struct NoopUserProcessor;

    #[async_trait]
    impl IdentitySourceSyncUserPostProcessor for NoopUserProcessor {
        async fn process(
            &self,
            _batch: &str,
            _identity_source_id: &str,
            _user_list: &[User],
            _start_time: DateTime<Utc>,
            _trigger_type: TriggerType,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    struct NoopDeptProcessor;

    #[async_trait]
    impl IdentitySourceSyncDeptPostProcessor for NoopDeptProcessor {
        async fn process(
            &self,
            _batch: &str,
            _identity_source_id: &str,
            _dept_list: &[Dept],
            _start_time: DateTime<Utc>,
            _trigger_type: TriggerType,
        ) -> Result<(), BrainIdException> {
            Ok(())
        }
    }

    fn aes_key() -> String {
        let key: Vec<u8> = (0..32_u8).map(|value| value.wrapping_add(7)).collect();
        STANDARD_NO_PAD.encode(key)
    }

    fn config() -> DingTalkConfig {
        DingTalkConfig {
            corp_id: Some("corp-id".to_string()),
            app_key: Some("corp-id".to_string()),
            app_secret: Some("secret".to_string()),
            aes_key: Some(aes_key()),
            token: Some("token".to_string()),
        }
    }

    fn crypto() -> DingTalkEventCryptoUtils {
        DingTalkEventCryptoUtils::new("token", &aes_key(), "corp-id").unwrap()
    }

    fn source(processor: Arc<RecordingEventProcessor>) -> DingTalkIdentitySource {
        DingTalkIdentitySource::new(
            "source-id",
            "DingTalk",
            config(),
            Arc::new(FakeClient),
            Arc::new(NoopUserProcessor),
            Arc::new(NoopDeptProcessor),
            processor,
        )
    }

    fn encrypted_event(crypto: &DingTalkEventCryptoUtils, payload: &str) -> (EventRequest, String) {
        let timestamp = 1_700_000_000_000_i64;
        let nonce = "nonce";
        let encrypted = crypto
            .get_encrypted_map_with(payload, timestamp, nonce)
            .unwrap();
        let request = EventRequest::from_pairs([
            ("msg_signature", encrypted["msg_signature"].clone()),
            ("timestamp", timestamp.to_string()),
            ("nonce", nonce.to_string()),
        ]);
        let body = serde_json::json!({ "encrypt": encrypted["encrypt"] }).to_string();
        (request, body)
    }

    fn response_text(crypto: &DingTalkEventCryptoUtils, response: &Value) -> String {
        let signature = response
            .get("msg_signature")
            .and_then(Value::as_str)
            .unwrap();
        let timestamp = response.get("timeStamp").and_then(Value::as_str).unwrap();
        let nonce = response.get("nonce").and_then(Value::as_str).unwrap();
        let encrypt = response.get("encrypt").and_then(Value::as_str).unwrap();
        crypto
            .get_decrypt_msg(signature, timestamp, nonce, encrypt)
            .unwrap()
    }

    #[tokio::test]
    async fn rejects_callback_without_encrypted_payload() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let request = EventRequest::default();
        for body in [
            "{}",
            "",
            "not-json",
            "[]",
            r#"{"encrypt":""}"#,
            r#"{"encrypt":1}"#,
        ] {
            let error = source.handle_event(&request, body).await.unwrap_err();
            assert_eq!(error.error_code(), "dingtalk_invalid_callback");
            assert_eq!(
                error.description(),
                Messages::get0("error.identity_source.dingtalk.invalid_callback")
            );
            assert_eq!(error.http_status(), 400);
        }
    }

    #[tokio::test]
    async fn propagates_processing_failure_for_provider_retry() {
        let processor = Arc::new(RecordingEventProcessor {
            fail: true,
            ..Default::default()
        });
        let source = source(processor.clone());
        let crypto = crypto();
        let (request, body) = encrypted_event(
            &crypto,
            r#"{"EventType":"user_leave_org","UserId":["external-user"]}"#,
        );
        let error = source.handle_event(&request, &body).await.unwrap_err();
        assert_eq!(error.description(), "database down");
        assert_eq!(processor.received.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn processes_leave_event_and_returns_encrypted_success() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let crypto = crypto();
        let (request, body) = encrypted_event(
            &crypto,
            r#"{"EventType":"user_leave_org","UserId":["external-user"]}"#,
        );
        let response = source.handle_event(&request, &body).await.unwrap();
        assert_eq!(response_text(&crypto, &response), "success");
        let received = processor.received.lock().unwrap();
        assert_eq!(received.len(), 1);
        assert_eq!(received[0].id, "source-id");
        assert_eq!(received[0].provider, IdentitySourceProvider::Dingtalk);
        assert_eq!(
            received[0].event_type,
            IdentitySourceEventReceiveType::UserLeave
        );
        assert_eq!(
            received[0].data,
            IdentitySourceEventPayload::Ids(vec!["external-user".to_string()])
        );
    }

    #[tokio::test]
    async fn maps_department_and_user_events_to_payloads() {
        let cases = [
            (
                "user_add_org",
                IdentitySourceEventReceiveType::UserAdd,
                false,
            ),
            (
                "user_modify_org",
                IdentitySourceEventReceiveType::UserModify,
                false,
            ),
            (
                "user_active_org",
                IdentitySourceEventReceiveType::UserModify,
                false,
            ),
            (
                "org_dept_create",
                IdentitySourceEventReceiveType::DeptCreate,
                true,
            ),
            (
                "org_dept_modify",
                IdentitySourceEventReceiveType::DeptModify,
                true,
            ),
        ];
        for (code, expected_type, is_dept) in cases {
            let processor = Arc::new(RecordingEventProcessor::default());
            let source = source(processor.clone());
            let crypto = crypto();
            let field = if is_dept { "DeptId" } else { "UserId" };
            let payload = format!(r#"{{"EventType":"{code}","{field}":["external-1"]}}"#);
            let (request, body) = encrypted_event(&crypto, &payload);
            source.handle_event(&request, &body).await.unwrap();
            let received = processor.received.lock().unwrap();
            assert_eq!(received[0].event_type, expected_type);
            if is_dept {
                assert_eq!(
                    received[0].data,
                    IdentitySourceEventPayload::Depts(vec![Dept {
                        dept_id: "external-1".to_string(),
                        ..Default::default()
                    }])
                );
            } else {
                assert_eq!(
                    received[0].data,
                    IdentitySourceEventPayload::Users(vec![User {
                        user_id: "external-1".to_string(),
                        ..Default::default()
                    }])
                );
            }
        }
    }

    #[tokio::test]
    async fn check_url_does_not_process_events() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let crypto = crypto();
        let (request, body) = encrypted_event(&crypto, r#"{"EventType":"check_url"}"#);
        let response = source.handle_event(&request, &body).await.unwrap();
        assert_eq!(response_text(&crypto, &response), "success");
        assert!(processor.received.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn rejects_missing_or_wrong_signature_parameters() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let crypto = crypto();
        let (request, body) =
            encrypted_event(&crypto, r#"{"EventType":"user_leave_org","UserId":["u"]}"#);
        let error = source
            .handle_event(&EventRequest::default(), &body)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "dingtalk_invalid_callback");
        let body_value: Value = serde_json::from_str(&body).unwrap();
        let bad_request = EventRequest::from_pairs([
            ("msg_signature", "bad".to_string()),
            (
                "timestamp",
                request.parameter("timestamp").unwrap().to_string(),
            ),
            ("nonce", request.parameter("nonce").unwrap().to_string()),
        ]);
        assert_eq!(
            source
                .handle_event(&bad_request, &body_value.to_string())
                .await
                .unwrap_err()
                .error_code(),
            "dingtalk_invalid_callback"
        );
    }

    #[tokio::test]
    async fn rejects_payload_without_event_type() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let crypto = crypto();
        let (request, body) = encrypted_event(&crypto, "{}");
        assert_eq!(
            source
                .handle_event(&request, &body)
                .await
                .unwrap_err()
                .error_code(),
            "dingtalk_invalid_callback"
        );
        let (request, body) = encrypted_event(&crypto, r#"{"EventType":"unknown"}"#);
        assert_eq!(
            source
                .handle_event(&request, &body)
                .await
                .unwrap_err()
                .error_code(),
            "dingtalk_invalid_callback"
        );
    }

    #[tokio::test]
    async fn rejects_callback_when_aes_key_is_missing() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = DingTalkIdentitySource::new(
            "source-id",
            "DingTalk",
            DingTalkConfig {
                token: Some("token".to_string()),
                app_key: Some("corp-id".to_string()),
                ..Default::default()
            },
            Arc::new(FakeClient),
            Arc::new(NoopUserProcessor),
            Arc::new(NoopDeptProcessor),
            processor,
        );
        let error = source
            .handle_event(&EventRequest::default(), r#"{"encrypt":"abc"}"#)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "dingtalk_invalid_callback");
    }

    #[test]
    fn parses_jackson_aliases_in_event_request() {
        let request: DingTalkEventRequest = serde_json::from_str(
            r#"{"CorpId":"corp","EventType":"user_leave_org","TimeStamp":"1700","DeptId":["d-1"],"OptStaffId":"staff","ignored":1}"#,
        )
        .unwrap();
        assert_eq!(request.corp_id.as_deref(), Some("corp"));
        assert_eq!(request.event_type, Some(DingTalkEventType::UserLeaveOrg));
        assert_eq!(request.time_stamp.as_deref(), Some("1700"));
        assert_eq!(request.id_list, vec!["d-1".to_string()]);
        assert_eq!(request.opt_staff_id.as_deref(), Some("staff"));
        let camel: DingTalkEventRequest =
            serde_json::from_str(r#"{"eventType":"org_dept_remove","idList":["x"]}"#).unwrap();
        assert_eq!(camel.event_type, Some(DingTalkEventType::OrgDeptRemove));
        assert_eq!(camel.id_list, vec!["x".to_string()]);
        let empty: DingTalkEventRequest = serde_json::from_str("{}").unwrap();
        assert!(empty.event_type.is_none());
    }

    #[tokio::test]
    async fn event_uses_trait_dispatch() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let crypto = crypto();
        let (request, body) = encrypted_event(
            &crypto,
            r#"{"EventType":"user_leave_org","UserId":["u-1"]}"#,
        );
        let response = IdentitySource::event(&source, &request, &body)
            .await
            .unwrap();
        assert_eq!(response_text(&crypto, &response), "success");
        assert_eq!(source.id(), "source-id");
        assert_eq!(source.name(), "DingTalk");
        assert_eq!(source.config(), &config());
    }
}
