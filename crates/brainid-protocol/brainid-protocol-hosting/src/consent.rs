use std::collections::{BTreeSet, HashMap};
use std::sync::Mutex;

use async_trait::async_trait;
use axum::http::Method;
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use redis::aio::ConnectionManager;
use serde::{Deserialize, Serialize};
use sqlx::{PgPool, Row};

pub const PENDING_TTL_SECONDS: u64 = 600;
pub const PENDING_KEY_PREFIX: &str = "brainid:auth:consent:pending:v1:";
const PENDING_TAKE_LUA: &str = "local value = redis.call('GET', KEYS[1]) if value then redis.call('DEL', KEYS[1]) end return value";
const PROTOCOL_SCOPE_PREFIX: &str = "protocol:";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum ConsentProtocol {
    #[serde(rename = "OIDC")]
    Oidc,
    #[serde(rename = "SAML")]
    Saml,
    #[serde(rename = "CAS")]
    Cas,
    #[serde(rename = "JWT")]
    Jwt,
    #[serde(rename = "FORM")]
    Form,
}

impl ConsentProtocol {
    pub const ALL: [ConsentProtocol; 5] = [
        ConsentProtocol::Oidc,
        ConsentProtocol::Saml,
        ConsentProtocol::Cas,
        ConsentProtocol::Jwt,
        ConsentProtocol::Form,
    ];

    pub const fn as_str(self) -> &'static str {
        match self {
            ConsentProtocol::Oidc => "OIDC",
            ConsentProtocol::Saml => "SAML",
            ConsentProtocol::Cas => "CAS",
            ConsentProtocol::Jwt => "JWT",
            ConsentProtocol::Form => "FORM",
        }
    }

    pub fn from_code(value: &str) -> Option<Self> {
        match value.trim().to_ascii_uppercase().as_str() {
            "OIDC" => Some(ConsentProtocol::Oidc),
            "SAML" => Some(ConsentProtocol::Saml),
            "CAS" => Some(ConsentProtocol::Cas),
            "JWT" => Some(ConsentProtocol::Jwt),
            "FORM" => Some(ConsentProtocol::Form),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FormField {
    pub name: String,
    pub value: String,
}

impl FormField {
    pub fn new(name: impl Into<String>, value: impl Into<String>) -> Self {
        Self {
            name: name.into(),
            value: value.into(),
        }
    }
}

pub fn form_fields_from_body(content_type: Option<&str>, body: &[u8]) -> Vec<FormField> {
    let Some(content_type) = content_type else {
        return Vec::new();
    };
    let media_type = content_type.split(';').next().unwrap_or_default().trim();
    if !media_type.eq_ignore_ascii_case("application/x-www-form-urlencoded") {
        return Vec::new();
    }
    url::form_urlencoded::parse(body)
        .filter(|(name, _)| name != brainid_core::csrf::CSRF_PARAMETER_NAME)
        .map(|(name, value)| FormField::new(name.into_owned(), value.into_owned()))
        .collect()
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ResumeRequest {
    pub method: String,
    pub path: String,
    pub query: Option<String>,
    pub fields: Vec<FormField>,
}

impl ResumeRequest {
    pub fn from_parts(
        method: &Method,
        path: &str,
        query: Option<&str>,
        content_type: Option<&str>,
        body: &[u8],
    ) -> Self {
        let method = method.as_str().to_ascii_uppercase();
        let fields = if method == "POST" {
            form_fields_from_body(content_type, body)
        } else {
            Vec::new()
        };
        Self {
            method,
            path: path.to_string(),
            query: query.filter(|value| !value.is_empty()).map(str::to_string),
            fields,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct PendingConsent {
    pub app_id: String,
    pub app_code: String,
    /// Authenticated user that initiated the authorization request.
    #[serde(default)]
    pub user_id: String,
    pub protocol: ConsentProtocol,
    #[serde(default)]
    pub scopes: Vec<String>,
    pub resume_method: String,
    pub resume_path: String,
    #[serde(default)]
    pub resume_query: Option<String>,
    #[serde(default)]
    pub resume_fields: Vec<FormField>,
    #[serde(default)]
    pub redirect_uri: Option<String>,
    #[serde(default)]
    pub state: Option<String>,
}

impl PendingConsent {
    #[allow(clippy::too_many_arguments)]
    pub fn from_resume(
        app_id: &str,
        app_code: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
        resume: ResumeRequest,
        redirect_uri: Option<String>,
        state: Option<String>,
    ) -> Result<Self, BrainIdException> {
        let method = resume.method.trim().to_ascii_uppercase();
        if method != "GET" && method != "POST" {
            return Err(invalid_resume_error());
        }
        validate_resume_path(&resume.path)?;
        let mut unique_scopes = BTreeSet::new();
        for scope in scopes {
            if !scope.trim().is_empty() {
                unique_scopes.insert(scope.clone());
            }
        }
        Ok(Self {
            app_id: app_id.to_string(),
            app_code: app_code.to_string(),
            user_id: user_id.to_string(),
            protocol,
            scopes: unique_scopes.into_iter().collect(),
            resume_method: method,
            resume_path: resume.path,
            resume_query: resume.query.filter(|value| !value.is_empty()),
            resume_fields: resume.fields,
            redirect_uri,
            state,
        })
    }

    pub fn belongs_to(&self, user_id: &str) -> bool {
        !self.user_id.is_empty() && self.user_id == user_id
    }

    pub fn is_post_resume(&self) -> bool {
        self.resume_method.eq_ignore_ascii_case("POST")
    }

    pub fn resume_url(&self) -> Result<String, BrainIdException> {
        let path = validate_resume_path(&self.resume_path)?;
        Ok(
            match self
                .resume_query
                .as_deref()
                .filter(|value| !value.is_empty())
            {
                Some(query) => format!("{path}?{query}"),
                None => path.to_string(),
            },
        )
    }

    pub fn resume_form(
        &self,
        encoded_csrf: &str,
    ) -> Result<(String, Vec<FormField>), BrainIdException> {
        let action = self.resume_url()?;
        let mut fields: Vec<FormField> = self
            .resume_fields
            .iter()
            .filter(|field| field.name != brainid_core::csrf::CSRF_PARAMETER_NAME)
            .cloned()
            .collect();
        fields.push(FormField::new(
            brainid_core::csrf::CSRF_PARAMETER_NAME,
            encoded_csrf,
        ));
        Ok((action, fields))
    }
}

pub fn validate_resume_path(path: &str) -> Result<&str, BrainIdException> {
    if !path.starts_with('/')
        || path.starts_with("//")
        || path.contains('\\')
        || path.contains("://")
        || path.chars().any(char::is_control)
    {
        return Err(invalid_resume_error());
    }
    Ok(path)
}

fn invalid_resume_error() -> BrainIdException {
    BrainIdException::detailed(
        "consent_invalid_resume",
        Messages::get0("error.auth.consent.save_failed"),
        500,
    )
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ConsentAppInfo {
    pub app_id: String,
    pub app_code: String,
    pub app_name: String,
    pub app_icon: Option<String>,
    pub enabled: bool,
    pub require_auth_consent: bool,
}

#[async_trait]
pub trait ConsentService: Send + Sync {
    async fn app_info_by_id(
        &self,
        app_id: &str,
    ) -> Result<Option<ConsentAppInfo>, BrainIdException>;

    async fn has_consent(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<bool, BrainIdException>;

    async fn record_consent(
        &self,
        app_id: &str,
        user_id: &str,
        scopes: &[String],
    ) -> Result<(), BrainIdException>;

    async fn record_consent_for_protocol(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<(), BrainIdException>;

    async fn create_pending(&self, pending: &PendingConsent) -> Result<String, BrainIdException>;

    async fn find_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException>;

    async fn take_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException>;

    async fn delete_pending(&self, token: &str) -> Result<(), BrainIdException>;
}

fn storage_error(error: impl std::fmt::Display) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

fn parse_scope_json(raw: Option<&str>) -> Result<BTreeSet<String>, BrainIdException> {
    let Some(raw) = raw.filter(|value| !value.trim().is_empty()) else {
        return Ok(BTreeSet::new());
    };
    let scopes: Vec<String> = serde_json::from_str(raw).map_err(storage_error)?;
    Ok(scopes.into_iter().collect())
}

fn protocol_marker(protocol: ConsentProtocol) -> String {
    format!("{PROTOCOL_SCOPE_PREFIX}{}", protocol.as_str())
}

fn stored_consent_covers(
    stored: &BTreeSet<String>,
    protocol: ConsentProtocol,
    scopes: &[String],
) -> bool {
    let mut has_any_marker = false;
    let mut has_protocol = false;
    for entry in stored {
        if let Some(marker) = entry.strip_prefix(PROTOCOL_SCOPE_PREFIX) {
            has_any_marker = true;
            if marker.eq_ignore_ascii_case(protocol.as_str()) {
                has_protocol = true;
            }
        }
    }
    match protocol {
        ConsentProtocol::Oidc => {
            if has_any_marker && !has_protocol {
                return false;
            }
            let granted: BTreeSet<&str> = stored
                .iter()
                .filter(|entry| !entry.starts_with(PROTOCOL_SCOPE_PREFIX))
                .map(String::as_str)
                .collect();
            scopes.iter().all(|scope| granted.contains(scope.as_str()))
        }
        _ => has_protocol,
    }
}

fn pending_key(token: &str) -> String {
    format!("{PENDING_KEY_PREFIX}{token}")
}

fn is_unknown_getdel_command(error: &redis::RedisError) -> bool {
    error.detail().is_some_and(|detail| {
        let detail = detail.to_ascii_lowercase();
        detail.contains("unknown command") && detail.contains("getdel")
    })
}

pub struct PostgresRedisConsentService {
    pool: PgPool,
    redis: ConnectionManager,
}

impl PostgresRedisConsentService {
    pub fn new(pool: PgPool, redis: ConnectionManager) -> Self {
        Self { pool, redis }
    }

    async fn app_info(&self, app_id: &str) -> Result<Option<ConsentAppInfo>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, name_, code_, icon_, is_enabled, require_auth_consent FROM brainid_app WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(app_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let app_id: String = row.try_get("id_").map_err(storage_error)?;
        let app_name: Option<String> = row.try_get("name_").map_err(storage_error)?;
        let app_code: Option<String> = row.try_get("code_").map_err(storage_error)?;
        let app_icon: Option<String> = row.try_get("icon_").map_err(storage_error)?;
        let enabled: Option<bool> = row.try_get("is_enabled").map_err(storage_error)?;
        let require_auth_consent: Option<bool> =
            row.try_get("require_auth_consent").map_err(storage_error)?;
        Ok(Some(ConsentAppInfo {
            app_id,
            app_code: app_code.unwrap_or_default(),
            app_name: app_name.unwrap_or_default(),
            app_icon,
            enabled: enabled.unwrap_or(false),
            require_auth_consent: require_auth_consent.unwrap_or(true),
        }))
    }

    async fn record_consent_entries(
        &self,
        app_id: &str,
        user_id: &str,
        entries: &[String],
    ) -> Result<(), BrainIdException> {
        let mut transaction = self.pool.begin().await.map_err(storage_error)?;
        let existing: Option<Option<String>> = sqlx::query_scalar(
            "SELECT scopes FROM brainid_app_consent WHERE app_id = $1 AND user_id = $2 FOR UPDATE",
        )
        .bind(app_id)
        .bind(user_id)
        .fetch_optional(&mut *transaction)
        .await
        .map_err(storage_error)?;
        let mut merged = parse_scope_json(existing.as_ref().and_then(|value| value.as_deref()))?;
        for entry in entries {
            if !entry.trim().is_empty() {
                merged.insert(entry.clone());
            }
        }
        let serialized = serde_json::to_string(&merged.into_iter().collect::<Vec<_>>())
            .map_err(storage_error)?;
        sqlx::query(
            "INSERT INTO brainid_app_consent (id_, app_id, user_id, scopes, create_time, update_time) VALUES ($1, $2, $3, $4, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (app_id, user_id) DO UPDATE SET scopes = EXCLUDED.scopes, update_time = CURRENT_TIMESTAMP",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(app_id)
        .bind(user_id)
        .bind(serialized)
        .execute(&mut *transaction)
        .await
        .map_err(storage_error)?;
        transaction.commit().await.map_err(storage_error)?;
        Ok(())
    }

    async fn get_and_delete(&self, key: &str) -> Result<Option<String>, BrainIdException> {
        let mut redis = self.redis.clone();
        match redis::cmd("GETDEL")
            .arg(key)
            .query_async::<Option<String>>(&mut redis)
            .await
        {
            Ok(value) => Ok(value),
            Err(error) if is_unknown_getdel_command(&error) => redis::Script::new(PENDING_TAKE_LUA)
                .key(key)
                .invoke_async(&mut redis)
                .await
                .map_err(storage_error),
            Err(error) => Err(storage_error(error)),
        }
    }
}

#[async_trait]
impl ConsentService for PostgresRedisConsentService {
    async fn app_info_by_id(
        &self,
        app_id: &str,
    ) -> Result<Option<ConsentAppInfo>, BrainIdException> {
        self.app_info(app_id).await
    }

    async fn has_consent(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<bool, BrainIdException> {
        let stored: Option<Option<String>> = sqlx::query_scalar(
            "SELECT scopes FROM brainid_app_consent WHERE app_id = $1 AND user_id = $2 LIMIT 1",
        )
        .bind(app_id)
        .bind(user_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        let Some(stored) = stored else {
            return Ok(false);
        };
        let mut stored_scopes = parse_scope_json(stored.as_deref())?;
        stored_scopes.retain(|entry| !entry.is_empty());
        Ok(stored_consent_covers(&stored_scopes, protocol, scopes))
    }

    async fn record_consent(
        &self,
        app_id: &str,
        user_id: &str,
        scopes: &[String],
    ) -> Result<(), BrainIdException> {
        self.record_consent_entries(app_id, user_id, scopes).await
    }

    async fn record_consent_for_protocol(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<(), BrainIdException> {
        let mut entries: Vec<String> = scopes
            .iter()
            .filter(|scope| !scope.trim().is_empty() && !scope.starts_with(PROTOCOL_SCOPE_PREFIX))
            .cloned()
            .collect();
        entries.push(protocol_marker(protocol));
        self.record_consent_entries(app_id, user_id, &entries).await
    }

    async fn create_pending(&self, pending: &PendingConsent) -> Result<String, BrainIdException> {
        let token = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(32));
        let payload = serde_json::to_string(pending).map_err(storage_error)?;
        let mut redis = self.redis.clone();
        let _: String = redis::cmd("SET")
            .arg(pending_key(&token))
            .arg(payload)
            .arg("EX")
            .arg(PENDING_TTL_SECONDS)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(token)
    }

    async fn find_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException> {
        let mut redis = self.redis.clone();
        let payload: Option<String> = redis::cmd("GET")
            .arg(pending_key(token))
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        let Some(payload) = payload else {
            return Ok(None);
        };
        Ok(Some(serde_json::from_str(&payload).map_err(storage_error)?))
    }

    async fn take_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException> {
        let Some(payload) = self.get_and_delete(&pending_key(token)).await? else {
            return Ok(None);
        };
        Ok(Some(serde_json::from_str(&payload).map_err(storage_error)?))
    }

    async fn delete_pending(&self, token: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(pending_key(token))
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }
}

#[derive(Default)]
pub struct MemoryConsentService {
    apps: Mutex<HashMap<String, ConsentAppInfo>>,
    consents: Mutex<HashMap<(String, String), BTreeSet<String>>>,
    pending: Mutex<HashMap<String, PendingConsent>>,
}

impl MemoryConsentService {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn insert_app(&self, app: ConsentAppInfo) {
        self.apps.lock().unwrap().insert(app.app_id.clone(), app);
    }

    pub fn expire_pending(&self, token: &str) {
        self.pending.lock().unwrap().remove(token);
    }

    pub fn pending_count(&self) -> usize {
        self.pending.lock().unwrap().len()
    }

    pub fn stored_scopes(&self, app_id: &str, user_id: &str) -> Vec<String> {
        self.consents
            .lock()
            .unwrap()
            .get(&(app_id.to_string(), user_id.to_string()))
            .map(|scopes| {
                scopes
                    .iter()
                    .filter(|scope| !scope.starts_with(PROTOCOL_SCOPE_PREFIX))
                    .cloned()
                    .collect()
            })
            .unwrap_or_default()
    }
}

#[async_trait]
impl ConsentService for MemoryConsentService {
    async fn app_info_by_id(
        &self,
        app_id: &str,
    ) -> Result<Option<ConsentAppInfo>, BrainIdException> {
        Ok(self.apps.lock().unwrap().get(app_id).cloned())
    }

    async fn has_consent(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<bool, BrainIdException> {
        let guard = self.consents.lock().unwrap();
        let Some(granted) = guard.get(&(app_id.to_string(), user_id.to_string())) else {
            return Ok(false);
        };
        Ok(stored_consent_covers(granted, protocol, scopes))
    }

    async fn record_consent(
        &self,
        app_id: &str,
        user_id: &str,
        scopes: &[String],
    ) -> Result<(), BrainIdException> {
        let mut guard = self.consents.lock().unwrap();
        let entry = guard
            .entry((app_id.to_string(), user_id.to_string()))
            .or_default();
        for scope in scopes {
            if !scope.trim().is_empty() {
                entry.insert(scope.clone());
            }
        }
        Ok(())
    }

    async fn record_consent_for_protocol(
        &self,
        app_id: &str,
        user_id: &str,
        protocol: ConsentProtocol,
        scopes: &[String],
    ) -> Result<(), BrainIdException> {
        let mut guard = self.consents.lock().unwrap();
        let entry = guard
            .entry((app_id.to_string(), user_id.to_string()))
            .or_default();
        for scope in scopes {
            if !scope.trim().is_empty() && !scope.starts_with(PROTOCOL_SCOPE_PREFIX) {
                entry.insert(scope.clone());
            }
        }
        entry.insert(protocol_marker(protocol));
        Ok(())
    }

    async fn create_pending(&self, pending: &PendingConsent) -> Result<String, BrainIdException> {
        let token = URL_SAFE_NO_PAD.encode(brainid_support::crypto::random_bytes(32));
        self.pending
            .lock()
            .unwrap()
            .insert(token.clone(), pending.clone());
        Ok(token)
    }

    async fn find_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException> {
        Ok(self.pending.lock().unwrap().get(token).cloned())
    }

    async fn take_pending(&self, token: &str) -> Result<Option<PendingConsent>, BrainIdException> {
        Ok(self.pending.lock().unwrap().remove(token))
    }

    async fn delete_pending(&self, token: &str) -> Result<(), BrainIdException> {
        self.pending.lock().unwrap().remove(token);
        Ok(())
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ConsentGateOutcome {
    Proceed,
    Redirect { token: String, url: String },
    ConsentRequired,
}

pub struct ConsentGateRequest<'a> {
    pub app_id: &'a str,
    pub app_code: &'a str,
    pub protocol: ConsentProtocol,
    pub scopes: &'a [String],
    pub user_id: &'a str,
    pub resume: ResumeRequest,
    pub redirect_uri: Option<String>,
    pub state: Option<String>,
    pub prompt_none: bool,
    pub force_consent: bool,
    pub auth_public_base_url: &'a str,
}

fn strip_consent_from_prompt(value: &str) -> Option<String> {
    let tokens: Vec<&str> = value
        .split_whitespace()
        .filter(|token| *token != "consent")
        .collect();
    if tokens.is_empty() {
        None
    } else {
        Some(tokens.join(" "))
    }
}

fn resume_without_consent_prompt(mut resume: ResumeRequest) -> ResumeRequest {
    if let Some(query) = resume.query.as_deref() {
        let pairs: Vec<(String, String)> = url::form_urlencoded::parse(query.as_bytes())
            .map(|(key, value)| (key.into_owned(), value.into_owned()))
            .collect();
        if pairs
            .iter()
            .any(|(key, value)| key == "prompt" && value.split_whitespace().any(|t| t == "consent"))
        {
            let mut serializer = url::form_urlencoded::Serializer::new(String::new());
            for (key, value) in &pairs {
                if key == "prompt" {
                    if let Some(stripped) = strip_consent_from_prompt(value) {
                        serializer.append_pair(key, &stripped);
                    }
                } else {
                    serializer.append_pair(key, value);
                }
            }
            let rebuilt = serializer.finish();
            resume.query = (!rebuilt.is_empty()).then_some(rebuilt);
        }
    }
    if resume.fields.iter().any(|field| {
        field.name == "prompt" && field.value.split_whitespace().any(|t| t == "consent")
    }) {
        let mut fields = Vec::new();
        for field in resume.fields {
            if field.name == "prompt" {
                if let Some(stripped) = strip_consent_from_prompt(&field.value) {
                    fields.push(FormField {
                        name: field.name,
                        value: stripped,
                    });
                }
            } else {
                fields.push(field);
            }
        }
        resume.fields = fields;
    }
    resume
}

pub async fn enforce_consent_gate(
    service: &dyn ConsentService,
    request: ConsentGateRequest<'_>,
) -> Result<ConsentGateOutcome, BrainIdException> {
    let Some(app) = service.app_info_by_id(request.app_id).await? else {
        return Err(BrainIdException::detailed(
            "consent_app_not_found",
            Messages::get0("error.auth.consent.app_not_found"),
            400,
        ));
    };
    if !request.force_consent {
        if !app.require_auth_consent {
            return Ok(ConsentGateOutcome::Proceed);
        }
        if service
            .has_consent(
                request.app_id,
                request.user_id,
                request.protocol,
                request.scopes,
            )
            .await?
        {
            return Ok(ConsentGateOutcome::Proceed);
        }
    }
    if request.prompt_none {
        return Ok(ConsentGateOutcome::ConsentRequired);
    }
    let resume = if request.force_consent {
        resume_without_consent_prompt(request.resume)
    } else {
        request.resume
    };
    let pending = PendingConsent::from_resume(
        request.app_id,
        request.app_code,
        request.user_id,
        request.protocol,
        request.scopes,
        resume,
        request.redirect_uri,
        request.state,
    )?;
    let token = match service.create_pending(&pending).await {
        Ok(token) => token,
        Err(error) => {
            tracing::error!(
                "{}",
                Messages::get("log.auth.consent.create_failed", &[error.to_string()])
            );
            return Err(BrainIdException::detailed(
                "consent_save_failed",
                Messages::get0("error.auth.consent.save_failed"),
                500,
            ));
        }
    };
    let url = format!(
        "{}/authorize?token={token}",
        request.auth_public_base_url.trim_end_matches('/')
    );
    Ok(ConsentGateOutcome::Redirect { token, url })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn resume_get(path: &str, query: Option<&str>) -> ResumeRequest {
        ResumeRequest::from_parts(&Method::GET, path, query, None, &[])
    }

    fn resume_post(path: &str, query: Option<&str>, body: &str) -> ResumeRequest {
        ResumeRequest::from_parts(
            &Method::POST,
            path,
            query,
            Some("application/x-www-form-urlencoded"),
            body.as_bytes(),
        )
    }

    fn app(require: bool) -> ConsentAppInfo {
        ConsentAppInfo {
            app_id: "app-1".to_string(),
            app_code: "app-one".to_string(),
            app_name: "App One".to_string(),
            app_icon: Some("https://icon.example.com/app.png".to_string()),
            enabled: true,
            require_auth_consent: require,
        }
    }

    fn gate_request<'a>(
        protocol: ConsentProtocol,
        scopes: &'a [String],
        resume: ResumeRequest,
    ) -> ConsentGateRequest<'a> {
        ConsentGateRequest {
            app_id: "app-1",
            app_code: "app-one",
            protocol,
            scopes,
            user_id: "user-1",
            resume,
            redirect_uri: None,
            state: None,
            prompt_none: false,
            force_consent: false,
            auth_public_base_url: "https://auth.example.com",
        }
    }

    #[tokio::test]
    async fn requires_consent_for_every_protocol_and_stores_pending_resume() {
        for protocol in ConsentProtocol::ALL {
            let service = MemoryConsentService::new();
            service.insert_app(app(true));
            let scopes = if protocol == ConsentProtocol::Oidc {
                vec!["openid".to_string(), "profile".to_string()]
            } else {
                Vec::new()
            };
            let resume = match protocol {
                ConsentProtocol::Oidc => resume_get(
                    "/connect/app-one/authorize",
                    Some("response_type=code&client_id=client"),
                ),
                ConsentProtocol::Saml => resume_post(
                    "/connect/app-one/saml/sso",
                    None,
                    "SAMLRequest=abc&RelayState=relay&_csrf=old",
                ),
                ConsentProtocol::Cas => resume_get(
                    "/connect/app-one/cas/login",
                    Some("service=https%3A%2F%2Fapp"),
                ),
                ConsentProtocol::Jwt => resume_get(
                    "/connect/app-one/jwt/sso",
                    Some("target_url=https%3A%2F%2Fapp"),
                ),
                ConsentProtocol::Form => resume_post(
                    "/connect/app-one/form/sso",
                    Some("RelayState=r"),
                    "username=alice&_csrf=old",
                ),
            };
            let outcome =
                enforce_consent_gate(&service, gate_request(protocol, &scopes, resume.clone()))
                    .await
                    .unwrap();
            let ConsentGateOutcome::Redirect { token, url } = outcome else {
                panic!("expected redirect for {protocol:?}");
            };
            assert!(url.starts_with("https://auth.example.com/authorize?token="));
            let pending = service.find_pending(&token).await.unwrap().unwrap();
            assert_eq!(pending.protocol, protocol);
            assert_eq!(pending.resume_method, resume.method);
            assert_eq!(pending.resume_path, resume.path);
            assert_eq!(pending.resume_query, resume.query);
            assert_eq!(pending.resume_fields, resume.fields);
            assert_eq!(pending.scopes, scopes);
            assert_eq!(pending.user_id, "user-1");
        }
    }

    #[tokio::test]
    async fn covered_consent_proceeds_and_skips_required_false_apps() {
        for protocol in ConsentProtocol::ALL {
            let service = MemoryConsentService::new();
            service.insert_app(app(true));
            let scopes = if protocol == ConsentProtocol::Oidc {
                vec!["openid".to_string(), "profile".to_string()]
            } else {
                Vec::new()
            };
            service
                .record_consent_for_protocol("app-1", "user-1", protocol, &scopes)
                .await
                .unwrap();
            let outcome = enforce_consent_gate(
                &service,
                gate_request(protocol, &scopes, resume_get("/connect/app-one", None)),
            )
            .await
            .unwrap();
            assert_eq!(outcome, ConsentGateOutcome::Proceed);
            assert_eq!(service.pending_count(), 0);
        }

        let service = MemoryConsentService::new();
        service.insert_app(app(false));
        let outcome = enforce_consent_gate(
            &service,
            gate_request(
                ConsentProtocol::Oidc,
                &["openid".to_string()],
                resume_get("/connect/app-one/authorize", None),
            ),
        )
        .await
        .unwrap();
        assert_eq!(outcome, ConsentGateOutcome::Proceed);
    }

    #[tokio::test]
    async fn consent_records_are_scoped_by_protocol() {
        let service = MemoryConsentService::new();
        service.insert_app(app(true));
        service
            .record_consent_for_protocol("app-1", "user-1", ConsentProtocol::Saml, &[])
            .await
            .unwrap();
        assert!(
            service
                .has_consent("app-1", "user-1", ConsentProtocol::Saml, &[])
                .await
                .unwrap()
        );
        for other in [
            ConsentProtocol::Oidc,
            ConsentProtocol::Cas,
            ConsentProtocol::Jwt,
            ConsentProtocol::Form,
        ] {
            assert!(
                !service
                    .has_consent("app-1", "user-1", other, &[])
                    .await
                    .unwrap(),
                "{other:?} must not inherit SAML consent"
            );
        }

        let oidc_scopes = vec!["openid".to_string(), "profile".to_string()];
        service
            .record_consent_for_protocol("app-1", "user-1", ConsentProtocol::Oidc, &oidc_scopes)
            .await
            .unwrap();
        assert!(
            service
                .has_consent("app-1", "user-1", ConsentProtocol::Oidc, &oidc_scopes)
                .await
                .unwrap()
        );
        assert!(
            !service
                .has_consent("app-1", "user-1", ConsentProtocol::Cas, &[])
                .await
                .unwrap()
        );

        let legacy = MemoryConsentService::new();
        legacy.insert_app(app(true));
        legacy
            .record_consent("app-1", "user-1", &oidc_scopes)
            .await
            .unwrap();
        assert!(
            legacy
                .has_consent("app-1", "user-1", ConsentProtocol::Oidc, &oidc_scopes)
                .await
                .unwrap()
        );
        for other in [
            ConsentProtocol::Saml,
            ConsentProtocol::Cas,
            ConsentProtocol::Jwt,
            ConsentProtocol::Form,
        ] {
            assert!(
                !legacy
                    .has_consent("app-1", "user-1", other, &[])
                    .await
                    .unwrap(),
                "legacy markerless consent must not cover {other:?}"
            );
        }
    }

    #[tokio::test]
    async fn force_consent_reprompts_despite_existing_consent_and_strips_consent_from_resume() {
        let scopes = vec!["openid".to_string(), "profile".to_string()];
        for resume in [
            resume_get(
                "/connect/app-one/authorize",
                Some("client_id=uc&prompt=consent&state=abc"),
            ),
            resume_post(
                "/connect/app-one/authorize",
                None,
                "client_id=uc&prompt=consent&state=abc",
            ),
            resume_post(
                "/connect/app-one/authorize",
                None,
                "client_id=uc&prompt=consent%20login&state=abc",
            ),
        ] {
            let service = MemoryConsentService::new();
            service.insert_app(app(true));
            service
                .record_consent("app-1", "user-1", &scopes)
                .await
                .unwrap();
            let mut request = gate_request(ConsentProtocol::Oidc, &scopes, resume);
            request.force_consent = true;
            let outcome = enforce_consent_gate(&service, request).await.unwrap();
            let ConsentGateOutcome::Redirect { token, .. } = outcome else {
                panic!("force_consent must bypass existing consent");
            };
            let pending = service.find_pending(&token).await.unwrap().unwrap();
            if let Some(query) = &pending.resume_query {
                for (key, value) in url::form_urlencoded::parse(query.as_bytes()) {
                    if key == "prompt" {
                        assert!(!value.split_whitespace().any(|token| token == "consent"));
                    }
                }
            }
            for field in &pending.resume_fields {
                if field.name == "prompt" {
                    assert!(
                        !field
                            .value
                            .split_whitespace()
                            .any(|token| token == "consent")
                    );
                }
            }
            service
                .record_consent("app-1", "user-1", &scopes)
                .await
                .unwrap();
            let resumed = gate_request(
                ConsentProtocol::Oidc,
                &scopes,
                ResumeRequest {
                    method: pending.resume_method,
                    path: pending.resume_path,
                    query: pending.resume_query,
                    fields: pending.resume_fields,
                },
            );
            let after_approval = enforce_consent_gate(&service, resumed).await.unwrap();
            assert_eq!(after_approval, ConsentGateOutcome::Proceed);
        }

        let service = MemoryConsentService::new();
        service.insert_app(app(false));
        let mut request = gate_request(
            ConsentProtocol::Oidc,
            &scopes,
            resume_post("/connect/app-one/authorize", None, "prompt=consent+login"),
        );
        request.force_consent = true;
        let outcome = enforce_consent_gate(&service, request).await.unwrap();
        let ConsentGateOutcome::Redirect { token, .. } = outcome else {
            panic!("force_consent must apply even when app consent is optional");
        };
        let pending = service.find_pending(&token).await.unwrap().unwrap();
        assert_eq!(
            pending.resume_fields,
            vec![FormField::new("prompt", "login")]
        );
    }

    #[tokio::test]
    async fn oidc_reconsents_when_a_requested_scope_is_not_covered() {
        let service = MemoryConsentService::new();
        service.insert_app(app(true));
        service
            .record_consent(
                "app-1",
                "user-1",
                &["openid".to_string(), "profile".to_string()],
            )
            .await
            .unwrap();
        let covered = vec!["openid".to_string(), "profile".to_string()];
        assert_eq!(
            enforce_consent_gate(
                &service,
                gate_request(
                    ConsentProtocol::Oidc,
                    &covered,
                    resume_get("/connect/app-one/authorize", None)
                )
            )
            .await
            .unwrap(),
            ConsentGateOutcome::Proceed
        );
        let expanded = vec![
            "openid".to_string(),
            "profile".to_string(),
            "email".to_string(),
        ];
        let outcome = enforce_consent_gate(
            &service,
            gate_request(
                ConsentProtocol::Oidc,
                &expanded,
                resume_get(
                    "/connect/app-one/authorize",
                    Some("scope=openid+profile+email"),
                ),
            ),
        )
        .await
        .unwrap();
        let ConsentGateOutcome::Redirect { token, .. } = outcome else {
            panic!("expanded scopes require consent");
        };
        let pending = service.find_pending(&token).await.unwrap().unwrap();
        assert_eq!(
            pending.scopes,
            vec![
                "email".to_string(),
                "openid".to_string(),
                "profile".to_string()
            ]
        );
        service
            .record_consent("app-1", "user-1", &["email".to_string()])
            .await
            .unwrap();
        assert_eq!(
            service.stored_scopes("app-1", "user-1"),
            vec![
                "email".to_string(),
                "openid".to_string(),
                "profile".to_string()
            ]
        );
        assert_eq!(
            enforce_consent_gate(
                &service,
                gate_request(
                    ConsentProtocol::Oidc,
                    &expanded,
                    resume_get("/connect/app-one/authorize", None)
                )
            )
            .await
            .unwrap(),
            ConsentGateOutcome::Proceed
        );
    }

    #[tokio::test]
    async fn prompt_none_without_consent_requires_consent_without_creating_pending() {
        let service = MemoryConsentService::new();
        service.insert_app(app(true));
        let scopes = vec!["openid".to_string()];
        let mut request = gate_request(
            ConsentProtocol::Oidc,
            &scopes,
            resume_get("/connect/app-one/authorize", Some("prompt=none")),
        );
        request.prompt_none = true;
        request.redirect_uri = Some("https://app.example.com/callback".to_string());
        request.state = Some("state-value".to_string());
        assert_eq!(
            enforce_consent_gate(&service, request).await.unwrap(),
            ConsentGateOutcome::ConsentRequired
        );
        assert_eq!(service.pending_count(), 0);
    }

    #[tokio::test]
    async fn pending_consent_preserves_query_and_excludes_stale_csrf_from_form_fields() {
        let pending = PendingConsent::from_resume(
            "app-1",
            "app-one",
            "user-1",
            ConsentProtocol::Form,
            &[],
            resume_post(
                "/connect/app-one/form/sso",
                Some("RelayState=query"),
                "username=alice&_csrf=stale&extra=a%20b",
            ),
            None,
            None,
        )
        .unwrap();
        assert_eq!(
            pending.resume_url().unwrap(),
            "/connect/app-one/form/sso?RelayState=query"
        );
        let (action, fields) = pending.resume_form("encoded-token").unwrap();
        assert_eq!(action, "/connect/app-one/form/sso?RelayState=query");
        assert_eq!(
            fields,
            vec![
                FormField::new("username", "alice"),
                FormField::new("extra", "a b"),
                FormField::new("_csrf", "encoded-token")
            ]
        );
        let get_pending = PendingConsent::from_resume(
            "app-1",
            "app-one",
            "user-1",
            ConsentProtocol::Cas,
            &[],
            resume_get(
                "/connect/app-one/cas/login",
                Some("service=https%3A%2F%2Fapp"),
            ),
            None,
            None,
        )
        .unwrap();
        assert_eq!(
            get_pending.resume_url().unwrap(),
            "/connect/app-one/cas/login?service=https%3A%2F%2Fapp"
        );
        assert!(!get_pending.is_post_resume());
    }

    #[test]
    fn resume_paths_must_be_same_origin_paths() {
        assert!(validate_resume_path("/connect/app/saml/sso").is_ok());
        for path in [
            "",
            "connect/app",
            "//evil.example.com/authorize",
            "https://evil.example.com/authorize",
            "/connect/app\r\nX-Injected: 1",
            "/connect\\app",
        ] {
            assert!(validate_resume_path(path).is_err(), "{path}");
        }
        let invalid = PendingConsent::from_resume(
            "app-1",
            "app-one",
            "user-1",
            ConsentProtocol::Cas,
            &[],
            resume_get("//evil.example.com/cas/login", None),
            None,
            None,
        );
        assert!(invalid.is_err());
    }

    #[test]
    fn parses_form_body_fields_only_for_form_urlencoded_content() {
        assert_eq!(
            form_fields_from_body(
                Some("application/x-www-form-urlencoded;charset=UTF-8"),
                b"SAMLRequest=abc%2Bdef&RelayState=relay&_csrf=old",
            ),
            vec![
                FormField::new("SAMLRequest", "abc+def"),
                FormField::new("RelayState", "relay")
            ]
        );
        assert!(form_fields_from_body(Some("application/json"), b"a=b").is_empty());
        assert!(form_fields_from_body(None, b"a=b").is_empty());
    }

    #[tokio::test]
    async fn memory_pending_tokens_are_single_use_and_pending_key_uses_versioned_prefix() {
        assert_eq!(PENDING_TTL_SECONDS, 600);
        assert_eq!(
            pending_key("token"),
            "brainid:auth:consent:pending:v1:token"
        );
        let service = MemoryConsentService::new();
        let pending = PendingConsent::from_resume(
            "app-1",
            "app-one",
            "user-1",
            ConsentProtocol::Jwt,
            &[],
            resume_get("/connect/app-one/jwt/sso", None),
            None,
            None,
        )
        .unwrap();
        let token = service.create_pending(&pending).await.unwrap();
        assert!(service.find_pending(&token).await.unwrap().is_some());
        assert_eq!(
            service.take_pending(&token).await.unwrap(),
            Some(pending.clone())
        );
        assert!(service.find_pending(&token).await.unwrap().is_none());
        assert!(service.take_pending("missing").await.unwrap().is_none());
        let expired_token = service.create_pending(&pending).await.unwrap();
        service.expire_pending(&expired_token);
        assert!(
            service
                .find_pending(&expired_token)
                .await
                .unwrap()
                .is_none()
        );
    }
}
