use std::collections::HashMap;
use std::sync::Arc;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_communal::entity::authn::{
    AuthenticationPolicyEntity, AuthenticationPolicyRegionEntity,
    AuthenticationPolicySubjectEntity, IdentityProviderEntity,
};
use brainid_core::context::ServerProperties;
use brainid_core::security::mfa::MfaConfigurationService;
use brainid_core::setting::security_setting_constants::SECURITY_MFA_CONFIG;
use brainid_core::web::API_PREFIX;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::models::authn::{
    AuthenticationPolicySaveParam, IdentityProviderCreateParam, IdpUpdateParam,
    MfaConfigurationSaveParam,
};
use crate::services::authn as svc;
use crate::services::setting::MapSettings;
use crate::services::wire::ok_response;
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

const POLICY_COLUMNS: &str = "id_, name_, priority_, effect_, user_scope, time_scope, start_time, end_time, region_scope, require_mfa, mfa_methods, is_enabled, create_by, update_by, remark_, create_time, update_time";
const SUBJECT_COLUMNS: &str = "id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, remark_, create_time, update_time";
const REGION_COLUMNS: &str =
    "id_, policy_id, region_code, create_by, update_by, remark_, create_time, update_time";
const IDP_COLUMNS: &str = "id_, name_, code_, type_, config_::text AS config_, category_, is_enabled, is_displayed, create_by, update_by, remark_, create_time, update_time";

fn policy_from_row(row: &PgRow) -> Result<AuthenticationPolicyEntity, sqlx::Error> {
    use brainid_communal::enums::authn::{
        AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicyTimeScope,
        AuthenticationPolicyUserScope, MfaMethod,
    };
    let effect: Option<String> = row.try_get("effect_")?;
    let user_scope: Option<String> = row.try_get("user_scope")?;
    let time_scope: Option<String> = row.try_get("time_scope")?;
    let region_scope: Option<String> = row.try_get("region_scope")?;
    let start: Option<chrono::NaiveDateTime> = row.try_get("start_time")?;
    let end: Option<chrono::NaiveDateTime> = row.try_get("end_time")?;
    let mfa_methods: Option<String> = row.try_get("mfa_methods")?;
    Ok(AuthenticationPolicyEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        priority: row.try_get("priority_")?,
        effect: effect
            .as_deref()
            .and_then(AuthenticationPolicyEffect::from_code),
        user_scope: user_scope
            .as_deref()
            .and_then(AuthenticationPolicyUserScope::from_code),
        time_scope: time_scope
            .as_deref()
            .and_then(AuthenticationPolicyTimeScope::from_code),
        start_time: start.map(|value| value.and_utc()),
        end_time: end.map(|value| value.and_utc()),
        region_scope: region_scope
            .as_deref()
            .and_then(AuthenticationPolicyRegionScope::from_code),
        require_mfa: row.try_get("require_mfa")?,
        mfa_methods: MfaMethod::parse_storage_list(mfa_methods.as_deref())
            .map_err(|error| sqlx::Error::Decode(Box::new(error)))?,
        enabled: row.try_get("is_enabled")?,
    })
}

fn subject_from_row(row: &PgRow) -> Result<AuthenticationPolicySubjectEntity, sqlx::Error> {
    use brainid_communal::enums::authn::AuthenticationPolicySubjectType;
    let subject_type: Option<String> = row.try_get("subject_type")?;
    Ok(AuthenticationPolicySubjectEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        policy_id: row.try_get("policy_id")?,
        subject_type: subject_type
            .as_deref()
            .and_then(AuthenticationPolicySubjectType::from_code),
        subject_id: row.try_get("subject_id")?,
        excluded: row.try_get("excluded")?,
    })
}

fn region_from_row(row: &PgRow) -> Result<AuthenticationPolicyRegionEntity, sqlx::Error> {
    Ok(AuthenticationPolicyRegionEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        policy_id: row.try_get("policy_id")?,
        region_code: row.try_get("region_code")?,
    })
}

fn idp_from_row(row: &PgRow) -> Result<IdentityProviderEntity, sqlx::Error> {
    Ok(IdentityProviderEntity {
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
        r#type: row.try_get("type_")?,
        category: row.try_get("category_")?,
        config: row.try_get("config_")?,
        enabled: row.try_get("is_enabled")?,
        displayed: row.try_get("is_displayed")?,
    })
}

async fn policy_detail(state: &AppState, id: &str) -> ApiResult<Response> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_authentication_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        POLICY_COLUMNS
    ))
    .bind(id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.authentication_policy.not_found"),
            404,
        )));
    };
    let entity = policy_from_row(&row)?;
    let subject_rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_authentication_policy_subjects WHERE policy_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        SUBJECT_COLUMNS
    ))
    .bind(id)
    .fetch_all(&state.pool)
    .await?;
    let mut subjects = Vec::new();
    for row in &subject_rows {
        subjects.push(subject_from_row(row)?);
    }
    let region_rows = sqlx::query(&format!(
        "SELECT {} FROM brainid_authentication_policy_regions WHERE policy_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        REGION_COLUMNS
    ))
    .bind(id)
    .fetch_all(&state.pool)
    .await?;
    let mut regions = Vec::new();
    for row in &region_rows {
        regions.push(region_from_row(row)?);
    }
    Ok(ok_response(svc::authentication_policy_result(
        &entity, &subjects, &regions,
    )))
}

async fn policy_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let apply_filters = |builder: &mut QueryBuilder<'_, Postgres>| {
        builder.push(" AND (is_deleted IS NULL OR is_deleted = FALSE)");
        if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
            builder
                .push(" AND LOWER(name_) LIKE ")
                .push_bind(format!("%{}%", name.trim().to_lowercase()));
        }
        if let Some(enabled) = query
            .get("enabled")
            .filter(|value| !value.trim().is_empty())
        {
            builder
                .push(" AND is_enabled = ")
                .push_bind(enabled == "true");
        }
    };
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {POLICY_COLUMNS} FROM brainid_authentication_policies WHERE 1 = 1"
    ));
    apply_filters(&mut list_builder);
    list_builder.push(" ORDER BY priority_ ASC NULLS LAST, create_time ASC LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut entities = Vec::new();
    let mut ids = Vec::new();
    for row in &rows {
        let entity = policy_from_row(row)?;
        if let Some(id) = entity.base.id.clone() {
            ids.push(id);
        }
        entities.push(entity);
    }
    let mut subjects: Vec<AuthenticationPolicySubjectEntity> = Vec::new();
    let mut regions: Vec<AuthenticationPolicyRegionEntity> = Vec::new();
    if !ids.is_empty() {
        let subject_rows = sqlx::query(&format!(
            "SELECT {} FROM brainid_authentication_policy_subjects WHERE policy_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
            SUBJECT_COLUMNS
        ))
        .bind(ids.clone())
        .fetch_all(&state.pool)
        .await?;
        for row in &subject_rows {
            subjects.push(subject_from_row(row)?);
        }
        let region_rows = sqlx::query(&format!(
            "SELECT {} FROM brainid_authentication_policy_regions WHERE policy_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
            REGION_COLUMNS
        ))
        .bind(ids)
        .fetch_all(&state.pool)
        .await?;
        for row in &region_rows {
            regions.push(region_from_row(row)?);
        }
    }
    let mut items = Vec::new();
    for entity in &entities {
        let id = entity.base.id.as_deref().unwrap_or_default();
        let entity_subjects: Vec<_> = subjects
            .iter()
            .filter(|subject| subject.policy_id.as_deref() == Some(id))
            .cloned()
            .collect();
        let entity_regions: Vec<_> = regions
            .iter()
            .filter(|region| region.policy_id.as_deref() == Some(id))
            .cloned()
            .collect();
        items.push(svc::authentication_policy_result(
            entity,
            &entity_subjects,
            &entity_regions,
        ));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_authentication_policies WHERE 1 = 1",
    );
    apply_filters(&mut count_builder);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(ok_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn write_policy_conditions(
    tx: &mut sqlx::Transaction<'_, Postgres>,
    policy_id: &str,
    param: &AuthenticationPolicySaveParam,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_authentication_policy_subjects WHERE policy_id = $1")
        .bind(policy_id)
        .execute(&mut **tx)
        .await?;
    sqlx::query("DELETE FROM brainid_authentication_policy_regions WHERE policy_id = $1")
        .bind(policy_id)
        .execute(&mut **tx)
        .await?;
    let (subjects, regions) = svc::policy_condition_entities(policy_id, param);
    for subject in &subjects {
        sqlx::query(
            "INSERT INTO brainid_authentication_policy_subjects (id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $6, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(subject.policy_id.clone())
        .bind(subject.subject_type.map(|kind| kind.code_str()))
        .bind(subject.subject_id.clone())
        .bind(subject.excluded)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    }
    for region in &regions {
        sqlx::query(
            "INSERT INTO brainid_authentication_policy_regions (id_, policy_id, region_code, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(region.policy_id.clone())
        .bind(region.region_code.clone())
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    }
    Ok(())
}

async fn policy_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AuthenticationPolicySaveParam>,
) -> ApiResult<Response> {
    svc::validate_authentication_policy(&param)?;
    let entity = svc::build_authentication_policy(&param, None);
    let id = uuid::Uuid::new_v4().to_string();
    let actor = actor(&identity);
    let mfa_methods =
        brainid_communal::enums::authn::MfaMethod::format_storage_list(&entity.mfa_methods);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "INSERT INTO brainid_authentication_policies (id_, name_, priority_, effect_, user_scope, time_scope, start_time, end_time, region_scope, require_mfa, mfa_methods, is_enabled, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, TRUE, $12, $12, $13, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(&id)
    .bind(entity.name.clone())
    .bind(entity.priority)
    .bind(entity.effect.map(|value| value.code_str()))
    .bind(entity.user_scope.map(|value| value.code_str()))
    .bind(entity.time_scope.map(|value| value.code_str()))
    .bind(entity.start_time.map(|value| value.naive_utc()))
    .bind(entity.end_time.map(|value| value.naive_utc()))
    .bind(entity.region_scope.map(|value| value.code_str()))
    .bind(entity.require_mfa)
    .bind(mfa_methods)
    .bind(&actor)
    .bind(entity.base.remark.clone())
    .execute(&mut *tx)
    .await?;
    write_policy_conditions(&mut tx, &id, &param, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(id))
}

async fn policy_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
    Json(param): Json<AuthenticationPolicySaveParam>,
) -> ApiResult<Response> {
    svc::validate_authentication_policy(&param)?;
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_authentication_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        POLICY_COLUMNS
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.authentication_policy.not_found"),
            404,
        )));
    };
    let existing = policy_from_row(&row)?;
    let entity = svc::build_authentication_policy(&param, Some(&existing));
    let actor = actor(&identity);
    let mfa_methods =
        brainid_communal::enums::authn::MfaMethod::format_storage_list(&entity.mfa_methods);
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_authentication_policies SET name_ = $1, priority_ = $2, effect_ = $3, user_scope = $4, time_scope = $5, start_time = $6, end_time = $7, region_scope = $8, require_mfa = $9, mfa_methods = $10, update_by = $11, remark_ = $12, update_time = CURRENT_TIMESTAMP WHERE id_ = $13",
    )
    .bind(entity.name.clone())
    .bind(entity.priority)
    .bind(entity.effect.map(|value| value.code_str()))
    .bind(entity.user_scope.map(|value| value.code_str()))
    .bind(entity.time_scope.map(|value| value.code_str()))
    .bind(entity.start_time.map(|value| value.naive_utc()))
    .bind(entity.end_time.map(|value| value.naive_utc()))
    .bind(entity.region_scope.map(|value| value.code_str()))
    .bind(entity.require_mfa)
    .bind(mfa_methods)
    .bind(&actor)
    .bind(entity.base.remark.clone())
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    write_policy_conditions(&mut tx, &id, &param, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn policy_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_authentication_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.authentication_policy.not_found"),
            404,
        )));
    }
    let mut tx = state.pool.begin().await?;
    for statement in [
        "DELETE FROM brainid_authentication_policy_subjects WHERE policy_id = $1",
        "DELETE FROM brainid_authentication_policy_regions WHERE policy_id = $1",
        "DELETE FROM brainid_authentication_policies WHERE id_ = $1",
    ] {
        sqlx::query(statement).bind(&id).execute(&mut *tx).await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn policy_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_authentication_policies WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.authentication_policy.not_found"),
            404,
        )));
    }
    sqlx::query(
        "UPDATE brainid_authentication_policies SET is_enabled = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3",
    )
    .bind(enabled)
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn policy_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    policy_set_status(&state, &id, true, &identity).await
}

async fn policy_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    policy_set_status(&state, &id, false, &identity).await
}

async fn regions() -> Response {
    ok_response(svc::region_options())
}

async fn mfa_get(State(state): State<AppState>) -> ApiResult<Response> {
    let values = db::load_settings_map(&state.pool, &[SECURITY_MFA_CONFIG]).await?;
    let service = MfaConfigurationService::new(Arc::new(MapSettings { values }));
    let enabled = service
        .get_enabled_methods()
        .map_err(|error| ApiError(error.into_brain_id_exception()))?;
    Ok(ok_response(svc::mfa_configuration(&enabled)))
}

async fn mfa_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<MfaConfigurationSaveParam>,
) -> ApiResult<Response> {
    for method in &param.enabled_methods {
        if !svc::SUPPORTED_MFA_METHODS.contains(method) {
            return Err(ApiError(BrainIdException::with_status(
                Messages::get(
                    "error.core.mfa.method_not_supported",
                    &[method.code_str().to_string()],
                ),
                400,
            )));
        }
    }
    let normalized = svc::sort_mfa_methods_dedup(&param.enabled_methods);
    let value = normalized
        .iter()
        .map(|method| method.code_str())
        .collect::<Vec<_>>()
        .join(",");
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    db::upsert_scalar_setting(&mut tx, SECURITY_MFA_CONFIG, &value, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn idp_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {IDP_COLUMNS} FROM brainid_identity_provider WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(category) = query
        .get("category")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder
            .push(" AND category_ = ")
            .push_bind(category.clone());
    }
    list_builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        items.push(svc::identity_provider_list_result(&idp_from_row(row)?)?);
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_identity_provider WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(category) = query
        .get("category")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND category_ = ")
            .push_bind(category.clone());
    }
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(ok_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn idp_get(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_identity_provider WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        IDP_COLUMNS
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Ok(ok_response(
            crate::models::authn::IdentityProviderResult::default(),
        ));
    };
    let entity = idp_from_row(&row)?;
    let base_url = ServerProperties::from_env().auth_public_base_url;
    Ok(ok_response(svc::identity_provider_detail_result(
        &entity, &base_url,
    )?))
}

async fn idp_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<IdentityProviderCreateParam>,
) -> ApiResult<Response> {
    svc::validate_identity_provider_category(&param)?;
    let provider_type = param.r#type.clone().unwrap_or_default();
    let map = param.config.clone().unwrap_or_default();
    let config = svc::identity_provider_config_from_map(&provider_type, &map)?;
    let id = uuid::Uuid::new_v4().to_string();
    let code = uuid::Uuid::new_v4().simple().to_string();
    let actor = actor(&identity);
    let config_json = serde_json::to_string(&config).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_provider.serialize_failed",
        )))
    })?;
    let aes_secret = crate::handlers::db::aes_secret(&state.pool).await?;
    let config_json = crate::services::identity_source_secrets::encrypt_idp_config_json(
        &config_json,
        None,
        aes_secret.as_deref(),
    )?;
    sqlx::query(
        "INSERT INTO brainid_identity_provider (id_, name_, code_, type_, config_, category_, is_enabled, is_displayed, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5::json, $6, TRUE, $7, $8, $8, $9, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(&id)
    .bind(param.name.clone())
    .bind(&code)
    .bind(&provider_type)
    .bind(config_json)
    .bind(param.category.clone())
    .bind(param.displayed)
    .bind(&actor)
    .bind(param.remark.clone())
    .execute(&state.pool)
    .await?;
    Ok(ok_response(
        crate::models::authn::IdentityProviderCreateResult {
            id: Some(id),
            r#type: param.r#type,
        },
    ))
}

async fn idp_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<IdpUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_identity_provider WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        IDP_COLUMNS
    ))
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(BrainIdException::detailed(
            "idp_not_exist",
            Messages::get0("error.authentication.idp.not_exist"),
            400,
        )));
    };
    let existing = idp_from_row(&row)?;
    let provider_type = param.r#type.clone().unwrap_or_default();
    let mut map = param.config.clone().unwrap_or_default();
    svc::preserve_existing_idp_secret(&mut map, existing.config.as_deref());
    let config = svc::identity_provider_config_from_map(&provider_type, &map)?;
    let config_json = serde_json::to_string(&config).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_provider.serialize_failed",
        )))
    })?;
    let aes_secret = crate::handlers::db::aes_secret(&state.pool).await?;
    let config_json = crate::services::identity_source_secrets::encrypt_idp_config_json(
        &config_json,
        existing.config.as_deref(),
        aes_secret.as_deref(),
    )?;
    let actor = actor(&identity);
    sqlx::query(
        "UPDATE brainid_identity_provider SET name_ = $1, type_ = $2, config_ = $3::json, is_displayed = COALESCE($4, is_displayed), remark_ = COALESCE($5, remark_), update_by = $6, update_time = CURRENT_TIMESTAMP WHERE id_ = $7 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(param.name.clone())
    .bind(&provider_type)
    .bind(config_json)
    .bind(param.displayed)
    .bind(param.remark.clone())
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn idp_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_identity_provider WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_provider.delete_failed_not_found",
        ))));
    }
    let updated = sqlx::query(
        "UPDATE brainid_identity_provider SET is_enabled = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(enabled)
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?
    .rows_affected();
    Ok(ok_response(updated > 0))
}

async fn idp_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    idp_set_status(&state, &id, true, &identity).await
}

async fn idp_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    idp_set_status(&state, &id, false, &identity).await
}

async fn idp_delete(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_identity_provider WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.identity_provider.delete_failed_not_found",
        ))));
    }
    sqlx::query("DELETE FROM brainid_identity_provider WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/list"),
            get(policy_list),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/get/{{id}}"),
            get(policy_detail_by_path),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/regions"),
            get(regions),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/create"),
            post(policy_create),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/update/{{id}}"),
            put(policy_update),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/delete/{{id}}"),
            delete(policy_delete),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/enable/{{id}}"),
            put(policy_enable),
        )
        .route(
            &format!("{API_PREFIX}/authn/authentication_policy/disable/{{id}}"),
            put(policy_disable),
        )
        .route(
            &format!("{API_PREFIX}/authn/mfa/config"),
            get(mfa_get).put(mfa_save),
        )
        .route(&format!("{API_PREFIX}/authn/idp/list"), get(idp_list))
        .route(&format!("{API_PREFIX}/authn/idp/create"), post(idp_create))
        .route(&format!("{API_PREFIX}/authn/idp/update"), put(idp_update))
        .route(&format!("{API_PREFIX}/authn/idp/get/{{id}}"), get(idp_get))
        .route(
            &format!("{API_PREFIX}/authn/idp/enable/{{id}}"),
            put(idp_enable),
        )
        .route(
            &format!("{API_PREFIX}/authn/idp/disable/{{id}}"),
            put(idp_disable),
        )
        .route(
            &format!("{API_PREFIX}/authn/idp/delete/{{id}}"),
            delete(idp_delete),
        )
}

async fn policy_detail_by_path(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    policy_detail(&state, &id).await
}
