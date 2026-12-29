use std::time::Duration;

use async_trait::async_trait;
use brainid_communal::constant::setting_constants::AES_SECRET;
use brainid_communal::entity::message::MailSendRecordEntity;
use brainid_communal::entity::setting::MailTemplateEntity;
use brainid_communal::enums::{Language, MailType};
use brainid_communal::message::enums::{MailProvider, MailSafetyType};
use brainid_communal::message::mail::MailProviderConfig;
use brainid_support::constant::SYSTEM_DEFAULT_USER_NAME;
use brainid_support::i18n::Messages;
use brainid_support::util::html;
use chrono::Local;
use lettre::message::header::ContentType;
use lettre::message::{Mailbox, Message};
use lettre::transport::smtp::authentication::Credentials;
use lettre::{SmtpTransport, Transport};
use rand::RngExt;
use rand::distr::Alphanumeric;
use serde_json::{Map, Value};
use sqlx::{PgPool, Row};
use uuid::Uuid;

use crate::error::CoreError;
use crate::message::MessageParameters;
use crate::message::msg_variable::{
    CLIENT_DESCRIPTION, CLIENT_NAME, EXPIRE_DAYS, TEST, TIME, USER_EMAIL, VERIFY_CODE,
};
use crate::message::rabbitmq::MailMsgEvent;
use crate::setting::message_setting_constants::MESSAGE_PROVIDER_EMAIL;

const DATE_TIME_FORMAT: &str = "%Y-%m-%d %H:%M:%S";
const VERIFY_LINK: &str = "verify_link";

pub trait MailPublisher: Send + Sync {
    fn publish(
        &self,
        mail_type: MailType,
        receiver: &str,
        parameters: MessageParameters,
    ) -> Result<(), CoreError>;

    fn publish_verify_code(
        &self,
        receiver: &str,
        mail_type: MailType,
        verify_code: &str,
    ) -> Result<(), CoreError>;
}

pub fn resolve_language(requested: Option<Language>, configured: Option<Language>) -> Language {
    requested.or(configured).unwrap_or(Language::Zh)
}

pub trait MailMessageDelivery: Send + Sync {
    fn deliver(&self, event: MailMsgEvent) -> Result<(), CoreError>;
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct MailSendProperties {
    pub send_interval_millis: u64,
    pub max_attempts: u32,
    pub retry_backoff_millis: u64,
}

impl Default for MailSendProperties {
    fn default() -> Self {
        Self {
            send_interval_millis: 250,
            max_attempts: 3,
            retry_backoff_millis: 1000,
        }
    }
}

impl MailSendProperties {
    pub fn from_env() -> Self {
        Self {
            send_interval_millis: env_u64(
                &[
                    "BRAINID_MESSAGE_MAIL_SENDINTERVALMILLIS",
                    "BRAINID_MESSAGE_MAIL_SEND_INTERVAL_MILLIS",
                ],
                250,
            ),
            max_attempts: env_u64(
                &[
                    "BRAINID_MESSAGE_MAIL_MAXATTEMPTS",
                    "BRAINID_MESSAGE_MAIL_MAX_ATTEMPTS",
                ],
                3,
            ) as u32,
            retry_backoff_millis: env_u64(
                &[
                    "BRAINID_MESSAGE_MAIL_RETRYBACKOFFMILLIS",
                    "BRAINID_MESSAGE_MAIL_RETRY_BACKOFF_MILLIS",
                ],
                1000,
            ),
        }
    }
}

fn env_u64(names: &[&str], default: u64) -> u64 {
    names
        .iter()
        .find_map(|name| brainid_support::config::var(name).ok())
        .and_then(|value| value.parse().ok())
        .unwrap_or(default)
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SendMailRequest {
    pub sender: Option<String>,
    pub receiver: String,
    pub subject: String,
    pub body: String,
}

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
#[error("{message}")]
pub struct MailSendError {
    message: String,
    transient: bool,
}

impl MailSendError {
    pub fn new(message: impl Into<String>, transient: bool) -> Self {
        Self {
            message: message.into(),
            transient,
        }
    }

    pub fn message(&self) -> &str {
        &self.message
    }

    pub fn is_transient(&self) -> bool {
        self.transient
    }
}

pub trait MailProviderSend: Send + Sync {
    fn send_mail_html(&self, request: &SendMailRequest) -> Result<(), MailSendError>;
    fn provider(&self) -> Option<MailProvider>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct NoneMailProviderSend;

impl MailProviderSend for NoneMailProviderSend {
    fn send_mail_html(&self, _request: &SendMailRequest) -> Result<(), MailSendError> {
        Ok(())
    }

    fn provider(&self) -> Option<MailProvider> {
        None
    }
}

pub struct SmtpMailProviderSend {
    host: String,
    port: u16,
    safety_type: MailSafetyType,
    username: String,
    secret: String,
    provider: Option<MailProvider>,
}

impl SmtpMailProviderSend {
    pub fn from_config(config: &MailProviderConfig) -> Result<Self, CoreError> {
        let host = required_field(config.smtp_url.clone(), "smtp_url")?;
        let username = required_field(config.username.clone(), "username")?;
        let secret = required_field(config.secret.clone(), "secret")?;
        let safety_type = config
            .safety_type
            .ok_or_else(|| missing_field("safety_type"))?;
        let port = config.port.ok_or_else(|| missing_field("port"))?;
        let port = u16::try_from(port).map_err(|_| CoreError::InvalidSetting {
            name: MESSAGE_PROVIDER_EMAIL.to_string(),
            value: port.to_string(),
        })?;
        Ok(Self {
            host,
            port,
            safety_type,
            username,
            secret,
            provider: config.provider,
        })
    }
}

fn required_field(value: Option<String>, field: &str) -> Result<String, CoreError> {
    value
        .filter(|text| !text.is_empty())
        .ok_or_else(|| missing_field(field))
}

fn missing_field(field: &str) -> CoreError {
    CoreError::Message(format!("mail provider config is missing {field}"))
}

impl MailProviderSend for SmtpMailProviderSend {
    fn send_mail_html(&self, request: &SendMailRequest) -> Result<(), MailSendError> {
        tracing::info!(
            "{}",
            Messages::get(
                "log.communal.mail.sending",
                &[
                    request.sender.clone().unwrap_or_default(),
                    request.receiver.clone(),
                ]
            )
        );
        let from_address =
            self.username
                .parse()
                .map_err(|error: lettre::address::AddressError| {
                    MailSendError::new(error.to_string(), false)
                })?;
        let to_address =
            request
                .receiver
                .parse()
                .map_err(|error: lettre::address::AddressError| {
                    MailSendError::new(error.to_string(), false)
                })?;
        let sender_name = request
            .sender
            .clone()
            .filter(|name| !name.trim().is_empty());
        let message = Message::builder()
            .from(Mailbox::new(sender_name, from_address))
            .to(Mailbox::new(None, to_address))
            .subject(request.subject.clone())
            .date_now()
            .header(ContentType::TEXT_HTML)
            .body(request.body.clone())
            .map_err(|error| MailSendError::new(error.to_string(), false))?;
        let builder = match self.safety_type {
            MailSafetyType::Ssl => SmtpTransport::relay(&self.host)
                .map_err(|error| MailSendError::new(error.to_string(), false))?,
            MailSafetyType::None => SmtpTransport::builder_dangerous(&self.host),
        };
        let transport = builder
            .port(self.port)
            .credentials(Credentials::new(self.username.clone(), self.secret.clone()))
            .build();
        transport
            .send(&message)
            .map_err(|error| MailSendError::new(error.to_string(), error.is_transient()))?;
        Ok(())
    }

    fn provider(&self) -> Option<MailProvider> {
        self.provider
    }
}

pub struct RetryingMailProviderSend {
    inner: Box<dyn MailProviderSend>,
    max_attempts: u32,
    retry_backoff_millis: u64,
}

impl RetryingMailProviderSend {
    pub fn new(
        inner: Box<dyn MailProviderSend>,
        max_attempts: u32,
        retry_backoff_millis: u64,
    ) -> Self {
        assert!(max_attempts > 0, "max attempts must be positive");
        Self {
            inner,
            max_attempts,
            retry_backoff_millis,
        }
    }
}

impl MailProviderSend for RetryingMailProviderSend {
    fn send_mail_html(&self, request: &SendMailRequest) -> Result<(), MailSendError> {
        let mut attempt = 1;
        loop {
            match self.inner.send_mail_html(request) {
                Ok(()) => return Ok(()),
                Err(error) => {
                    if attempt >= self.max_attempts || !error.is_transient() {
                        return Err(error);
                    }
                    tracing::warn!(
                        "{}",
                        Messages::get(
                            "log.communal.mail.retrying",
                            &[
                                request.receiver.clone(),
                                attempt.to_string(),
                                self.max_attempts.to_string(),
                                error.message().to_string(),
                            ]
                        )
                    );
                    let wait = self.retry_backoff_millis.saturating_mul(u64::from(attempt));
                    if wait > 0 {
                        std::thread::sleep(Duration::from_millis(wait));
                    }
                    attempt += 1;
                }
            }
        }
    }

    fn provider(&self) -> Option<MailProvider> {
        self.inner.provider()
    }
}

pub fn build_mail_provider_send(
    config: &MailProviderConfig,
    properties: &MailSendProperties,
) -> Result<Box<dyn MailProviderSend>, CoreError> {
    let sender = SmtpMailProviderSend::from_config(config)?;
    Ok(Box::new(RetryingMailProviderSend::new(
        Box::new(sender),
        properties.max_attempts,
        properties.retry_backoff_millis,
    )))
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RenderedMail {
    pub sender: Option<String>,
    pub receiver: String,
    pub subject: String,
    pub body: String,
}

pub fn render_mail(
    event: &MailMsgEvent,
    template: Option<&MailTemplateEntity>,
) -> Result<RenderedMail, CoreError> {
    let language = event.language;
    let mut sender = Some(event.mail_type.sender(Some(language)));
    let mut subject = event.mail_type.subject(Some(language));
    let mut content = read_email_content(event.mail_type, language);
    if let Some(template) = template {
        if let Some(value) = &template.sender {
            sender = Some(value.clone());
        }
        if let Some(value) = &template.subject {
            subject = value.clone();
        }
        if let Some(value) = &template.content {
            content = html::unescape(value);
        }
    }
    render_mail_parts(event, sender, &subject, &content)
}

fn render_mail_parts(
    event: &MailMsgEvent,
    sender: Option<String>,
    subject: &str,
    content: &str,
) -> Result<RenderedMail, CoreError> {
    let mut rendered_subject = render_template(subject, &event.parameter)?;
    if let Some(test) = event.parameter.get(TEST) {
        rendered_subject.push_str(&value_to_string(test, TEST)?);
    }
    let body = render_template(content, &event.parameter)?;
    Ok(RenderedMail {
        sender,
        receiver: event.receiver.clone(),
        subject: rendered_subject,
        body,
    })
}

pub fn render_template(
    template: &str,
    parameters: &Map<String, Value>,
) -> Result<String, CoreError> {
    let mut output = String::with_capacity(template.len());
    let mut rest = template;
    while let Some(start) = rest.find("${") {
        output.push_str(&rest[..start]);
        let after = &rest[start + 2..];
        let Some(end) = after.find('}') else {
            return Err(CoreError::Message(
                "unterminated mail template expression".to_string(),
            ));
        };
        let expression = after[..end].trim();
        let (key, builtin) = match expression.split_once('?') {
            Some((key, builtin)) => (key.trim(), Some(builtin.trim())),
            None => (expression, None),
        };
        let Some(value) = parameters.get(key) else {
            return Err(CoreError::Message(format!(
                "mail template parameter {key} is missing"
            )));
        };
        let rendered = value_to_string(value, key)?;
        match builtin {
            None | Some("string") | Some("c") => output.push_str(&rendered),
            Some("html") => output.push_str(&html::escape(&rendered)),
            Some(other) => {
                return Err(CoreError::Message(format!(
                    "unsupported mail template builtin {other}"
                )));
            }
        }
        rest = &after[end + 1..];
    }
    output.push_str(rest);
    Ok(output)
}

fn value_to_string(value: &Value, key: &str) -> Result<String, CoreError> {
    match value {
        Value::String(value) => Ok(value.clone()),
        Value::Number(value) => Ok(value.to_string()),
        Value::Bool(value) => Ok(value.to_string()),
        Value::Null => Err(CoreError::Message(format!(
            "mail template parameter {key} is null"
        ))),
        Value::Array(_) | Value::Object(_) => Ok(value.to_string()),
    }
}

pub fn read_email_content(mail_type: MailType, language: Language) -> String {
    strip_html_comments(mail_type.template_content(Some(language)))
}

fn strip_html_comments(content: &str) -> String {
    let mut result = content.to_string();
    while let Some(start) = result.find("<!--") {
        let Some(relative_end) = result[start + 4..].find("-->") else {
            break;
        };
        let end = start + 4 + relative_end + 3;
        result.replace_range(start..end, "");
    }
    result.replace("<!--", "").replace("-->", "")
}

pub fn prepare_mail_parameters(
    mut parameter: Map<String, Value>,
    receiver: &str,
) -> Map<String, Value> {
    parameter.insert(
        TIME.to_string(),
        Value::String(Local::now().format(DATE_TIME_FORMAT).to_string()),
    );
    parameter.insert(
        CLIENT_NAME.to_string(),
        Value::String("BrainID".to_string()),
    );
    parameter.insert(
        CLIENT_DESCRIPTION.to_string(),
        Value::String("BrainID enterprise identity and access management platform.".to_string()),
    );
    parameter.insert(USER_EMAIL.to_string(), Value::String(receiver.to_string()));
    parameter
}

pub fn build_mail_event(
    mail_type: MailType,
    receiver: &str,
    parameter: Map<String, Value>,
    language: Language,
) -> MailMsgEvent {
    MailMsgEvent {
        mail_type,
        receiver: receiver.to_string(),
        parameter: prepare_mail_parameters(parameter, receiver),
        language,
    }
}

pub fn build_test_mail_parameters(
    mail_type: MailType,
    uc_public_base_url: &str,
) -> Map<String, Value> {
    let mut parameter = Map::new();
    if matches!(
        mail_type,
        MailType::UpdatePassword | MailType::UpdateBindMail | MailType::ResetPassword
    ) {
        let verify_code: String = rand::rng()
            .sample_iter(Alphanumeric)
            .take(6)
            .map(char::from)
            .collect();
        parameter.insert(VERIFY_CODE.to_string(), Value::String(verify_code));
    }
    parameter.insert(TEST.to_string(), Value::String("(TEST)".to_string()));
    parameter.insert(EXPIRE_DAYS.to_string(), Value::String("3".to_string()));
    parameter.insert(
        VERIFY_LINK.to_string(),
        Value::String(uc_public_base_url.to_string()),
    );
    parameter
}

#[async_trait]
pub trait MailDataStore: Send + Sync {
    async fn load_mail_provider_config(&self) -> Result<Option<MailProviderConfig>, CoreError>;
    async fn load_mail_template(
        &self,
        mail_type: MailType,
    ) -> Result<Option<MailTemplateEntity>, CoreError>;
    async fn save_mail_send_record(&self, record: &MailSendRecordEntity) -> Result<(), CoreError>;
    async fn load_system_name(&self) -> Result<String, CoreError> {
        Ok(crate::system_config::DEFAULT_SYSTEM_NAME.to_string())
    }
}

#[derive(Clone)]
pub struct DatabaseMailStore {
    pool: PgPool,
}

impl DatabaseMailStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl MailDataStore for DatabaseMailStore {
    async fn load_mail_provider_config(&self) -> Result<Option<MailProviderConfig>, CoreError> {
        let value: Option<String> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(MESSAGE_PROVIDER_EMAIL)
        .fetch_optional(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        let Some(value) = value.filter(|value| !value.trim().is_empty()) else {
            return Ok(None);
        };
        let mut config: MailProviderConfig =
            serde_json::from_str(&value).map_err(CoreError::dependency)?;
        if let Some(secret) = config.secret.clone() {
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
            config.secret = brainid_support::util::aes::decrypt(&secret, &aes_secret)
                .map_err(CoreError::dependency)?;
        }
        Ok(Some(config))
    }

    async fn load_mail_template(
        &self,
        mail_type: MailType,
    ) -> Result<Option<MailTemplateEntity>, CoreError> {
        let row = sqlx::query(
            "SELECT id_, type_, sender_, subject_, content_, create_by, create_time, update_by, update_time, remark_ FROM brainid_mail_template WHERE type_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(mail_type.code_str())
        .fetch_optional(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let type_code: Option<String> = row.try_get("type_").map_err(CoreError::dependency)?;
        Ok(Some(MailTemplateEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: row.try_get("id_").map_err(CoreError::dependency)?,
                create_by: row.try_get("create_by").map_err(CoreError::dependency)?,
                create_time: row.try_get("create_time").map_err(CoreError::dependency)?,
                update_by: row.try_get("update_by").map_err(CoreError::dependency)?,
                update_time: row.try_get("update_time").map_err(CoreError::dependency)?,
                remark: row.try_get("remark_").map_err(CoreError::dependency)?,
            },
            r#type: type_code.as_deref().and_then(MailType::from_code),
            sender: row.try_get("sender_").map_err(CoreError::dependency)?,
            subject: row.try_get("subject_").map_err(CoreError::dependency)?,
            content: row.try_get("content_").map_err(CoreError::dependency)?,
        }))
    }

    async fn load_system_name(&self) -> Result<String, CoreError> {
        let value: Option<Option<String>> = sqlx::query_scalar(
            "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
        )
        .bind(crate::system_config::SYSTEM_NAME_KEY)
        .fetch_optional(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        Ok(crate::system_config::build_system_config(value.flatten().as_deref(), None).name)
    }

    async fn save_mail_send_record(&self, record: &MailSendRecordEntity) -> Result<(), CoreError> {
        let id = record
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        sqlx::query(
            "INSERT INTO brainid_mail_send_record (id_, subject_, sender_, receiver_, content_, type_, provider_, is_success, send_time, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $10, '', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(id)
        .bind(record.subject.clone())
        .bind(record.sender.clone())
        .bind(record.receiver.clone())
        .bind(record.content.clone())
        .bind(record.r#type.map(|value| value.code_str().to_string()))
        .bind(record.provider.map(|value| value.code_str().to_string()))
        .bind(record.success)
        .bind(record.send_time)
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .execute(&self.pool)
        .await
        .map_err(CoreError::dependency)?;
        Ok(())
    }
}

pub async fn deliver_mail_event(
    event: &MailMsgEvent,
    store: &dyn MailDataStore,
    properties: &MailSendProperties,
) -> Result<(), CoreError> {
    let mut event = event.clone();
    let system_name = store.load_system_name().await?;
    event
        .parameter
        .insert(CLIENT_NAME.to_string(), Value::String(system_name));
    let config = store.load_mail_provider_config().await?;
    let provider: Box<dyn MailProviderSend> = match config.as_ref() {
        Some(config) => build_mail_provider_send(config, properties)?,
        None => Box::new(NoneMailProviderSend),
    };
    let provider_name = provider.provider();
    let language = event.language;
    let mut sender = Some(event.mail_type.sender(Some(language)));
    let mut subject = event.mail_type.subject(Some(language));
    let mut content = read_email_content(event.mail_type, language);
    let mut outcome: Result<(), CoreError> = Ok(());
    match store.load_mail_template(event.mail_type).await {
        Ok(Some(template)) => {
            if let Some(value) = &template.sender {
                sender = Some(value.clone());
            }
            if let Some(value) = &template.subject {
                subject = value.clone();
            }
            if let Some(value) = &template.content {
                content = html::unescape(value);
            }
        }
        Ok(None) => {}
        Err(error) => outcome = Err(error),
    }
    if outcome.is_ok() {
        match render_mail_parts(&event, sender.clone(), &subject, &content) {
            Ok(rendered) => {
                let request = SendMailRequest {
                    sender: rendered.sender,
                    receiver: rendered.receiver,
                    subject: rendered.subject,
                    body: rendered.body,
                };
                let sent =
                    tokio::task::spawn_blocking(move || provider.send_mail_html(&request)).await;
                outcome = match sent {
                    Ok(Ok(())) => Ok(()),
                    Ok(Err(error)) => Err(CoreError::dependency(error)),
                    Err(error) => Err(CoreError::dependency(error)),
                };
            }
            Err(error) => outcome = Err(error),
        }
    }
    if let Err(error) = &outcome {
        tracing::error!(
            error = %error,
            "{}",
            Messages::get(
                "log.core.mail.send_failed",
                &[
                    event.mail_type.code_str().to_string(),
                    event.receiver.clone(),
                ]
            )
        );
    }
    let record = MailSendRecordEntity {
        subject: Some(subject),
        sender,
        receiver: Some(event.receiver.clone()),
        content: Some(content),
        r#type: Some(event.mail_type),
        provider: provider_name,
        success: Some(outcome.is_ok()),
        send_time: Some(Local::now().naive_local()),
        ..Default::default()
    };
    store.save_mail_send_record(&record).await?;
    outcome
}

pub struct DatabaseMailDelivery {
    pool: PgPool,
    properties: MailSendProperties,
    runtime: Option<tokio::runtime::Handle>,
}

impl DatabaseMailDelivery {
    pub fn new(pool: PgPool) -> Self {
        Self {
            pool,
            properties: MailSendProperties::from_env(),
            runtime: tokio::runtime::Handle::try_current().ok(),
        }
    }

    pub fn with_properties(pool: PgPool, properties: MailSendProperties) -> Self {
        Self {
            pool,
            properties,
            runtime: tokio::runtime::Handle::try_current().ok(),
        }
    }
}

impl MailMessageDelivery for DatabaseMailDelivery {
    fn deliver(&self, event: MailMsgEvent) -> Result<(), CoreError> {
        let properties = self.properties;
        let result = match &self.runtime {
            Some(runtime) => {
                let pool = self.pool.clone();
                let (sender, receiver) = std::sync::mpsc::sync_channel(1);
                runtime.spawn(async move {
                    let store = DatabaseMailStore::new(pool);
                    let result = deliver_mail_event(&event, &store, &properties).await;
                    let _ = sender.send(result);
                });
                receiver.recv().map_err(|_| {
                    CoreError::Message("mail delivery task was cancelled".to_string())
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
                        let store = DatabaseMailStore::new(pool);
                        deliver_mail_event(&event, &store, &properties).await
                    })
                })
                .join()
                .map_err(|_| CoreError::Message("mail delivery thread panicked".to_string()))?
            }
        };
        if properties.send_interval_millis > 0 {
            std::thread::sleep(Duration::from_millis(properties.send_interval_millis));
        }
        result
    }
}

#[cfg(test)]
mod tests {
    use std::sync::{Arc, Mutex};

    use base64::Engine as _;
    use brainid_communal::entity::message::MailSendRecordEntity;
    use brainid_communal::entity::setting::MailTemplateEntity;
    use brainid_communal::enums::{Language, MailType};
    use brainid_communal::message::enums::{MailProvider, MailSafetyType};
    use brainid_communal::message::mail::MailProviderConfig;
    use serde_json::{Map, Value, json};
    use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
    use tokio::net::{TcpListener, TcpStream};

    use super::*;

    fn parameters(value: Value) -> Map<String, Value> {
        value.as_object().expect("object parameters").clone()
    }

    #[test]
    fn requested_language_overrides_the_configured_language() {
        assert_eq!(
            resolve_language(Some(Language::En), Some(Language::Zh)),
            Language::En
        );
        assert_eq!(resolve_language(None, Some(Language::En)), Language::En);
        assert_eq!(resolve_language(None, None), Language::Zh);
    }

    #[test]
    fn build_mail_event_adds_common_parameters() {
        let event = build_mail_event(
            MailType::Login,
            "alice@example.com",
            Map::new(),
            Language::En,
        );
        assert_eq!(event.mail_type, MailType::Login);
        assert_eq!(event.receiver, "alice@example.com");
        assert_eq!(event.parameter["client_name"], "BrainID");
        assert_eq!(
            event.parameter["client_description"],
            "BrainID enterprise identity and access management platform."
        );
        assert_eq!(event.parameter["user_email"], "alice@example.com");
        assert_eq!(
            event.parameter["time"].as_str().unwrap().len(),
            "2026-12-22 12:34:56".len()
        );
    }

    #[test]
    fn default_templates_render_the_requested_language_and_parameters() {
        let event = build_mail_event(
            MailType::Login,
            "alice@example.com",
            parameters(json!({"verify_code": "123456", "expire_time": 5})),
            Language::En,
        );
        let rendered = render_mail(&event, None).unwrap();
        assert_eq!(rendered.sender.as_deref(), Some("System account"));
        assert_eq!(
            rendered.subject,
            "You are signing in to BrainID. The verification code is 123456 and expires in 5 minutes. Do not share it."
        );
        assert!(rendered.body.contains("Dear user,alice@example.com"));
        assert!(rendered.body.contains("123456"));
        assert!(!rendered.body.contains("${"));

        let zh_event = build_mail_event(
            MailType::Login,
            "alice@example.com",
            parameters(json!({"verify_code": "654321", "expire_time": 5})),
            Language::Zh,
        );
        let zh_rendered = render_mail(&zh_event, None).unwrap();
        assert!(zh_rendered.subject.contains("654321"));
        assert!(zh_rendered.body.contains("用户：alice@example.com"));
        assert!(zh_rendered.body.contains("654321"));
    }

    #[test]
    fn render_mail_uses_the_html_unescaped_custom_template_and_test_marker() {
        let template = MailTemplateEntity {
            r#type: Some(MailType::UpdatePassword),
            sender: Some("Custom sender".to_string()),
            subject: Some("Code ${verify_code}".to_string()),
            content: Some("&lt;p&gt;Hi ${user_email}&lt;/p&gt;".to_string()),
            ..MailTemplateEntity::default()
        };
        let mut parameter = parameters(json!({"verify_code": "777777"}));
        parameter.insert(TEST.to_string(), Value::String("(TEST)".to_string()));
        let event = build_mail_event(
            MailType::UpdatePassword,
            "bob@example.com",
            parameter,
            Language::En,
        );
        let rendered = render_mail(&event, Some(&template)).unwrap();
        assert_eq!(rendered.sender.as_deref(), Some("Custom sender"));
        assert_eq!(rendered.subject, "Code 777777(TEST)");
        assert_eq!(rendered.body, "<p>Hi bob@example.com</p>");
    }

    #[test]
    fn render_mail_fails_when_a_template_parameter_is_missing() {
        let event = build_mail_event(
            MailType::Login,
            "alice@example.com",
            Map::new(),
            Language::En,
        );
        let error = render_mail(&event, None).unwrap_err();
        assert!(error.to_string().contains("verify_code"));
    }

    #[test]
    fn test_mail_parameters_match_the_legacy_mail_provider_test_endpoint() {
        let reset = build_test_mail_parameters(MailType::ResetPassword, "http://localhost:1989");
        let verify_code = reset["verify_code"].as_str().unwrap();
        assert_eq!(verify_code.len(), 6);
        assert!(
            verify_code
                .chars()
                .all(|value| value.is_ascii_alphanumeric())
        );
        assert_eq!(reset["test"], "(TEST)");
        assert_eq!(reset["expire_days"], "3");
        assert_eq!(reset["verify_link"], "http://localhost:1989");

        for mail_type in [MailType::UpdatePassword, MailType::UpdateBindMail] {
            let values = build_test_mail_parameters(mail_type, "http://localhost:1989");
            assert!(values.get("verify_code").is_some());
        }
        for mail_type in [MailType::Login, MailType::WelcomeMail, MailType::Mfa] {
            let values = build_test_mail_parameters(mail_type, "http://localhost:1989");
            assert!(values.get("verify_code").is_none());
        }
    }

    #[test]
    fn html_comments_are_removed_from_default_content() {
        assert_eq!(
            strip_html_comments("<p>a</p><!-- hidden --><p>b</p><!--c-->"),
            "<p>a</p><p>b</p>"
        );
    }

    #[derive(Debug, Clone, Default)]
    struct CapturedMail {
        auth: Option<String>,
        mail_from: Option<String>,
        recipients: Vec<String>,
        data: String,
    }

    #[derive(Debug, Default)]
    struct SinkState {
        messages: Vec<CapturedMail>,
        attempts: Vec<u16>,
        script: Vec<u16>,
    }

    async fn spawn_smtp_sink(script: Vec<u16>) -> (u16, Arc<Mutex<SinkState>>) {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let port = listener.local_addr().unwrap().port();
        let state = Arc::new(Mutex::new(SinkState {
            script,
            ..SinkState::default()
        }));
        let sink_state = state.clone();
        tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    break;
                };
                let connection_state = sink_state.clone();
                tokio::spawn(async move {
                    handle_smtp_connection(stream, connection_state).await;
                });
            }
        });
        (port, state)
    }

    async fn send_reply(reader: &mut BufReader<TcpStream>, reply: &str) {
        let stream = reader.get_mut();
        stream
            .write_all(format!("{reply}\r\n").as_bytes())
            .await
            .unwrap();
        stream.flush().await.unwrap();
    }

    fn extract_address(line: &str) -> Option<String> {
        if let Some(start) = line.find('<') {
            let end = line[start + 1..].find('>')?;
            return Some(line[start + 1..start + 1 + end].to_string());
        }
        line.split_once(':')
            .and_then(|(_, rest)| rest.split_whitespace().next())
            .map(str::to_string)
    }

    async fn handle_smtp_connection(stream: TcpStream, state: Arc<Mutex<SinkState>>) {
        let mut reader = BufReader::new(stream);
        send_reply(&mut reader, "220 localhost ESMTP").await;
        let mut capture = CapturedMail::default();
        let mut data_lines: Option<Vec<String>> = None;
        loop {
            let mut line = String::new();
            match reader.read_line(&mut line).await {
                Ok(0) | Err(_) => break,
                Ok(_) => {}
            }
            let line = line.trim_end_matches(['\r', '\n']).to_string();
            if let Some(lines) = data_lines.as_mut() {
                if line == "." {
                    let data = lines.join("\r\n");
                    let code = {
                        let mut sink = state.lock().unwrap();
                        let code = if sink.script.is_empty() {
                            250
                        } else {
                            sink.script.remove(0)
                        };
                        sink.attempts.push(code);
                        if code == 250 {
                            capture.data = data;
                            sink.messages.push(capture.clone());
                        }
                        code
                    };
                    data_lines = None;
                    match code {
                        250 => send_reply(&mut reader, "250 2.0.0 queued").await,
                        400..=499 => {
                            send_reply(&mut reader, &format!("{code} 4.2.0 try later")).await
                        }
                        _ => send_reply(&mut reader, &format!("{code} 5.5.1 rejected")).await,
                    }
                } else {
                    let unstuffed = line
                        .strip_prefix("..")
                        .map(|rest| format!(".{rest}"))
                        .unwrap_or(line);
                    lines.push(unstuffed);
                }
                continue;
            }
            let upper = line.to_ascii_uppercase();
            if upper.starts_with("EHLO") {
                send_reply(
                    &mut reader,
                    "250-localhost\r\n250-AUTH PLAIN LOGIN\r\n250 8BITMIME",
                )
                .await;
            } else if upper.starts_with("HELO") {
                send_reply(&mut reader, "250 localhost").await;
            } else if upper.starts_with("AUTH PLAIN") {
                capture.auth = Some(line.clone());
                send_reply(&mut reader, "235 2.7.0 Authentication successful").await;
            } else if upper.starts_with("MAIL FROM:") {
                capture.mail_from = extract_address(&line);
                send_reply(&mut reader, "250 2.1.0 OK").await;
            } else if upper.starts_with("RCPT TO:") {
                if let Some(address) = extract_address(&line) {
                    capture.recipients.push(address);
                }
                send_reply(&mut reader, "250 2.1.5 OK").await;
            } else if upper == "DATA" {
                data_lines = Some(Vec::new());
                send_reply(&mut reader, "354 End data with <CR><LF>.<CR><LF>").await;
            } else if upper == "QUIT" {
                send_reply(&mut reader, "221 2.0.0 Bye").await;
                break;
            } else {
                send_reply(&mut reader, "250 2.0.0 OK").await;
            }
        }
    }

    fn header_value(headers: &str, name: &str) -> Option<String> {
        let mut current_name: Option<String> = None;
        let mut current_value = String::new();
        for line in headers.split("\r\n") {
            if let Some(rest) = line.strip_prefix(' ').or_else(|| line.strip_prefix('\t')) {
                current_value.push(' ');
                current_value.push_str(rest.trim());
                continue;
            }
            if let Some(found) = current_name.take()
                && found.eq_ignore_ascii_case(name)
            {
                return Some(current_value);
            }
            if let Some((header_name, value)) = line.split_once(':') {
                current_name = Some(header_name.trim().to_string());
                current_value = value.trim().to_string();
            }
        }
        current_name
            .filter(|found| found.eq_ignore_ascii_case(name))
            .map(|_| current_value)
    }

    fn decode_quoted_printable(input: &str) -> Vec<u8> {
        let bytes = input.as_bytes();
        let mut output = Vec::new();
        let mut index = 0;
        while index < bytes.len() {
            if bytes[index] == b'=' {
                if bytes.get(index + 1) == Some(&b'\r') && bytes.get(index + 2) == Some(&b'\n') {
                    index += 3;
                    continue;
                }
                if bytes.get(index + 1) == Some(&b'\n') {
                    index += 2;
                    continue;
                }
                if let (Some(high), Some(low)) = (
                    bytes.get(index + 1).and_then(|value| hex_value(*value)),
                    bytes.get(index + 2).and_then(|value| hex_value(*value)),
                ) {
                    output.push(high * 16 + low);
                    index += 3;
                    continue;
                }
            }
            output.push(bytes[index]);
            index += 1;
        }
        output
    }

    fn hex_value(value: u8) -> Option<u8> {
        match value {
            b'0'..=b'9' => Some(value - b'0'),
            b'a'..=b'f' => Some(value - b'a' + 10),
            b'A'..=b'F' => Some(value - b'A' + 10),
            _ => None,
        }
    }

    fn decode_mail_body(mail: &CapturedMail) -> String {
        let (headers, body) = mail.data.split_once("\r\n\r\n").unwrap();
        let encoding = header_value(headers, "Content-Transfer-Encoding")
            .unwrap_or_default()
            .to_ascii_lowercase();
        let bytes = if encoding.contains("quoted-printable") {
            decode_quoted_printable(body)
        } else if encoding.contains("base64") {
            let compact: String = body
                .chars()
                .filter(|value| !value.is_whitespace())
                .collect();
            base64::engine::general_purpose::STANDARD
                .decode(compact)
                .unwrap()
        } else {
            body.as_bytes().to_vec()
        };
        String::from_utf8(bytes).unwrap()
    }

    fn sink_config(port: u16) -> MailProviderConfig {
        MailProviderConfig {
            provider: Some(MailProvider::Customize),
            smtp_url: Some("127.0.0.1".to_string()),
            port: Some(i32::from(port)),
            safety_type: Some(MailSafetyType::None),
            username: Some("noreply@example.com".to_string()),
            secret: Some("sink-secret".to_string()),
            language: Some(Language::En),
        }
    }

    #[derive(Default)]
    struct MemoryMailStore {
        provider: Mutex<Option<MailProviderConfig>>,
        template: Mutex<Option<MailTemplateEntity>>,
        records: Mutex<Vec<MailSendRecordEntity>>,
        system_name: Mutex<Option<String>>,
    }

    impl MemoryMailStore {
        fn with_provider(config: MailProviderConfig) -> Self {
            Self {
                provider: Mutex::new(Some(config)),
                template: Mutex::new(None),
                records: Mutex::new(Vec::new()),
                system_name: Mutex::new(None),
            }
        }
    }

    #[async_trait]
    impl MailDataStore for MemoryMailStore {
        async fn load_system_name(&self) -> Result<String, CoreError> {
            Ok(self
                .system_name
                .lock()
                .unwrap()
                .clone()
                .unwrap_or_else(|| "BrainID".to_string()))
        }
        async fn load_mail_provider_config(&self) -> Result<Option<MailProviderConfig>, CoreError> {
            Ok(self.provider.lock().unwrap().clone())
        }

        async fn load_mail_template(
            &self,
            _mail_type: MailType,
        ) -> Result<Option<MailTemplateEntity>, CoreError> {
            Ok(self.template.lock().unwrap().clone())
        }

        async fn save_mail_send_record(
            &self,
            record: &MailSendRecordEntity,
        ) -> Result<(), CoreError> {
            self.records.lock().unwrap().push(record.clone());
            Ok(())
        }
    }

    fn zero_backoff() -> MailSendProperties {
        MailSendProperties {
            send_interval_millis: 0,
            max_attempts: 3,
            retry_backoff_millis: 0,
        }
    }

    fn login_event() -> MailMsgEvent {
        build_mail_event(
            MailType::Login,
            "alice@example.com",
            parameters(json!({"verify_code": "123456", "expire_time": 5})),
            Language::En,
        )
    }

    #[tokio::test]
    async fn deliver_mail_event_sends_rendered_html_to_the_configured_smtp_sink() {
        let (port, sink) = spawn_smtp_sink(Vec::new()).await;
        let store = MemoryMailStore::with_provider(sink_config(port));
        deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap();
        let captured = {
            let sink = sink.lock().unwrap();
            assert_eq!(sink.attempts, vec![250]);
            sink.messages.clone()
        };
        assert_eq!(captured.len(), 1);
        let mail = &captured[0];
        assert_eq!(mail.mail_from.as_deref(), Some("noreply@example.com"));
        assert_eq!(mail.recipients, vec!["alice@example.com".to_string()]);
        assert!(mail.auth.as_deref().unwrap().starts_with("AUTH PLAIN "));
        let (headers, _) = mail.data.split_once("\r\n\r\n").unwrap();
        assert_eq!(
            header_value(headers, "Subject").as_deref(),
            Some(
                "You are signing in to BrainID. The verification code is 123456 and expires in 5 minutes. Do not share it."
            )
        );
        assert!(
            header_value(headers, "Content-Type")
                .unwrap()
                .starts_with("text/html")
        );
        assert!(
            header_value(headers, "From")
                .unwrap()
                .contains("<noreply@example.com>")
        );
        let body = decode_mail_body(mail);
        assert!(body.contains("Dear user,alice@example.com"));
        assert!(body.contains("123456"));

        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(true));
        assert_eq!(records[0].provider, Some(MailProvider::Customize));
        assert_eq!(records[0].sender.as_deref(), Some("System account"));
        assert_eq!(records[0].receiver.as_deref(), Some("alice@example.com"));
        assert_eq!(records[0].r#type, Some(MailType::Login));
        assert_eq!(
            records[0].subject.as_deref(),
            Some(
                "You are signing in to ${client_name}. The verification code is ${verify_code} and expires in ${expire_time} minutes. Do not share it."
            )
        );
        assert!(
            records[0]
                .content
                .as_deref()
                .unwrap()
                .contains("${verify_code}")
        );
        assert!(records[0].send_time.is_some());
    }

    #[tokio::test]
    async fn deliver_mail_event_uses_the_configured_system_name() {
        let (port, sink) = spawn_smtp_sink(Vec::new()).await;
        let store = MemoryMailStore::with_provider(sink_config(port));
        *store.system_name.lock().unwrap() = Some("Acme ID".to_string());
        deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap();
        let captured = sink.lock().unwrap().messages.clone();
        let (headers, _) = captured[0].data.split_once("\r\n\r\n").unwrap();
        assert_eq!(
            header_value(headers, "Subject").as_deref(),
            Some(
                "You are signing in to Acme ID. The verification code is 123456 and expires in 5 minutes. Do not share it."
            )
        );
        let body = decode_mail_body(&captured[0]);
        assert!(body.contains("You are signing in to Acme ID."));
        assert!(!body.contains("BrainID"));
    }

    #[tokio::test]
    async fn transient_smtp_failure_is_retried_and_recorded_as_success() {
        let (port, sink) = spawn_smtp_sink(vec![451]).await;
        let store = MemoryMailStore::with_provider(sink_config(port));
        deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap();
        assert_eq!(sink.lock().unwrap().attempts, vec![451, 250]);
        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(true));
    }

    #[tokio::test]
    async fn permanent_smtp_failure_is_not_retried_and_records_failure() {
        let (port, sink) = spawn_smtp_sink(vec![550]).await;
        let store = MemoryMailStore::with_provider(sink_config(port));
        let error = deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap_err();
        assert!(error.to_string().contains("550"));
        assert_eq!(sink.lock().unwrap().attempts, vec![550]);
        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(false));
        assert_eq!(records[0].provider, Some(MailProvider::Customize));
    }

    #[tokio::test]
    async fn transient_smtp_failure_stops_after_max_attempts() {
        let (port, sink) = spawn_smtp_sink(vec![451, 451, 451]).await;
        let store = MemoryMailStore::with_provider(sink_config(port));
        let error = deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap_err();
        assert!(error.to_string().contains("451"));
        assert_eq!(sink.lock().unwrap().attempts, vec![451, 451, 451]);
        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(false));
    }

    #[tokio::test]
    async fn missing_provider_config_is_a_noop_success_with_no_provider_recorded() {
        let store = MemoryMailStore::default();
        deliver_mail_event(&login_event(), &store, &zero_backoff())
            .await
            .unwrap();
        let records = store.records.lock().unwrap();
        assert_eq!(records.len(), 1);
        assert_eq!(records[0].success, Some(true));
        assert_eq!(records[0].provider, None);
    }
}
