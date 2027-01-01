use std::collections::{HashMap, HashSet};

use axum::Json;
use axum::extract::{Path, Query, State};
use axum::http::header;
use axum::response::Response;
use base64::Engine;
use brainid_audit::event::types::EventType;
use brainid_core::context::ServerProperties;
use brainid_core::web;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use chrono::{DateTime, NaiveDateTime, SecondsFormat, Utc};
use hmac::{Hmac, Mac};
use rand::Rng;
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use sha2::Sha256;
use sqlx::{PgPool, Postgres, QueryBuilder};
use url::Url;

use crate::AppState;
use crate::principal::OpenApiPrincipal;

type HmacSha256 = Hmac<Sha256>;
type WebhookRow = (
    String,
    String,
    String,
    String,
    bool,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
);
type WebhookExisting = (String, String, String, String, bool, Option<NaiveDateTime>);
type DeliveryRow = (
    String,
    String,
    String,
    String,
    i32,
    NaiveDateTime,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
    Option<i32>,
    Option<String>,
    NaiveDateTime,
);
type AuditRow = (
    String,
    String,
    Option<String>,
    Option<String>,
    NaiveDateTime,
);
type ScimUserRow = (
    String,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
);
type ExportOrganizationRow = (
    String,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
    Option<bool>,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
);

const SUPPORTED_WEBHOOK_EVENTS: &[&str] = &[
    "user.created",
    "user.updated",
    "user.deleted",
    "user.merged",
    "user.enabled",
    "user.disabled",
    "user.unlocked",
    "organization.created",
    "organization.updated",
    "organization.deleted",
    "user_group.created",
    "user_group.updated",
    "user_group.deleted",
    "user_group.member_added",
    "user_group.member_removed",
];

const EXPORT_RESOURCES: &[&str] = &["users", "organizations", "user_groups"];
const SCIM_USER_SCHEMA: &str = "urn:ietf:params:scim:schemas:core:2.0:User";
const SCIM_GROUP_SCHEMA: &str = "urn:ietf:params:scim:schemas:core:2.0:Group";
const SCIM_LIST_SCHEMA: &str = "urn:ietf:params:scim:api:messages:2.0:ListResponse";
const SCIM_ERROR_SCHEMA: &str = "urn:ietf:params:scim:api:messages:2.0:Error";

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
struct IntegrationConfig {
    webhook_enabled: bool,
    scim_enabled: bool,
    export_enabled: bool,
}

impl Default for IntegrationConfig {
    fn default() -> Self {
        Self {
            webhook_enabled: true,
            scim_enabled: true,
            export_enabled: true,
        }
    }
}

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IntegrationConfigUpdate {
    webhook_enabled: Option<bool>,
    scim_enabled: Option<bool>,
    export_enabled: Option<bool>,
}

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct WebhookRequest {
    name: Option<String>,
    url: Option<String>,
    secret: Option<String>,
    event_types: Option<Vec<String>>,
    enabled: Option<bool>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct WebhookView {
    id: String,
    name: String,
    url: String,
    event_types: Vec<String>,
    enabled: bool,
    create_time: Option<NaiveDateTime>,
    update_time: Option<NaiveDateTime>,
    #[serde(skip_serializing_if = "Option::is_none")]
    secret: Option<String>,
}

fn integration_error(key: &str, status: u16) -> BrainIdException {
    BrainIdException::with_status(Messages::get0(key), status)
}

fn error_response(exception: BrainIdException) -> Response {
    let status = axum::http::StatusCode::from_u16(exception.http_status())
        .unwrap_or(axum::http::StatusCode::INTERNAL_SERVER_ERROR);
    let body = ApiRestResult::<()>::from_exception(&exception);
    let mut response = web::json_response(&body);
    *response.status_mut() = status;
    response
}

fn db_error(error: sqlx::Error) -> Response {
    tracing::error!(%error, "{}", Messages::get0("error.open_api.internal_server_error"));
    error_response(integration_error(
        "error.open_api.internal_server_error",
        500,
    ))
}

fn forbidden(key: &str) -> Response {
    error_response(integration_error(key, 403))
}

fn bad_request(key: &str) -> Response {
    error_response(integration_error(key, 400))
}

fn not_found(key: &str) -> Response {
    error_response(integration_error(key, 404))
}

async fn load_config(state: &AppState, app_id: &str) -> Result<IntegrationConfig, sqlx::Error> {
    let raw: Option<String> = sqlx::query_scalar(
        "SELECT config_ FROM brainid_open_api_integration_config WHERE app_id = $1",
    )
    .bind(app_id)
    .fetch_optional(&state.pool)
    .await?;
    Ok(raw
        .and_then(|value| serde_json::from_str::<IntegrationConfig>(&value).ok())
        .unwrap_or_default())
}

async fn save_config(
    state: &AppState,
    app_id: &str,
    config: &IntegrationConfig,
) -> Result<(), sqlx::Error> {
    let value = serde_json::to_string(config).unwrap_or_else(|_| "{}".to_string());
    sqlx::query(
        "INSERT INTO brainid_open_api_integration_config (app_id, config_, update_time) VALUES ($1, $2, LOCALTIMESTAMP) ON CONFLICT (app_id) DO UPDATE SET config_ = EXCLUDED.config_, update_time = LOCALTIMESTAMP",
    )
    .bind(app_id)
    .bind(value)
    .execute(&state.pool)
    .await?;
    Ok(())
}

fn app_id(principal: &OpenApiPrincipal) -> Result<String, Response> {
    principal.app.base.id.clone().ok_or_else(|| {
        error_response(integration_error(
            "error.open_api.internal_server_error",
            500,
        ))
    })
}

fn actor_name(principal: &OpenApiPrincipal) -> String {
    principal
        .app
        .code
        .clone()
        .or_else(|| principal.app.client_id.clone())
        .unwrap_or_else(|| "openapi".to_string())
}

fn scim_base_url() -> String {
    let base = ServerProperties::from_env().open_api_public_base_url;
    let base = if base.trim().is_empty() {
        "http://localhost:1988".to_string()
    } else {
        base.trim_end_matches('/').to_string()
    };
    format!("{}{}/integration/scim/v2", base, web::API_PREFIX)
}

pub async fn config_get(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let config = match load_config(&state, &app_id).await {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    web::json_response(&ApiRestResult::ok(json!({
        "webhookEnabled": config.webhook_enabled,
        "scimEnabled": config.scim_enabled,
        "exportEnabled": config.export_enabled,
        "scimBaseUrl": scim_base_url(),
        "supportedEvents": SUPPORTED_WEBHOOK_EVENTS,
        "exportResources": EXPORT_RESOURCES
    })))
}

pub async fn config_update(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Json(update): Json<IntegrationConfigUpdate>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let mut config = match load_config(&state, &app_id).await {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    if let Some(value) = update.webhook_enabled {
        config.webhook_enabled = value;
    }
    if let Some(value) = update.scim_enabled {
        config.scim_enabled = value;
    }
    if let Some(value) = update.export_enabled {
        config.export_enabled = value;
    }
    if let Err(error) = save_config(&state, &app_id, &config).await {
        return db_error(error);
    }
    config_get(State(state), axum::Extension(principal)).await
}

fn normalize_event_types(input: Option<Vec<String>>) -> Result<Vec<String>, Response> {
    let Some(input) = input else {
        return Ok(vec!["*".to_string()]);
    };
    if input.is_empty() {
        return Ok(vec!["*".to_string()]);
    }
    let mut unique = HashSet::new();
    let mut result = Vec::new();
    for raw in input {
        let value = raw.trim();
        if value.is_empty() {
            continue;
        }
        if value != "*" && !SUPPORTED_WEBHOOK_EVENTS.contains(&value) {
            return Err(bad_request(
                "error.open_api.integration.invalid_event_types",
            ));
        }
        if unique.insert(value.to_string()) {
            result.push(value.to_string());
        }
    }
    if result.is_empty() {
        result.push("*".to_string());
    }
    Ok(result)
}

fn validate_webhook_url(raw: &str) -> Result<String, Response> {
    let url = raw.trim();
    let parsed = Url::parse(url)
        .map_err(|_| bad_request("error.open_api.integration.invalid_webhook_url"))?;
    if !parsed.username().is_empty() || parsed.password().is_some() {
        return Err(bad_request(
            "error.open_api.integration.invalid_webhook_url",
        ));
    }
    let allowed = match parsed.scheme() {
        "https" => true,
        "http" => parsed
            .host_str()
            .is_some_and(|host| matches!(host, "localhost" | "127.0.0.1" | "::1" | "[::1]")),
        _ => false,
    };
    if !allowed {
        return Err(bad_request(
            "error.open_api.integration.invalid_webhook_url",
        ));
    }
    Ok(url.to_string())
}

fn validate_webhook_name(raw: Option<&str>) -> Result<String, Response> {
    let value = raw.unwrap_or_default().trim();
    if value.is_empty() || value.chars().count() > 200 {
        return Err(bad_request(
            "error.open_api.integration.invalid_webhook_name",
        ));
    }
    Ok(value.to_string())
}

fn parse_event_types(raw: &str) -> Vec<String> {
    serde_json::from_str(raw).unwrap_or_else(|_| vec!["*".to_string()])
}

fn generate_secret() -> String {
    let mut bytes = [0u8; 32];
    rand::rng().fill_bytes(&mut bytes);
    base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(bytes)
}

async fn encrypt_secret(secret: &str, state: &AppState) -> Result<String, Response> {
    let aes = brainid_mgt::handlers::db::aes_secret(&state.pool)
        .await
        .map_err(db_error)?
        .ok_or_else(|| bad_request("error.open_api.integration.secret_unavailable"))?;
    brainid_support::crypto::aes_gcm_encrypt(secret, &aes).map_err(|_| {
        error_response(integration_error(
            "error.open_api.internal_server_error",
            500,
        ))
    })
}

async fn decrypt_secret(pool: &PgPool, encrypted: &str) -> Result<String, sqlx::Error> {
    let aes = brainid_mgt::handlers::db::aes_secret(pool)
        .await?
        .unwrap_or_default();
    Ok(brainid_support::crypto::aes_gcm_decrypt(encrypted, &aes).unwrap_or_default())
}

async fn require_webhook_enabled(state: &AppState, app_id: &str) -> Result<(), Response> {
    let config = load_config(state, app_id).await.map_err(db_error)?;
    if config.webhook_enabled {
        Ok(())
    } else {
        Err(forbidden("error.open_api.integration.webhook_disabled"))
    }
}

pub async fn webhook_event_types() -> Response {
    web::json_response(&ApiRestResult::ok(SUPPORTED_WEBHOOK_EVENTS))
}

pub async fn webhook_list(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    let rows: Vec<WebhookRow> =
        match sqlx::query_as(
            "SELECT id_, name_, url_, event_types, is_enabled, create_time, update_time FROM brainid_open_api_webhook_subscription WHERE app_id = $1 AND COALESCE(is_deleted, FALSE) = FALSE ORDER BY create_time DESC",
        )
        .bind(&app_id)
        .fetch_all(&state.pool)
        .await
        {
            Ok(rows) => rows,
            Err(error) => return db_error(error),
        };
    let value: Vec<Value> = rows
        .into_iter()
        .map(
            |(id, name, url, event_types, enabled, create_time, update_time)| {
                json!({
                    "id": id,
                    "name": name,
                    "url": url,
                    "eventTypes": parse_event_types(&event_types),
                    "enabled": enabled,
                    "createTime": create_time,
                    "updateTime": update_time
                })
            },
        )
        .collect();
    web::json_response(&ApiRestResult::ok(value))
}

pub async fn webhook_create(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Json(request): Json<WebhookRequest>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    let name = match validate_webhook_name(request.name.as_deref()) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let url = match validate_webhook_url(request.url.as_deref().unwrap_or_default()) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let event_types = match normalize_event_types(request.event_types) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let secret = request
        .secret
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .unwrap_or_else(generate_secret);
    let encrypted = match encrypt_secret(&secret, &state).await {
        Ok(value) => value,
        Err(response) => return response,
    };
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor_name(&principal);
    let event_types_json =
        serde_json::to_string(&event_types).unwrap_or_else(|_| "[\"*\"]".to_string());
    let enabled = request.enabled.unwrap_or(true);
    if let Err(error) = sqlx::query(
        "INSERT INTO brainid_open_api_webhook_subscription (id_, app_id, name_, url_, secret_, event_types, is_enabled, is_deleted, create_by, create_time, update_by, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, FALSE, $8, LOCALTIMESTAMP, $8, LOCALTIMESTAMP)",
    )
    .bind(&id)
    .bind(&app_id)
    .bind(&name)
    .bind(&url)
    .bind(&encrypted)
    .bind(&event_types_json)
    .bind(enabled)
    .bind(&actor)
    .execute(&state.pool)
    .await
    {
        return db_error(error);
    }
    let view = WebhookView {
        id,
        name,
        url,
        event_types,
        enabled,
        create_time: Some(chrono::Local::now().naive_local()),
        update_time: Some(chrono::Local::now().naive_local()),
        secret: Some(secret),
    };
    web::json_response(&ApiRestResult::ok(view))
}

pub async fn webhook_update(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
    Json(request): Json<WebhookRequest>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    let existing: Option<WebhookExisting> = match sqlx::query_as(
        "SELECT name_, url_, secret_, event_types, is_enabled, create_time FROM brainid_open_api_webhook_subscription WHERE id_ = $1 AND app_id = $2 AND COALESCE(is_deleted, FALSE) = FALSE LIMIT 1",
    )
    .bind(&id)
    .bind(&app_id)
    .fetch_optional(&state.pool)
    .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let Some((old_name, old_url, old_secret, old_types, old_enabled, create_time)) = existing
    else {
        return not_found("error.open_api.integration.webhook_not_found");
    };
    let name = match validate_webhook_name(request.name.as_deref().or(Some(old_name.as_str()))) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let url = match validate_webhook_url(request.url.as_deref().unwrap_or(&old_url)) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let event_types = match normalize_event_types(
        request
            .event_types
            .or_else(|| Some(parse_event_types(&old_types))),
    ) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let enabled = request.enabled.unwrap_or(old_enabled);
    let (encrypted, returned_secret) = match request
        .secret
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
    {
        Some(secret) => {
            let encrypted = match encrypt_secret(secret, &state).await {
                Ok(value) => value,
                Err(response) => return response,
            };
            (encrypted, Some(secret.to_string()))
        }
        None => (old_secret, None),
    };
    let actor = actor_name(&principal);
    let event_types_json =
        serde_json::to_string(&event_types).unwrap_or_else(|_| "[\"*\"]".to_string());
    if let Err(error) = sqlx::query(
        "UPDATE brainid_open_api_webhook_subscription SET name_ = $3, url_ = $4, secret_ = $5, event_types = $6, is_enabled = $7, update_by = $8, update_time = LOCALTIMESTAMP WHERE id_ = $1 AND app_id = $2 AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .bind(&id)
    .bind(&app_id)
    .bind(&name)
    .bind(&url)
    .bind(&encrypted)
    .bind(&event_types_json)
    .bind(enabled)
    .bind(&actor)
    .execute(&state.pool)
    .await
    {
        return db_error(error);
    }
    let view = WebhookView {
        id,
        name,
        url,
        event_types,
        enabled,
        create_time,
        update_time: Some(chrono::Local::now().naive_local()),
        secret: returned_secret,
    };
    web::json_response(&ApiRestResult::ok(view))
}

pub async fn webhook_delete(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    let result = sqlx::query(
        "UPDATE brainid_open_api_webhook_subscription SET is_deleted = TRUE, update_time = LOCALTIMESTAMP WHERE id_ = $1 AND app_id = $2 AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .bind(&id)
    .bind(&app_id)
    .execute(&state.pool)
    .await;
    match result {
        Ok(result) if result.rows_affected() > 0 => web::json_response(&ApiRestResult::ok(true)),
        Ok(_) => not_found("error.open_api.integration.webhook_not_found"),
        Err(error) => db_error(error),
    }
}

async fn subscription_owned(pool: &PgPool, app_id: &str, id: &str) -> Result<bool, sqlx::Error> {
    let found: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_open_api_webhook_subscription WHERE id_ = $1 AND app_id = $2 AND COALESCE(is_deleted, FALSE) = FALSE LIMIT 1",
    )
    .bind(id)
    .bind(app_id)
    .fetch_optional(pool)
    .await?;
    Ok(found.is_some())
}

pub async fn webhook_test(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    match subscription_owned(&state.pool, &app_id, &id).await {
        Ok(true) => {}
        Ok(false) => return not_found("error.open_api.integration.webhook_not_found"),
        Err(error) => return db_error(error),
    }
    let delivery_id = uuid::Uuid::new_v4().to_string();
    let payload = json!({
        "id": delivery_id,
        "type": "webhook.test",
        "createdAt": Utc::now().to_rfc3339(),
        "data": { "subscriptionId": id, "message": "BrainID webhook test" }
    })
    .to_string();
    if let Err(error) = sqlx::query(
        "INSERT INTO brainid_open_api_webhook_delivery (id_, subscription_id, app_id, event_type, payload, status, attempts, next_attempt_time, create_time, update_time) VALUES ($1, $2, $3, 'webhook.test', $4, 'pending', 0, LOCALTIMESTAMP, LOCALTIMESTAMP, LOCALTIMESTAMP)",
    )
    .bind(&delivery_id)
    .bind(&id)
    .bind(&app_id)
    .bind(payload)
    .execute(&state.pool)
    .await
    {
        return db_error(error);
    }
    web::json_response(&ApiRestResult::ok(json!({ "deliveryId": delivery_id })))
}

pub async fn webhook_deliveries(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(response) = require_webhook_enabled(&state, &app_id).await {
        return response;
    }
    match subscription_owned(&state.pool, &app_id, &id).await {
        Ok(true) => {}
        Ok(false) => return not_found("error.open_api.integration.webhook_not_found"),
        Err(error) => return db_error(error),
    }
    let rows: Vec<DeliveryRow> = match sqlx::query_as(
        "SELECT id_, event_type, payload, status, attempts, next_attempt_time, last_attempt_time, delivered_time, response_status, last_error, create_time FROM brainid_open_api_webhook_delivery WHERE subscription_id = $1 AND app_id = $2 ORDER BY create_time DESC LIMIT 100",
    )
    .bind(&id)
    .bind(&app_id)
    .fetch_all(&state.pool)
    .await
    {
        Ok(rows) => rows,
        Err(error) => return db_error(error),
    };
    let value: Vec<Value> = rows
        .into_iter()
        .map(|(id, event_type, payload, status, attempts, next_attempt_time, last_attempt_time, delivered_time, response_status, last_error, create_time)| {
            json!({
                "id": id,
                "eventType": event_type,
                "payload": serde_json::from_str::<Value>(&payload).unwrap_or(Value::String(payload)),
                "status": status,
                "attempts": attempts,
                "nextAttemptTime": next_attempt_time,
                "lastAttemptTime": last_attempt_time,
                "deliveredTime": delivered_time,
                "responseStatus": response_status,
                "lastError": last_error,
                "createTime": create_time
            })
        })
        .collect();
    web::json_response(&ApiRestResult::ok(value))
}

fn audit_event_mapping(event: EventType) -> Option<&'static str> {
    match event {
        EventType::CreateUser => Some("user.created"),
        EventType::UpdateUser
        | EventType::ModifyUserPhone
        | EventType::ModifyUserPassword
        | EventType::ModifyAccountInfoUc
        | EventType::ModifyUserPasswordUc
        | EventType::ModifyUserPhoneUc
        | EventType::ModifyUserEmailUc
        | EventType::BindMfa
        | EventType::UnbindMfa
        | EventType::BindIdpUser
        | EventType::UnbindIdpUser
        | EventType::DeleteUserIdpBind => Some("user.updated"),
        EventType::DeleteUser | EventType::UserResign => Some("user.deleted"),
        EventType::MergeUser => Some("user.merged"),
        EventType::EnableUser => Some("user.enabled"),
        EventType::DisableUser => Some("user.disabled"),
        EventType::UnlockUser => Some("user.unlocked"),
        EventType::CreateOrg => Some("organization.created"),
        EventType::UpdateOrg
        | EventType::MoveOrganization
        | EventType::CreateOrganizationMember => Some("organization.updated"),
        EventType::DeleteOrg => Some("organization.deleted"),
        EventType::CreateUserGroup | EventType::CreateUserDynamicGroup => {
            Some("user_group.created")
        }
        EventType::UpdateUserGroup
        | EventType::UpdateUserDynamicGroup
        | EventType::UpdateUserDynamicGroupFilterRule => Some("user_group.updated"),
        EventType::DeleteUserGroup | EventType::DeleteUserDynamicGroup => {
            Some("user_group.deleted")
        }
        EventType::AddUserGroupMember => Some("user_group.member_added"),
        EventType::RemoveUserGroupMember => Some("user_group.member_removed"),
        _ => None,
    }
}

fn audited_event_codes() -> Vec<&'static str> {
    [
        EventType::CreateUser,
        EventType::UpdateUser,
        EventType::DeleteUser,
        EventType::MergeUser,
        EventType::EnableUser,
        EventType::DisableUser,
        EventType::UserResign,
        EventType::ModifyUserPhone,
        EventType::ModifyUserPassword,
        EventType::UnlockUser,
        EventType::ModifyAccountInfoUc,
        EventType::ModifyUserPasswordUc,
        EventType::ModifyUserPhoneUc,
        EventType::ModifyUserEmailUc,
        EventType::BindMfa,
        EventType::UnbindMfa,
        EventType::BindIdpUser,
        EventType::UnbindIdpUser,
        EventType::DeleteUserIdpBind,
        EventType::CreateOrg,
        EventType::UpdateOrg,
        EventType::DeleteOrg,
        EventType::MoveOrganization,
        EventType::CreateOrganizationMember,
        EventType::CreateUserGroup,
        EventType::UpdateUserGroup,
        EventType::DeleteUserGroup,
        EventType::AddUserGroupMember,
        EventType::RemoveUserGroupMember,
        EventType::CreateUserDynamicGroup,
        EventType::UpdateUserDynamicGroup,
        EventType::DeleteUserDynamicGroup,
        EventType::UpdateUserDynamicGroupFilterRule,
    ]
    .into_iter()
    .map(EventType::code_str)
    .collect()
}

fn matches_event(types: &[String], event_type: &str) -> bool {
    types
        .iter()
        .any(|value| value == "*" || value == event_type)
}

pub async fn poll_audit_events(pool: &PgPool) -> Result<usize, sqlx::Error> {
    sqlx::query(
        "INSERT INTO brainid_open_api_webhook_cursor (name_, last_time, last_id, update_time) SELECT 'audit', COALESCE(MAX(create_time), LOCALTIMESTAMP), '', LOCALTIMESTAMP FROM brainid_audit ON CONFLICT (name_) DO NOTHING",
    )
    .execute(pool)
    .await?;
    let mut tx = pool.begin().await?;
    let (last_time, last_id): (NaiveDateTime, String) = sqlx::query_as(
        "SELECT last_time, last_id FROM brainid_open_api_webhook_cursor WHERE name_ = 'audit' FOR UPDATE",
    )
    .fetch_one(&mut *tx)
    .await?;
    let codes = audited_event_codes();
    let rows: Vec<AuditRow> = sqlx::query_as(
        "SELECT id_, event_type, event_content, target_::text, create_time FROM brainid_audit WHERE COALESCE(is_deleted, FALSE) = FALSE AND event_type = ANY($1) AND (create_time > $2 OR (create_time = $2 AND id_ > $3)) ORDER BY create_time, id_ LIMIT 200",
    )
    .bind(&codes)
    .bind(last_time)
    .bind(&last_id)
    .fetch_all(&mut *tx)
    .await?;
    if rows.is_empty() {
        tx.commit().await?;
        return Ok(0);
    }
    let subscriptions: Vec<(String, String, String)> = sqlx::query_as(
        "SELECT id_, app_id, event_types FROM brainid_open_api_webhook_subscription WHERE is_enabled = TRUE AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .fetch_all(&mut *tx)
    .await?;
    let configs: Vec<(String, String)> =
        sqlx::query_as("SELECT app_id, config_ FROM brainid_open_api_integration_config")
            .fetch_all(&mut *tx)
            .await?;
    let mut disabled_apps = HashSet::new();
    for (app_id, config) in configs {
        if let Ok(config) = serde_json::from_str::<IntegrationConfig>(&config)
            && !config.webhook_enabled
        {
            disabled_apps.insert(app_id);
        }
    }
    let mut delivered = 0usize;
    let mut cursor = (last_time, last_id);
    for (audit_id, audit_code, content, targets, create_time) in rows {
        let Some(event) = EventType::from_code(&audit_code) else {
            continue;
        };
        let Some(webhook_type) = audit_event_mapping(event) else {
            continue;
        };
        let targets_value = targets
            .as_deref()
            .and_then(|value| serde_json::from_str::<Value>(value).ok())
            .unwrap_or_else(|| json!(targets));
        let payload = json!({
            "id": audit_id,
            "type": webhook_type,
            "createdAt": create_time.and_utc().to_rfc3339(),
            "data": {
                "auditEventType": audit_code,
                "content": content,
                "targets": targets_value
            }
        })
        .to_string();
        for (subscription_id, app_id, event_types) in &subscriptions {
            if disabled_apps.contains(app_id) {
                continue;
            }
            if !matches_event(&parse_event_types(event_types), webhook_type) {
                continue;
            }
            let delivery_id = uuid::Uuid::new_v4().to_string();
            sqlx::query(
                "INSERT INTO brainid_open_api_webhook_delivery (id_, subscription_id, app_id, event_type, payload, status, attempts, next_attempt_time, create_time, update_time) VALUES ($1, $2, $3, $4, $5, 'pending', 0, LOCALTIMESTAMP, LOCALTIMESTAMP, LOCALTIMESTAMP)",
            )
            .bind(&delivery_id)
            .bind(subscription_id)
            .bind(app_id)
            .bind(webhook_type)
            .bind(&payload)
            .execute(&mut *tx)
            .await?;
            delivered += 1;
        }
        cursor = (create_time, audit_id);
    }
    sqlx::query(
        "UPDATE brainid_open_api_webhook_cursor SET last_time = $1, last_id = $2, update_time = LOCALTIMESTAMP WHERE name_ = 'audit'",
    )
    .bind(cursor.0)
    .bind(&cursor.1)
    .execute(&mut *tx)
    .await?;
    tx.commit().await?;
    Ok(delivered)
}

fn signature(timestamp: i64, payload: &str, secret: &str) -> Option<String> {
    let mut mac = HmacSha256::new_from_slice(secret.as_bytes()).ok()?;
    mac.update(format!("{timestamp}.{payload}").as_bytes());
    Some(format!(
        "sha256={}",
        hex::encode(mac.finalize().into_bytes())
    ))
}

fn retry_backoff(attempts: i32) -> i64 {
    let exponent = attempts.saturating_sub(1).clamp(0, 7) as u32;
    (30_i64 * (1_i64 << exponent)).min(3600)
}

async fn mark_delivery_failed(
    pool: &PgPool,
    id: &str,
    attempts: i32,
    response_status: Option<i32>,
    last_error: &str,
) -> Result<(), sqlx::Error> {
    let attempts = attempts + 1;
    let status = if attempts >= 8 { "failed" } else { "pending" };
    let backoff = retry_backoff(attempts);
    let error = last_error.chars().take(1000).collect::<String>();
    sqlx::query(
        "UPDATE brainid_open_api_webhook_delivery SET status = $2, attempts = $3, next_attempt_time = LOCALTIMESTAMP + make_interval(secs => $4::double precision), last_attempt_time = LOCALTIMESTAMP, response_status = $5, last_error = $6, update_time = LOCALTIMESTAMP WHERE id_ = $1",
    )
    .bind(id)
    .bind(status)
    .bind(attempts)
    .bind(backoff as f64)
    .bind(response_status)
    .bind(error)
    .execute(pool)
    .await?;
    Ok(())
}

pub async fn process_deliveries(
    pool: &PgPool,
    http: &reqwest::Client,
) -> Result<usize, sqlx::Error> {
    sqlx::query(
        "UPDATE brainid_open_api_webhook_delivery SET status = 'pending', next_attempt_time = LOCALTIMESTAMP, update_time = LOCALTIMESTAMP WHERE status = 'processing' AND update_time < LOCALTIMESTAMP - INTERVAL '5 minutes'",
    )
    .execute(pool)
    .await?;
    let rows: Vec<(String, String, String, String, i32)> = sqlx::query_as(
        "UPDATE brainid_open_api_webhook_delivery SET status = 'processing', update_time = LOCALTIMESTAMP WHERE id_ IN (SELECT id_ FROM brainid_open_api_webhook_delivery WHERE status = 'pending' AND next_attempt_time <= LOCALTIMESTAMP ORDER BY next_attempt_time LIMIT 20 FOR UPDATE SKIP LOCKED) RETURNING id_, subscription_id, event_type, payload, attempts",
    )
    .fetch_all(pool)
    .await?;
    let mut processed = 0usize;
    for (delivery_id, subscription_id, event_type, payload, attempts) in rows {
        let subscription: Option<(String, String, bool, bool)> = sqlx::query_as(
            "SELECT url_, secret_, is_enabled, COALESCE(is_deleted, FALSE) FROM brainid_open_api_webhook_subscription WHERE id_ = $1",
        )
        .bind(&subscription_id)
        .fetch_optional(pool)
        .await?;
        let Some((url, encrypted, enabled, deleted)) = subscription else {
            let _ =
                mark_delivery_failed(pool, &delivery_id, attempts, None, "subscription not found")
                    .await;
            processed += 1;
            continue;
        };
        if !enabled || deleted {
            let _ =
                mark_delivery_failed(pool, &delivery_id, attempts, None, "subscription disabled")
                    .await;
            processed += 1;
            continue;
        }
        let Ok(secret) = decrypt_secret(pool, &encrypted).await else {
            let _ = mark_delivery_failed(pool, &delivery_id, attempts, None, "secret unavailable")
                .await;
            processed += 1;
            continue;
        };
        if secret.is_empty() {
            let _ = mark_delivery_failed(pool, &delivery_id, attempts, None, "secret unavailable")
                .await;
            processed += 1;
            continue;
        }
        let timestamp = Utc::now().timestamp();
        let Some(signature) = signature(timestamp, &payload, &secret) else {
            let _ =
                mark_delivery_failed(pool, &delivery_id, attempts, None, "signature unavailable")
                    .await;
            processed += 1;
            continue;
        };
        let result = http
            .post(&url)
            .header(header::CONTENT_TYPE, "application/json")
            .header("X-BrainID-Event", &event_type)
            .header("X-BrainID-Delivery", &delivery_id)
            .header("X-BrainID-Timestamp", timestamp.to_string())
            .header("X-BrainID-Signature", signature)
            .body(payload)
            .timeout(std::time::Duration::from_secs(10))
            .send()
            .await;
        match result {
            Ok(response) => {
                let status = response.status();
                let attempts = attempts + 1;
                if status.is_success() {
                    sqlx::query(
                        "UPDATE brainid_open_api_webhook_delivery SET status = 'success', attempts = $2, last_attempt_time = LOCALTIMESTAMP, delivered_time = LOCALTIMESTAMP, response_status = $3, last_error = NULL, update_time = LOCALTIMESTAMP WHERE id_ = $1",
                    )
                    .bind(&delivery_id)
                    .bind(attempts)
                    .bind(status.as_u16() as i32)
                    .execute(pool)
                    .await?;
                } else {
                    mark_delivery_failed(
                        pool,
                        &delivery_id,
                        attempts - 1,
                        Some(status.as_u16() as i32),
                        &format!("http status {}", status.as_u16()),
                    )
                    .await?;
                }
            }
            Err(error) => {
                mark_delivery_failed(pool, &delivery_id, attempts, None, &error.to_string())
                    .await?;
            }
        }
        processed += 1;
    }
    Ok(processed)
}

fn is_same_webhook_origin(origin: &Url, target: &Url) -> bool {
    origin.scheme() == target.scheme()
        && origin.host_str() == target.host_str()
        && origin.port_or_known_default() == target.port_or_known_default()
}

fn build_webhook_http_client() -> reqwest::Client {
    reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(10))
        .redirect(reqwest::redirect::Policy::custom(|attempt| {
            if attempt.previous().len() >= 5 {
                return attempt.stop();
            }
            if validate_webhook_url(attempt.url().as_str()).is_err() {
                return attempt.stop();
            }
            if let Some(origin) = attempt.previous().first()
                && !is_same_webhook_origin(origin, attempt.url())
            {
                return attempt.stop();
            }
            attempt.follow()
        }))
        .build()
        .expect("webhook http client")
}

pub async fn run_worker(pool: PgPool) {
    let http = build_webhook_http_client();
    let mut interval = tokio::time::interval(std::time::Duration::from_secs(2));
    loop {
        interval.tick().await;
        if let Err(error) = poll_audit_events(&pool).await {
            tracing::error!(%error, "{}", Messages::get0("log.open_api.integration.worker_failed"));
        }
        if let Err(error) = process_deliveries(&pool, &http).await {
            tracing::error!(%error, "{}", Messages::get0("log.open_api.integration.worker_failed"));
        }
    }
}

#[derive(Debug, Clone)]
struct ScimFilter {
    attribute: String,
    operator: String,
    value: String,
}

fn scim_error(status: u16, detail: &str) -> Response {
    let status_code =
        axum::http::StatusCode::from_u16(status).unwrap_or(axum::http::StatusCode::BAD_REQUEST);
    let mut response = web::json_response(&json!({
        "schemas": [SCIM_ERROR_SCHEMA],
        "status": status.to_string(),
        "detail": detail
    }));
    *response.status_mut() = status_code;
    response
}

fn parse_scim_filter(raw: Option<&str>, allowed: &[&str]) -> Result<Option<ScimFilter>, Response> {
    let Some(raw) = raw.map(str::trim).filter(|value| !value.is_empty()) else {
        return Ok(None);
    };
    let parts: Vec<&str> = raw.split_whitespace().collect();
    if parts.len() != 3 {
        return Err(scim_error(400, "invalidFilter"));
    }
    let attribute = parts[0];
    if !allowed.contains(&attribute) {
        return Err(scim_error(400, "invalidFilter"));
    }
    let operator = parts[1].to_ascii_lowercase();
    if !matches!(operator.as_str(), "eq" | "gt" | "ge") {
        return Err(scim_error(400, "invalidFilter"));
    }
    let value = parts[2].trim_matches('"').to_string();
    Ok(Some(ScimFilter {
        attribute: attribute.to_string(),
        operator,
        value,
    }))
}

fn parse_time_value(value: &str) -> Result<NaiveDateTime, Response> {
    if let Ok(parsed) = DateTime::parse_from_rfc3339(value) {
        return Ok(parsed.with_timezone(&chrono::Local).naive_local());
    }
    for format in ["%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S"] {
        if let Ok(parsed) = NaiveDateTime::parse_from_str(value, format) {
            return Ok(parsed);
        }
    }
    Err(scim_error(400, "invalidFilter"))
}

fn push_time_filter(
    builder: &mut QueryBuilder<'_, Postgres>,
    column: &str,
    operator: &str,
    time: NaiveDateTime,
) {
    builder.push(" AND ").push(column);
    builder.push(match operator {
        "gt" => " > ",
        "ge" => " >= ",
        _ => " = ",
    });
    builder.push_bind(time);
}

fn push_user_filter(
    builder: &mut QueryBuilder<'_, Postgres>,
    filter: &Option<ScimFilter>,
) -> Result<(), Response> {
    let Some(filter) = filter else {
        return Ok(());
    };
    match filter.attribute.as_str() {
        "userName" => {
            if filter.operator != "eq" {
                return Err(scim_error(400, "invalidFilter"));
            }
            builder.push(" AND LOWER(username_) = LOWER(");
            builder.push_bind(filter.value.clone());
            builder.push(")");
        }
        "externalId" => {
            if filter.operator != "eq" {
                return Err(scim_error(400, "invalidFilter"));
            }
            builder.push(" AND external_id = ");
            builder.push_bind(filter.value.clone());
        }
        "meta.lastModified" => {
            let time = parse_time_value(&filter.value)?;
            push_time_filter(builder, "update_time", &filter.operator, time);
        }
        _ => return Err(scim_error(400, "invalidFilter")),
    }
    Ok(())
}

fn format_scim_time(value: Option<NaiveDateTime>) -> Option<String> {
    value.map(|value| value.and_utc().to_rfc3339_opts(SecondsFormat::Secs, true))
}

fn user_scim_resource(base: &str, row: ScimUserRow) -> Value {
    let (
        id,
        username,
        external_id,
        full_name,
        nick_name,
        email,
        phone,
        status,
        create_time,
        update_time,
    ) = row;
    let active = status.as_deref() != Some("disabled");
    let display_name = full_name
        .clone()
        .or_else(|| nick_name.clone())
        .or_else(|| username.clone());
    json!({
        "schemas": [SCIM_USER_SCHEMA],
        "id": id,
        "externalId": external_id,
        "userName": username.clone().unwrap_or_default(),
        "displayName": display_name,
        "name": {
            "formatted": full_name,
            "givenName": nick_name
        },
        "emails": email.map(|value| vec![json!({ "value": value, "primary": true })]).unwrap_or_default(),
        "phoneNumbers": phone.map(|value| vec![json!({ "value": value, "primary": true })]).unwrap_or_default(),
        "active": active,
        "meta": {
            "resourceType": "User",
            "created": format_scim_time(create_time),
            "lastModified": format_scim_time(update_time.or(create_time)),
            "location": format!("{base}/Users/{id}")
        }
    })
}

const USER_SCIM_COLUMNS: &str = "id_, username_, external_id, full_name, nick_name, email_, phone_, status_, create_time, update_time";
const GROUP_SCIM_COLUMNS: &str = "id_, name_, code_, group_type, is_enabled, (SELECT COUNT(*) FROM brainid_user_group_member m WHERE m.group_id = brainid_user_group.id_ AND (m.is_deleted IS NULL OR m.is_deleted = FALSE)) AS member_count, last_refresh_time, create_time, update_time";

pub async fn scim_users(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match load_config(&state, &app_id).await {
        Ok(config) if config.scim_enabled => {}
        Ok(_) => return forbidden("error.open_api.integration.scim_disabled"),
        Err(error) => return db_error(error),
    }
    let filter = match parse_scim_filter(
        query.get("filter").map(String::as_str),
        &["userName", "externalId", "meta.lastModified"],
    ) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let start_index = query
        .get("startIndex")
        .and_then(|value| value.parse::<i64>().ok())
        .filter(|value| *value >= 1)
        .unwrap_or(1);
    let count = query
        .get("count")
        .and_then(|value| value.parse::<i64>().ok())
        .map(|value| value.clamp(0, 200))
        .unwrap_or(100);
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Err(response) = push_user_filter(&mut count_builder, &filter) {
        return response;
    }
    let total: i64 = match count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let offset = (start_index - 1).saturating_mul(count);
    let mut builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {USER_SCIM_COLUMNS} FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    if let Err(response) = push_user_filter(&mut builder, &filter) {
        return response;
    }
    builder.push(" ORDER BY update_time NULLS LAST, id_ LIMIT ");
    builder.push_bind(count);
    builder.push(" OFFSET ");
    builder.push_bind(offset);
    let rows: Vec<ScimUserRow> = match builder.build_query_as().fetch_all(&state.pool).await {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let base = scim_base_url();
    let resources: Vec<Value> = rows
        .into_iter()
        .map(|row| user_scim_resource(&base, row))
        .collect();
    web::json_response(&json!({
        "schemas": [SCIM_LIST_SCHEMA],
        "totalResults": total,
        "startIndex": start_index,
        "itemsPerPage": resources.len(),
        "Resources": resources
    }))
}

pub async fn scim_user(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match load_config(&state, &app_id).await {
        Ok(config) if config.scim_enabled => {}
        Ok(_) => return forbidden("error.open_api.integration.scim_disabled"),
        Err(error) => return db_error(error),
    }
    let row: Option<ScimUserRow> = match sqlx::query_as(&format!("SELECT {USER_SCIM_COLUMNS} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"))
        .bind(&id)
        .fetch_optional(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let Some(row) = row else {
        return scim_error(404, "Resource not found");
    };
    web::json_response(&user_scim_resource(&scim_base_url(), row))
}

fn push_group_filter(
    builder: &mut QueryBuilder<'_, Postgres>,
    filter: &Option<ScimFilter>,
) -> Result<(), Response> {
    let Some(filter) = filter else {
        return Ok(());
    };
    match filter.attribute.as_str() {
        "displayName" => {
            if filter.operator != "eq" {
                return Err(scim_error(400, "invalidFilter"));
            }
            builder.push(" AND LOWER(name_) = LOWER(");
            builder.push_bind(filter.value.clone());
            builder.push(")");
        }
        "meta.lastModified" => {
            let time = parse_time_value(&filter.value)?;
            push_time_filter(builder, "update_time", &filter.operator, time);
        }
        _ => return Err(scim_error(400, "invalidFilter")),
    }
    Ok(())
}

type ScimGroupRow = (
    String,
    Option<String>,
    Option<String>,
    String,
    bool,
    i64,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
    Option<NaiveDateTime>,
);

fn group_members_map(rows: Vec<(String, String)>) -> HashMap<String, Vec<String>> {
    let mut map: HashMap<String, Vec<String>> = HashMap::new();
    for (group_id, user_id) in rows {
        map.entry(group_id).or_default().push(user_id);
    }
    map
}

fn group_scim_resource(base: &str, row: ScimGroupRow, members: &[String]) -> Value {
    let (
        id,
        name,
        code,
        group_type,
        enabled,
        member_count,
        last_refresh_time,
        create_time,
        update_time,
    ) = row;
    let member_values: Vec<Value> = members
        .iter()
        .map(|user_id| json!({ "value": user_id }))
        .collect();
    json!({
        "schemas": [SCIM_GROUP_SCHEMA],
        "id": id,
        "displayName": name,
        "externalId": code,
        "members": member_values,
        "active": enabled,
        "groupType": group_type,
        "memberCount": member_count,
        "meta": {
            "resourceType": "Group",
            "created": format_scim_time(create_time),
            "lastModified": format_scim_time(update_time.or(last_refresh_time).or(create_time)),
            "location": format!("{base}/Groups/{id}")
        }
    })
}

pub async fn scim_groups(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match load_config(&state, &app_id).await {
        Ok(config) if config.scim_enabled => {}
        Ok(_) => return forbidden("error.open_api.integration.scim_disabled"),
        Err(error) => return db_error(error),
    }
    let filter = match parse_scim_filter(
        query.get("filter").map(String::as_str),
        &["displayName", "meta.lastModified"],
    ) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let start_index = query
        .get("startIndex")
        .and_then(|value| value.parse::<i64>().ok())
        .filter(|value| *value >= 1)
        .unwrap_or(1);
    let count = query
        .get("count")
        .and_then(|value| value.parse::<i64>().ok())
        .map(|value| value.clamp(0, 200))
        .unwrap_or(100);
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Err(response) = push_group_filter(&mut count_builder, &filter) {
        return response;
    }
    let total: i64 = match count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let offset = (start_index - 1).saturating_mul(count);
    let mut builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {GROUP_SCIM_COLUMNS} FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    if let Err(response) = push_group_filter(&mut builder, &filter) {
        return response;
    }
    builder.push(" ORDER BY update_time NULLS LAST, id_ LIMIT ");
    builder.push_bind(count);
    builder.push(" OFFSET ");
    builder.push_bind(offset);
    let rows: Vec<ScimGroupRow> = match builder.build_query_as().fetch_all(&state.pool).await {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let ids: Vec<String> = rows.iter().map(|row| row.0.clone()).collect();
    let members: Vec<(String, String)> = if ids.is_empty() {
        Vec::new()
    } else {
        match sqlx::query_as("SELECT group_id, user_id FROM brainid_user_group_member WHERE group_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY user_id")
            .bind(&ids)
            .fetch_all(&state.pool)
            .await
        {
            Ok(value) => value,
            Err(error) => return db_error(error),
        }
    };
    let members = group_members_map(members);
    let base = scim_base_url();
    let resources: Vec<Value> = rows
        .into_iter()
        .map(|row| {
            let group_members = members.get(&row.0).cloned().unwrap_or_default();
            group_scim_resource(&base, row, &group_members)
        })
        .collect();
    web::json_response(&json!({
        "schemas": [SCIM_LIST_SCHEMA],
        "totalResults": total,
        "startIndex": start_index,
        "itemsPerPage": resources.len(),
        "Resources": resources
    }))
}

pub async fn scim_group(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(id): Path<String>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match load_config(&state, &app_id).await {
        Ok(config) if config.scim_enabled => {}
        Ok(_) => return forbidden("error.open_api.integration.scim_disabled"),
        Err(error) => return db_error(error),
    }
    let row: Option<ScimGroupRow> = match sqlx::query_as(&format!("SELECT {GROUP_SCIM_COLUMNS} FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"))
        .bind(&id)
        .fetch_optional(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let Some(row) = row else {
        return scim_error(404, "Resource not found");
    };
    let members: Vec<(String, String)> = match sqlx::query_as("SELECT group_id, user_id FROM brainid_user_group_member WHERE group_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY user_id")
        .bind(&id)
        .fetch_all(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let member_ids: Vec<String> = members.into_iter().map(|(_, user_id)| user_id).collect();
    web::json_response(&group_scim_resource(&scim_base_url(), row, &member_ids))
}

pub async fn scim_service_provider_config(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    match load_config(&state, &app_id).await {
        Ok(config) if config.scim_enabled => {}
        Ok(_) => return forbidden("error.open_api.integration.scim_disabled"),
        Err(error) => return db_error(error),
    }
    web::json_response(&json!({
        "schemas": ["urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig"],
        "patch": { "supported": false },
        "bulk": { "supported": false, "maxOperations": 0, "maxPayloadSize": 0 },
        "filter": { "supported": true, "maxResults": 200 },
        "changePassword": { "supported": false },
        "sort": { "supported": false },
        "etag": { "supported": false },
        "authenticationSchemes": [
            { "type": "oauthbearertoken", "name": "OAuth Bearer Token", "description": "BrainID Open API application access token" }
        ]
    }))
}

fn parse_export_time(value: Option<&String>) -> Result<Option<NaiveDateTime>, Response> {
    let Some(value) = value
        .map(String::as_str)
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return Ok(None);
    };
    if let Ok(parsed) = DateTime::parse_from_rfc3339(value) {
        return Ok(Some(parsed.with_timezone(&chrono::Local).naive_local()));
    }
    for format in ["%Y-%m-%d %H:%M:%S", "%Y-%m-%dT%H:%M:%S"] {
        if let Ok(parsed) = NaiveDateTime::parse_from_str(value, format) {
            return Ok(Some(parsed));
        }
    }
    Err(bad_request(
        "error.open_api.integration.invalid_updated_since",
    ))
}

pub async fn export_resource(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    Path(resource): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> Response {
    let app_id = match app_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let config = match load_config(&state, &app_id).await {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    if !config.export_enabled {
        return forbidden("error.open_api.integration.export_disabled");
    }
    if !EXPORT_RESOURCES.contains(&resource.as_str()) {
        return not_found("error.open_api.integration.invalid_resource");
    }
    let updated_since = match parse_export_time(query.get("updatedSince")) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let limit = query
        .get("limit")
        .and_then(|value| value.parse::<i64>().ok())
        .map(|value| value.clamp(1, 500))
        .unwrap_or(100);
    let offset = query
        .get("offset")
        .and_then(|value| value.parse::<i64>().ok())
        .filter(|value| *value >= 0)
        .unwrap_or(0);
    let total: i64 = match sqlx::query_scalar(&format!("SELECT COUNT(*) FROM brainid_{resource} WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND ($1::timestamp IS NULL OR update_time > $1)"))
        .bind(updated_since)
        .fetch_one(&state.pool)
        .await
    {
        Ok(value) => value,
        Err(error) => return db_error(error),
    };
    let items: Vec<Value> = match resource.as_str() {
        "users" => {
            let rows: Vec<ScimUserRow> = match sqlx::query_as(
                "SELECT id_, username_, external_id, full_name, nick_name, email_, phone_, status_, create_time, update_time FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND ($1::timestamp IS NULL OR update_time > $1) ORDER BY update_time NULLS LAST, id_ LIMIT $2 OFFSET $3",
            )
            .bind(updated_since)
            .bind(limit)
            .bind(offset)
            .fetch_all(&state.pool)
            .await
            {
                Ok(value) => value,
                Err(error) => return db_error(error),
            };
            rows.into_iter()
                .map(
                    |(
                        id,
                        username,
                        external_id,
                        full_name,
                        nick_name,
                        email,
                        phone,
                        status,
                        create_time,
                        update_time,
                    )| {
                        json!({
                            "id": id,
                            "username": username,
                            "externalId": external_id,
                            "fullName": full_name,
                            "nickName": nick_name,
                            "email": email,
                            "phone": phone,
                            "status": status,
                            "createTime": create_time,
                            "updateTime": update_time
                        })
                    },
                )
                .collect()
        }
        "organizations" => {
            let rows: Vec<ExportOrganizationRow> = match sqlx::query_as(
                "SELECT id_, name_::text, code_::text, parent_id, path_, external_id, type_, is_enabled, create_time, update_time FROM brainid_organization WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND ($1::timestamp IS NULL OR update_time > $1) ORDER BY update_time NULLS LAST, id_ LIMIT $2 OFFSET $3",
            )
            .bind(updated_since)
            .bind(limit)
            .bind(offset)
            .fetch_all(&state.pool)
            .await
            {
                Ok(value) => value,
                Err(error) => return db_error(error),
            };
            rows.into_iter()
                .map(
                    |(
                        id,
                        name,
                        code,
                        parent_id,
                        path,
                        external_id,
                        organization_type,
                        enabled,
                        create_time,
                        update_time,
                    )| {
                        json!({
                            "id": id,
                            "name": name,
                            "code": code,
                            "parentId": parent_id,
                            "path": path,
                            "externalId": external_id,
                            "type": organization_type,
                            "enabled": enabled,
                            "createTime": create_time,
                            "updateTime": update_time
                        })
                    },
                )
                .collect()
        }
        _ => {
            let rows: Vec<ScimGroupRow> = match sqlx::query_as(&format!("SELECT {GROUP_SCIM_COLUMNS} FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND ($1::timestamp IS NULL OR update_time > $1) ORDER BY update_time NULLS LAST, id_ LIMIT $2 OFFSET $3"))
                .bind(updated_since)
                .bind(limit)
                .bind(offset)
                .fetch_all(&state.pool)
                .await
            {
                Ok(value) => value,
                Err(error) => return db_error(error),
            };
            rows.into_iter()
                .map(
                    |(
                        id,
                        name,
                        code,
                        group_type,
                        enabled,
                        member_count,
                        last_refresh_time,
                        create_time,
                        update_time,
                    )| {
                        json!({
                            "id": id,
                            "name": name,
                            "code": code,
                            "groupType": group_type,
                            "enabled": enabled,
                            "memberCount": member_count,
                            "lastRefreshTime": last_refresh_time,
                            "createTime": create_time,
                            "updateTime": update_time
                        })
                    },
                )
                .collect()
        }
    };
    let returned = items.len() as i64;
    web::json_response(&ApiRestResult::ok(json!({
        "resource": resource,
        "items": items,
        "total": total,
        "offset": offset,
        "limit": limit,
        "hasMore": offset + returned < total,
        "exportedAt": Utc::now().to_rfc3339()
    })))
}

pub fn spawn_worker(pool: PgPool) {
    tokio::spawn(run_worker(pool));
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_webhook_destinations() {
        assert!(validate_webhook_url("https://hooks.example.com/brainid").is_ok());
        assert!(validate_webhook_url("http://localhost:8080/hook").is_ok());
        assert!(validate_webhook_url("http://127.0.0.1:8080/hook").is_ok());
        assert!(validate_webhook_url("http://hooks.example.com/brainid").is_err());
        assert!(validate_webhook_url("https://user:pass@hooks.example.com").is_err());
    }

    #[test]
    fn normalizes_webhook_event_types() {
        assert_eq!(normalize_event_types(None).unwrap(), vec!["*".to_string()]);
        assert_eq!(
            normalize_event_types(Some(vec![
                "user.created".to_string(),
                "user.created".to_string()
            ]))
            .unwrap(),
            vec!["user.created".to_string()]
        );
        assert!(normalize_event_types(Some(vec!["user.unknown".to_string()])).is_err());
    }

    #[test]
    fn parses_scim_filters_and_events() {
        let filter = parse_scim_filter(
            Some("userName eq \"alice\""),
            &["userName", "externalId", "meta.lastModified"],
        )
        .unwrap()
        .unwrap();
        assert_eq!(filter.attribute, "userName");
        assert_eq!(filter.operator, "eq");
        assert_eq!(filter.value, "alice");
        assert!(parse_scim_filter(Some("unknown eq \"x\""), &["userName"]).is_err());
        assert_eq!(
            audit_event_mapping(EventType::CreateUser),
            Some("user.created")
        );
        assert_eq!(
            audit_event_mapping(EventType::AddUserGroupMember),
            Some("user_group.member_added")
        );
        assert_eq!(
            audit_event_mapping(EventType::DeleteOrg),
            Some("organization.deleted")
        );
    }

    #[test]
    fn signs_webhook_payloads() {
        let first = signature(1700000000, "{\"type\":\"user.created\"}", "secret").unwrap();
        let second = signature(1700000000, "{\"type\":\"user.created\"}", "secret").unwrap();
        assert_eq!(first, second);
        assert!(first.starts_with("sha256="));
    }

    use std::sync::Arc;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use tokio::io::{AsyncReadExt, AsyncWriteExt};

    type CapturedRequests = Arc<std::sync::Mutex<Vec<(String, String, String)>>>;

    async fn spawn_stub_server<F>(
        handler: F,
    ) -> (
        std::net::SocketAddr,
        Arc<AtomicUsize>,
        CapturedRequests,
        tokio::task::JoinHandle<()>,
    )
    where
        F: Fn(&str) -> String + Send + Sync + 'static,
    {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0")
            .await
            .expect("bind stub listener");
        let addr = listener.local_addr().expect("stub addr");
        let count = Arc::new(AtomicUsize::new(0));
        let requests: CapturedRequests = Arc::new(std::sync::Mutex::new(Vec::new()));
        let server_count = count.clone();
        let server_requests = requests.clone();
        let handler = Arc::new(handler);

        let task = tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    break;
                };
                let count = server_count.clone();
                let requests = server_requests.clone();
                let handler = handler.clone();
                tokio::spawn(async move {
                    handle_stub_connection(stream, &count, &requests, &*handler).await;
                });
            }
        });

        (addr, count, requests, task)
    }

    async fn handle_stub_connection(
        mut stream: tokio::net::TcpStream,
        count: &AtomicUsize,
        requests: &CapturedRequests,
        handler: &(dyn Fn(&str) -> String + Send + Sync),
    ) {
        let mut buf = Vec::new();
        let mut chunk = [0u8; 1024];
        let header_end = loop {
            if let Some(pos) = buf.windows(4).position(|window| window == b"\r\n\r\n") {
                break pos + 4;
            }
            let read = stream.read(&mut chunk).await.unwrap_or(0);
            if read == 0 {
                break buf.len();
            }
            buf.extend_from_slice(&chunk[..read]);
        };
        let headers = String::from_utf8_lossy(&buf[..header_end]).to_string();
        let path = headers
            .lines()
            .next()
            .and_then(|line| line.split_whitespace().nth(1))
            .unwrap_or_default()
            .to_string();
        let signature = headers
            .lines()
            .find_map(|line| {
                let (name, value) = line.split_once(':')?;
                name.eq_ignore_ascii_case("x-brainid-signature")
                    .then(|| value.trim().to_string())
            })
            .unwrap_or_default();
        let content_length = headers
            .lines()
            .find_map(|line| {
                let (name, value) = line.split_once(':')?;
                if name.eq_ignore_ascii_case("content-length") {
                    value.trim().parse::<usize>().ok()
                } else {
                    None
                }
            })
            .unwrap_or(0);
        while buf.len() < header_end + content_length {
            let read = stream.read(&mut chunk).await.unwrap_or(0);
            if read == 0 {
                break;
            }
            buf.extend_from_slice(&chunk[..read]);
        }
        let body_end = (header_end + content_length).min(buf.len());
        let body = String::from_utf8_lossy(&buf[header_end..body_end]).to_string();

        count.fetch_add(1, Ordering::SeqCst);
        requests
            .lock()
            .unwrap()
            .push((path.clone(), signature, body));

        let response = handler(&path);
        let _ = stream.write_all(response.as_bytes()).await;
        let _ = stream.shutdown().await;
    }

    fn redirect_response(location: &str) -> String {
        format!(
            "HTTP/1.1 307 Temporary Redirect\r\nLocation: {location}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        )
    }

    const OK_RESPONSE: &str = "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok";

    #[tokio::test]
    async fn webhook_client_blocks_cross_port_redirect_without_leaking_payload_or_signature() {
        let (sink_addr, sink_count, sink_requests, sink_task) =
            spawn_stub_server(|_| OK_RESPONSE.to_string()).await;
        let location = format!("http://127.0.0.1:{}/sink", sink_addr.port());
        let expected_location = location.clone();
        let (start_addr, start_count, start_requests, start_task) =
            spawn_stub_server(move |_| redirect_response(&location)).await;

        let client = build_webhook_http_client();
        let response = tokio::time::timeout(
            std::time::Duration::from_secs(5),
            client
                .post(format!("http://127.0.0.1:{}/start", start_addr.port()))
                .header("X-BrainID-Signature", "sha256=top-secret-signature")
                .body("sensitive-payload")
                .send(),
        )
        .await
        .expect("redirect response without hanging")
        .expect("http response");

        let status = response.status();
        let location_header = response
            .headers()
            .get(header::LOCATION)
            .and_then(|value| value.to_str().ok())
            .map(str::to_string);

        start_task.abort();
        sink_task.abort();

        assert_eq!(status, reqwest::StatusCode::TEMPORARY_REDIRECT);
        assert_eq!(location_header.as_deref(), Some(expected_location.as_str()));
        assert_eq!(start_count.load(Ordering::SeqCst), 1);
        assert_eq!(
            start_requests.lock().unwrap()[0].2,
            "sensitive-payload".to_string()
        );
        assert_eq!(
            sink_count.load(Ordering::SeqCst),
            0,
            "cross-port redirect target must never receive the request"
        );
        assert!(sink_requests.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn webhook_client_blocks_redirect_to_non_local_http_url() {
        let (start_addr, start_count, _start_requests, start_task) =
            spawn_stub_server(|_| redirect_response("http://169.254.169.254/latest/meta-data"))
                .await;

        let client = build_webhook_http_client();
        let response = tokio::time::timeout(
            std::time::Duration::from_secs(2),
            client
                .post(format!("http://127.0.0.1:{}/start", start_addr.port()))
                .header("X-BrainID-Signature", "sha256=top-secret-signature")
                .body("sensitive-payload")
                .send(),
        )
        .await
        .expect("non-local redirect must stop immediately")
        .expect("http response");

        start_task.abort();

        assert_eq!(response.status(), reqwest::StatusCode::TEMPORARY_REDIRECT);
        assert_eq!(start_count.load(Ordering::SeqCst), 1);
    }

    #[tokio::test]
    async fn webhook_client_follows_same_origin_redirect_preserving_body_and_signature() {
        let (addr, count, requests, task) = spawn_stub_server(|path| {
            if path == "/a" {
                redirect_response("/b")
            } else {
                OK_RESPONSE.to_string()
            }
        })
        .await;

        let client = build_webhook_http_client();
        let response = client
            .post(format!("http://127.0.0.1:{}/a", addr.port()))
            .header("X-BrainID-Signature", "sha256=expected-signature")
            .body("webhook-payload")
            .send()
            .await
            .expect("same-origin redirect should complete");

        let status = response.status();
        task.abort();

        assert_eq!(status, reqwest::StatusCode::OK);
        assert_eq!(count.load(Ordering::SeqCst), 2);
        let captured = requests.lock().unwrap();
        assert_eq!(captured.len(), 2);
        assert_eq!(captured[0].0, "/a");
        assert_eq!(captured[1].0, "/b");
        assert_eq!(captured[1].1, "sha256=expected-signature");
        assert_eq!(captured[1].2, "webhook-payload");
    }
}
