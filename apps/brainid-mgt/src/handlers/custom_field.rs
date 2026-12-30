use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::entity::custom_field::CustomFieldEntity;
use brainid_communal::enums::account::{CustomFieldScope, CustomFieldType};
use brainid_core::custom_field::{
    CUSTOM_FIELD_COLUMNS, MAX_CUSTOM_FIELD_LABEL_CHARS, custom_field_entity_from_row,
    encode_options, is_valid_field_key, normalize_options,
};
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::custom_field::{
    CustomFieldCreateParam, CustomFieldResult, CustomFieldUpdateParam,
};
use crate::services::wire::{ok_response, page_response};
use crate::state::AppState;

const DEFAULT_SORT: i32 = 100;
const MAX_SORT: i32 = 10000;

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn validation_error(key: &str) -> ApiError {
    ApiError(crate::services::setting::constraint_violation(&[
        Messages::get0(key),
    ]))
}

fn not_found() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.mgt.custom_field.not_found"),
        404,
    ))
}

fn key_exists() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.mgt.custom_field.key_exists"),
        409,
    ))
}

fn normalize_remark(value: Option<&str>) -> Option<String> {
    value
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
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

fn parse_scope_filter(query: &HashMap<String, String>) -> ApiResult<Option<CustomFieldScope>> {
    match query.get("scope") {
        None => Ok(None),
        Some(raw) => CustomFieldScope::from_code(raw)
            .map(Some)
            .ok_or_else(|| validation_error("validation.mgt.custom_field_scope.invalid")),
    }
}

fn parse_enabled_filter(query: &HashMap<String, String>) -> Option<bool> {
    match query
        .get("enabled")
        .map(|value| value.trim().to_ascii_lowercase())
        .as_deref()
    {
        Some("true") => Some(true),
        Some("false") => Some(false),
        _ => None,
    }
}

fn keyword_pattern(query: &HashMap<String, String>) -> Option<String> {
    query
        .get("keyword")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(|value| format!("%{value}%"))
}

fn validate_label(value: Option<&str>) -> ApiResult<String> {
    let label = value.map(str::trim).unwrap_or_default();
    if label.is_empty() {
        return Err(validation_error(
            "validation.mgt.custom_field_label.required",
        ));
    }
    if label.chars().count() > MAX_CUSTOM_FIELD_LABEL_CHARS {
        return Err(validation_error(
            "validation.mgt.custom_field_label.too_long",
        ));
    }
    Ok(label.to_string())
}

fn validate_sort(value: i32) -> ApiResult<i32> {
    if !(0..=MAX_SORT).contains(&value) {
        return Err(validation_error("validation.mgt.custom_field_sort.invalid"));
    }
    Ok(value)
}

#[derive(Debug, Clone, PartialEq, Eq)]
struct ValidatedCreate {
    scope: CustomFieldScope,
    key: String,
    label: String,
    field_type: CustomFieldType,
    required: bool,
    options: Vec<String>,
    enabled: bool,
    sort: i32,
    remark: Option<String>,
}

fn validate_create(param: &CustomFieldCreateParam) -> ApiResult<ValidatedCreate> {
    let scope = param
        .scope
        .ok_or_else(|| validation_error("validation.mgt.custom_field_scope.required"))?;
    let key = param.key.as_deref().map(str::trim).unwrap_or_default();
    if key.is_empty() {
        return Err(validation_error("validation.mgt.custom_field_key.required"));
    }
    if !is_valid_field_key(key) {
        return Err(validation_error("validation.mgt.custom_field_key.invalid"));
    }
    let label = validate_label(param.label.as_deref())?;
    let field_type = param
        .field_type
        .ok_or_else(|| validation_error("validation.mgt.custom_field_type.required"))?;
    let sort = validate_sort(param.sort.unwrap_or(DEFAULT_SORT))?;
    let raw_options = param.options.clone().unwrap_or_default();
    let options = normalize_options(field_type, &raw_options).map_err(validation_error)?;
    Ok(ValidatedCreate {
        scope,
        key: key.to_string(),
        label,
        field_type,
        required: param.required.unwrap_or(false),
        options,
        enabled: param.enabled.unwrap_or(true),
        sort,
        remark: normalize_remark(param.remark.as_deref()),
    })
}

#[derive(Debug, Clone, PartialEq, Eq)]
struct ValidatedUpdate {
    label: String,
    field_type: CustomFieldType,
    required: bool,
    options: Vec<String>,
    enabled: bool,
    sort: i32,
    remark: Option<String>,
}

fn validate_update(
    param: &CustomFieldUpdateParam,
    existing: &CustomFieldEntity,
) -> ApiResult<ValidatedUpdate> {
    let label = match param.label.as_deref() {
        Some(value) => validate_label(Some(value))?,
        None => existing
            .label
            .clone()
            .ok_or_else(|| validation_error("validation.mgt.custom_field_label.required"))?,
    };
    let field_type = param
        .field_type
        .or(existing.field_type)
        .ok_or_else(|| validation_error("validation.mgt.custom_field_type.required"))?;
    let options = match (&param.options, field_type) {
        (Some(raw), _) => normalize_options(field_type, raw).map_err(validation_error)?,
        (None, CustomFieldType::Select) => {
            normalize_options(field_type, &existing.options).map_err(validation_error)?
        }
        (None, _) => Vec::new(),
    };
    let sort = validate_sort(param.sort.unwrap_or(existing.sort))?;
    let required = param.required.unwrap_or(existing.required);
    let enabled = param.enabled.unwrap_or(existing.enabled);
    let remark = if param.remark.is_some() {
        normalize_remark(param.remark.as_deref())
    } else {
        existing.base.remark.clone()
    };
    Ok(ValidatedUpdate {
        label,
        field_type,
        required,
        options,
        enabled,
        sort,
        remark,
    })
}

fn result_from_row(row: &PgRow) -> Result<CustomFieldResult, sqlx::Error> {
    let entity = custom_field_entity_from_row(row)?;
    Ok(CustomFieldResult {
        id: entity.base.id,
        scope: entity.scope,
        key: entity.key,
        label: entity.label,
        field_type: entity.field_type,
        required: entity.required,
        options: entity.options,
        enabled: entity.enabled,
        sort: entity.sort,
        remark: entity.base.remark,
        create_time: entity.base.create_time,
        update_time: entity.base.update_time,
    })
}

async fn load_field(pool: &PgPool, id: &str) -> Result<Option<CustomFieldEntity>, sqlx::Error> {
    let sql = format!(
        "SELECT {CUSTOM_FIELD_COLUMNS} FROM brainid_custom_field WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    );
    let row = sqlx::query(&sql).bind(id).fetch_optional(pool).await?;
    row.as_ref().map(custom_field_entity_from_row).transpose()
}

async fn custom_field_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let scope = parse_scope_filter(&query)?;
    let enabled = parse_enabled_filter(&query);
    let pattern = keyword_pattern(&query);
    let apply_filters = |builder: &mut QueryBuilder<'_, Postgres>| {
        builder.push(" AND (is_deleted IS NULL OR is_deleted = FALSE)");
        if let Some(scope) = scope {
            builder
                .push(" AND scope = ")
                .push_bind(scope.code_str().to_string());
        }
        if let Some(enabled) = enabled {
            builder.push(" AND is_enabled = ").push_bind(enabled);
        }
        if let Some(pattern) = &pattern {
            builder
                .push(" AND (field_key LIKE ")
                .push_bind(pattern.clone())
                .push(" OR label_ LIKE ")
                .push_bind(pattern.clone())
                .push(")");
        }
    };
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {CUSTOM_FIELD_COLUMNS} FROM brainid_custom_field WHERE 1 = 1"
    ));
    apply_filters(&mut list_builder);
    list_builder
        .push(" ORDER BY sort_ ASC, create_time ASC LIMIT ")
        .push_bind(i64::from(page.page_size))
        .push(" OFFSET ")
        .push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::with_capacity(rows.len());
    for row in &rows {
        items.push(result_from_row(row)?);
    }
    let mut count_builder =
        QueryBuilder::<Postgres>::new("SELECT COUNT(*) FROM brainid_custom_field WHERE 1 = 1");
    apply_filters(&mut count_builder);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn custom_field_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let sql = format!(
        "SELECT {CUSTOM_FIELD_COLUMNS} FROM brainid_custom_field WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    );
    let row = sqlx::query(&sql)
        .bind(&id)
        .fetch_optional(&state.pool)
        .await?;
    let result = row.as_ref().map(result_from_row).transpose()?;
    Ok(ok_response(result))
}

async fn custom_field_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<CustomFieldCreateParam>,
) -> ApiResult<Response> {
    let validated = validate_create(&param)?;
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_custom_field WHERE scope = $1 AND field_key = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(validated.scope.code_str())
    .bind(&validated.key)
    .fetch_one(&state.pool)
    .await?;
    if exists > 0 {
        return Err(key_exists());
    }
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    let now = chrono::Utc::now().naive_utc();
    let entity = CustomFieldEntity {
        base: BaseEntity {
            id: Some(id.clone()),
            create_by: Some(actor.clone()),
            create_time: Some(now),
            update_by: Some(actor.clone()),
            update_time: Some(now),
            remark: validated.remark,
        },
        scope: Some(validated.scope),
        key: Some(validated.key),
        label: Some(validated.label),
        field_type: Some(validated.field_type),
        required: validated.required,
        options: validated.options,
        enabled: validated.enabled,
        sort: validated.sort,
    };
    let result = sqlx::query(
        "INSERT INTO brainid_custom_field (id_, scope, field_key, label_, field_type, is_required, options_, is_enabled, sort_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, FALSE)",
    )
    .bind(&id)
    .bind(entity.scope.map(|value| value.code_str()))
    .bind(entity.key.as_deref())
    .bind(entity.label.as_deref())
    .bind(entity.field_type.map(|value| value.code_str()))
    .bind(entity.required)
    .bind(encode_options(&entity.options))
    .bind(entity.enabled)
    .bind(entity.sort)
    .bind(&actor)
    .bind(now)
    .bind(&actor)
    .bind(now)
    .bind(entity.base.remark.as_deref())
    .execute(&state.pool)
    .await;
    match result {
        Ok(_) => Ok(ok_response(true)),
        Err(error)
            if error
                .as_database_error()
                .is_some_and(|database_error| database_error.is_unique_violation()) =>
        {
            Err(key_exists())
        }
        Err(error) => Err(ApiError::from(error)),
    }
}

async fn custom_field_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<CustomFieldUpdateParam>,
) -> ApiResult<Response> {
    let id = param
        .id
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
        .ok_or_else(|| validation_error("validation.mgt.custom_field_id.required"))?;
    let existing = load_field(&state.pool, &id).await?.ok_or_else(not_found)?;
    let validated = validate_update(&param, &existing)?;
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_custom_field SET label_ = $1, field_type = $2, is_required = $3, options_ = $4, is_enabled = $5, sort_ = $6, remark_ = $7, update_by = $8, update_time = CURRENT_TIMESTAMP WHERE id_ = $9 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&validated.label)
    .bind(validated.field_type.code_str())
    .bind(validated.required)
    .bind(encode_options(&validated.options))
    .bind(validated.enabled)
    .bind(validated.sort)
    .bind(validated.remark.as_deref())
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn custom_field_delete(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let updated = sqlx::query(
        "UPDATE brainid_custom_field SET is_deleted = TRUE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .bind(actor(&identity))
    .execute(&state.pool)
    .await?
    .rows_affected();
    if updated == 0 {
        return Err(not_found());
    }
    Ok(ok_response(true))
}

async fn set_enabled(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let updated = sqlx::query(
        "UPDATE brainid_custom_field SET is_enabled = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .bind(enabled)
    .bind(actor(identity))
    .execute(&state.pool)
    .await?
    .rows_affected();
    if updated == 0 {
        return Err(not_found());
    }
    Ok(ok_response(true))
}

async fn custom_field_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    set_enabled(&state, &id, true, &identity).await
}

async fn custom_field_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    set_enabled(&state, &id, false, &identity).await
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/custom_field/list"),
            get(custom_field_list),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/get/{{id}}"),
            get(custom_field_get),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/create"),
            post(custom_field_create),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/update"),
            put(custom_field_update),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/delete/{{id}}"),
            delete(custom_field_delete),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/enable/{{id}}"),
            put(custom_field_enable),
        )
        .route(
            &format!("{API_PREFIX}/custom_field/disable/{{id}}"),
            put(custom_field_disable),
        )
}

#[cfg(test)]
mod tests {
    use super::*;

    fn create_param(
        scope: Option<CustomFieldScope>,
        key: Option<&str>,
        label: Option<&str>,
        field_type: Option<CustomFieldType>,
    ) -> CustomFieldCreateParam {
        CustomFieldCreateParam {
            scope,
            key: key.map(str::to_string),
            label: label.map(str::to_string),
            field_type,
            ..CustomFieldCreateParam::default()
        }
    }

    #[test]
    fn create_applies_defaults_and_normalizes_select_options() {
        let mut param = create_param(
            Some(CustomFieldScope::User),
            Some(" employee_no "),
            Some(" Employee number "),
            Some(CustomFieldType::Select),
        );
        param.options = Some(vec![" A ".to_string(), "B".to_string()]);
        let validated = validate_create(&param).unwrap();
        assert_eq!(validated.scope, CustomFieldScope::User);
        assert_eq!(validated.key, "employee_no");
        assert_eq!(validated.label, "Employee number");
        assert_eq!(validated.options, vec!["A".to_string(), "B".to_string()]);
        assert_eq!(validated.sort, 100);
        assert!(!validated.required);
        assert!(validated.enabled);

        let mut text = create_param(
            Some(CustomFieldScope::Organization),
            Some("level"),
            Some("Level"),
            Some(CustomFieldType::Text),
        );
        text.options = Some(vec!["ignored".to_string()]);
        assert!(validate_create(&text).unwrap().options.is_empty());
    }

    #[test]
    fn create_rejects_invalid_scope_key_label_type_options_and_sort() {
        let cases = [
            (
                create_param(
                    None,
                    Some("key"),
                    Some("Label"),
                    Some(CustomFieldType::Text),
                ),
                "validation.mgt.custom_field_scope.required",
            ),
            (
                create_param(
                    Some(CustomFieldScope::User),
                    Some(" "),
                    Some("Label"),
                    Some(CustomFieldType::Text),
                ),
                "validation.mgt.custom_field_key.required",
            ),
            (
                create_param(
                    Some(CustomFieldScope::User),
                    Some("1bad-key"),
                    Some("Label"),
                    Some(CustomFieldType::Text),
                ),
                "validation.mgt.custom_field_key.invalid",
            ),
            (
                create_param(
                    Some(CustomFieldScope::User),
                    Some("key"),
                    Some(" "),
                    Some(CustomFieldType::Text),
                ),
                "validation.mgt.custom_field_label.required",
            ),
            (
                create_param(
                    Some(CustomFieldScope::User),
                    Some("key"),
                    Some(&"a".repeat(129)),
                    Some(CustomFieldType::Text),
                ),
                "validation.mgt.custom_field_label.too_long",
            ),
            (
                create_param(
                    Some(CustomFieldScope::User),
                    Some("key"),
                    Some("Label"),
                    None,
                ),
                "validation.mgt.custom_field_type.required",
            ),
        ];
        for (param, key) in cases {
            let error = validate_create(&param).unwrap_err();
            assert_eq!(error.0.description(), &Messages::get0(key));
        }

        let mut select_without_options = create_param(
            Some(CustomFieldScope::User),
            Some("key"),
            Some("Label"),
            Some(CustomFieldType::Select),
        );
        select_without_options.options = Some(Vec::new());
        let error = validate_create(&select_without_options).unwrap_err();
        assert_eq!(
            error.0.description(),
            &Messages::get0("validation.mgt.custom_field.options.required")
        );

        let mut duplicate_options = create_param(
            Some(CustomFieldScope::User),
            Some("key"),
            Some("Label"),
            Some(CustomFieldType::Select),
        );
        duplicate_options.options = Some(vec!["A".to_string(), "A".to_string()]);
        let error = validate_create(&duplicate_options).unwrap_err();
        assert_eq!(
            error.0.description(),
            &Messages::get0("validation.mgt.custom_field.options.invalid")
        );

        let mut bad_sort = create_param(
            Some(CustomFieldScope::User),
            Some("key"),
            Some("Label"),
            Some(CustomFieldType::Text),
        );
        bad_sort.sort = Some(10001);
        let error = validate_create(&bad_sort).unwrap_err();
        assert_eq!(
            error.0.description(),
            &Messages::get0("validation.mgt.custom_field_sort.invalid")
        );
    }

    #[test]
    fn list_filters_validate_scope_exactly_and_parse_flags() {
        let mut query = HashMap::new();
        query.insert("scope".to_string(), "USER".to_string());
        assert_eq!(
            parse_scope_filter(&query).unwrap(),
            Some(CustomFieldScope::User)
        );
        query.insert("scope".to_string(), "user".to_string());
        let error = parse_scope_filter(&query).unwrap_err();
        assert_eq!(
            error.0.description(),
            &Messages::get0("validation.mgt.custom_field_scope.invalid")
        );
        query.remove("scope");
        assert_eq!(parse_scope_filter(&query).unwrap(), None);

        let mut query = HashMap::new();
        query.insert("enabled".to_string(), "false".to_string());
        assert_eq!(parse_enabled_filter(&query), Some(false));
        query.insert("enabled".to_string(), "true".to_string());
        assert_eq!(parse_enabled_filter(&query), Some(true));
        query.insert("enabled".to_string(), " ".to_string());
        assert_eq!(parse_enabled_filter(&query), None);

        let mut query = HashMap::new();
        query.insert("keyword".to_string(), " emp ".to_string());
        assert_eq!(keyword_pattern(&query).as_deref(), Some("%emp%"));
    }

    #[test]
    fn update_preserves_or_clears_options_by_field_type() {
        let existing = CustomFieldEntity {
            base: BaseEntity {
                remark: Some("old".to_string()),
                ..BaseEntity::default()
            },
            scope: Some(CustomFieldScope::User),
            key: Some("grade".to_string()),
            label: Some("Grade".to_string()),
            field_type: Some(CustomFieldType::Select),
            required: false,
            options: vec!["A".to_string(), "B".to_string()],
            enabled: true,
            sort: 50,
        };
        let keep = validate_update(&CustomFieldUpdateParam::default(), &existing).unwrap();
        assert_eq!(keep.label, "Grade");
        assert_eq!(keep.field_type, CustomFieldType::Select);
        assert_eq!(keep.options, vec!["A".to_string(), "B".to_string()]);
        assert_eq!(keep.sort, 50);
        assert_eq!(keep.remark.as_deref(), Some("old"));

        let switch_to_text = CustomFieldUpdateParam {
            field_type: Some(CustomFieldType::Text),
            ..CustomFieldUpdateParam::default()
        };
        let validated = validate_update(&switch_to_text, &existing).unwrap();
        assert!(validated.options.is_empty());
    }
}
