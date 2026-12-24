use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::enums::TriggerType;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_identity_source_core::client::IdentitySourceClient;
use brainid_identity_source_core::enums::IdentitySourceEventReceiveType;
use brainid_identity_source_core::event::{
    EventRequest, RedisWebhookEventReplayStore, WEBHOOK_EVENT_REPLAY_TTL_SECONDS,
    WebhookEventReplayStore, is_within_webhook_window, now_millis, parse_provider_timestamp_millis,
    webhook_event_time, webhook_replay_key,
};
use brainid_identity_source_core::processor::modal::{
    IdentitySourceEventPayload, IdentitySourceEventProcessData,
};
use brainid_identity_source_core::processor::{
    IdentitySourceEventPostProcessor, IdentitySourceSyncDeptPostProcessor,
    IdentitySourceSyncUserPostProcessor,
};
use brainid_identity_source_core::{DefaultIdentitySourceBase, IdentitySource};
use brainid_support::crypto::{constant_time_equals, sha256_hex};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use serde_json::{Map, Value};

use crate::config::FeiShuConfig;
use crate::crypto::FeiShuEventDecryptUtils;
use crate::enums::FeiShuEventType;

pub const CHALLENGE: &str = "challenge";
pub const TOKEN: &str = "token";
pub const ENCRYPT: &str = "encrypt";
pub const TYPE: &str = "type";
pub const USER_ID: &str = "user_id";
pub const DEPARTMENT_ID: &str = "open_department_id";
pub const HEADER: &str = "header";
pub const EVENT_TYPE: &str = "event_type";
pub const EVENT: &str = "event";
pub const OBJECT: &str = "object";
pub const EVENT_ID: &str = "event_id";
pub const CREATE_TIME: &str = "create_time";
pub const UUID: &str = "uuid";
pub const TS: &str = "ts";

pub struct FieShuIdentitySource {
    base: DefaultIdentitySourceBase<FeiShuConfig>,
    replay_store: Arc<dyn WebhookEventReplayStore>,
}

impl FieShuIdentitySource {
    pub fn new(
        id: impl Into<String>,
        name: impl Into<String>,
        config: FeiShuConfig,
        identity_source_client: Arc<dyn IdentitySourceClient>,
        identity_source_sync_user_post_processor: Arc<dyn IdentitySourceSyncUserPostProcessor>,
        identity_source_sync_dept_post_processor: Arc<dyn IdentitySourceSyncDeptPostProcessor>,
        identity_source_event_post_processor: Arc<dyn IdentitySourceEventPostProcessor>,
    ) -> Self {
        Self {
            base: DefaultIdentitySourceBase::new(
                id,
                name,
                config,
                identity_source_client,
                identity_source_sync_user_post_processor,
                identity_source_sync_dept_post_processor,
                identity_source_event_post_processor,
            ),
            replay_store: Arc::new(RedisWebhookEventReplayStore::from_environment()),
        }
    }

    pub fn with_replay_store(mut self, replay_store: Arc<dyn WebhookEventReplayStore>) -> Self {
        self.replay_store = replay_store;
        self
    }

    pub async fn handle_event(
        &self,
        _request: &EventRequest,
        body: &str,
    ) -> Result<Value, BrainIdException> {
        let payload = read_payload(body)?;
        let params = self.decrypt_payload(&payload)?;
        let token = get_token(&params)?;
        let config_token = self
            .base
            .config()
            .verification_token
            .as_deref()
            .unwrap_or_default();
        if !constant_time_equals(config_token.as_bytes(), token.as_bytes()) {
            return Err(BrainIdException::detailed(
                "feishu_invalid_token",
                Messages::get0("error.identity_source.feishu.invalid_token"),
                401,
            ));
        }
        let event_type_code = get_event_type(&params)?;
        let event_type = match FeiShuEventType::get_type(&event_type_code) {
            Ok(value) => value,
            Err(_) => {
                return Err(BrainIdException::detailed(
                    "feishu_unsupported_event",
                    Messages::get(
                        "error.identity_source.feishu.unsupported_event",
                        std::slice::from_ref(&event_type_code),
                    ),
                    400,
                ));
            }
        };
        if event_type == FeiShuEventType::UrlVerification {
            let challenge = require_text(params.get(CHALLENGE))?;
            let mut result = Map::new();
            result.insert(CHALLENGE.to_string(), Value::String(challenge));
            return Ok(Value::Object(result));
        }
        let metadata = get_event_metadata(&params);
        let now = now_millis();
        let event_time = match metadata.timestamp_millis {
            Some(timestamp_millis) => {
                if !is_within_webhook_window(now, timestamp_millis) {
                    return Err(invalid_callback());
                }
                webhook_event_time(timestamp_millis).ok_or_else(invalid_callback)?
            }
            // Older v1 payloads and some event types omit ts/create_time. 0.1.7
            // used the receipt time, so accept them and rely on the event id or
            // content-hash dedupe claim below for replay protection.
            None => webhook_event_time(now).ok_or_else(invalid_callback)?,
        };
        let event_key = metadata
            .event_id
            .unwrap_or_else(|| sha256_hex(params.to_string().as_bytes()));
        let replay_key = webhook_replay_key("feishu", self.base.id(), &event_key);
        if !self
            .replay_store
            .claim(&replay_key, WEBHOOK_EVENT_REPLAY_TTL_SECONDS)
            .await?
        {
            return Ok(Value::Object(Map::new()));
        }
        let object_id = get_object_id(&params)?;
        let processed = async {
            Ok::<_, BrainIdException>(match event_type {
                FeiShuEventType::UserAddOrg => Some((
                    IdentitySourceEventReceiveType::UserAdd,
                    IdentitySourceEventPayload::Users(self.base.get_user(&object_id).await?),
                )),
                FeiShuEventType::UserModifyOrg => Some((
                    IdentitySourceEventReceiveType::UserModify,
                    IdentitySourceEventPayload::Users(self.base.get_user(&object_id).await?),
                )),
                FeiShuEventType::UserLeaveOrg => Some((
                    IdentitySourceEventReceiveType::UserLeave,
                    IdentitySourceEventPayload::Ids(self.base.get_id_list(&object_id)),
                )),
                FeiShuEventType::OrgDeptCreate => Some((
                    IdentitySourceEventReceiveType::DeptCreate,
                    IdentitySourceEventPayload::Depts(self.base.get_dept(&object_id).await?),
                )),
                FeiShuEventType::OrgDeptModify => Some((
                    IdentitySourceEventReceiveType::DeptModify,
                    IdentitySourceEventPayload::Depts(self.base.get_dept(&object_id).await?),
                )),
                FeiShuEventType::OrgDeptRemove => Some((
                    IdentitySourceEventReceiveType::DeptRemove,
                    IdentitySourceEventPayload::Ids(self.base.get_id_list(&object_id)),
                )),
                FeiShuEventType::UrlVerification => None,
            })
        }
        .await;
        let processed = match processed {
            Ok(processed) => processed,
            Err(error) => {
                self.replay_store.release(&replay_key).await?;
                return Err(error);
            }
        };
        let Some((receive_type, data)) = processed else {
            self.replay_store.release(&replay_key).await?;
            return Err(BrainIdException::detailed(
                "feishu_unsupported_event",
                Messages::get(
                    "error.identity_source.feishu.unsupported_event",
                    &[event_type_code],
                ),
                400,
            ));
        };
        let process_data = IdentitySourceEventProcessData {
            id: self.base.id().to_string(),
            data,
            provider: IdentitySourceProvider::Feishu,
            event_time,
            event_type: receive_type,
        };
        if let Err(error) = self.base.process_event(&process_data).await {
            self.replay_store.release(&replay_key).await?;
            return Err(error);
        }
        Ok(Value::Object(Map::new()))
    }

    fn decrypt_payload(&self, json: &Value) -> Result<Value, BrainIdException> {
        let encrypted = json
            .get(ENCRYPT)
            .and_then(Value::as_str)
            .ok_or_else(invalid_callback)?;
        let Some(key) = self.base.config().encrypt_key.as_deref() else {
            return Err(invalid_callback());
        };
        let decrypted =
            FeiShuEventDecryptUtils::decrypt(key, encrypted).map_err(|_| invalid_callback())?;
        if decrypted.trim().is_empty() {
            return Err(invalid_callback());
        }
        serde_json::from_str(&decrypted).map_err(|_| invalid_callback())
    }
}

#[async_trait]
impl IdentitySource<FeiShuConfig> for FieShuIdentitySource {
    fn id(&self) -> &str {
        self.base.id()
    }

    fn name(&self) -> &str {
        self.base.name()
    }

    fn config(&self) -> &FeiShuConfig {
        self.base.config()
    }

    async fn sync(&self, trigger_type: TriggerType) -> Result<(), BrainIdException> {
        self.base.sync(trigger_type).await
    }

    async fn event(&self, request: &EventRequest, body: &str) -> Result<Value, BrainIdException> {
        self.handle_event(request, body).await
    }
}

fn read_payload(body: &str) -> Result<Value, BrainIdException> {
    if body.trim().is_empty() {
        return Err(invalid_callback());
    }
    serde_json::from_str(body).map_err(|_| invalid_callback())
}

fn get_token(params: &Value) -> Result<String, BrainIdException> {
    let node = if params.get(TOKEN).is_some() {
        params.get(TOKEN)
    } else {
        params.get(HEADER).and_then(|header| header.get(TOKEN))
    };
    require_text(node)
}

fn get_event_type(params: &Value) -> Result<String, BrainIdException> {
    let node = if params.get(TYPE).is_some() {
        params.get(TYPE)
    } else {
        params.get(HEADER).and_then(|header| header.get(EVENT_TYPE))
    };
    require_text(node)
}

fn get_object_id(params: &Value) -> Result<String, BrainIdException> {
    let object = params
        .get(EVENT)
        .and_then(|event| event.get(OBJECT))
        .ok_or_else(invalid_callback)?;
    let field = if object.get(USER_ID).is_some() {
        USER_ID
    } else {
        DEPARTMENT_ID
    };
    require_text(object.get(field))
}

struct FeishuEventMetadata {
    event_id: Option<String>,
    timestamp_millis: Option<i64>,
}

/// Extract the optional v2 header or v1 top-level replay metadata. Missing or
/// unparseable metadata is not a callback error: 0.1.7 accepted those payloads,
/// and the caller falls back to a content hash and the receipt time.
fn get_event_metadata(params: &Value) -> FeishuEventMetadata {
    let header = params.get(HEADER);
    let event_id = header
        .and_then(|header| header.get(EVENT_ID))
        .or_else(|| params.get(UUID))
        .and_then(|value| require_text(Some(value)).ok());
    let timestamp_millis = header
        .and_then(|header| header.get(CREATE_TIME))
        .or_else(|| params.get(TS))
        .and_then(|value| require_text(Some(value)).ok())
        .and_then(|value| parse_provider_timestamp_millis(&value));
    FeishuEventMetadata {
        event_id,
        timestamp_millis,
    }
}

fn require_text(node: Option<&Value>) -> Result<String, BrainIdException> {
    let text = match node {
        Some(Value::String(value)) => value.clone(),
        Some(Value::Number(value)) => value.to_string(),
        Some(Value::Bool(value)) => value.to_string(),
        _ => return Err(invalid_callback()),
    };
    if text.trim().is_empty() {
        return Err(invalid_callback());
    }
    Ok(text)
}

fn invalid_callback() -> BrainIdException {
    BrainIdException::detailed(
        "feishu_invalid_callback",
        Messages::get0("error.identity_source.feishu.invalid_callback"),
        400,
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    use brainid_identity_source_core::domain::{Dept, User};
    use std::sync::Mutex;

    use brainid_identity_source_core::event::WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS;
    use brainid_support::crypto::{aes_cbc_encrypt, base64, sha256};
    use chrono::{DateTime, Utc};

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

    fn config() -> FeiShuConfig {
        FeiShuConfig {
            app_id: Some("app-id".to_string()),
            app_secret: Some("app-secret".to_string()),
            encrypt_key: Some("encrypt-key".to_string()),
            verification_token: Some("verification-token".to_string()),
        }
    }

    fn source(processor: Arc<RecordingEventProcessor>) -> FieShuIdentitySource {
        FieShuIdentitySource::new(
            "source-id",
            "Feishu",
            config(),
            Arc::new(FakeClient),
            Arc::new(NoopUserProcessor),
            Arc::new(NoopDeptProcessor),
            processor,
        )
        .with_replay_store(Arc::new(RecordingReplayStore::default()))
    }

    #[derive(Default)]
    struct RecordingReplayStore {
        claimed: Mutex<std::collections::HashSet<String>>,
    }

    #[async_trait]
    impl WebhookEventReplayStore for RecordingReplayStore {
        async fn claim(&self, key: &str, _ttl_seconds: u64) -> Result<bool, BrainIdException> {
            Ok(self.claimed.lock().unwrap().insert(key.to_string()))
        }

        async fn release(&self, key: &str) -> Result<(), BrainIdException> {
            self.claimed.lock().unwrap().remove(key);
            Ok(())
        }
    }

    fn encrypt(plaintext: &str, key: &str) -> String {
        let mut plaintext_bytes = plaintext.as_bytes().to_vec();
        let padding = 16 - plaintext_bytes.len() % 16;
        plaintext_bytes.resize(plaintext_bytes.len() + padding, padding as u8);
        let iv = [0_u8; 16];
        let cipher = aes_cbc_encrypt(&sha256(key.as_bytes()), &iv, &plaintext_bytes).unwrap();
        let mut payload = iv.to_vec();
        payload.extend_from_slice(&cipher);
        base64(&payload)
    }

    fn body(plaintext: &str) -> String {
        serde_json::json!({ "encrypt": encrypt(plaintext, "encrypt-key") }).to_string()
    }

    fn business_payload() -> String {
        format!(
            r#"{{"uuid":"event-1","ts":"{}","token":"verification-token","type":"contact.user.deleted_v3","event":{{"object":{{"user_id":"external-user"}}}}}}"#,
            Utc::now().timestamp()
        )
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
            assert_eq!(error.error_code(), "feishu_invalid_callback");
            assert_eq!(
                error.description(),
                Messages::get0("error.identity_source.feishu.invalid_callback")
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
        let error = source
            .handle_event(&EventRequest::default(), &body(&business_payload()))
            .await
            .unwrap_err();
        assert_eq!(error.description(), "database down");
        assert_eq!(processor.received.lock().unwrap().len(), 1);
        let error = source
            .handle_event(&EventRequest::default(), &body(&business_payload()))
            .await
            .unwrap_err();
        assert_eq!(error.description(), "database down");
        assert_eq!(processor.received.lock().unwrap().len(), 2);
    }

    #[tokio::test]
    async fn returns_empty_response_for_business_event() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let response = source
            .handle_event(&EventRequest::default(), &body(&business_payload()))
            .await
            .unwrap();
        assert_eq!(response, serde_json::json!({}));
        let received = processor.received.lock().unwrap();
        assert_eq!(received.len(), 1);
        assert_eq!(received[0].id, "source-id");
        assert_eq!(received[0].provider, IdentitySourceProvider::Feishu);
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
    async fn rejects_mismatched_verification_token() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let payload = r#"{"token":"other","type":"contact.user.deleted_v3","event":{"object":{"user_id":"u"}}}"#;
        let error = source
            .handle_event(&EventRequest::default(), &body(payload))
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "feishu_invalid_token");
        assert_eq!(error.http_status(), 401);
        assert_eq!(
            error.description(),
            Messages::get0("error.identity_source.feishu.invalid_token")
        );
    }

    #[tokio::test]
    async fn returns_challenge_for_url_verification() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let payload = r#"{"token":"verification-token","type":"url_verification","challenge":"challenge-value"}"#;
        let response = source
            .handle_event(&EventRequest::default(), &body(payload))
            .await
            .unwrap();
        assert_eq!(
            response,
            serde_json::json!({"challenge": "challenge-value"})
        );
        assert!(processor.received.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn handles_header_event_fields_and_user_events() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let payload = format!(
            r#"{{"header":{{"token":"verification-token","event_type":"contact.user.created_v3","event_id":"event-1","create_time":"{}"}},"event":{{"object":{{"user_id":"u-1"}}}}}}"#,
            Utc::now().timestamp_millis()
        );
        let response = source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        assert_eq!(response, serde_json::json!({}));
        let received = processor.received.lock().unwrap();
        assert_eq!(
            received[0].event_type,
            IdentitySourceEventReceiveType::UserAdd
        );
        assert_eq!(
            received[0].data,
            IdentitySourceEventPayload::Users(vec![User {
                user_id: "u-1".to_string(),
                ..Default::default()
            }])
        );
    }

    #[tokio::test]
    async fn handles_department_events_with_open_department_id() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let payload = format!(
            r#"{{"uuid":"event-1","ts":"{}","token":"verification-token","type":"contact.department.updated_v3","event":{{"object":{{"open_department_id":"d-1"}}}}}}"#,
            Utc::now().timestamp()
        );
        source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        let received = processor.received.lock().unwrap();
        assert_eq!(
            received[0].event_type,
            IdentitySourceEventReceiveType::DeptModify
        );
        assert_eq!(
            received[0].data,
            IdentitySourceEventPayload::Depts(vec![Dept {
                dept_id: "d-1".to_string(),
                ..Default::default()
            }])
        );
    }

    #[tokio::test]
    async fn rejects_unsupported_event_type() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let payload = r#"{"token":"verification-token","type":"contact.unknown_v3","event":{"object":{"user_id":"u"}}}"#;
        let error = source
            .handle_event(&EventRequest::default(), &body(payload))
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "feishu_unsupported_event");
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            Messages::get(
                "error.identity_source.feishu.unsupported_event",
                &["contact.unknown_v3".to_string()]
            )
        );
    }

    #[tokio::test]
    async fn rejects_incomplete_encrypted_payloads() {
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let payloads = [
            r#"{"type":"contact.user.deleted_v3","event":{"object":{"user_id":"u"}}}"#,
            r#"{"token":"verification-token","event":{"object":{"user_id":"u"}}}"#,
            r#"{"token":"verification-token","type":"contact.user.deleted_v3"}"#,
            r#"{"token":"verification-token","type":"contact.user.deleted_v3","event":{"object":{}}}"#,
            r#"{"token":" ","type":"contact.user.deleted_v3","event":{"object":{"user_id":"u"}}}"#,
        ];
        for payload in payloads {
            let error = source
                .handle_event(&EventRequest::default(), &body(payload))
                .await
                .unwrap_err();
            assert_eq!(error.error_code(), "feishu_invalid_callback");
        }
    }

    #[tokio::test]
    async fn rejects_missing_encrypt_key_and_bad_ciphertext() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let missing_key = FieShuIdentitySource::new(
            "source-id",
            "Feishu",
            FeiShuConfig {
                encrypt_key: None,
                ..config()
            },
            Arc::new(FakeClient),
            Arc::new(NoopUserProcessor),
            Arc::new(NoopDeptProcessor),
            processor,
        );
        let error = missing_key
            .handle_event(&EventRequest::default(), &body(&business_payload()))
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "feishu_invalid_callback");
        let source = source(Arc::new(RecordingEventProcessor::default()));
        let error = source
            .handle_event(&EventRequest::default(), r#"{"encrypt":"bad"}"#)
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "feishu_invalid_callback");
    }

    #[tokio::test]
    async fn event_uses_trait_dispatch() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor);
        let response = IdentitySource::event(
            &source,
            &EventRequest::default(),
            &body(&business_payload()),
        )
        .await
        .unwrap();
        assert_eq!(response, serde_json::json!({}));
        assert_eq!(source.id(), "source-id");
        assert_eq!(source.name(), "Feishu");
        assert_eq!(source.config(), &config());
    }

    #[tokio::test]
    async fn duplicate_delivery_is_acknowledged_without_reprocessing() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let payload = business_payload();
        let first = source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        let second = source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        assert_eq!(first, serde_json::json!({}));
        assert_eq!(second, serde_json::json!({}));
        assert_eq!(processor.received.lock().unwrap().len(), 1);
    }

    #[tokio::test]
    async fn rejects_callback_outside_the_timestamp_window() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let stale = Utc::now().timestamp_millis() - WEBHOOK_TIMESTAMP_TOLERANCE_MILLIS - 5_000;
        let payload = format!(
            r#"{{"uuid":"event-1","ts":"{stale}","token":"verification-token","type":"contact.user.deleted_v3","event":{{"object":{{"user_id":"external-user"}}}}}}"#
        );
        let error = source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "feishu_invalid_callback");
        assert!(processor.received.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn uses_the_provider_event_time() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let timestamp = Utc::now().timestamp() - 30;
        let payload = format!(
            r#"{{"uuid":"event-1","ts":"{timestamp}","token":"verification-token","type":"contact.user.deleted_v3","event":{{"object":{{"user_id":"external-user"}}}}}}"#
        );
        source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        let received = processor.received.lock().unwrap();
        assert_eq!(
            received[0].event_time,
            DateTime::from_timestamp(timestamp, 0).unwrap()
        );
    }

    #[tokio::test]
    async fn accepts_v1_payload_without_replay_metadata() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let payload = r#"{"token":"verification-token","type":"contact.user.deleted_v3","event":{"object":{"user_id":"external-user"}}}"#;
        let first = source
            .handle_event(&EventRequest::default(), &body(payload))
            .await
            .unwrap();
        let duplicate = source
            .handle_event(&EventRequest::default(), &body(payload))
            .await
            .unwrap();
        assert_eq!(first, serde_json::json!({}));
        assert_eq!(duplicate, serde_json::json!({}));
        let received = processor.received.lock().unwrap();
        assert_eq!(received.len(), 1);
        assert_eq!(
            received[0].data,
            IdentitySourceEventPayload::Ids(vec!["external-user".to_string()])
        );
    }

    #[tokio::test]
    async fn accepts_feishu_retry_after_six_hours() {
        let processor = Arc::new(RecordingEventProcessor::default());
        let source = source(processor.clone());
        let timestamp = Utc::now().timestamp() - 6 * 60 * 60;
        let payload = format!(
            r#"{{"uuid":"event-1","ts":"{timestamp}","token":"verification-token","type":"contact.user.deleted_v3","event":{{"object":{{"user_id":"external-user"}}}}}}"#
        );
        source
            .handle_event(&EventRequest::default(), &body(&payload))
            .await
            .unwrap();
        let received = processor.received.lock().unwrap();
        assert_eq!(received.len(), 1);
        assert_eq!(
            received[0].event_time,
            DateTime::from_timestamp(timestamp, 0).unwrap()
        );
    }
}
