use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, RawQuery, State};
use axum::response::Response;
use axum::routing::{delete, get, post, put};
use axum::{Json, Router};
use brainid_application_all::brainid_application_core::exception::app_not_exist_exception;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_communal::entity::app::{AppEntity, AppGroupEntity};
use brainid_communal::enums::app::{AppCertUsingType, AppPolicySubjectType, AppProtocol, AppType};
use brainid_core::web::API_PREFIX;
use brainid_support::constant::FIRST_PARTY_APP_ID_PREFIX;
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use sqlx::postgres::PgRow;
use sqlx::{Postgres, QueryBuilder, Row};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::app::{
    AppAccessPolicyCreateParam, AppAccessPolicyResult, AppAccountCreateParam, AppAccountListResult,
    AppCreateParam, AppCreateResult, AppGroupCreateParam, AppGroupUpdateParam, AppSaveConfigParam,
    AppUpdateParam,
};
use crate::services::app as svc;
use crate::services::wire::{ok_response, page_response};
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

const APP_COLUMNS: &str = "id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_type, init_login_url, authorization_type, require_auth_consent, is_configured, is_enabled, create_by, update_by, remark_, open_api_scopes, open_api_organization_ids, create_time, update_time";

pub const FIRST_PARTY_LOCKED_MESSAGE: &str = "error.mgt.app.first_party_forbidden";

fn is_first_party_app(id: &str) -> bool {
    id.trim().starts_with(FIRST_PARTY_APP_ID_PREFIX)
}

fn first_party_forbidden() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0(FIRST_PARTY_LOCKED_MESSAGE),
        403,
    ))
}

fn forbidden_error(key: &str) -> ApiError {
    ApiError(BrainIdException::with_status(Messages::get0(key), 403))
}

fn bad_request_error(key: &str) -> ApiError {
    ApiError(BrainIdException::with_status(Messages::get0(key), 400))
}

fn parse_string_set(value: Option<String>) -> Vec<String> {
    value
        .as_deref()
        .and_then(|raw| serde_json::from_str::<Vec<String>>(raw).ok())
        .unwrap_or_default()
}

fn decode_app_account_password(raw: &str) -> ApiResult<String> {
    use base64::Engine as _;
    let engines = [
        base64::engine::general_purpose::STANDARD,
        base64::engine::general_purpose::STANDARD_NO_PAD,
        base64::engine::general_purpose::URL_SAFE,
        base64::engine::general_purpose::URL_SAFE_NO_PAD,
    ];
    let decoded = engines
        .iter()
        .find_map(|engine| engine.decode(raw).ok())
        .ok_or_else(|| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
    String::from_utf8(decoded).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    })
}

fn parse_optional_string_set(value: Option<String>) -> Option<std::collections::BTreeSet<String>> {
    value
        .and_then(|raw| {
            serde_json::from_str::<Option<std::collections::BTreeSet<String>>>(&raw).ok()
        })
        .flatten()
}

fn app_from_row(row: &PgRow) -> Result<AppEntity, sqlx::Error> {
    use brainid_communal::enums::app::AuthorizationType;
    let protocol: Option<String> = row.try_get("protocol_")?;
    let kind: Option<String> = row.try_get("type_")?;
    let authorization: Option<String> = row.try_get("authorization_type")?;
    let scopes: Option<String> = row.try_get("open_api_scopes")?;
    let organization_ids: Option<String> = row.try_get("open_api_organization_ids")?;
    Ok(AppEntity {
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
        client_id: row.try_get("client_id")?,
        client_secret: row.try_get("client_secret")?,
        protocol: protocol.as_deref().and_then(AppProtocol::from_code),
        r#type: kind.as_deref().and_then(AppType::from_code),
        template: row.try_get("template_")?,
        icon: row.try_get("icon_")?,
        init_login_url: row.try_get("init_login_url")?,
        authorization_type: authorization
            .as_deref()
            .and_then(AuthorizationType::from_code),
        require_auth_consent: row.try_get("require_auth_consent")?,
        enabled: row.try_get("is_enabled")?,
        configured: row.try_get("is_configured")?,
        open_api_scopes: parse_string_set(scopes),
        open_api_organization_ids: parse_string_set(organization_ids),
        groups: Vec::new(),
    })
}

fn app_group_from_row(row: &PgRow) -> Result<AppGroupEntity, sqlx::Error> {
    use brainid_communal::enums::app::AppGroupType;
    let kind: Option<String> = row.try_get("type_")?;
    Ok(AppGroupEntity {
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
        r#type: kind.as_deref().and_then(AppGroupType::from_code),
    })
}

async fn load_app(pool: &sqlx::PgPool, id: &str) -> Result<Option<AppEntity>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {} FROM brainid_app WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        APP_COLUMNS
    ))
    .bind(id)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(app_from_row).transpose()
}

pub async fn app_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {APP_COLUMNS} FROM brainid_app WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    list_builder
        .push(" AND id_ NOT LIKE ")
        .push_bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"));
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(protocol) = query
        .get("protocol")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder
            .push(" AND protocol_ = ")
            .push_bind(protocol.clone());
    }
    list_builder.push(" ORDER BY update_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let loader = application_loader(&state);
    let mut items = Vec::new();
    for row in &rows {
        let entity = app_from_row(row)?;
        let service = entity
            .template
            .as_deref()
            .and_then(|template| loader.get_application_service(template).ok());
        let icon = service.as_ref().map(|value| value.base64_icon());
        let description = service.as_ref().map(|value| value.description());
        items.push(svc::app_list_result(
            &entity,
            icon.as_deref(),
            description.as_deref(),
        ));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_app WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    count_builder
        .push(" AND id_ NOT LIKE ")
        .push_bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"));
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(protocol) = query
        .get("protocol")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND protocol_ = ")
            .push_bind(protocol.clone());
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

async fn app_get(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    if is_first_party_app(&id) {
        return Err(first_party_forbidden());
    }
    let Some(entity) = load_app(&state.pool, &id).await? else {
        return Ok(ok_response(None::<crate::models::app::AppGetResult>));
    };
    let rows = sqlx::query(
        "SELECT group_id FROM brainid_app_group_association WHERE app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_all(&state.pool)
    .await?;
    let mut group_ids = Vec::new();
    for row in &rows {
        let group_id: Option<String> = row.try_get("group_id")?;
        if let Some(group_id) = group_id {
            group_ids.push(group_id);
        }
    }
    let protocol_name = entity.protocol.map(|protocol| protocol.desc());
    let loader = application_loader(&state);
    let service = entity
        .template
        .as_deref()
        .and_then(|template| loader.get_application_service(template).ok());
    let icon = service.as_ref().map(|value| value.base64_icon());
    let mut result = svc::app_get_result(&entity, group_ids, protocol_name, icon.as_deref());
    let raw_sets = sqlx::query(
        "SELECT open_api_scopes::text AS open_api_scopes, open_api_organization_ids::text AS open_api_organization_ids, logout_notification_url FROM brainid_app WHERE id_ = $1",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    if let Some(row) = raw_sets {
        let scopes: Option<String> = row.try_get("open_api_scopes")?;
        let organizations: Option<String> = row.try_get("open_api_organization_ids")?;
        result.open_api_scopes = parse_optional_string_set(scopes);
        result.open_api_organization_ids = parse_optional_string_set(organizations);
        result.logout_notification_url = row.try_get("logout_notification_url")?;
    }
    redact_client_secret_for_caller(&mut result, &identity);
    if !identity.is_open_api()
        && let Some(stored) = result.client_secret.take()
    {
        result.client_secret = reveal_client_secret(&state.pool, &stored).await?;
    }
    Ok(ok_response(result))
}

fn redact_client_secret_for_caller(
    result: &mut crate::models::app::AppGetResult,
    identity: &AdminIdentity,
) {
    if identity.is_open_api() {
        // Open-API callers must never receive application client secrets.
        result.client_secret = None;
    }
}

/// Reveals an encrypted client-secret envelope for authenticated Admin Console callers. Legacy
/// plaintext values are returned unchanged; Open-API callers never reach this path.
async fn reveal_client_secret(pool: &sqlx::PgPool, stored: &str) -> ApiResult<Option<String>> {
    if stored.trim().is_empty() || !brainid_support::crypto::is_client_secret_envelope(stored) {
        return Ok(Some(stored.to_string()));
    }
    let decrypt_error = || {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app.client_secret_decrypt_failed",
        )))
    };
    let (_, encrypted) =
        brainid_support::crypto::parse_client_secret_envelope(stored).ok_or_else(decrypt_error)?;
    let db_key = crate::handlers::db::aes_secret(pool).await?;
    brainid_support::crypto::decrypt_at_rest(encrypted, db_key.as_deref())
        .map(Some)
        .map_err(|_| decrypt_error())
}

async fn app_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    let Some(existing) = load_app(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app.operation_failed_not_found",
        ))));
    };
    if is_first_party_app(&id) {
        return Err(first_party_forbidden());
    }
    if identity.is_open_api() {
        enforce_open_api_app_update(&identity, &param)?;
    }
    let merged = svc::merge_app_update(&existing, &param)?;
    let current_logout_notification_url: Option<String> =
        sqlx::query_scalar("SELECT logout_notification_url FROM brainid_app WHERE id_ = $1")
            .bind(&id)
            .fetch_optional(&state.pool)
            .await?
            .flatten();
    let logout_notification_url = match param.logout_notification_url.as_deref() {
        Some(raw) => svc::normalize_logout_notification_url(raw)?,
        None => current_logout_notification_url,
    };
    if !logout_notification_url
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.app.logout_notification_url.required"),
        ])));
    }
    let actor = actor(&identity);
    let scopes_json = serde_json::to_string(&merged.open_api_scopes).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    })?;
    let orgs_json = serde_json::to_string(&merged.open_api_organization_ids).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )))
    })?;
    let mut tx = state.pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_app SET name_ = $1, icon_ = $2, authorization_type = $3, remark_ = $4, open_api_scopes = $5, open_api_organization_ids = $6, require_auth_consent = COALESCE($7, require_auth_consent), update_by = $8, update_time = CURRENT_TIMESTAMP WHERE id_ = $9",
    )
    .bind(merged.name.clone())
    .bind(merged.icon.clone())
    .bind(merged.authorization_type.map(|value| value.code_str()))
    .bind(merged.base.remark.clone())
    .bind(scopes_json)
    .bind(orgs_json)
    .bind(merged.require_auth_consent)
    .bind(&actor)
    .bind(&id)
    .execute(&mut *tx)
    .await?;
    sqlx::query("UPDATE brainid_app SET logout_notification_url = $1 WHERE id_ = $2")
        .bind(logout_notification_url.as_deref())
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    if let Some(group_ids) = &param.group_ids {
        let rows = sqlx::query(
            "SELECT group_id FROM brainid_app_group_association WHERE app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(&id)
        .fetch_all(&mut *tx)
        .await?;
        let mut existing_group_ids = Vec::new();
        for row in &rows {
            let group_id: Option<String> = row.try_get("group_id")?;
            if let Some(group_id) = group_id {
                existing_group_ids.push(group_id);
            }
        }
        let (add, remove) = svc::app_group_association_diff(&existing_group_ids, group_ids);
        for group_id in add {
            sqlx::query(
                "INSERT INTO brainid_app_group_association (id_, group_id, app_id, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(uuid::Uuid::new_v4().to_string())
            .bind(&group_id)
            .bind(&id)
            .bind(&actor)
            .execute(&mut *tx)
            .await?;
        }
        for group_id in remove {
            sqlx::query(
                "DELETE FROM brainid_app_group_association WHERE group_id = $1 AND app_id = $2",
            )
            .bind(&group_id)
            .bind(&id)
            .execute(&mut *tx)
            .await?;
        }
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn app_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
    identity: &AdminIdentity,
) -> ApiResult<Response> {
    if is_first_party_app(id) {
        return Err(first_party_forbidden());
    }
    let Some(_) = load_app(&state.pool, id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app.operation_failed_not_found",
        ))));
    };
    if enabled {
        let logout_notification_url: Option<String> =
            sqlx::query_scalar("SELECT logout_notification_url FROM brainid_app WHERE id_ = $1")
                .bind(id)
                .fetch_optional(&state.pool)
                .await?
                .flatten();
        if !logout_notification_url
            .as_deref()
            .is_some_and(|value| !value.trim().is_empty())
        {
            return Err(ApiError(crate::services::setting::constraint_violation(&[
                Messages::get0("validation.mgt.app.logout_notification_url.required"),
            ])));
        }
    }
    let updated = sqlx::query(
        "UPDATE brainid_app SET is_enabled = $1, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $3",
    )
    .bind(enabled)
    .bind(actor(identity))
    .bind(id)
    .execute(&state.pool)
    .await?
    .rows_affected();
    Ok(ok_response(updated > 0))
}

async fn app_enable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_set_status(&state, &id, true, &identity).await
}

async fn app_disable(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_set_status(&state, &id, false, &identity).await
}

async fn app_cert_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(app_id) = query.get("appId").filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.app_id.required"),
        ])));
    };
    let mut builder = QueryBuilder::<Postgres>::new(
        "SELECT id_, app_id, sign_algo, key_long, cert_, using_type FROM brainid_app_cert WHERE app_id = ",
    );
    builder.push_bind(app_id.clone());
    builder.push(" AND (is_deleted IS NULL OR is_deleted = FALSE)");
    if let Some(using_type) = query
        .get("usingType")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND using_type = ")
            .push_bind(using_type.clone());
    }
    let rows = builder.build().fetch_all(&state.pool).await?;
    let mut results = Vec::new();
    for row in &rows {
        let using_type: Option<String> = row.try_get("using_type")?;
        results.push(crate::models::app::AppCertListResult {
            id: row.try_get("id_")?,
            app_id: row.try_get("app_id")?,
            sign_algo: row.try_get("sign_algo")?,
            key_long: row.try_get("key_long")?,
            cert: row.try_get("cert_")?,
            using_type: using_type.as_deref().and_then(AppCertUsingType::from_code),
        });
    }
    Ok(ok_response(results))
}

async fn app_groups(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(
        "SELECT g.id_, g.name_, g.code_, g.type_, g.remark_, g.create_by, g.create_time, g.update_by, g.update_time, (SELECT COUNT(*) FROM brainid_app_group_association a WHERE a.group_id = g.id_ AND (a.is_deleted IS NULL OR a.is_deleted = FALSE)) AS app_count FROM brainid_app_group g WHERE (g.is_deleted IS NULL OR g.is_deleted = FALSE)",
    );
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND g.name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(code) = query.get("code").filter(|value| !value.trim().is_empty()) {
        list_builder
            .push(" AND g.code_ LIKE ")
            .push_bind(format!("%{code}%"));
    }
    if let Some(kind) = query.get("type").filter(|value| !value.trim().is_empty()) {
        list_builder.push(" AND g.type_ = ").push_bind(kind.clone());
    }
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder.push(" AND EXISTS (SELECT 1 FROM brainid_app_group_association a2 JOIN brainid_app p2 ON p2.id_ = a2.app_id WHERE a2.group_id = g.id_ AND p2.name_ LIKE ").push_bind(format!("%{app_name}%"));
        list_builder.push(" AND (a2.is_deleted IS NULL OR a2.is_deleted = FALSE) AND (p2.is_deleted IS NULL OR p2.is_deleted = FALSE))");
    }
    list_builder.push(" ORDER BY g.update_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        let entity = app_group_from_row(row)?;
        let app_count: Option<i64> = row.try_get("app_count")?;
        items.push(svc::app_group_list_result(&AppGroupRow {
            entity,
            app_count: app_count.map(|value| value.to_string()),
        }));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_app_group g WHERE (g.is_deleted IS NULL OR g.is_deleted = FALSE)",
    );
    if let Some(name) = query.get("name").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND g.name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    if let Some(code) = query.get("code").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND g.code_ LIKE ")
            .push_bind(format!("%{code}%"));
    }
    if let Some(kind) = query.get("type").filter(|value| !value.trim().is_empty()) {
        count_builder
            .push(" AND g.type_ = ")
            .push_bind(kind.clone());
    }
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder.push(" AND EXISTS (SELECT 1 FROM brainid_app_group_association a2 JOIN brainid_app p2 ON p2.id_ = a2.app_id WHERE a2.group_id = g.id_ AND p2.name_ LIKE ").push_bind(format!("%{app_name}%"));
        count_builder.push(" AND (a2.is_deleted IS NULL OR a2.is_deleted = FALSE) AND (p2.is_deleted IS NULL OR p2.is_deleted = FALSE))");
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

async fn app_group_get(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let row = sqlx::query(
        "SELECT id_, name_, code_, type_, remark_, create_by, create_time, update_by, update_time FROM brainid_app_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    let result = match row {
        Some(row) => Some(svc::app_group_get_result(&app_group_from_row(&row)?)),
        None => None,
    };
    Ok(ok_response(result))
}

async fn app_group_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppGroupCreateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .name
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.group_name.required"));
    }
    if param
        .code
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.group_code.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    if let Some(name) = param.name.as_deref() {
        let exists: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_app_group WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(name.trim())
        .fetch_one(&state.pool)
        .await?;
        if exists > 0 {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.app_group.name_exists",
            ))));
        }
    }
    let actor = actor(&identity);
    sqlx::query(
        "INSERT INTO brainid_app_group (id_, name_, code_, type_, create_by, update_by, is_deleted, remark_, create_time, update_time) VALUES ($1, $2, $3, 'custom', $4, $4, FALSE, $5, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
    )
    .bind(uuid::Uuid::new_v4().to_string())
    .bind(param.name.clone())
    .bind(param.code.clone())
    .bind(&actor)
    .bind(param.remark.clone())
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn app_group_update(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppGroupUpdateParam>,
) -> ApiResult<Response> {
    let Some(id) = param.id.clone().filter(|value| !value.trim().is_empty()) else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.id.required"),
        ])));
    };
    if let Some(name) = param
        .name
        .as_deref()
        .filter(|value| !value.trim().is_empty())
    {
        let exists: i64 = sqlx::query_scalar(
            "SELECT COUNT(*) FROM brainid_app_group WHERE name_ = $1 AND id_ <> $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(name.trim())
        .bind(&id)
        .fetch_one(&state.pool)
        .await?;
        if exists > 0 {
            return Err(ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.app_group.name_exists",
            ))));
        }
    }
    let actor = actor(&identity);
    let updated = sqlx::query(
        "UPDATE brainid_app_group SET name_ = COALESCE($1, name_), code_ = COALESCE($2, code_), remark_ = COALESCE($3, remark_), update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $5 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(param.name.clone())
    .bind(param.code.clone())
    .bind(param.remark.clone())
    .bind(&actor)
    .bind(&id)
    .execute(&state.pool)
    .await?
    .rows_affected();
    if updated == 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app_group.operation_failed_not_found",
        ))));
    }
    Ok(ok_response(true))
}

async fn app_group_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_app_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app_group.operation_failed_not_found",
        ))));
    }
    let mut tx = state.pool.begin().await?;
    sqlx::query("DELETE FROM brainid_app_group WHERE id_ = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    sqlx::query("DELETE FROM brainid_app_group_association WHERE group_id = $1")
        .bind(&id)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

fn application_loader(
    state: &AppState,
) -> brainid_application_all::brainid_application_core::ApplicationServiceLoader {
    let server = brainid_core::context::ServerProperties::from_env();
    crate::repository::build_application_loader(
        &state.pool,
        &server.auth_public_base_url,
        &server.uc_public_base_url,
    )
}

const POLICY_FROM: &str = "FROM brainid_app_access_policy a INNER JOIN brainid_app app ON a.app_id = app.id_ AND (app.is_deleted IS NULL OR app.is_deleted = FALSE) INNER JOIN (SELECT id_, name_ AS name FROM brainid_user_group WHERE (is_deleted IS NULL OR is_deleted = FALSE) UNION ALL SELECT id_, name_ AS name FROM brainid_organization WHERE (is_deleted IS NULL OR is_deleted = FALSE) UNION ALL SELECT id_, username_ AS name FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE) UNION ALL SELECT id_, name_ AS name FROM brainid_position WHERE (is_deleted IS NULL OR is_deleted = FALSE)) subject ON a.subject_id = subject.id_ WHERE (a.is_deleted IS NULL OR a.is_deleted = FALSE)";

fn push_policy_filters(builder: &mut QueryBuilder<'_, Postgres>, query: &HashMap<String, String>) {
    if let Some(subject_type) = query
        .get("subjectType")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND a.subject_type = ")
            .push_bind(subject_type.trim().to_string());
    }
    if let Some(subject_name) = query
        .get("subjectName")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND subject.name LIKE ")
            .push_bind(format!("%{}%", subject_name.trim()));
    }
    if let Some(subject_id) = query
        .get("subjectId")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND a.subject_id = ")
            .push_bind(subject_id.trim().to_string());
    }
    if let Some(app_id) = query.get("appId").filter(|value| !value.trim().is_empty()) {
        builder
            .push(" AND a.app_id = ")
            .push_bind(app_id.trim().to_string());
    }
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND app.name_ LIKE ")
            .push_bind(format!("%{}%", app_name.trim()));
    }
}

async fn app_access_policy_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let has_subject_id = query
        .get("subjectId")
        .is_some_and(|value| !value.trim().is_empty());
    let has_app_id = query
        .get("appId")
        .is_some_and(|value| !value.trim().is_empty());
    if !has_subject_id && !has_app_id {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.communal.app_access_policy.subject_required",
        ))));
    }
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT a.id_, a.app_id, a.subject_id, a.subject_type, a.is_enabled, a.create_time, subject.name AS subject_name, app.name_ AS app_name, app.icon_ AS app_icon, app.template_ AS app_template, app.protocol_ AS app_protocol, app.type_ AS app_type {POLICY_FROM}"
    ));
    push_policy_filters(&mut list_builder, &query);
    list_builder.push(" LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let loader = application_loader(&state);
    let mut items = Vec::new();
    for row in &rows {
        let subject_type: Option<String> = row.try_get("subject_type")?;
        let app_template: Option<String> = row.try_get("app_template")?;
        let mut app_icon: Option<String> = row.try_get("app_icon")?;
        if app_icon
            .as_deref()
            .is_none_or(|value| value.trim().is_empty())
            && let Some(template) = app_template.as_deref()
            && let Ok(service) = loader.get_application_service(template)
        {
            app_icon = Some(service.base64_icon());
        }
        items.push(AppAccessPolicyResult {
            id: row.try_get("id_")?,
            app_id: row.try_get("app_id")?,
            app_name: row.try_get("app_name")?,
            app_icon,
            app_template,
            app_protocol: row.try_get("app_protocol")?,
            app_type: row.try_get("app_type")?,
            subject_id: row.try_get("subject_id")?,
            subject_name: row.try_get("subject_name")?,
            subject_type: subject_type
                .as_deref()
                .and_then(AppPolicySubjectType::from_code),
            enabled: row.try_get("is_enabled")?,
            create_time: row.try_get("create_time")?,
        });
    }
    let mut count_builder =
        QueryBuilder::<Postgres>::new(format!("SELECT COUNT(DISTINCT a.id_) {POLICY_FROM}"));
    push_policy_filters(&mut count_builder, &query);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn app_access_policy_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppAccessPolicyCreateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .app_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.app_id.required"));
    }
    let subject_ids = match param.subject_ids.clone() {
        Some(ids) => ids,
        None => {
            messages.push(Messages::get0("validation.mgt.subject.required"));
            Vec::new()
        }
    };
    let subject_type = match param.subject_type {
        Some(value) => value,
        None => {
            messages.push(Messages::get0("validation.mgt.subject_type.required"));
            AppPolicySubjectType::User
        }
    };
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let actor = actor(&identity);
    let app_id = param.app_id.clone().unwrap_or_default();
    let mut tx = state.pool.begin().await?;
    for subject_id in subject_ids {
        let existing: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_app_access_policy WHERE app_id = $1 AND subject_id = $2 AND subject_type = $3 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(&app_id)
        .bind(&subject_id)
        .bind(subject_type.code_str())
        .fetch_optional(&mut *tx)
        .await?;
        if let Some(id) = existing {
            sqlx::query("UPDATE brainid_app_access_policy SET is_enabled = TRUE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
                .bind(&id)
                .bind(&actor)
                .execute(&mut *tx)
                .await?;
        } else {
            sqlx::query("INSERT INTO brainid_app_access_policy (id_, app_id, subject_id, subject_type, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, TRUE, $5, $5, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
                .bind(uuid::Uuid::new_v4().to_string())
                .bind(&app_id)
                .bind(&subject_id)
                .bind(subject_type.code_str())
                .bind(&actor)
                .execute(&mut *tx)
                .await?;
        }
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn app_access_policy_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_app_access_policy WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_none() {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app_access_policy.delete_failed_not_found",
        ))));
    }
    sqlx::query("UPDATE brainid_app_access_policy SET is_deleted = TRUE WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn app_access_policy_set_status(
    state: &AppState,
    id: &str,
    enabled: bool,
) -> ApiResult<Response> {
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_app_access_policy WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_none() {
        let key = if enabled {
            "error.mgt.app_access_policy.enable_failed_not_found"
        } else {
            "error.mgt.app_access_policy.disable_failed_not_found"
        };
        return Err(ApiError(BrainIdException::new(Messages::get0(key))));
    }
    let updated = sqlx::query(
        "UPDATE brainid_app_access_policy SET is_enabled = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .bind(enabled)
    .execute(&state.pool)
    .await?
    .rows_affected();
    Ok(ok_response(updated > 0))
}

async fn app_access_policy_enable(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_access_policy_set_status(&state, &id, true).await
}

async fn app_access_policy_disable(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_access_policy_set_status(&state, &id, false).await
}

async fn app_create(
    State(state): State<AppState>,
    Json(param): Json<AppCreateParam>,
) -> ApiResult<Response> {
    svc::app_create_validation(&param)?;
    let loader = application_loader(&state);
    let template = param.template.clone().unwrap_or_default();
    let service = loader.get_application_service(&template)?;
    let name = param.name.clone().unwrap_or_default();
    let icon = param.icon.clone().unwrap_or_default();
    let remark = param.remark.clone().unwrap_or_default();
    let id = match &param.group_ids {
        Some(groups) if !groups.is_empty() => {
            service
                .create_with_groups(&name, &icon, &remark, groups)
                .await?
        }
        _ => service.create(&name, &icon, &remark).await?,
    };
    Ok(ok_response(AppCreateResult { id: Some(id) }))
}

async fn app_delete(State(state): State<AppState>, Path(id): Path<String>) -> ApiResult<Response> {
    if is_first_party_app(&id) {
        return Err(first_party_forbidden());
    }
    let Some(entity) = load_app(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app.operation_failed_not_found",
        ))));
    };
    let loader = application_loader(&state);
    let template = entity.template.clone().unwrap_or_default();
    let service = loader.get_application_service(&template)?;
    service.delete(&id).await?;
    sqlx::query("UPDATE brainid_app_group_association SET is_deleted = TRUE WHERE app_id = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn app_save_config(
    State(state): State<AppState>,
    Json(param): Json<AppSaveConfigParam>,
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
        .template
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.template.required"));
    }
    if param.config.is_none() {
        messages.push(Messages::get0("validation.mgt.configuration.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let id = param.id.clone().unwrap_or_default();
    if is_first_party_app(&id) {
        return Err(first_party_forbidden());
    }
    let Some(existing) = load_app(&state.pool, &id).await? else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app.operation_failed_not_found",
        ))));
    };
    let requested_template = param.template.as_deref().unwrap_or_default().trim();
    let existing_template = existing.template.as_deref().unwrap_or_default().trim();
    if requested_template.is_empty() || !requested_template.eq_ignore_ascii_case(existing_template)
    {
        return Err(bad_request_error("error.mgt.app.template_mismatch"));
    }
    let loader = application_loader(&state);
    let service = loader.get_application_service(existing_template)?;
    let config = param.config.clone().unwrap_or_default();
    service.save_config(&id, config).await?;
    Ok(ok_response(true))
}

async fn app_get_config(
    State(state): State<AppState>,
    Path(app_id): Path<String>,
) -> ApiResult<Response> {
    if is_first_party_app(&app_id) {
        return Err(first_party_forbidden());
    }
    let Some(entity) = load_app(&state.pool, &app_id).await? else {
        return Err(ApiError(app_not_exist_exception()));
    };
    let loader = application_loader(&state);
    let template = entity.template.clone().unwrap_or_default();
    let service = loader.get_application_service(&template)?;
    let config = service.get_config(&app_id).await?;
    Ok(ok_response(config))
}

async fn app_template_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let loader = application_loader(&state);
    let results = svc::app_templates(
        &loader.get_application_service_list(),
        AppType::Standard,
        query.get("name").map(String::as_str),
    );
    Ok(ok_response(results))
}

async fn app_template_form_schema(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let Some(code) = query
        .get("code")
        .filter(|value| !value.trim().is_empty())
        .cloned()
    else {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.template_code.required"),
        ])));
    };
    let loader = application_loader(&state);
    Ok(ok_response(svc::app_template_form_schema(&loader, &code)))
}

fn push_account_filters(builder: &mut QueryBuilder<'_, Postgres>, query: &HashMap<String, String>) {
    if let Some(username) = query
        .get("username")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND u.username_ LIKE ")
            .push_bind(format!("%{}%", username.trim()));
    }
    if let Some(user_id) = query.get("userId").filter(|value| !value.trim().is_empty()) {
        builder
            .push(" AND u.id_ = ")
            .push_bind(user_id.trim().to_string());
    }
    if let Some(account) = query
        .get("account")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND a.account_ LIKE ")
            .push_bind(format!("%{}%", account.trim()));
    }
    if let Some(app_id) = query.get("appId").filter(|value| !value.trim().is_empty()) {
        builder
            .push(" AND a.app_id = ")
            .push_bind(app_id.trim().to_string());
    }
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        builder
            .push(" AND p.name_ LIKE ")
            .push_bind(format!("%{}%", app_name.trim()));
    }
}

const ACCOUNT_FROM: &str = "FROM brainid_app_account a LEFT JOIN brainid_user u ON a.user_id = u.id_ AND (u.is_deleted IS NULL OR u.is_deleted = FALSE) LEFT JOIN brainid_app p ON a.app_id = p.id_ AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) WHERE (a.is_deleted IS NULL OR a.is_deleted = FALSE)";

async fn app_account_list(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT a.id_, a.app_id, a.user_id, a.account_, a.create_time, a.default_, u.username_ AS username, p.name_ AS app_name, p.template_ AS app_template, p.protocol_ AS app_protocol, p.type_ AS app_type {ACCOUNT_FROM}"
    ));
    push_account_filters(&mut list_builder, &query);
    list_builder.push(" LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let mut items = Vec::new();
    for row in &rows {
        items.push(AppAccountListResult {
            id: row.try_get("id_")?,
            app_id: row.try_get("app_id")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            app_protocol: row.try_get("app_protocol")?,
            app_type: row.try_get("app_type")?,
            user_id: row.try_get("user_id")?,
            username: row.try_get("username")?,
            account: row.try_get("account_")?,
            create_time: row.try_get("create_time")?,
            defaulted: row.try_get("default_")?,
        });
    }
    let mut count_builder =
        QueryBuilder::<Postgres>::new(format!("SELECT COUNT(DISTINCT a.id_) {ACCOUNT_FROM}"));
    push_account_filters(&mut count_builder, &query);
    let total: i64 = count_builder
        .build_query_scalar()
        .fetch_one(&state.pool)
        .await?;
    Ok(page_response(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    )))
}

async fn app_account_create(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<AppAccountCreateParam>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    if param
        .app_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.app_id.required"));
    }
    if param
        .user_id
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.user_id.required"));
    }
    if param
        .account
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(Messages::get0("validation.mgt.account_name.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let app_id = param.app_id.clone().unwrap_or_default();
    let user_id = param.user_id.clone().unwrap_or_default();
    let account = param.account.clone().unwrap_or_default();
    let existing = sqlx::query(
        "SELECT account_, default_ FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&app_id)
    .bind(&user_id)
    .fetch_all(&state.pool)
    .await?;
    if existing.iter().any(|row| {
        row.try_get::<Option<String>, _>("account_")
            .ok()
            .flatten()
            .as_deref()
            == Some(account.as_str())
    }) {
        return Err(ApiError(BrainIdException::detailed(
            "app_account_exist",
            Messages::get0("error.communal.app.account_exist"),
            500,
        )));
    }
    if param.defaulted == Some(true) {
        let mut has_default = false;
        for row in &existing {
            if row.try_get::<Option<bool>, _>("default_")?.unwrap_or(false) {
                has_default = true;
            }
        }
        if has_default {
            return Err(ApiError(BrainIdException::detailed(
                "app_default_account_exist",
                Messages::get0("error.communal.app.default_account_exist"),
                500,
            )));
        }
    }
    let mut encrypted = None;
    if let Some(password) = param
        .password
        .as_deref()
        .filter(|value| !value.trim().is_empty())
    {
        let plain = decode_app_account_password(password)?;
        encrypted = crate::handlers::db::encrypt_secret(&state.pool, &plain).await?;
    }
    let actor = actor(&identity);
    sqlx::query("INSERT INTO brainid_app_account (id_, app_id, user_id, account_, password_, default_, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $7, $7, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&app_id)
        .bind(&user_id)
        .bind(&account)
        .bind(encrypted)
        .bind(param.defaulted)
        .bind(&actor)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn app_account_delete(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_app_account WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_none() {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app_account.delete_failed_not_found",
        ))));
    }
    sqlx::query("UPDATE brainid_app_account SET is_deleted = TRUE WHERE id_ = $1")
        .bind(&id)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn app_account_set_default(
    state: &AppState,
    id: &str,
    defaulted: bool,
) -> ApiResult<Response> {
    use brainid_application_all::brainid_application_core::exception::app_account_not_exist_exception;
    let row = sqlx::query(
        "SELECT app_id, user_id, default_ FROM brainid_app_account WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(id)
    .fetch_optional(&state.pool)
    .await?;
    let Some(row) = row else {
        return Err(ApiError(app_account_not_exist_exception()));
    };
    let app_id: Option<String> = row.try_get("app_id")?;
    let user_id: Option<String> = row.try_get("user_id")?;
    let current: Option<bool> = row.try_get("default_")?;
    if current == Some(defaulted) || (!defaulted && current.is_none()) {
        return Ok(ok_response(true));
    }
    if defaulted {
        let existing: Option<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND default_ = TRUE AND id_ <> $3 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(app_id.as_deref())
        .bind(user_id.as_deref())
        .bind(id)
        .fetch_optional(&state.pool)
        .await?;
        if existing.is_some() {
            return Err(ApiError(BrainIdException::detailed(
                "app_default_account_exist",
                Messages::get0("error.communal.app.default_account_exist"),
                500,
            )));
        }
    }
    let value = if defaulted { Some(true) } else { None };
    sqlx::query("UPDATE brainid_app_account SET default_ = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(id)
        .bind(value)
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn app_account_activate_default(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_account_set_default(&state, &id, true).await
}

async fn app_account_deactivate_default(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> ApiResult<Response> {
    app_account_set_default(&state, &id, false).await
}

async fn app_group_remove_association(
    State(state): State<AppState>,
    Path(id): Path<String>,
    RawQuery(raw): RawQuery,
) -> ApiResult<Response> {
    let mut app_ids: Vec<String> = Vec::new();
    if let Some(raw) = raw {
        for (key, value) in url::form_urlencoded::parse(raw.as_bytes()) {
            if key == "appIds" {
                for part in value.split(',') {
                    let trimmed = part.trim();
                    if !trimmed.is_empty() {
                        app_ids.push(trimmed.to_string());
                    }
                }
            }
        }
    }
    if app_ids.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(&[
            Messages::get0("validation.mgt.app_id.required"),
        ])));
    }
    let exists: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_app_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&id)
    .fetch_one(&state.pool)
    .await?;
    if exists == 0 {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.app_group.operation_failed_not_found",
        ))));
    }
    for app_id in &app_ids {
        sqlx::query("UPDATE brainid_app_group_association SET is_deleted = TRUE WHERE group_id = $1 AND app_id = $2")
            .bind(&id)
            .bind(app_id)
            .execute(&state.pool)
            .await?;
    }
    Ok(ok_response(true))
}

async fn app_group_app_list(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let page = parse_page(&query);
    validate_page(&page)?;
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {APP_COLUMNS} FROM brainid_app WHERE (is_deleted IS NULL OR is_deleted = FALSE) AND id_ IN (SELECT app_id FROM brainid_app_group_association WHERE group_id = "
    ));
    list_builder.push_bind(id.clone());
    list_builder.push(" AND (is_deleted IS NULL OR is_deleted = FALSE)) AND id_ NOT LIKE ");
    list_builder.push_bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"));
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        list_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{}%", app_name.trim()));
    }
    list_builder.push(" ORDER BY create_time DESC NULLS LAST LIMIT ");
    list_builder.push_bind(i64::from(page.page_size));
    list_builder.push(" OFFSET ");
    list_builder.push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(&state.pool).await?;
    let loader = application_loader(&state);
    let mut items = Vec::new();
    for row in &rows {
        let entity = app_from_row(row)?;
        let service = entity
            .template
            .as_deref()
            .and_then(|template| loader.get_application_service(template).ok());
        let icon = service.as_ref().map(|value| value.base64_icon());
        let description = service.as_ref().map(|value| value.description());
        items.push(svc::app_list_result(
            &entity,
            icon.as_deref(),
            description.as_deref(),
        ));
    }
    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(DISTINCT app.id_) FROM brainid_app app INNER JOIN brainid_app_group_association ass ON app.id_ = ass.app_id AND (ass.is_deleted IS NULL OR ass.is_deleted = FALSE) WHERE ass.group_id = ",
    );
    count_builder.push_bind(id);
    count_builder
        .push(" AND (app.is_deleted IS NULL OR app.is_deleted = FALSE) AND app.id_ NOT LIKE ")
        .push_bind(format!("{FIRST_PARTY_APP_ID_PREFIX}%"));
    if let Some(app_name) = query
        .get("appName")
        .filter(|value| !value.trim().is_empty())
    {
        count_builder
            .push(" AND app.name_ LIKE ")
            .push_bind(format!("%{}%", app_name.trim()));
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
fn enforce_open_api_app_update(identity: &AdminIdentity, param: &AppUpdateParam) -> ApiResult<()> {
    let changes_protected_field = param.open_api_scopes.is_some()
        || param.open_api_organization_ids.is_some()
        || param.logout_notification_url.is_some();
    if !changes_protected_field {
        return Ok(());
    }
    if !identity.holds_open_api_scope("system:write") {
        return Err(forbidden_error("error.mgt.app.scope_write_forbidden"));
    }
    if let Some(scopes) = &param.open_api_scopes
        && !scopes
            .iter()
            .all(|scope| identity.holds_open_api_scope(scope))
    {
        return Err(forbidden_error("error.mgt.app.scope_subset_forbidden"));
    }
    if let Some(organization_ids) = &param.open_api_organization_ids
        && !organization_ids.iter().all(|organization_id| {
            identity
                .open_api_organization_ids
                .iter()
                .any(|owned| owned == organization_id)
        })
    {
        return Err(forbidden_error("error.mgt.app.scope_subset_forbidden"));
    }
    Ok(())
}

pub fn router() -> Router<AppState> {
    let mut router = router_without_app_list();
    router = router.route(&format!("{API_PREFIX}/app/list"), get(app_list));
    router
}

pub fn router_without_app_list() -> Router<AppState> {
    Router::new()
        .route(&format!("{API_PREFIX}/app/create"), post(app_create))
        .route(
            &format!("{API_PREFIX}/app/delete/{{id}}"),
            delete(app_delete),
        )
        .route(&format!("{API_PREFIX}/app/update"), put(app_update))
        .route(
            &format!("{API_PREFIX}/app/save/config"),
            put(app_save_config),
        )
        .route(
            &format!("{API_PREFIX}/app/get/config/{{appId}}"),
            get(app_get_config),
        )
        .route(&format!("{API_PREFIX}/app/get/{{id}}"), get(app_get))
        .route(&format!("{API_PREFIX}/app/enable/{{id}}"), put(app_enable))
        .route(
            &format!("{API_PREFIX}/app/disable/{{id}}"),
            put(app_disable),
        )
        .route(
            &format!("{API_PREFIX}/app/template/list"),
            get(app_template_list),
        )
        .route(
            &format!("{API_PREFIX}/app/template/form_schema"),
            get(app_template_form_schema),
        )
        .route(&format!("{API_PREFIX}/app/cert/list"), get(app_cert_list))
        .route(
            &format!("{API_PREFIX}/app/access_policy/list"),
            get(app_access_policy_list),
        )
        .route(
            &format!("{API_PREFIX}/app/access_policy/create"),
            post(app_access_policy_create),
        )
        .route(
            &format!("{API_PREFIX}/app/access_policy/delete/{{id}}"),
            delete(app_access_policy_delete),
        )
        .route(
            &format!("{API_PREFIX}/app/access_policy/enable/{{id}}"),
            put(app_access_policy_enable),
        )
        .route(
            &format!("{API_PREFIX}/app/access_policy/disable/{{id}}"),
            put(app_access_policy_disable),
        )
        .route(
            &format!("{API_PREFIX}/app/account/list"),
            get(app_account_list),
        )
        .route(
            &format!("{API_PREFIX}/app/account/create"),
            post(app_account_create),
        )
        .route(
            &format!("{API_PREFIX}/app/account/delete/{{id}}"),
            delete(app_account_delete),
        )
        .route(
            &format!("{API_PREFIX}/app/account/activate_default/{{id}}"),
            put(app_account_activate_default),
        )
        .route(
            &format!("{API_PREFIX}/app/account/deactivate_default/{{id}}"),
            put(app_account_deactivate_default),
        )
        .route(&format!("{API_PREFIX}/app/group/list"), get(app_groups))
        .route(
            &format!("{API_PREFIX}/app/group/get/{{id}}"),
            get(app_group_get),
        )
        .route(
            &format!("{API_PREFIX}/app/group/create"),
            post(app_group_create),
        )
        .route(
            &format!("{API_PREFIX}/app/group/update"),
            put(app_group_update),
        )
        .route(
            &format!("{API_PREFIX}/app/group/delete/{{id}}"),
            delete(app_group_delete),
        )
        .route(
            &format!("{API_PREFIX}/app/group/remove_association/{{id}}"),
            delete(app_group_remove_association),
        )
        .route(
            &format!("{API_PREFIX}/app/group/{{id}}/app_list"),
            get(app_group_app_list),
        )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_optional_scope_sets_distinguishing_null_from_empty() {
        assert_eq!(parse_optional_string_set(None), None);
        assert_eq!(parse_optional_string_set(Some("null".to_string())), None);
        assert_eq!(
            parse_optional_string_set(Some("[]".to_string())),
            Some(std::collections::BTreeSet::new())
        );
        let parsed = parse_optional_string_set(Some("[\"b\",\"a\"]".to_string())).unwrap();
        assert_eq!(
            parsed.into_iter().collect::<Vec<_>>(),
            vec!["a".to_string(), "b".to_string()]
        );
    }

    #[test]
    fn first_party_app_ids_follow_the_reserved_prefix() {
        assert!(is_first_party_app("first-party-mgt"));
        assert!(is_first_party_app("first-party-uc"));
        assert!(is_first_party_app(" first-party-other "));
        assert!(!is_first_party_app("app-1"));
        assert!(!is_first_party_app("my-first-party-app"));
    }

    fn open_api_identity(scopes: &[&str], organizations: &[&str]) -> AdminIdentity {
        AdminIdentity {
            auth_type: Some("open_api".to_string()),
            open_api_scopes: scopes.iter().map(|value| (*value).to_string()).collect(),
            open_api_organization_ids: organizations
                .iter()
                .map(|value| (*value).to_string())
                .collect(),
            ..Default::default()
        }
    }

    #[test]
    fn open_api_scope_write_requires_system_write_and_a_subset_of_caller_scopes() {
        let scopes = std::collections::BTreeSet::from(["application:write".to_string()]);
        let param = AppUpdateParam {
            id: Some("app-1".to_string()),
            open_api_scopes: Some(scopes.clone()),
            ..Default::default()
        };
        let no_system = open_api_identity(&["application:write", "application:read"], &[]);
        let error = enforce_open_api_app_update(&no_system, &param).unwrap_err();
        assert_eq!(error.0.http_status(), 403);

        let system_write = open_api_identity(
            &["application:write", "system:write", "application:read"],
            &[],
        );
        assert!(enforce_open_api_app_update(&system_write, &param).is_ok());

        let narrower = open_api_identity(&["system:write", "application:read"], &[]);
        let error = enforce_open_api_app_update(&narrower, &param).unwrap_err();
        assert_eq!(error.0.http_status(), 403);
        assert_eq!(
            error.0.description(),
            Messages::get0("error.mgt.app.scope_subset_forbidden")
        );
    }

    #[test]
    fn open_api_organization_and_logout_url_writes_require_system_write_and_owned_orgs() {
        let org_param = AppUpdateParam {
            id: Some("app-1".to_string()),
            open_api_organization_ids: Some(std::collections::BTreeSet::from(
                ["org-1".to_string()],
            )),
            ..Default::default()
        };
        let caller_without_org = open_api_identity(&["system:write"], &[]);
        assert!(enforce_open_api_app_update(&caller_without_org, &org_param).is_err());
        let caller_with_org = open_api_identity(&["system:write"], &["org-1"]);
        assert!(enforce_open_api_app_update(&caller_with_org, &org_param).is_ok());

        let url_param = AppUpdateParam {
            id: Some("app-1".to_string()),
            logout_notification_url: Some("https://app.example.com/logout".to_string()),
            ..Default::default()
        };
        let read_only = open_api_identity(&["application:write", "application:read"], &[]);
        assert!(enforce_open_api_app_update(&read_only, &url_param).is_err());
        assert!(enforce_open_api_app_update(&caller_with_org, &url_param).is_ok());
    }

    #[test]
    fn open_api_app_get_never_returns_the_client_secret() {
        let mut result = crate::models::app::AppGetResult {
            client_secret: Some("super-secret".to_string()),
            ..Default::default()
        };
        let mgt_caller = AdminIdentity {
            auth_type: Some("oidc".to_string()),
            ..Default::default()
        };
        redact_client_secret_for_caller(&mut result, &mgt_caller);
        assert_eq!(result.client_secret.as_deref(), Some("super-secret"));
        let open_api = open_api_identity(&["application:read"], &[]);
        redact_client_secret_for_caller(&mut result, &open_api);
        assert!(result.client_secret.is_none());
    }

    #[test]
    fn open_api_update_without_protected_fields_needs_no_system_write() {
        let param = AppUpdateParam {
            id: Some("app-1".to_string()),
            name: Some("Renamed".to_string()),
            ..Default::default()
        };
        let caller = open_api_identity(&["application:write"], &[]);
        assert!(enforce_open_api_app_update(&caller, &param).is_ok());
    }

    #[test]
    fn app_account_password_decoder_accepts_standard_and_url_safe_base64() {
        use base64::Engine as _;
        let raw = "p@ssw0rd+/?=\u{4e2d}";
        let url_safe = base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(raw);
        let padded_url_safe = base64::engine::general_purpose::URL_SAFE.encode(raw);
        let standard = base64::engine::general_purpose::STANDARD.encode(raw);
        assert_eq!(decode_app_account_password(&url_safe).unwrap(), raw);
        assert_eq!(decode_app_account_password(&padded_url_safe).unwrap(), raw);
        assert_eq!(decode_app_account_password(&standard).unwrap(), raw);
        assert!(decode_app_account_password("not * base64").is_err());
    }
}
