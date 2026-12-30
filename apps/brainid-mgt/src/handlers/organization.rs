use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, RawQuery, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::entity::account::OrganizationEntity;
use brainid_communal::enums::account::CustomFieldScope;
use brainid_core::custom_field::{
    CustomFieldValueError, load_custom_field_definitions, serialize_custom_fields,
    validate_and_merge_custom_fields,
};
use brainid_core::web::API_PREFIX;
use brainid_support::constant::ROOT_NODE;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use sqlx::PgPool;

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::models::account::{OrganizationCreateParam, OrganizationUpdateParam};
use crate::services::account as svc;
use crate::services::wire::ok_response;
use crate::state::AppState;

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn custom_field_value_error(error: CustomFieldValueError) -> ApiError {
    ApiError(crate::services::setting::constraint_violation(&[
        Messages::get(error.message_key(), &[error.key().to_string()]),
    ]))
}

fn parse_ids(raw: Option<String>, key: &str) -> Vec<String> {
    let raw = raw.unwrap_or_default();
    let mut ids = Vec::new();
    for (name, value) in url::form_urlencoded::parse(raw.as_bytes()) {
        if name == key {
            for part in value.split(',') {
                if !part.trim().is_empty() {
                    ids.push(part.trim().to_string());
                }
            }
        }
    }
    ids
}

fn require_org_fields(
    name: Option<&str>,
    kind: Option<brainid_communal::enums::account::OrganizationType>,
    name_key: &str,
    type_key: &str,
) -> ApiResult<()> {
    let mut messages = Vec::new();
    if name.is_none_or(|value| value.trim().is_empty()) {
        messages.push(Messages::get0(name_key));
    }
    if kind.is_none() {
        messages.push(Messages::get0(type_key));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    Ok(())
}

async fn load_org(pool: &PgPool, id: &str) -> Result<Option<OrganizationEntity>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(id)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(db::organization_from_row).transpose()
}

async fn load_all_orgs(pool: &PgPool) -> Result<Vec<OrganizationEntity>, sqlx::Error> {
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY order_ ASC NULLS LAST, create_time ASC",
        db::ORGANIZATION_COLUMNS
    ))
    .fetch_all(pool)
    .await?;
    let mut orgs = Vec::new();
    for row in &rows {
        orgs.push(db::organization_from_row(row)?);
    }
    Ok(orgs)
}

async fn org_get_root(State(state): State<AppState>) -> ApiResult<Response> {
    let org = load_org(&state.pool, ROOT_NODE).await?;
    let result = org.as_ref().map(svc::organization_root_result);
    Ok(ok_response(result))
}

async fn org_get_child(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(parent_id) = query.get("parentId").filter(|value| !value.is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.parent_organization.required"),
        ])));
    };
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY order_ ASC NULLS LAST",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(parent_id)
    .fetch_all(&state.pool)
    .await?;
    let mut results = Vec::new();
    for row in &rows {
        results.push(svc::organization_child_result(&db::organization_from_row(
            row,
        )?));
    }
    Ok(ok_response(results))
}

async fn org_get(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let org = load_org(&state.pool, &id).await?;
    let result = org.as_ref().map(svc::organization_result);
    Ok(ok_response(result))
}

async fn org_batch_get(
    State(state): State<AppState>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let ids = parse_ids(raw, "ids");
    if ids.is_empty() {
        return Ok(ok_response(Vec::<
            crate::models::account::BatchOrganizationResult,
        >::new()));
    }
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(ids)
    .fetch_all(&state.pool)
    .await?;
    let mut results = Vec::new();
    for row in &rows {
        results.push(svc::organization_result(&db::organization_from_row(row)?));
    }
    Ok(ok_response(results))
}

async fn org_search(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let keyword = query.get("keyWord").cloned().unwrap_or_default();
    let pattern = format!("%{keyword}%");
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE (name_ LIKE $1 OR code_ LIKE $1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(&pattern)
    .fetch_all(&state.pool)
    .await?;
    let mut results = Vec::new();
    for row in &rows {
        results.push(svc::organization_child_result(&db::organization_from_row(
            row,
        )?));
    }
    Ok(ok_response(results))
}

async fn org_search_tree(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let keyword = query.get("keyWord").cloned().unwrap_or_default();
    let pattern = format!("%{keyword}%");
    let matches = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE (name_ LIKE $1 OR code_ LIKE $1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(&pattern)
    .fetch_all(&state.pool)
    .await?;
    let mut path_ids: Vec<String> = Vec::new();
    for row in &matches {
        let org = db::organization_from_row(row)?;
        if let Some(path) = org.path {
            for id in path.split('/') {
                if !id.is_empty() && !path_ids.iter().any(|existing| existing == id) {
                    path_ids.push(id.to_string());
                }
            }
        }
    }
    if path_ids.is_empty() {
        return Ok(ok_response(Vec::<
            crate::models::account::SearchOrganizationTreeResult,
        >::new()));
    }
    let rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_organization WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY order_ ASC NULLS LAST",
        db::ORGANIZATION_COLUMNS
    ))
    .bind(path_ids)
    .fetch_all(&state.pool)
    .await?;
    let mut entities = Vec::new();
    for row in &rows {
        entities.push(db::organization_from_row(row)?);
    }
    Ok(ok_response(svc::build_organization_tree(&entities)))
}

async fn org_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<OrganizationCreateParam>,
) -> ApiResult<Response> {
    if param
        .parent_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.parent_organization.required"),
        ])));
    }
    require_org_fields(
        param.name.as_deref(),
        param.r#type,
        "validation.mgt.name.required",
        "validation.mgt.type.required",
    )?;
    let id = uuid::Uuid::new_v4().to_string();
    let external_id = uuid::Uuid::new_v4().to_string();
    let now = chrono::Utc::now().naive_utc();
    let actor = actor(&identity);
    let parent = load_org(&state.pool, param.parent_id.as_deref().unwrap_or_default()).await?;
    let definitions =
        load_custom_field_definitions(&state.pool, CustomFieldScope::Organization).await?;
    let custom_fields =
        validate_and_merge_custom_fields(None, param.custom_fields.as_ref(), &definitions, true)
            .map_err(custom_field_value_error)?;
    let mut entity =
        svc::organization_create_entity(&param, id.clone(), external_id, now, Some(actor.clone()));
    svc::apply_parent_paths(&mut entity, parent.as_ref());
    entity.custom_fields = Some(custom_fields);
    let stored_custom_fields = entity
        .custom_fields
        .as_ref()
        .filter(|fields| !fields.is_empty())
        .map(serialize_custom_fields);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, is_leaf, is_enabled, order_, create_by, update_by, remark_, custom_fields, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $13, $14, $15, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(&id)
    .bind(entity.name.clone())
    .bind(entity.code.clone())
    .bind(entity.r#type.map(|kind| kind.code_str()))
    .bind(entity.parent_id.clone())
    .bind(entity.path.clone())
    .bind(entity.display_path.clone())
    .bind(entity.external_id.clone())
    .bind(entity.data_origin.clone())
    .bind(entity.leaf)
    .bind(entity.enabled)
    .bind(entity.order)
    .bind(&actor)
    .bind(entity.base.remark.clone())
    .bind(stored_custom_fields.as_deref())
    .execute(&mut *tx)
    .await?;
    if parent
        .as_ref()
        .is_some_and(|parent| parent.leaf == Some(true))
        && let Some(parent_id) = &entity.parent_id
    {
        sqlx::query(
            "UPDATE brainid_organization SET is_leaf = FALSE, update_by = $1, update_time = CURRENT_TIMESTAMP WHERE id_ = $2",
        )
        .bind(&actor)
        .bind(parent_id)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn org_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<OrganizationUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    require_org_fields(
        param.name.as_deref(),
        param.r#type,
        "validation.mgt.organization_name.required",
        "validation.mgt.organization_type.required",
    )?;
    let Some(previous) = load_org(&state.pool, &id).await? else {
        return Ok(ok_response(false));
    };
    let now = chrono::Utc::now().naive_utc();
    let actor = actor(&identity);
    let mut entities = load_all_orgs(&state.pool).await?;
    let name_changed = previous.name.as_deref() != param.name.as_deref();
    if name_changed {
        let new_name = param.name.clone().unwrap_or_default();
        entities = svc::update_subtree_display_paths(&entities, &id, &new_name);
    }
    let validated_custom_fields = if param.custom_fields.is_some() {
        let definitions =
            load_custom_field_definitions(&state.pool, CustomFieldScope::Organization).await?;
        let existing_raw =
            serialize_custom_fields(&previous.custom_fields.clone().unwrap_or_default());
        let merged_fields = validate_and_merge_custom_fields(
            Some(&existing_raw),
            param.custom_fields.as_ref(),
            &definitions,
            true,
        )
        .map_err(custom_field_value_error)?;
        Some(if merged_fields.is_empty() {
            None
        } else {
            Some(merged_fields)
        })
    } else {
        None
    };
    let mut tx = state.pool.begin().await?;
    for entity in &entities {
        if let Some(entity_id) = &entity.base.id {
            sqlx::query(
                "UPDATE brainid_organization SET display_path = $1 WHERE id_ = $2 AND path_ IS NOT NULL",
            )
            .bind(entity.display_path.clone())
            .bind(entity_id)
            .execute(&mut *tx)
            .await?;
        }
    }
    let mut merged = svc::organization_update_entity(&param, &previous, now, Some(actor.clone()));
    merged.display_path = entities
        .iter()
        .find(|entity| entity.base.id.as_deref() == Some(id.as_str()))
        .and_then(|entity| entity.display_path.clone());
    if let Some(validated_custom_fields) = validated_custom_fields {
        merged.custom_fields = validated_custom_fields;
    }
    let stored_custom_fields = merged
        .custom_fields
        .as_ref()
        .filter(|fields| !fields.is_empty())
        .map(serialize_custom_fields);
    sqlx::query(
        "UPDATE brainid_organization SET name_ = $1, type_ = $2, order_ = $3, is_enabled = $4, remark_ = $5, display_path = $6, custom_fields = $7, update_by = $8, update_time = CURRENT_TIMESTAMP WHERE id_ = $9",
    )
    .bind(merged.name.clone())
    .bind(merged.r#type.map(|kind| kind.code_str()))
    .bind(merged.order)
    .bind(merged.enabled)
    .bind(merged.base.remark.clone())
    .bind(merged.display_path.clone())
    .bind(stored_custom_fields.as_deref())
    .bind(&actor)
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn org_delete(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let Some(org) = load_org(&state.pool, &id).await? else {
        return Ok(ok_response(false));
    };
    let children: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if children > 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.organization.delete_has_children",
        ))));
    }
    let members: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_organization_member WHERE org_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if members > 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.organization.delete_contains_users",
        ))));
    }
    let mut tx = state.pool.begin().await?;
    sqlx::query("DELETE FROM brainid_organization WHERE id_ = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("DELETE FROM brainid_app_access_policy WHERE subject_id = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    if let Some(parent_id) = org.parent_id.as_deref().filter(|value| *value != ROOT_NODE) {
        let siblings: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_organization WHERE parent_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(parent_id)
        .fetch_one(&mut *tx)
        .await?;
        if siblings == 0 {
            sqlx::query("UPDATE brainid_organization SET is_leaf = TRUE WHERE id_ = $1")
                .bind(parent_id)
                .execute(&mut *tx)
                .await?;
        }
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn org_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let updated = sqlx::query(
        "UPDATE brainid_organization SET is_enabled = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(enabled)
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?
    .rows_affected();
    Ok(ok_response(updated > 0))
}

async fn org_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    org_set_status(&state, &id, true, &identity).await
}

async fn org_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    org_set_status(&state, &id, false, &identity).await
}

async fn org_move(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(id) = query.get("id").cloned() else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    let Some(parent_id) = query.get("parentId").cloned() else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.parent_organization.required"),
        ])));
    };
    let entities = load_all_orgs(&state.pool).await?;
    if !entities
        .iter()
        .any(|entity| entity.base.id.as_deref() == Some(id.as_str()))
    {
        return Ok(ok_response(false));
    }
    if !entities
        .iter()
        .any(|entity| entity.base.id.as_deref() == Some(parent_id.as_str()))
    {
        return Ok(ok_response(false));
    }
    let updated = svc::move_organization(&entities, &id, &parent_id)?;
    let mut tx = state.pool.begin().await?;
    for entity in &updated {
        sqlx::query(
            "UPDATE brainid_organization SET parent_id = $1, path_ = $2, display_path = $3, is_leaf = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $5",
        )
        .bind(entity.parent_id.clone())
        .bind(entity.path.clone())
        .bind(entity.display_path.clone())
        .bind(entity.leaf)
        .bind(entity.base.id.clone())
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/organization/get_root"),
            get(org_get_root),
        )
        .route(
            &format!("{API_PREFIX}/organization/get_child"),
            get(org_get_child),
        )
        .route(
            &format!("{API_PREFIX}/organization/get/{{id}}"),
            get(org_get),
        )
        .route(
            &format!("{API_PREFIX}/organization/batch_get"),
            get(org_batch_get),
        )
        .route(
            &format!("{API_PREFIX}/organization/search"),
            get(org_search),
        )
        .route(
            &format!("{API_PREFIX}/organization/search/tree"),
            get(org_search_tree),
        )
        .route(
            &format!("{API_PREFIX}/organization/create"),
            post(org_create),
        )
        .route(
            &format!("{API_PREFIX}/organization/update"),
            put(org_update),
        )
        .route(
            &format!("{API_PREFIX}/organization/delete/{{id}}"),
            delete(org_delete),
        )
        .route(
            &format!("{API_PREFIX}/organization/enable/{{id}}"),
            put(org_enable),
        )
        .route(
            &format!("{API_PREFIX}/organization/disable/{{id}}"),
            put(org_disable),
        )
        .route(&format!("{API_PREFIX}/organization/move"), put(org_move))
}
