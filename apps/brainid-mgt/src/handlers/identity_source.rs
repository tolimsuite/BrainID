use std::collections::HashMap;

use axum::body::Bytes;
use axum::extract::{Extension, Path, Query, RawQuery, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::constant::synchronizer_constants::EVENT_RECEIVE_PATH;
use brainid_communal::entity::identitysource::IdentitySourceEntity;
use brainid_communal::enums::identitysource::IdentitySourceProvider;
use brainid_communal::enums::{SyncStatus, TriggerType};
use brainid_core::web::API_PREFIX;
use brainid_identity_source_all::brainid_identity_source_core::IdentitySourceConfigValidator;
use brainid_identity_source_all::brainid_identity_source_core::event::{
    EventRequest, IdentitySourceEvent, IdentitySourceEventType, IdentitySourceEventUtils,
};
use brainid_identity_source_all::brainid_identity_source_core::exception::identity_source_not_exist_exception;
use brainid_identity_source_all::brainid_identity_source_dingtalk::{
    DingTalkConfig, DingTalkConfigValidator,
};
use brainid_identity_source_all::brainid_identity_source_feishu::{
    FeiShuConfig, FeiShuConfigValidator,
};
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use serde::Deserialize;
use sqlx::postgres::PgRow;
use sqlx::{Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::identitysource::{
    IdentitySourceConfigGetResult, IdentitySourceConfigSaveParam,
    IdentitySourceConfigValidatorParam, IdentitySourceCreateParam, IdentitySourceCreateResult,
    IdentitySourceEventRecordListResult, IdentitySourceGetResult, IdentitySourceListResult,
    IdentitySourceSyncHistoryListResult, IdentitySourceSyncRecordListResult,
    IdentitySourceUpdateParam,
};
use crate::services::wire::{empty_ok_response, ok_response, page_response};
use crate::state::AppState;

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn parse_page(query: &HashMap<String, String>) -> PageModel {
    let mut page = PageModel::default();
    if let Some(value) = query
        .get("current")
        .and_then(|value| value.parse::<i32>().ok())
    {
        page.current = value;
    }
    if let Some(value) = query
        .get("pageSize")
        .and_then(|value| value.parse::<i32>().ok())
    {
        page.page_size = value;
    }
    page
}

fn validate_page(page: &PageModel) -> ApiResult<()> {
    if let Err(violations) = page.validate() {
        let messages: Vec<String> = violations.iter().map(|v| v.message()).collect();
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    Ok(())
}

fn total_pages(total: i64, page_size: i32) -> i32 {
    if page_size <= 0 {
        0
    } else {
        i32::try_from((total + i64::from(page_size) - 1) / i64::from(page_size)).unwrap_or(i32::MAX)
    }
}

pub(crate) fn source_from_row(row: &PgRow) -> Result<IdentitySourceEntity, sqlx::Error> {
    let provider: Option<String> = row.try_get("provider_")?;
    let basic: Option<String> = row.try_get("basic_config")?;
    let strategy: Option<String> = row.try_get("strategy_config")?;
    let job: Option<String> = row.try_get("job_config")?;
    Ok(IdentitySourceEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        provider: provider
            .as_deref()
            .and_then(IdentitySourceProvider::from_code),
        basic_config: basic,
        strategy_config: strategy.and_then(|raw| serde_json::from_str(&raw).ok()),
        job_config: job.and_then(|raw| serde_json::from_str(&raw).ok()),
        enabled: row.try_get("is_enabled")?,
        configured: row.try_get("is_configured")?,
    })
}

pub(crate) const SOURCE_COLUMNS: &str = "id_, name_, code_, provider_, basic_config::text AS basic_config, strategy_config::text AS strategy_config, job_config::text AS job_config, is_enabled, is_configured, create_by, create_time, update_by, update_time, remark_";

async fn load_source(
    pool: &sqlx::PgPool,
    id: &str,
) -> Result<Option<IdentitySourceEntity>, sqlx::Error> {
    let sql = format!(
        "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
    );
    let row = sqlx::query(&sql).bind(id).fetch_optional(pool).await?;
    row.as_ref().map(source_from_row).transpose()
}

async fn publish_event(state: &AppState, event: IdentitySourceEvent) -> ApiResult<()> {
    let payload = serde_json::to_string(&event).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    })?;
    let mut connection = state.redis.clone();
    let _: i64 = redis::cmd("PUBLISH")
        .arg(IdentitySourceEventUtils::IDENTITY_SOURCE_EVENT)
        .arg(payload)
        .query_async(&mut connection)
        .await
        .map_err(|error| {
            tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.identity_source.event_publish_failed"));
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
    Ok(())
}

async fn publish_register(state: &AppState, id: &str) -> ApiResult<()> {
    publish_event(
        state,
        IdentitySourceEvent::new(id, IdentitySourceEventType::Register),
    )
    .await
}

async fn publish_destroy(state: &AppState, id: &str) -> ApiResult<()> {
    publish_event(
        state,
        IdentitySourceEvent::new(id, IdentitySourceEventType::Destroy),
    )
    .await
}

async fn identity_source_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{}%", name.trim()));
    }
    builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    builder.push_bind(i64::from(page.page_size));
    builder.push(" OFFSET ");
    builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = source_from_row(row)?;
        let provider = entity.provider;
        items.push(IdentitySourceListResult {
            id: entity.base.id.clone(),
            name: entity.name.clone(),
            icon: None,
            desc: provider.map(|value| value.desc()),
            provider: provider.map(|value| value.code_str().to_string()),
            remark: entity.base.remark.clone(),
            enabled: entity.enabled,
        });
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_identity_source WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{}%", name.trim()));
    }
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn identity_source_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(entity) = load_source(&state.pool, &id).await? else {
        return Ok(ok_response(None::<IdentitySourceGetResult>));
    };
    Ok(ok_response(IdentitySourceGetResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        code: entity.code.clone(),
        create_time: entity.base.create_time,
        provider: entity.provider,
        enabled: entity.enabled,
        configured: entity.configured,
        remark: entity.base.remark.clone(),
    }))
}

fn decode_provider_config(
    provider: IdentitySourceProvider,
    config: &serde_json::Map<String, serde_json::Value>,
) -> ApiResult<String> {
    let value = serde_json::Value::Object(config.clone());
    match provider {
        IdentitySourceProvider::Dingtalk => {
            let parsed: DingTalkConfig = serde_json::from_value(value).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.serialize_failed",
                )))
            })?;
            DingTalkConfigValidator::validate_required(&parsed)?;
            serde_json::to_string(&parsed).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.serialize_failed",
                )))
            })
        }
        IdentitySourceProvider::Feishu => {
            let parsed: FeiShuConfig = serde_json::from_value(value).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.serialize_failed",
                )))
            })?;
            FeiShuConfigValidator::validate_required(&parsed)?;
            serde_json::to_string(&parsed).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.serialize_failed",
                )))
            })
        }
    }
}

async fn identity_source_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<IdentitySourceCreateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .name
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.name.required"));
    }
    if param.provider.is_none() {
        messages.push(Messages::get0(
            "validation.mgt.identity_source_provider.required",
        ));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    sqlx::query("INSERT INTO brainid_identity_source (id_, name_, code_, provider_, is_enabled, is_configured, create_by, update_by, is_deleted, remark_, create_time, update_time) VALUES ($1, $2, $3, $4, TRUE, FALSE, $5, $5, FALSE, $6, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(&id)
        .bind(param.name.as_deref())
        .bind(uuid::Uuid::new_v4().simple().to_string())
        .bind(param.provider.map(|value| value.code_str()))
        .bind(&actor)

        .bind(None::<&str>)
        .execute(&state.pool)
        .await?;
    publish_register(&state, &id).await?;
    Ok(ok_response(IdentitySourceCreateResult { id: Some(id) }))
}

async fn identity_source_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<IdentitySourceUpdateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.id.required"));
    }
    if param
        .name
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.name.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let id = param.id.clone().unwrap_or_default();
    let Some(entity) = load_source(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::detailed(
            "identity_source_not_exist",
            Messages::get0("error.identity_source.not_found"),
            500,
        )));
    };
    let remark = param.remark.clone().or(entity.base.remark);
    sqlx::query("UPDATE brainid_identity_source SET name_ = $2, remark_ = $3, update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .bind(param.name.as_deref())
        .bind(remark.as_deref())
        .bind(actor(&identity))
        .execute(&state.pool)
        .await?;
    publish_register(&state, &id).await?;
    Ok(ok_response(true))
}

fn constraint_from_violations(
    violations: Vec<brainid_communal::validation::ValidationViolation>,
) -> BrainIdException {
    crate::services::setting::constraint_violation(
        &violations
            .iter()
            .map(|violation| violation.message())
            .collect::<Vec<_>>(),
    )
}

async fn identity_source_save_config(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<IdentitySourceConfigSaveParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.id.required"));
    }
    if param.basic_config.is_none() {
        messages.push(Messages::get0("validation.mgt.provider_config.required"));
    }
    if param.strategy_config.is_none() {
        messages.push(Messages::get0("validation.mgt.strategy_config.required"));
    }
    if param.job_config.is_none() {
        messages.push(Messages::get0("validation.mgt.job_config.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let id = param.id.clone().unwrap_or_default();
    let Some(entity) = load_source(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::detailed(
            "identity_source_not_exist",
            Messages::get0("error.identity_source.not_found"),
            500,
        )));
    };
    let provider = entity.provider.ok_or_else(|| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.communal.identity_source.provider_not_supported",
        )))
    })?;
    let mut incoming_basic_config = param.basic_config.clone().unwrap_or_default();
    crate::services::identity_source_secrets::preserve_secret_fields(
        Some(provider),
        &mut incoming_basic_config,
        entity.basic_config.as_deref(),
    );
    let decoded_basic_config = decode_provider_config(provider, &incoming_basic_config)?;
    let aes_secret = crate::handlers::db::aes_secret(&state.pool).await?;
    let basic_config = crate::services::identity_source_secrets::encrypt_config_json(
        &decoded_basic_config,
        Some(provider),
        aes_secret.as_deref(),
    )
    .map_err(ApiError)?;
    let strategy = param.strategy_config.clone().unwrap_or_default();
    if let Err(violations) = strategy.validate() {
        return Err(ApiError(constraint_from_violations(violations)));
    }
    let job = param.job_config.clone().unwrap_or_default();
    if let Err(violations) = job.validate() {
        return Err(ApiError(constraint_from_violations(violations)));
    }
    let strategy_json = serde_json::to_string(&strategy).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.serialize_failed",
        )))
    })?;
    let job_json = serde_json::to_string(&job).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.serialize_failed",
        )))
    })?;
    sqlx::query("UPDATE brainid_identity_source SET basic_config = $2::json, strategy_config = $3::json, job_config = $4::json, is_configured = TRUE, update_by = $5, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .bind(&basic_config)
        .bind(&strategy_json)
        .bind(&job_json)
        .bind(actor(&identity))
        .execute(&state.pool)
        .await?;
    publish_register(&state, &id).await?;
    Ok(ok_response(true))
}

fn clean_json(value: &serde_json::Value) -> serde_json::Value {
    match value {
        serde_json::Value::Object(map) => {
            let cleaned = map
                .iter()
                .map(|(key, item)| (key.clone(), clean_json(item)))
                .collect();
            serde_json::Value::Object(cleaned)
        }
        serde_json::Value::Array(items) => {
            serde_json::Value::Array(items.iter().map(clean_json).collect())
        }
        other => other.clone(),
    }
}

async fn identity_source_get_config(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(entity) = load_source(&state.pool, &id).await? else {
        return Ok(ok_response(None::<IdentitySourceConfigGetResult>));
    };
    let server = brainid_core::context::ServerProperties::from_env();
    let callback_url = format!(
        "{}{EVENT_RECEIVE_PATH}/{}",
        server.mgt_public_base_url,
        entity.code.as_deref().unwrap_or_default()
    );
    let mut basic = serde_json::Map::new();
    basic.insert(
        "callbackUrl".to_string(),
        serde_json::Value::String(callback_url),
    );
    let mut has_secret = false;
    if let Some(raw) = entity.basic_config.as_deref() {
        // Read endpoints must not decrypt stored credentials; secret fields are masked and
        // reported through `hasSecret`.
        let stored: serde_json::Value = serde_json::from_str(raw).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.identity_source.parse_failed",
            )))
        })?;
        match entity.provider {
            Some(IdentitySourceProvider::Dingtalk) => {
                if let Ok(parsed) = serde_json::from_value::<DingTalkConfig>(clean_json(&stored))
                    && let Ok(mut value) = serde_json::to_value(&parsed)
                {
                    has_secret = crate::services::identity_source_secrets::mask_secret_fields(
                        entity.provider,
                        &mut value,
                    );
                    if let serde_json::Value::Object(map) = value {
                        basic.extend(map);
                    }
                }
            }
            Some(IdentitySourceProvider::Feishu) => {
                if let Ok(parsed) = serde_json::from_value::<FeiShuConfig>(clean_json(&stored))
                    && let Ok(mut value) = serde_json::to_value(&parsed)
                {
                    has_secret = crate::services::identity_source_secrets::mask_secret_fields(
                        entity.provider,
                        &mut value,
                    );
                    if let serde_json::Value::Object(map) = value {
                        basic.extend(map);
                    }
                }
            }
            None => {}
        }
    }
    Ok(ok_response(IdentitySourceConfigGetResult {
        id: entity.base.id.clone(),
        configured: entity.configured,
        basic_config: Some(serde_json::Value::Object(basic)),
        strategy_config: entity.strategy_config,
        job_config: entity.job_config,
        has_secret: Some(has_secret),
    }))
}

async fn identity_source_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let Some(_entity) = load_source(&state.pool, id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.operation_failed_not_found",
        ))));
    };
    let updated = sqlx::query("UPDATE brainid_identity_source SET is_enabled = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)")
        .bind(id)
        .bind(enabled)
        .bind(actor(identity))
        .execute(&state.pool)
        .await?
        .rows_affected();
    if enabled {
        publish_register(state, id).await?;
    } else {
        publish_destroy(state, id).await?;
    }
    Ok(ok_response(updated > 0))
}

async fn identity_source_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    identity_source_set_status(&state, &id, true, &identity).await
}

async fn identity_source_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    identity_source_set_status(&state, &id, false, &identity).await
}

async fn identity_source_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(_entity) = load_source(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.operation_failed_not_found",
        ))));
    };
    sqlx::query("UPDATE brainid_identity_source SET is_deleted = TRUE, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    publish_destroy(&state, &id).await?;
    Ok(ok_response(true))
}

async fn identity_source_config_validator(
    Json(param): Json<IdentitySourceConfigValidatorParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param.provider.is_none() {
        messages.push(Messages::get0(
            "validation.mgt.identity_source_provider.required",
        ));
    }
    if param.config.is_none() {
        messages.push(Messages::get0("validation.mgt.validation_config.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let value = serde_json::Value::Object(param.config.clone().unwrap_or_default());
    let result = match param.provider.unwrap_or(IdentitySourceProvider::Dingtalk) {
        IdentitySourceProvider::Dingtalk => {
            let parsed: DingTalkConfig = serde_json::from_value(value).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.validate_failed",
                )))
            })?;
            DingTalkConfigValidator::new().validate(&parsed).await?
        }
        IdentitySourceProvider::Feishu => {
            let parsed: FeiShuConfig = serde_json::from_value(value).map_err(|_| {
                ApiError(BrainIdException::new(Messages::get0(
                    "error.mgt.identity_source.validate_failed",
                )))
            })?;
            FeiShuConfigValidator::new().validate(&parsed).await?
        }
    };
    Ok(ok_response(result))
}

fn push_event_filters(builder: &mut QueryBuilder<'_, Postgres>, query: &HashMap<String, String>) {
    if let Some(source_id) = query
        .get("identitySourceId")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND identity_source_id = ")
            .push_bind(source_id.trim().to_string());
    }
    for (name, column) in [
        ("actionType", "action_type"),
        ("objectType", "object_type"),
        ("status", "status_"),
    ] {
        if let Some(value) = query.get(name).filter(|value| !value.trim().is_empty()) {
            builder
                .push(format!(" AND {column} = "))
                .push_bind(value.trim().to_string());
        }
    }
}

async fn identity_source_event_record_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut builder = QueryBuilder::<Postgres>::new(
        "SELECT id_, identity_source_id, action_type, object_id, object_name, object_type, event_time, status_, desc_, create_by, create_time, update_by, update_time, remark_ FROM brainid_identity_source_event_record WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    push_event_filters(&mut builder, &query);
    builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    builder.push_bind(i64::from(page.page_size));
    builder.push(" OFFSET ");
    builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let action: Option<String> = row.try_get("action_type")?;
        let object_type: Option<String> = row.try_get("object_type")?;
        let status: Option<String> = row.try_get("status_")?;
        items.push(IdentitySourceEventRecordListResult {
            id: row.try_get("id_")?,
            action_type: action.as_deref().and_then(
                brainid_communal::enums::identitysource::IdentitySourceActionType::from_code,
            ),
            object_id: row.try_get("object_id")?,
            object_name: row.try_get("object_name")?,
            object_type: object_type.as_deref().and_then(
                brainid_communal::enums::identitysource::IdentitySourceObjectType::from_code,
            ),
            event_time: row.try_get("event_time")?,
            status: status.as_deref().and_then(SyncStatus::from_code),
        });
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_identity_source_event_record WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    push_event_filters(&mut count_builder, &query);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn identity_source_sync_execute(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let Some(entity) = load_source(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::detailed(
            "identity_source_not_exist",
            Messages::get0("error.identity_source.not_found"),
            500,
        )));
    };
    if entity.basic_config.is_none() {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.config_incomplete",
        ))));
    }
    if entity.enabled != Some(true) {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_source.disabled",
        ))));
    }
    publish_event(
        &state,
        IdentitySourceEvent::new(&id, IdentitySourceEventType::Sync),
    )
    .await?;
    Ok(empty_ok_response())
}

async fn identity_source_sync_history_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut builder = QueryBuilder::<Postgres>::new(
        "SELECT id_, batch_, identity_source_id, created_count, updated_count, deleted_count, skipped_count, start_time, end_time, object_type, trigger_type, status_, create_by, create_time, update_by, update_time, remark_ FROM brainid_identity_source_sync_history WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND identity_source_id = ",
    );
    builder.push_bind(query.get("identitySourceId").cloned().unwrap_or_default());
    for (name, column) in [
        ("triggerType", "trigger_type"),
        ("status", "status_"),
        ("objectType", "object_type"),
    ] {
        if let Some(value) = query.get(name).filter(|value| !value.trim().is_empty()) {
            builder
                .push(format!(" AND {column} = "))
                .push_bind(value.trim().to_string());
        }
    }
    builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    builder.push_bind(i64::from(page.page_size));
    builder.push(" OFFSET ");
    builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let object_type: Option<String> = row.try_get("object_type")?;
        let trigger_type: Option<String> = row.try_get("trigger_type")?;
        let status: Option<String> = row.try_get("status_")?;
        let start_time: Option<chrono::NaiveDateTime> = row.try_get("start_time")?;
        let end_time: Option<chrono::NaiveDateTime> = row.try_get("end_time")?;
        let spend_time = match (start_time, end_time) {
            (Some(start), Some(end)) => Some((end - start).num_seconds().to_string()),
            _ => None,
        };
        let created: Option<i64> = row.try_get("created_count")?;
        let updated: Option<i64> = row.try_get("updated_count")?;
        let deleted: Option<i64> = row.try_get("deleted_count")?;
        let skipped: Option<i64> = row.try_get("skipped_count")?;
        items.push(IdentitySourceSyncHistoryListResult {
            id: row.try_get("id_")?,
            batch: row.try_get("batch_")?,
            identity_source_id: row.try_get("identity_source_id")?,
            created_count: created.map(|value| value.to_string()),
            updated_count: updated.map(|value| value.to_string()),
            deleted_count: deleted.map(|value| value.to_string()),
            skipped_count: skipped.map(|value| value.to_string()),
            start_time,
            end_time,
            spend_time,
            object_type: object_type.as_deref().and_then(
                brainid_communal::enums::identitysource::IdentitySourceObjectType::from_code,
            ),
            trigger_type: trigger_type.as_deref().and_then(TriggerType::from_code),
            status: status.map(|value| value.to_string()),
        });
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND identity_source_id = ",
    );
    count_builder.push_bind(query.get("identitySourceId").cloned().unwrap_or_default());
    for (name, column) in [
        ("triggerType", "trigger_type"),
        ("status", "status_"),
        ("objectType", "object_type"),
    ] {
        if let Some(value) = query.get(name).filter(|value| !value.trim().is_empty()) {
            count_builder
                .push(format!(" AND {column} = "))
                .push_bind(value.trim().to_string());
        }
    }
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn identity_source_sync_record_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut builder = QueryBuilder::<Postgres>::new(
        "SELECT id_, sync_history_id, action_type, object_id, object_name, object_type, status_, desc_, create_by, create_time, update_by, update_time, remark_ FROM brainid_identity_source_sync_record WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(history_id) = query
        .get("syncHistoryId")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND sync_history_id = ")
            .push_bind(history_id.trim().to_string());
    }
    for (name, column) in [
        ("status", "status_"),
        ("objectType", "object_type"),
        ("actionType", "action_type"),
    ] {
        if let Some(value) = query.get(name).filter(|value| !value.trim().is_empty()) {
            builder
                .push(format!(" AND {column} = "))
                .push_bind(value.trim().to_string());
        }
    }
    builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    builder.push_bind(i64::from(page.page_size));
    builder.push(" OFFSET ");
    builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let action: Option<String> = row.try_get("action_type")?;
        let object_type: Option<String> = row.try_get("object_type")?;
        let status: Option<String> = row.try_get("status_")?;
        items.push(IdentitySourceSyncRecordListResult {
            id: row.try_get("id_")?,
            action_type: action.as_deref().and_then(
                brainid_communal::enums::identitysource::IdentitySourceActionType::from_code,
            ),
            object_id: row.try_get("object_id")?,
            object_name: row.try_get("object_name")?,
            object_type: object_type.as_deref().and_then(
                brainid_communal::enums::identitysource::IdentitySourceObjectType::from_code,
            ),
            status: status.map(|value| value.to_string()),
            desc: row.try_get("desc_")?,
        });
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_identity_source_sync_record WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(history_id) = query
        .get("syncHistoryId")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND sync_history_id = ")
            .push_bind(history_id.trim().to_string());
    }
    for (name, column) in [
        ("status", "status_"),
        ("objectType", "object_type"),
        ("actionType", "action_type"),
    ] {
        if let Some(value) = query.get(name).filter(|value| !value.trim().is_empty()) {
            count_builder
                .push(format!(" AND {column} = "))
                .push_bind(value.trim().to_string());
        }
    }
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

pub const WEBHOOK_MAX_BODY_BYTES: usize = 256 * 1024;

#[derive(Debug, Deserialize)]
struct WebhookEnvelope<'a> {
    #[serde(borrow)]
    encrypt: Option<&'a str>,
}

fn invalid_webhook_callback() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.mgt.identity_source.invalid_callback"),
        400,
    ))
}

fn webhook_rate_limited() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.mgt.identity_source.rate_limit_exceeded"),
        429,
    ))
}

async fn enforce_webhook_bucket(state: &AppState, key: &str, limit: i64) -> Result<(), ApiError> {
    match crate::rate_limit::check_bucket_rate_limit(&state.redis, key, limit).await {
        crate::rate_limit::BucketRateLimitOutcome::Limited { .. } => Err(webhook_rate_limited()),
        crate::rate_limit::BucketRateLimitOutcome::Allowed { .. }
        | crate::rate_limit::BucketRateLimitOutcome::Unavailable => Ok(()),
    }
}

fn dingtalk_precheck(event_request: &EventRequest) -> bool {
    let Some(timestamp) = event_request
        .parameter("timestamp")
        .and_then(brainid_identity_source_all::brainid_identity_source_core::event::parse_provider_timestamp_millis)
    else {
        return false;
    };
    let within_window =
        brainid_identity_source_all::brainid_identity_source_core::event::is_within_webhook_window(
            brainid_identity_source_all::brainid_identity_source_core::event::now_millis(),
            timestamp,
        );
    within_window
        && event_request.parameter("msg_signature").is_some()
        && event_request.parameter("nonce").is_some()
}

async fn identity_source_event_receive(
    State(state): State<AppState>,
    client_ip: Option<Extension<crate::rate_limit::ResolvedClientIp>>,
    Path(code): Path<String>,
    RawQuery(raw): RawQuery,
    body: Bytes,
) -> Result<Response, ApiError> {
    let ip = client_ip
        .map(|Extension(client_ip)| client_ip.0)
        .unwrap_or_default();
    enforce_webhook_bucket(
        &state,
        &crate::rate_limit::webhook_ip_counter_key(&ip),
        crate::rate_limit::WEBHOOK_IP_LIMIT_PER_MINUTE,
    )
    .await?;
    if body.len() > WEBHOOK_MAX_BODY_BYTES {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.identity_source.payload_too_large"),
            413,
        )));
    }
    // Borrow the request body as UTF-8 and only inspect the minimal `{ "encrypt": "..." }`
    // envelope before the provider-specific decoding; never copy the full body.
    let body_text = std::str::from_utf8(&body).map_err(|_| invalid_webhook_callback())?;
    let envelope: WebhookEnvelope<'_> =
        serde_json::from_str(body_text).map_err(|_| invalid_webhook_callback())?;
    if envelope.encrypt.is_none_or(|value| value.trim().is_empty()) {
        return Err(invalid_webhook_callback());
    }
    let sql = format!(
        "SELECT {SOURCE_COLUMNS} FROM brainid_identity_source WHERE code_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
    );
    let row = sqlx::query(&sql)
        .bind(&code)
        .fetch_optional(&state.pool)
        .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::detailed(
            "identity_source_not_found",
            Messages::get0("error.identity_source.not_found"),
            404,
        )));
    };
    let entity = source_from_row(&row)?;
    if entity.enabled != Some(true) || entity.configured != Some(true) {
        return Err(ApiError(BrainIdException::detailed(
            "identity_source_unavailable",
            Messages::get0("error.synchronizer.event.source_unavailable"),
            503,
        )));
    }
    enforce_webhook_bucket(
        &state,
        &crate::rate_limit::webhook_code_counter_key(&code),
        crate::rate_limit::WEBHOOK_CODE_LIMIT_PER_MINUTE,
    )
    .await?;
    let source = state
        .identity_sources
        .get()
        .and_then(|registry| registry.source(entity.base.id.as_deref().unwrap_or_default()))
        .ok_or_else(identity_source_not_exist_exception)?;
    let parameters: Vec<(String, String)> = raw
        .as_deref()
        .map(|raw| {
            url::form_urlencoded::parse(raw.as_bytes())
                .map(|(key, value)| (key.into_owned(), value.into_owned()))
                .collect()
        })
        .unwrap_or_default();
    let event_request = EventRequest::from_pairs(parameters);
    if entity.provider == Some(IdentitySourceProvider::Dingtalk)
        && !dingtalk_precheck(&event_request)
    {
        return Err(invalid_webhook_callback());
    }
    let result = source.event(&event_request, body_text).await?;
    Ok(brainid_core::web::json_response(&result))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/identity_source/list"),
            get(identity_source_list),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/create"),
            post(identity_source_create),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/update"),
            put(identity_source_update),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/save/config"),
            put(identity_source_save_config),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/get/config/{{id}}"),
            get(identity_source_get_config),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/get/{{id}}"),
            get(identity_source_get),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/enable/{{id}}"),
            put(identity_source_enable),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/disable/{{id}}"),
            put(identity_source_disable),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/delete/{{id}}"),
            delete(identity_source_delete),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/config_validator"),
            post(identity_source_config_validator),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/event/record_list"),
            get(identity_source_event_record_list),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/sync/execute/{{id}}"),
            post(identity_source_sync_execute),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/sync/history_list"),
            get(identity_source_sync_history_list),
        )
        .route(
            &format!("{API_PREFIX}/identity_source/sync/record_list"),
            get(identity_source_sync_record_list),
        )
}

pub fn public_router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{EVENT_RECEIVE_PATH}/{{code}}"),
            axum::routing::any(identity_source_event_receive),
        )
        .layer(axum::extract::DefaultBodyLimit::max(WEBHOOK_MAX_BODY_BYTES))
        .layer(axum::middleware::from_fn(
            crate::rate_limit::resolve_client_ip_middleware,
        ))
}

#[cfg(test)]
mod webhook_hardening_tests {
    use super::*;

    #[test]
    fn webhook_envelope_borrows_only_the_encrypt_field() {
        let body = r#"{"encrypt":"ciphertext","extra":{"nested":[1,2,3]}}"#;
        let envelope: WebhookEnvelope<'_> = serde_json::from_str(body).unwrap();
        assert_eq!(envelope.encrypt, Some("ciphertext"));
        assert!(
            serde_json::from_str::<WebhookEnvelope<'_>>(r#"{"encrypt":""}"#)
                .unwrap()
                .encrypt
                .is_some()
        );
        let empty = serde_json::from_str::<WebhookEnvelope<'_>>(r#"{"encrypt":"   "}"#).unwrap();
        assert!(empty.encrypt.is_none_or(|value| value.trim().is_empty()));
        assert!(serde_json::from_str::<WebhookEnvelope<'_>>("not json").is_err());
    }

    #[test]
    fn dingtalk_precheck_requires_fresh_timestamp_signature_and_nonce() {
        let now = brainid_identity_source_all::brainid_identity_source_core::event::now_millis();
        let fresh = EventRequest::from_pairs(vec![
            ("timestamp".to_string(), now.to_string()),
            ("msg_signature".to_string(), "sig".to_string()),
            ("nonce".to_string(), "n".to_string()),
        ]);
        assert!(dingtalk_precheck(&fresh));
        let stale = EventRequest::from_pairs(vec![
            (
                "timestamp".to_string(),
                (now - 48 * 60 * 60 * 1000).to_string(),
            ),
            ("msg_signature".to_string(), "sig".to_string()),
            ("nonce".to_string(), "n".to_string()),
        ]);
        assert!(!dingtalk_precheck(&stale));
        let missing_signature = EventRequest::from_pairs(vec![
            ("timestamp".to_string(), now.to_string()),
            ("nonce".to_string(), "n".to_string()),
        ]);
        assert!(!dingtalk_precheck(&missing_signature));
    }

    #[test]
    fn webhook_body_limit_is_bounded_to_256_kib() {
        let limit = std::hint::black_box(WEBHOOK_MAX_BODY_BYTES);
        assert_eq!(limit, 256 * 1024);
        assert!(limit < 2 * 1024 * 1024);
    }
}
