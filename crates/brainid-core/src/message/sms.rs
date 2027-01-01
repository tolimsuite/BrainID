use async_trait::async_trait;
use brainid_communal::constant::setting_constants::AES_SECRET;
use brainid_communal::entity::message::SmsSendRecordEntity;
use brainid_communal::entity::setting::config::SmsConfig;
use brainid_communal::enums::{MessageCategory, SmsType};
pub use brainid_communal::message::sms::{
    SendSmsRequest, SmsParameters, SmsProviderConfig, SmsProviderSend, SmsSendProviderFactory,
};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::password::{DefaultPasswordGenerator, PasswordGenerator};
use chrono::Local;
use sqlx::PgPool;
use uuid::Uuid;

use crate::error::CoreError;
use crate::message::msg_variable::{EXPIRE_DAYS, EXPIRE_TIME_KEY, PASSWORD, VERIFY_CODE};
use crate::message::rabbitmq::SmsMsgEvent;
use crate::setting::message_setting_constants::MESSAGE_SMS_PROVIDER;

pub const TEMPLATE_CODE: &str = "template_code";
pub const CONTENT: &str = "content";
pub const PHONE: &str = "phone";
pub const USERNAME: &str = "username";

pub trait SmsPublisher: Send + Sync {
    fn publish(
        &self,
        sms_type: SmsType,
        receiver: &str,
        parameters: crate::message::MessageParameters,
    ) -> Result<(), CoreError>;

    fn publish_verify_code(
        &self,
        receiver: &str,
        sms_type: SmsType,
        verify_code: &str,
    ) -> Result<(), CoreError>;
}

pub trait SmsMessageDelivery: Send + Sync {
    fn deliver(&self, event: SmsMsgEvent) -> Result<(), CoreError>;
}

pub fn build_sms_event(
    config: &SmsConfig,
    sms_type: SmsType,
    receiver: &str,
    mut parameters: SmsParameters,
) -> Result<Option<SmsMsgEvent>, CoreError> {
    if receiver.trim().is_empty() {
        tracing::warn!(
            "{}",
            Messages::get(
                "log.core.sms.skipped_empty_phone",
                &[sms_type.code_str().to_string()]
            )
        );
        return Ok(None);
    }
    parameters.insert(PHONE, receiver);
    let template = config.templates.iter().find(|template| {
        template.r#type == Some(sms_type)
            && template
                .code
                .as_deref()
                .is_some_and(|code| !code.trim().is_empty())
    });
    let Some(template) = template else {
        return Err(CoreError::BrainId(BrainIdException::new(Messages::get(
            "error.core.sms.template_not_configured",
            &[sms_type.desc()],
        ))));
    };
    let code = template.code.clone().unwrap_or_default();
    parameters.insert(TEMPLATE_CODE, code);
    let content = serde_json::to_string(&parameters).map_err(CoreError::dependency)?;
    parameters.insert(CONTENT, content);
    Ok(Some(SmsMsgEvent {
        sms_type,
        parameter: parameters,
    }))
}

pub fn build_test_sms_parameters(sms_type: SmsType, code_valid_time_minutes: i64) -> SmsParameters {
    let mut parameters = SmsParameters::new();
    match sms_type.category() {
        MessageCategory::Notice => {
            let with_credentials = matches!(
                sms_type,
                SmsType::WelcomeSms | SmsType::ResetPassword | SmsType::ResetPasswordSuccess
            );
            if with_credentials {
                parameters.insert(USERNAME, "test");
                parameters.insert(
                    PASSWORD,
                    DefaultPasswordGenerator::new().generate_password(),
                );
            }
            if sms_type == SmsType::PasswordSoonExpiredRemind {
                parameters.insert(EXPIRE_DAYS, "3");
            }
        }
        MessageCategory::Code => {
            parameters.insert(VERIFY_CODE, "123456");
            parameters.insert(EXPIRE_TIME_KEY, code_valid_time_minutes.to_string());
        }
    }
    parameters
}

fn redact_sms_record_content(content: &str) -> String {
    match serde_json::from_str::<serde_json::Value>(content) {
        Ok(mut value) => {
            if let Some(object) = value.as_object_mut() {
                for key in [VERIFY_CODE, PASSWORD] {
                    if object.contains_key(key) {
                        object.insert(
                            key.to_string(),
                            serde_json::Value::String("***".to_string()),
                        );
                    }
                }
            }
            value.to_string()
        }
        Err(_) => "[redacted]".to_string(),
    }
}

#[async_trait]
pub trait SmsDataStore: Send + Sync {
    async fn load_sms_config(&self) -> Result<Option<SmsConfig>, CoreError>;
    async fn save_sms_send_record(&self, record: &SmsSendRecordEntity) -> Result<(), CoreError>;
}

#[derive(Clone)]
pub struct DatabaseSmsStore {
    pool: PgPool,
}

impl DatabaseSmsStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn decrypt_secret(&self, cipher: Option<String>) -> Result<Option<String>, CoreError> {
        let Some(cipher) = cipher else {
            return Ok(None);
        };
        let aes_secret: Option<String> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(AES_SECRET)
        .fetch_optional(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        let Some(aes_secret) = aes_secret else {
            return Err(CoreError::Message(
                "security.aes_secret is not configured".to_string(),
            ));
        };
        brainid_support::util::aes::decrypt(&cipher, &aes_secret).map_err(CoreError::dependency)
    }
}

#[async_trait]
impl SmsDataStore for DatabaseSmsStore {
    async fn load_sms_config(&self) -> Result<Option<SmsConfig>, CoreError> {
        let value: Option<String> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(MESSAGE_SMS_PROVIDER)
        .fetch_optional(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        let Some(value) = value.filter(|value| !value.trim().is_empty()) else {
            return Ok(None);
        };
        let mut config: SmsConfig = serde_json::from_str(&value).map_err(CoreError::dependency)?;
        if let Some(detail) = config.config.as_mut() {
            match detail {
                SmsProviderConfig::Aliyun(config) => {
                    config.access_key_secret = self
                        .decrypt_secret(config.access_key_secret.clone())
                        .await?;
                }
                SmsProviderConfig::Tencent(config) => {
                    config.secret_key = self.decrypt_secret(config.secret_key.clone()).await?;
                }
                SmsProviderConfig::Qiniu(config) => {
                    config.secret_key = self.decrypt_secret(config.secret_key.clone()).await?;
                }
            }
        }
        Ok(Some(config))
    }

    async fn save_sms_send_record(&self, record: &SmsSendRecordEntity) -> Result<(), CoreError> {
        let id = record
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        sqlx::query(
            "INSERT INTO brainid_sms_send_record (id_, phone_, content_, type_, category_, provider_, is_success, result_, send_time, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $10, $11, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(id)
        .bind(record.phone.clone())
        .bind(record.content.clone())
        .bind(record.r#type.map(|value| value.code_str().to_string()))
        .bind(record.category.map(|value| value.code_str().to_string()))
        .bind(record.provider.map(|value| value.code_str().to_string()))
        .bind(record.success)
        .bind(record.result.clone())
        .bind(record.send_time)
        .bind(brainid_support::constant::SYSTEM_DEFAULT_USER_NAME)
        .bind(record.base.remark.clone())
        .execute(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        Ok(())
    }
}

fn message_send_error() -> CoreError {
    CoreError::BrainId(BrainIdException::detailed(
        "message_send_error",
        Messages::get0("error.communal.sms.send_failed"),
        500,
    ))
}

fn log_send_exception(event: &SmsMsgEvent, error: &CoreError) {
    tracing::error!(
        error = %error,
        "{}",
        Messages::get(
            "log.core.sms.send_exception",
            &[event.sms_type.code_str().to_string()]
        )
    );
}

fn log_no_response(event: &SmsMsgEvent) {
    tracing::error!(
        "{}",
        Messages::get(
            "log.core.sms.no_response",
            &[event.sms_type.code_str().to_string()]
        )
    );
}

async fn deliver_sms_event_with_builder<F>(
    event: &SmsMsgEvent,
    store: &dyn SmsDataStore,
    build: F,
) -> Result<(), CoreError>
where
    F: FnOnce(&SmsProviderConfig) -> Box<dyn SmsProviderSend>,
{
    let loaded = match store.load_sms_config().await {
        Ok(config) => config,
        Err(error) => {
            log_send_exception(event, &error);
            return Err(message_send_error());
        }
    };
    let Some(config) = loaded else {
        log_no_response(event);
        return Err(message_send_error());
    };
    let Some(provider_config) = config.config.as_ref() else {
        log_no_response(event);
        return Err(message_send_error());
    };
    let provider = build(provider_config);
    let mut parameter = event.parameter.clone();
    let phone = parameter.remove(PHONE);
    let mut template = parameter
        .get(TEMPLATE_CODE)
        .cloned()
        .filter(|code| !code.trim().is_empty());
    let content = parameter.get(CONTENT).cloned();
    parameter.remove(TEMPLATE_CODE);
    parameter.remove(CONTENT);
    if template.is_none() {
        template = config
            .templates
            .iter()
            .find(|item| {
                item.r#type == Some(event.sms_type)
                    && item
                        .code
                        .as_deref()
                        .is_some_and(|code| !code.trim().is_empty())
            })
            .and_then(|item| item.code.clone());
        if template.is_none() {
            return Err(CoreError::BrainId(BrainIdException::new(Messages::get(
                "error.core.sms.template_not_configured",
                &[event.sms_type.desc()],
            ))));
        }
    }
    let content = match content {
        Some(content) => Some(content),
        None => {
            let mut content_parameters = event.parameter.clone();
            if content_parameters.get(TEMPLATE_CODE).is_none()
                && let Some(code) = &template
            {
                content_parameters.insert(TEMPLATE_CODE, code.clone());
            }
            Some(serde_json::to_string(&content_parameters).map_err(CoreError::dependency)?)
        }
    };
    let request = SendSmsRequest {
        phone: phone.clone(),
        template,
        parameters: parameter,
    };
    let Some(response) = provider.send(request).await else {
        log_no_response(event);
        return Err(message_send_error());
    };
    let mut record = SmsSendRecordEntity {
        phone,
        content: content.as_deref().map(redact_sms_record_content),
        r#type: Some(event.sms_type),
        category: Some(MessageCategory::Code),
        provider: response.provider,
        success: response.success,
        result: response.message.clone(),
        send_time: Some(Local::now().naive_local()),
        ..Default::default()
    };
    match serde_json::to_string(&response) {
        Ok(remark) => record.base.remark = Some(remark),
        Err(error) => {
            let error = CoreError::dependency(error);
            log_send_exception(event, &error);
            return Err(message_send_error());
        }
    }
    if let Err(error) = store.save_sms_send_record(&record).await {
        log_send_exception(event, &error);
        return Err(message_send_error());
    }
    if !response.is_success() {
        let provider_name = response
            .provider
            .map(|provider| provider.code_str().to_string())
            .unwrap_or_else(|| "null".to_string());
        tracing::error!(
            "{}",
            Messages::get(
                "log.core.sms.send_failed",
                &[event.sms_type.code_str().to_string(), provider_name]
            )
        );
        return Err(message_send_error());
    }
    Ok(())
}

pub async fn deliver_sms_event(
    event: &SmsMsgEvent,
    store: &dyn SmsDataStore,
) -> Result<(), CoreError> {
    deliver_sms_event_with_builder(event, store, SmsSendProviderFactory::new_instance).await
}

pub struct DatabaseSmsDelivery {
    pool: PgPool,
    runtime: Option<tokio::runtime::Handle>,
}

impl DatabaseSmsDelivery {
    pub fn new(pool: PgPool) -> Self {
        Self {
            pool,
            runtime: tokio::runtime::Handle::try_current().ok(),
        }
    }
}

impl SmsMessageDelivery for DatabaseSmsDelivery {
    fn deliver(&self, event: SmsMsgEvent) -> Result<(), CoreError> {
        match &self.runtime {
            Some(runtime) => {
                let pool = self.pool.clone();
                let (sender, receiver) = std::sync::mpsc::sync_channel(1);
                runtime.spawn(async move {
                    let store = DatabaseSmsStore::new(pool);
                    let result = deliver_sms_event(&event, &store).await;
                    let _ = sender.send(result);
                });
                receiver.recv().map_err(|_| {
                    CoreError::Message("sms delivery task was cancelled".to_string())
                })?
            }
            None => {
                let pool = self.pool.clone();
                std::thread::spawn(move || -> Result<(), CoreError> {
                    let runtime = tokio::runtime::Builder::new_current_thread()
                        .enable_all()
                        .build()
                        .map_err(CoreError::dependency)?;
                    runtime.block_on(async move {
                        let store = DatabaseSmsStore::new(pool);
                        deliver_sms_event(&event, &store).await
                    })
                })
                .join()
                .map_err(|_| CoreError::Message("sms delivery thread panicked".to_string()))?
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::{Arc, Mutex};

    use brainid_communal::entity::setting::config::TemplateConfig;
    use brainid_communal::message::sms::{
        AliyunSmsProviderSend, QiNiuSmsProviderConfig, QiNiuSmsProviderSend, TencentSmsProviderSend,
    };
    use tokio::io::{AsyncReadExt, AsyncWriteExt};
    use tokio::net::{TcpListener, TcpStream};

    fn qiniu_config() -> SmsConfig {
        SmsConfig {
            provider: Some(brainid_communal::message::enums::SmsProvider::Qiniu),
            language: Some(brainid_communal::enums::Language::Zh),
            config: Some(SmsProviderConfig::Qiniu(QiNiuSmsProviderConfig {
                access_key: Some("test-ak".to_string()),
                secret_key: Some("test-skey".to_string()),
            })),
            templates: vec![TemplateConfig {
                r#type: Some(SmsType::Login),
                code: Some("tpl-login".to_string()),
            }],
        }
    }

    struct MemorySmsStore {
        config: Mutex<Option<SmsConfig>>,
        records: Mutex<Vec<SmsSendRecordEntity>>,
    }

    impl MemorySmsStore {
        fn with_config(config: SmsConfig) -> Self {
            Self {
                config: Mutex::new(Some(config)),
                records: Mutex::new(Vec::new()),
            }
        }

        fn empty() -> Self {
            Self {
                config: Mutex::new(None),
                records: Mutex::new(Vec::new()),
            }
        }
    }

    #[async_trait]
    impl SmsDataStore for MemorySmsStore {
        async fn load_sms_config(&self) -> Result<Option<SmsConfig>, CoreError> {
            Ok(self.config.lock().unwrap().clone())
        }

        async fn save_sms_send_record(
            &self,
            record: &SmsSendRecordEntity,
        ) -> Result<(), CoreError> {
            self.records.lock().unwrap().push(record.clone());
            Ok(())
        }
    }

    type CapturedHttpRequest = (String, String, Vec<(String, String)>, Vec<u8>);
    type SharedCapture = Arc<Mutex<Vec<CapturedHttpRequest>>>;
    type MockServerState = (SharedCapture, u16, &'static str);

    struct MockHttpServer {
        endpoint: String,
        captured: SharedCapture,
    }

    async fn spawn_mock(status: u16, body: &'static str) -> MockHttpServer {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let captured = Arc::new(Mutex::new(Vec::new()));
        let state = (captured.clone(), status, body);
        tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    break;
                };
                let state = state.clone();
                tokio::spawn(async move {
                    handle_mock_connection(stream, state).await;
                });
            }
        });
        MockHttpServer {
            endpoint: format!("http://{address}"),
            captured,
        }
    }

    async fn handle_mock_connection(mut stream: TcpStream, state: MockServerState) {
        let mut buffer = Vec::new();
        let mut chunk = [0u8; 4096];
        let header_end = loop {
            if let Some(position) = buffer.windows(4).position(|window| window == b"\r\n\r\n") {
                break position + 4;
            }
            match stream.read(&mut chunk).await {
                Ok(0) | Err(_) => return,
                Ok(read) => buffer.extend_from_slice(&chunk[..read]),
            }
        };
        let header_text = String::from_utf8_lossy(&buffer[..header_end]).to_string();
        let mut lines = header_text.split("\r\n");
        let request_line = lines.next().unwrap_or_default();
        let mut parts = request_line.split_whitespace();
        let method = parts.next().unwrap_or_default().to_string();
        let path = parts.next().unwrap_or_default().to_string();
        let mut headers = Vec::new();
        let mut content_length = 0usize;
        for line in lines {
            if let Some((name, value)) = line.split_once(':') {
                let name = name.trim().to_string();
                let value = value.trim().to_string();
                if name.eq_ignore_ascii_case("content-length") {
                    content_length = value.parse().unwrap_or(0);
                }
                headers.push((name, value));
            }
        }
        let mut body = buffer[header_end..].to_vec();
        while body.len() < content_length {
            match stream.read(&mut chunk).await {
                Ok(0) | Err(_) => break,
                Ok(read) => body.extend_from_slice(&chunk[..read]),
            }
        }
        body.truncate(content_length);
        state.0.lock().unwrap().push((method, path, headers, body));
        let (_, status, response_body) = state;
        let response = format!(
            "HTTP/1.1 {status} X\r\nContent-Type: application/json\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{response_body}",
            response_body.len()
        );
        let _ = stream.write_all(response.as_bytes()).await;
        let _ = stream.shutdown().await;
    }

    fn builder(endpoint: String) -> impl FnOnce(&SmsProviderConfig) -> Box<dyn SmsProviderSend> {
        move |config| match config {
            SmsProviderConfig::Aliyun(config) => Box::new(AliyunSmsProviderSend::with_endpoint(
                config.clone(),
                endpoint.clone(),
            )),
            SmsProviderConfig::Tencent(config) => Box::new(TencentSmsProviderSend::with_endpoint(
                config.clone(),
                endpoint.clone(),
            )),
            SmsProviderConfig::Qiniu(config) => Box::new(QiNiuSmsProviderSend::with_endpoint(
                config.clone(),
                endpoint.clone(),
            )),
        }
    }

    fn publisher_event() -> SmsMsgEvent {
        let mut parameters = SmsParameters::new();
        parameters.insert(VERIFY_CODE, "123456");
        parameters.insert(EXPIRE_TIME_KEY, "5");
        parameters.insert(PHONE, "13800138000");
        SmsMsgEvent {
            sms_type: SmsType::Login,
            parameter: parameters,
        }
    }

    fn find_header<'a>(headers: &'a [(String, String)], name: &str) -> Option<&'a str> {
        headers
            .iter()
            .find(|(candidate, _)| candidate.eq_ignore_ascii_case(name))
            .map(|(_, value)| value.as_str())
    }

    #[test]
    fn build_sms_event_adds_phone_template_code_and_content_in_order() {
        let config = qiniu_config();
        let mut parameters = SmsParameters::new();
        parameters.insert(VERIFY_CODE, "123456");
        parameters.insert(EXPIRE_TIME_KEY, "5");
        let event = build_sms_event(&config, SmsType::Login, "13800138000", parameters)
            .unwrap()
            .expect("event is built");
        assert_eq!(event.sms_type, SmsType::Login);
        let keys: Vec<String> = event.parameter.iter().map(|(key, _)| key.clone()).collect();
        assert_eq!(
            keys,
            vec![
                VERIFY_CODE.to_string(),
                EXPIRE_TIME_KEY.to_string(),
                PHONE.to_string(),
                TEMPLATE_CODE.to_string(),
                CONTENT.to_string(),
            ]
        );
        assert_eq!(
            event.parameter.get(TEMPLATE_CODE).map(String::as_str),
            Some("tpl-login")
        );
        let content = event.parameter.get(CONTENT).unwrap();
        assert_eq!(
            content.as_str(),
            "{\"verify_code\":\"123456\",\"expire_time\":\"5\",\"phone\":\"13800138000\",\"template_code\":\"tpl-login\"}"
        );
    }

    #[test]
    fn build_sms_event_skips_blank_phone_and_rejects_missing_templates() {
        let config = qiniu_config();
        let event = build_sms_event(&config, SmsType::Login, "   ", SmsParameters::new()).unwrap();
        assert!(event.is_none());
        let error = build_sms_event(
            &SmsConfig::default(),
            SmsType::Login,
            "13800138000",
            SmsParameters::new(),
        )
        .unwrap_err();
        assert!(error.to_string().contains(&SmsType::Login.desc()));
    }

    #[test]
    fn test_sms_parameters_mirror_the_legacy_provider_test_endpoint() {
        let login = build_test_sms_parameters(SmsType::Login, 5);
        assert_eq!(login.get(VERIFY_CODE).map(String::as_str), Some("123456"));
        assert_eq!(login.get(EXPIRE_TIME_KEY).map(String::as_str), Some("5"));
        let reset = build_test_sms_parameters(SmsType::ResetPassword, 5);
        assert_eq!(reset.get(USERNAME).map(String::as_str), Some("test"));
        let password = reset.get(PASSWORD).unwrap();
        assert_eq!(password.chars().count(), 10);
        assert!(password.chars().all(|ch| ch.is_ascii_alphanumeric()));
        let expiry = build_test_sms_parameters(SmsType::PasswordSoonExpiredRemind, 5);
        assert_eq!(expiry.get(EXPIRE_DAYS).map(String::as_str), Some("3"));
        assert!(expiry.get(PASSWORD).is_none());
        let welcome = build_test_sms_parameters(SmsType::WelcomeSms, 5);
        assert_eq!(welcome.get(USERNAME).map(String::as_str), Some("test"));
        assert!(welcome.get(PASSWORD).is_some());
    }

    #[tokio::test]
    async fn deliver_sms_event_builds_template_content_and_saves_a_success_record() {
        let server = spawn_mock(200, r#"{"message_id":"message-1"}"#).await;
        let store = MemorySmsStore::with_config(qiniu_config());
        deliver_sms_event_with_builder(
            &publisher_event(),
            &store,
            builder(server.endpoint.clone()),
        )
        .await
        .unwrap();
        let captured = server.captured.lock().unwrap().clone();
        assert_eq!(captured.len(), 1);
        let (method, path, headers, body) = &captured[0];
        assert_eq!(method, "POST");
        assert_eq!(path, "/v1/message/single");
        assert_eq!(
            find_header(headers, "Content-Type"),
            Some("application/json")
        );
        let json: serde_json::Value = serde_json::from_slice(body).unwrap();
        assert_eq!(json["template_id"], "tpl-login");
        assert_eq!(json["mobile"], "13800138000");
        assert_eq!(
            json["parameters"],
            serde_json::json!({"verify_code":"123456","expire_time":"5"})
        );
        assert!(json["parameters"].get("phone").is_none());
        assert!(json["parameters"].get("template_code").is_none());
        assert!(json["parameters"].get("content").is_none());

        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        let record = &records[0];
        assert_eq!(record.success, Some(true));
        assert_eq!(
            record.provider,
            Some(brainid_communal::message::enums::SmsProvider::Qiniu)
        );
        assert_eq!(record.r#type, Some(SmsType::Login));
        assert_eq!(record.category, Some(MessageCategory::Code));
        assert_eq!(record.phone.as_deref(), Some("13800138000"));
        assert_eq!(record.result.as_deref(), Some("success"));
        assert!(record.send_time.is_some());
        let content: serde_json::Value =
            serde_json::from_str(record.content.as_deref().unwrap()).unwrap();
        assert_eq!(content["template_code"], "tpl-login");
        assert_eq!(content["phone"], "13800138000");
        assert_eq!(content["verify_code"], "***");
        assert!(!record.content.as_deref().unwrap().contains("123456"));
        let remark: serde_json::Value =
            serde_json::from_str(record.base.remark.as_deref().unwrap()).unwrap();
        assert_eq!(remark["success"], true);
        assert_eq!(remark["provider"], "qiniu");
        assert_eq!(remark["message"], "success");
    }

    #[tokio::test]
    async fn deliver_sms_event_saves_a_failure_record_and_propagates_the_error() {
        let server = spawn_mock(200, r#"{"message_id":""}"#).await;
        let store = MemorySmsStore::with_config(qiniu_config());
        let error = deliver_sms_event_with_builder(
            &publisher_event(),
            &store,
            builder(server.endpoint.clone()),
        )
        .await
        .unwrap_err();
        assert!(
            error
                .to_string()
                .contains(&Messages::get0("error.communal.sms.send_failed"))
        );
        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(false));
        assert_eq!(records[0].result.as_deref(), Some("failure"));
        assert_eq!(
            records[0].provider,
            Some(brainid_communal::message::enums::SmsProvider::Qiniu)
        );
    }

    #[tokio::test]
    async fn deliver_sms_event_without_provider_config_fails_without_a_record() {
        let server = spawn_mock(200, "{}").await;
        let store = MemorySmsStore::empty();
        let error = deliver_sms_event_with_builder(
            &publisher_event(),
            &store,
            builder(server.endpoint.clone()),
        )
        .await
        .unwrap_err();
        assert!(
            error
                .to_string()
                .contains(&Messages::get0("error.communal.sms.send_failed"))
        );
        assert!(store.records.lock().unwrap().is_empty());
        assert!(server.captured.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn deliver_sms_event_without_a_template_for_the_type_fails_without_a_record() {
        let server = spawn_mock(200, "{}").await;
        let mut config = qiniu_config();
        config.templates.clear();
        let store = MemorySmsStore::with_config(config);
        let error = deliver_sms_event_with_builder(
            &publisher_event(),
            &store,
            builder(server.endpoint.clone()),
        )
        .await
        .unwrap_err();
        assert!(error.to_string().contains(&SmsType::Login.desc()));
        assert!(store.records.lock().unwrap().is_empty());
        assert!(server.captured.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn deliver_sms_event_uses_event_template_code_and_content_when_present() {
        let server = spawn_mock(200, r#"{"message_id":"message-1"}"#).await;
        let store = MemorySmsStore::with_config(qiniu_config());
        let mut parameters = SmsParameters::new();
        parameters.insert(VERIFY_CODE, "654321");
        parameters.insert(PHONE, "13800138000");
        parameters.insert(TEMPLATE_CODE, "event-template");
        parameters.insert(CONTENT, "{\"event\":true}");
        let event = SmsMsgEvent {
            sms_type: SmsType::Login,
            parameter: parameters,
        };
        deliver_sms_event_with_builder(&event, &store, builder(server.endpoint.clone()))
            .await
            .unwrap();
        let captured = server.captured.lock().unwrap().clone();
        let json: serde_json::Value = serde_json::from_slice(&captured[0].3).unwrap();
        assert_eq!(json["template_id"], "event-template");
        assert_eq!(
            json["parameters"],
            serde_json::json!({"verify_code":"654321"})
        );
        let records = store.records.lock().unwrap();
        assert_eq!(records[0].content.as_deref(), Some("{\"event\":true}"));
    }

    #[test]
    fn sms_record_content_redacts_verification_codes_and_passwords() {
        let redacted = redact_sms_record_content(
            r#"{"verify_code":"123456","password":"S3cret","phone":"13800138000"}"#,
        );
        assert!(!redacted.contains("123456"));
        assert!(!redacted.contains("S3cret"));
        let value: serde_json::Value = serde_json::from_str(&redacted).unwrap();
        assert_eq!(value["verify_code"], "***");
        assert_eq!(value["password"], "***");
        assert_eq!(value["phone"], "13800138000");
        assert_eq!(redact_sms_record_content("not-json"), "[redacted]");
    }
}
