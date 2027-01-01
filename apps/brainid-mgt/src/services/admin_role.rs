use std::collections::HashMap;

use brainid_core::security::admin_rbac::{
    ADMIN_PERMISSION_GROUPS, ADMIN_PERMISSION_WILDCARD, ADMIN_PERMISSIONS, SUPER_ADMIN_ROLE_CODE,
    SUPER_ADMIN_ROLE_ID, is_known_permission, load_admin_authorization,
};
use brainid_support::constant::DEFAULT_ADMIN_USERNAME;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use chrono::NaiveDateTime;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, QueryBuilder, Row, Transaction};

use crate::models::admin_role::{
    AdminPermissionCatalogItem, AdminPermissionGroupResult, AdminRoleCreateParam, AdminRoleResult,
    AdminRoleUpdateParam, CurrentAdminResult, CurrentAdminRoleResult,
};
use crate::models::setting::{AdministratorAssignRolesParam, AdministratorRoleSummary};

#[derive(Debug)]
pub enum AdminRoleError {
    Domain(BrainIdException),
    Database(sqlx::Error),
}

impl From<BrainIdException> for AdminRoleError {
    fn from(value: BrainIdException) -> Self {
        Self::Domain(value)
    }
}

impl From<sqlx::Error> for AdminRoleError {
    fn from(value: sqlx::Error) -> Self {
        Self::Database(value)
    }
}

pub type AdminRoleOutcome<T> = Result<T, AdminRoleError>;

#[derive(Debug, Clone, Default)]
pub struct AdministratorRoles {
    pub role_ids: Vec<String>,
    pub roles: Vec<AdministratorRoleSummary>,
}

#[derive(Debug, Clone)]
struct AdminRoleRow {
    id: String,
    name: String,
    code: String,
    description: Option<String>,
    builtin: bool,
    enabled: bool,
    create_time: Option<NaiveDateTime>,
    update_time: Option<NaiveDateTime>,
    permissions: Vec<String>,
}

impl AdminRoleRow {
    fn is_super_admin(&self) -> bool {
        self.id == SUPER_ADMIN_ROLE_ID || (self.builtin && self.code == SUPER_ADMIN_ROLE_CODE)
    }

    fn into_result(self) -> AdminRoleResult {
        AdminRoleResult {
            id: Some(self.id),
            name: Some(self.name),
            code: Some(self.code),
            description: self.description,
            builtin: Some(self.builtin),
            enabled: Some(self.enabled),
            permissions: self.permissions,
            create_time: self.create_time,
            update_time: self.update_time,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidatedAdminRole {
    pub name: String,
    pub code: Option<String>,
    pub description: Option<String>,
    pub permissions: Vec<String>,
}

fn constraint_violation(messages: &[String]) -> BrainIdException {
    crate::services::setting::constraint_violation(messages)
}

fn role_not_found() -> BrainIdException {
    BrainIdException::with_status(Messages::get0("error.mgt.admin_role.not_found"), 404)
}

fn role_code_exists() -> BrainIdException {
    BrainIdException::with_status(Messages::get0("error.mgt.admin_role.code.exists"), 409)
}

fn super_admin_action_forbidden() -> BrainIdException {
    BrainIdException::with_status(
        Messages::get0("error.mgt.admin_role.super_admin_action_forbidden"),
        400,
    )
}

fn super_admin_assignment_forbidden() -> BrainIdException {
    BrainIdException::with_status(Messages::get0("error.mgt.authorization.forbidden"), 403)
}

fn permission_escalation_forbidden() -> BrainIdException {
    BrainIdException::with_status(
        Messages::get0("error.mgt.admin_role.permission_escalation_forbidden"),
        403,
    )
}

/// Returns whether a caller may grant or manage every permission in `required`.
pub fn caller_covers_permissions(
    caller_is_super_admin: bool,
    caller_permissions: &[String],
    required: &[String],
) -> bool {
    caller_is_super_admin
        || required.iter().all(|permission| {
            caller_permissions
                .iter()
                .any(|granted| granted == ADMIN_PERMISSION_WILDCARD || granted == permission)
        })
}

async fn ensure_caller_covers_role_permissions(
    pool: &PgPool,
    role_ids: &[String],
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<()> {
    if caller_is_super_admin || role_ids.is_empty() {
        return Ok(());
    }
    let rows = sqlx::query(
        "SELECT p.permission_code FROM brainid_admin_role_permissions p INNER JOIN brainid_admin_roles r ON r.id_ = p.role_id WHERE p.role_id = ANY($1) AND (r.is_deleted IS NULL OR r.is_deleted = FALSE)",
    )
    .bind(role_ids)
    .fetch_all(pool)
    .await?;
    let mut required = Vec::new();
    for row in rows {
        let permission: String = row.try_get("permission_code")?;
        required.push(permission);
    }
    if !caller_covers_permissions(caller_is_super_admin, caller_permissions, &required) {
        return Err(permission_escalation_forbidden().into());
    }
    Ok(())
}

/// Rejects management actions on an administrator who outranks the caller or is the
/// built-in root super administrator.
pub async fn ensure_target_administrator_manageable(
    pool: &PgPool,
    target_user_id: &str,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<()> {
    if caller_is_super_admin {
        return Ok(());
    }
    let username: Option<String> = sqlx::query_scalar(
        "SELECT username_ FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(target_user_id)
    .fetch_optional(pool)
    .await?
    .flatten();
    if username
        .as_deref()
        .is_some_and(|name| name.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME))
    {
        return Err(permission_escalation_forbidden().into());
    }
    let authorization = load_admin_authorization(pool, target_user_id).await?;
    if authorization.is_super_admin()
        || !caller_covers_permissions(
            caller_is_super_admin,
            caller_permissions,
            &authorization.permissions,
        )
    {
        return Err(permission_escalation_forbidden().into());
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

pub fn is_valid_role_code(code: &str) -> bool {
    if code.is_empty() || code.len() > 64 {
        return false;
    }
    let mut chars = code.chars();
    matches!(chars.next(), Some(first) if first.is_ascii_lowercase())
        && chars.all(|value| value.is_ascii_lowercase() || value.is_ascii_digit() || value == '_')
}

fn validate_role_name(name: Option<&str>) -> Result<String, BrainIdException> {
    let Some(name) = name.map(str::trim).filter(|value| !value.is_empty()) else {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.admin_role.name.required",
        )]));
    };
    if name.chars().count() > 128 {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.admin_role.name.too_long",
        )]));
    }
    Ok(name.to_string())
}

fn validate_role_code(code: Option<&str>) -> Result<String, BrainIdException> {
    let Some(code) = code.map(str::trim).filter(|value| !value.is_empty()) else {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.admin_role.code.required",
        )]));
    };
    if !is_valid_role_code(code) {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.admin_role.code.invalid",
        )]));
    }
    Ok(code.to_string())
}

fn normalize_description(description: Option<&str>) -> Option<String> {
    description
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string)
}

pub fn validate_permission_codes(
    codes: &[String],
    allow_wildcard: bool,
) -> Result<Vec<String>, BrainIdException> {
    let mut result = Vec::new();
    for raw in codes {
        let code = raw.trim();
        if code == ADMIN_PERMISSION_WILDCARD {
            if !allow_wildcard {
                return Err(constraint_violation(&[Messages::get0(
                    "validation.mgt.admin_role.permission.wildcard_forbidden",
                )]));
            }
        } else if !is_known_permission(code) {
            return Err(constraint_violation(&[Messages::get(
                "validation.mgt.admin_role.permission.unknown",
                &[code.to_string()],
            )]));
        }
        if !result.iter().any(|existing| existing == code) {
            result.push(code.to_string());
        }
    }
    Ok(result)
}

pub fn validate_role_create(
    param: &AdminRoleCreateParam,
) -> Result<ValidatedAdminRole, BrainIdException> {
    let name = validate_role_name(param.name.as_deref())?;
    let code = validate_role_code(param.code.as_deref())?;
    let description = normalize_description(param.description.as_deref());
    let permissions =
        validate_permission_codes(param.permission_codes.as_deref().unwrap_or(&[]), false)?;
    Ok(ValidatedAdminRole {
        name,
        code: Some(code),
        description,
        permissions,
    })
}

pub fn validate_role_update(
    role_id: &str,
    role_code: &str,
    role_builtin: bool,
    param: &AdminRoleUpdateParam,
) -> Result<ValidatedAdminRole, BrainIdException> {
    let name = validate_role_name(param.name.as_deref())?;
    let description = normalize_description(param.description.as_deref());
    let super_admin =
        role_id == SUPER_ADMIN_ROLE_ID || (role_builtin && role_code == SUPER_ADMIN_ROLE_CODE);
    let permissions = validate_permission_codes(
        param.permission_codes.as_deref().unwrap_or(&[]),
        super_admin,
    )?;
    if super_admin
        && !permissions
            .iter()
            .any(|code| code == ADMIN_PERMISSION_WILDCARD)
    {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.admin_role.permission.super_admin_required",
        )]));
    }
    Ok(ValidatedAdminRole {
        name,
        code: None,
        description,
        permissions,
    })
}

pub fn validate_role_ids_input(
    role_ids: Option<&[String]>,
) -> Result<Vec<String>, BrainIdException> {
    let Some(role_ids) = role_ids else {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.administrator.role_ids.required",
        )]));
    };
    let mut result = Vec::new();
    for raw in role_ids {
        let id = raw.trim();
        if id.is_empty() {
            return Err(constraint_violation(&[Messages::get0(
                "validation.mgt.administrator.role_ids.required",
            )]));
        }
        if !result.iter().any(|existing| existing == id) {
            result.push(id.to_string());
        }
    }
    if result.is_empty() {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.administrator.role_ids.required",
        )]));
    }
    Ok(result)
}

pub fn resolve_initial_role_ids(
    role_ids: Option<&[String]>,
) -> Result<Vec<String>, BrainIdException> {
    match role_ids {
        None => Ok(vec![SUPER_ADMIN_ROLE_ID.to_string()]),
        Some(role_ids) => validate_role_ids_input(Some(role_ids)),
    }
}

pub async fn validate_role_ids_exist(pool: &PgPool, role_ids: &[String]) -> AdminRoleOutcome<()> {
    let existing: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM brainid_admin_roles WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(role_ids.to_vec())
    .fetch_one(pool)
    .await?;
    if existing != role_ids.len() as i64 {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.administrator.role.not_found",
        )])
        .into());
    }
    Ok(())
}

async fn ensure_super_admin_assignment_allowed(
    pool: &PgPool,
    role_ids: &[String],
    caller_is_super_admin: bool,
) -> AdminRoleOutcome<()> {
    if caller_is_super_admin {
        return Ok(());
    }
    if role_ids.iter().any(|id| id == SUPER_ADMIN_ROLE_ID) {
        return Err(super_admin_assignment_forbidden().into());
    }
    let includes_builtin_super_admin: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_admin_roles WHERE id_ = ANY($1) AND is_builtin = TRUE AND code_ = $2 AND (is_deleted IS NULL OR is_deleted = FALSE))",
    )
    .bind(role_ids)
    .bind(SUPER_ADMIN_ROLE_CODE)
    .fetch_one(pool)
    .await?;
    if includes_builtin_super_admin {
        return Err(super_admin_assignment_forbidden().into());
    }
    Ok(())
}

pub async fn resolve_initial_admin_role_ids(
    pool: &PgPool,
    role_ids: Option<&[String]>,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<Vec<String>> {
    if !caller_is_super_admin && role_ids.is_none() {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.administrator.role_ids.required",
        )])
        .into());
    }
    let role_ids = resolve_initial_role_ids(role_ids)?;
    ensure_super_admin_assignment_allowed(pool, &role_ids, caller_is_super_admin).await?;
    validate_role_ids_exist(pool, &role_ids).await?;
    ensure_caller_covers_role_permissions(
        pool,
        &role_ids,
        caller_is_super_admin,
        caller_permissions,
    )
    .await?;
    Ok(role_ids)
}

pub async fn replace_admin_roles_tx(
    tx: &mut Transaction<'_, Postgres>,
    user_id: &str,
    role_ids: &[String],
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_admin_user_roles WHERE user_id = $1")
        .bind(user_id)
        .execute(&mut **tx)
        .await?;
    for role_id in role_ids {
        sqlx::query(
            "INSERT INTO brainid_admin_user_roles (id_, user_id, role_id, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (user_id, role_id) DO NOTHING",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(user_id)
        .bind(role_id)
        .execute(&mut **tx)
        .await?;
    }
    Ok(())
}

pub fn validate_assign_roles_param(
    param: &AdministratorAssignRolesParam,
) -> Result<(String, Vec<String>), BrainIdException> {
    let Some(user_id) = param
        .user_id
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.administrator.user_id.required",
        )]));
    };
    let role_ids = validate_role_ids_input(param.role_ids.as_deref())?;
    Ok((user_id.to_string(), role_ids))
}

pub async fn assign_admin_roles(
    pool: &PgPool,
    param: &AdministratorAssignRolesParam,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<()> {
    let (user_id, role_ids) = validate_assign_roles_param(param)?;
    let user_id = user_id.as_str();
    let is_admin: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_user WHERE id_ = $1 AND user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE))",
    )
    .bind(user_id)
    .fetch_one(pool)
    .await?;
    if !is_admin {
        return Err(BrainIdException::with_status(
            Messages::get0("error.mgt.administrator.not_found"),
            404,
        )
        .into());
    }
    ensure_super_admin_assignment_allowed(pool, &role_ids, caller_is_super_admin).await?;
    validate_role_ids_exist(pool, &role_ids).await?;
    ensure_target_administrator_manageable(
        pool,
        user_id,
        caller_is_super_admin,
        caller_permissions,
    )
    .await?;
    ensure_caller_covers_role_permissions(
        pool,
        &role_ids,
        caller_is_super_admin,
        caller_permissions,
    )
    .await?;
    let mut tx = pool.begin().await?;
    replace_admin_roles_tx(&mut tx, user_id, &role_ids).await?;
    tx.commit().await?;
    Ok(())
}

fn role_row_from_row(row: &PgRow, permissions: Vec<String>) -> Result<AdminRoleRow, sqlx::Error> {
    Ok(AdminRoleRow {
        id: row.try_get("id_")?,
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        description: row.try_get("description")?,
        builtin: row.try_get("is_builtin")?,
        enabled: row.try_get("is_enabled")?,
        create_time: row.try_get("create_time")?,
        update_time: row.try_get("update_time")?,
        permissions,
    })
}

const ROLE_COLUMNS: &str =
    "id_, name_, code_, description, is_builtin, is_enabled, create_time, update_time";

async fn load_role_row(pool: &PgPool, id: &str) -> Result<Option<AdminRoleRow>, sqlx::Error> {
    let row = sqlx::query(&format!(
        "SELECT {ROLE_COLUMNS} FROM brainid_admin_roles WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)"
    ))
    .bind(id)
    .fetch_optional(pool)
    .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let permissions: Vec<String> = sqlx::query_scalar(
        "SELECT permission_code FROM brainid_admin_role_permissions WHERE role_id = $1 ORDER BY permission_code",
    )
    .bind(id)
    .fetch_all(pool)
    .await?;
    role_row_from_row(&row, permissions).map(Some)
}

pub async fn list_roles(
    pool: &PgPool,
    page: &PageModel,
    name: Option<&str>,
) -> AdminRoleOutcome<Page<AdminRoleResult>> {
    let name = name.map(str::trim).filter(|value| !value.is_empty());
    let mut list_builder = QueryBuilder::<Postgres>::new(format!(
        "SELECT {ROLE_COLUMNS} FROM brainid_admin_roles WHERE (is_deleted IS NULL OR is_deleted = FALSE)"
    ));
    if let Some(name) = name {
        list_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    list_builder
        .push(" ORDER BY is_builtin DESC, create_time ASC, id_ ASC LIMIT ")
        .push_bind(i64::from(page.page_size))
        .push(" OFFSET ")
        .push_bind(i64::from(page.current_index()) * i64::from(page.page_size));
    let rows = list_builder.build().fetch_all(pool).await?;

    let ids: Vec<String> = rows.iter().map(|row| row.get::<String, _>("id_")).collect();
    let mut permissions_by_role: HashMap<String, Vec<String>> = HashMap::new();
    if !ids.is_empty() {
        let permission_rows = sqlx::query(
            "SELECT role_id, permission_code FROM brainid_admin_role_permissions WHERE role_id = ANY($1) ORDER BY role_id, permission_code",
        )
        .bind(ids.clone())
        .fetch_all(pool)
        .await?;
        for row in permission_rows {
            let role_id: String = row.try_get("role_id")?;
            let permission_code: String = row.try_get("permission_code")?;
            permissions_by_role
                .entry(role_id)
                .or_default()
                .push(permission_code);
        }
    }
    let mut items = Vec::new();
    for row in &rows {
        let id: String = row.try_get("id_")?;
        let permissions = permissions_by_role.remove(&id).unwrap_or_default();
        items.push(role_row_from_row(row, permissions)?.into_result());
    }

    let mut count_builder = QueryBuilder::<Postgres>::new(
        "SELECT COUNT(*) FROM brainid_admin_roles WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    );
    if let Some(name) = name {
        count_builder
            .push(" AND name_ LIKE ")
            .push_bind(format!("%{name}%"));
    }
    let total: i64 = count_builder.build_query_scalar().fetch_one(pool).await?;
    Ok(Page::new(
        items,
        Pagination::new(total, total_pages(total, page.page_size), page.current),
    ))
}

pub async fn get_role(pool: &PgPool, id: &str) -> AdminRoleOutcome<AdminRoleResult> {
    let Some(role) = load_role_row(pool, id).await? else {
        return Err(role_not_found().into());
    };
    Ok(role.into_result())
}

pub async fn create_role(
    pool: &PgPool,
    actor: &str,
    param: &AdminRoleCreateParam,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<AdminRoleResult> {
    let validated = validate_role_create(param)?;
    if !caller_covers_permissions(
        caller_is_super_admin,
        caller_permissions,
        &validated.permissions,
    ) {
        return Err(permission_escalation_forbidden().into());
    }
    let code = validated.code.unwrap_or_default();
    let mut tx = pool.begin().await?;
    let exists: bool =
        sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM brainid_admin_roles WHERE code_ = $1)")
            .bind(&code)
            .fetch_one(&mut *tx)
            .await?;
    if exists {
        return Err(role_code_exists().into());
    }
    let id = uuid::Uuid::new_v4().to_string();
    let insert = sqlx::query(
        "INSERT INTO brainid_admin_roles (id_, name_, code_, description, is_builtin, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, FALSE, TRUE, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, '', FALSE)",
    )
    .bind(&id)
    .bind(&validated.name)
    .bind(&code)
    .bind(validated.description.as_deref())
    .bind(actor)
    .execute(&mut *tx)
    .await;
    if let Err(error) = insert {
        if error
            .as_database_error()
            .is_some_and(|database_error| database_error.is_unique_violation())
        {
            return Err(role_code_exists().into());
        }
        return Err(error.into());
    }
    for permission in &validated.permissions {
        sqlx::query(
            "INSERT INTO brainid_admin_role_permissions (id_, role_id, permission_code, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (role_id, permission_code) DO NOTHING",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&id)
        .bind(permission)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    get_role(pool, &id).await
}

pub async fn update_role(
    pool: &PgPool,
    actor: &str,
    id: &str,
    param: &AdminRoleUpdateParam,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<AdminRoleResult> {
    let Some(role) = load_role_row(pool, id).await? else {
        return Err(role_not_found().into());
    };
    if !caller_is_super_admin
        && !caller_covers_permissions(false, caller_permissions, &role.permissions)
    {
        return Err(permission_escalation_forbidden().into());
    }
    let mut effective = param.clone();
    if effective.description.is_none() {
        effective.description = role.description.clone();
    }
    if effective.permission_codes.is_none() {
        effective.permission_codes = Some(role.permissions.clone());
    }
    let validated = validate_role_update(&role.id, &role.code, role.builtin, &effective)?;
    if !caller_covers_permissions(
        caller_is_super_admin,
        caller_permissions,
        &validated.permissions,
    ) {
        return Err(permission_escalation_forbidden().into());
    }
    let mut tx = pool.begin().await?;
    sqlx::query(
        "UPDATE brainid_admin_roles SET name_ = $1, description = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $4",
    )
    .bind(&validated.name)
    .bind(validated.description.as_deref())
    .bind(actor)
    .bind(id)
    .execute(&mut *tx)
    .await?;
    sqlx::query("DELETE FROM brainid_admin_role_permissions WHERE role_id = $1")
        .bind(id)
        .execute(&mut *tx)
        .await?;
    for permission in &validated.permissions {
        sqlx::query(
            "INSERT INTO brainid_admin_role_permissions (id_, role_id, permission_code, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (role_id, permission_code) DO NOTHING",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(id)
        .bind(permission)
        .execute(&mut *tx)
        .await?;
    }
    tx.commit().await?;
    get_role(pool, id).await
}

pub async fn delete_role(
    pool: &PgPool,
    id: &str,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<()> {
    let Some(role) = load_role_row(pool, id).await? else {
        return Err(role_not_found().into());
    };
    if role.builtin {
        return Err(BrainIdException::with_status(
            Messages::get0("error.mgt.admin_role.builtin_delete_forbidden"),
            400,
        )
        .into());
    }
    if !caller_is_super_admin
        && !caller_covers_permissions(false, caller_permissions, &role.permissions)
    {
        return Err(permission_escalation_forbidden().into());
    }
    let assigned: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_admin_user_roles WHERE role_id = $1)",
    )
    .bind(id)
    .fetch_one(pool)
    .await?;
    if assigned {
        return Err(BrainIdException::with_status(
            Messages::get0("error.mgt.admin_role.assigned_delete_forbidden"),
            400,
        )
        .into());
    }
    sqlx::query("DELETE FROM brainid_admin_roles WHERE id_ = $1")
        .bind(id)
        .execute(pool)
        .await?;
    Ok(())
}

pub async fn set_role_enabled(
    pool: &PgPool,
    actor: &str,
    id: &str,
    enabled: bool,
    caller_is_super_admin: bool,
    caller_permissions: &[String],
) -> AdminRoleOutcome<()> {
    let Some(role) = load_role_row(pool, id).await? else {
        return Err(role_not_found().into());
    };
    if role.is_super_admin() {
        return Err(super_admin_action_forbidden().into());
    }
    if !caller_is_super_admin
        && !caller_covers_permissions(false, caller_permissions, &role.permissions)
    {
        return Err(permission_escalation_forbidden().into());
    }
    sqlx::query(
        "UPDATE brainid_admin_roles SET is_enabled = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
    )
    .bind(id)
    .bind(enabled)
    .bind(actor)
    .execute(pool)
    .await?;
    Ok(())
}

pub fn permission_catalog() -> Vec<AdminPermissionGroupResult> {
    ADMIN_PERMISSION_GROUPS
        .iter()
        .map(|group| AdminPermissionGroupResult {
            group: Messages::get0(group.name_key),
            permissions: ADMIN_PERMISSIONS
                .iter()
                .filter(|permission| permission.group == group.code)
                .map(|permission| AdminPermissionCatalogItem {
                    code: permission.code.to_string(),
                    name: Messages::get0(permission.name_key),
                    description: None,
                })
                .collect(),
        })
        .collect()
}

pub async fn current_admin_result(
    pool: &PgPool,
    user_id: &str,
) -> AdminRoleOutcome<CurrentAdminResult> {
    let authorization = load_admin_authorization(pool, user_id).await?;
    Ok(CurrentAdminResult {
        roles: authorization
            .roles
            .into_iter()
            .map(|role| CurrentAdminRoleResult {
                id: Some(role.id),
                name: Some(role.name),
                code: Some(role.code),
            })
            .collect(),
        permissions: authorization.permissions,
    })
}

pub async fn load_administrator_roles_map(
    pool: &PgPool,
    user_ids: &[String],
) -> AdminRoleOutcome<HashMap<String, AdministratorRoles>> {
    let mut result: HashMap<String, AdministratorRoles> = HashMap::new();
    if user_ids.is_empty() {
        return Ok(result);
    }
    let rows = sqlx::query(
        "SELECT ur.user_id, r.id_, r.name_, r.code_ FROM brainid_admin_user_roles ur INNER JOIN brainid_admin_roles r ON r.id_ = ur.role_id WHERE ur.user_id = ANY($1) AND (r.is_deleted IS NULL OR r.is_deleted = FALSE) ORDER BY ur.user_id, r.is_builtin DESC, r.create_time ASC, r.id_ ASC",
    )
    .bind(user_ids.to_vec())
    .fetch_all(pool)
    .await?;
    for row in rows {
        let user_id: String = row.try_get("user_id")?;
        let id: String = row.try_get("id_")?;
        let name: String = row.try_get("name_")?;
        let code: String = row.try_get("code_")?;
        let entry = result.entry(user_id).or_default();
        entry.role_ids.push(id.clone());
        entry.roles.push(AdministratorRoleSummary {
            id: Some(id),
            name: Some(name),
            code: Some(code),
        });
    }
    Ok(result)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn role_code_accepts_lowercase_snake_case_only() {
        assert!(is_valid_role_code("auditor"));
        assert!(is_valid_role_code("app_manager_2"));
        assert!(!is_valid_role_code(""));
        assert!(!is_valid_role_code("Auditor"));
        assert!(!is_valid_role_code("1auditor"));
        assert!(!is_valid_role_code("_auditor"));
        assert!(!is_valid_role_code("app-manager"));
        assert!(!is_valid_role_code(&"a".repeat(65)));
    }

    #[test]
    fn role_create_validates_name_code_and_permissions() {
        let valid = AdminRoleCreateParam {
            name: Some("  Auditor ".to_string()),
            code: Some("auditor".to_string()),
            description: Some("  Reads audit logs ".to_string()),
            permission_codes: Some(vec!["audit:view".to_string(), "audit:view".to_string()]),
        };
        let validated = validate_role_create(&valid).unwrap();
        assert_eq!(validated.name, "Auditor");
        assert_eq!(validated.code.as_deref(), Some("auditor"));
        assert_eq!(validated.description.as_deref(), Some("Reads audit logs"));
        assert_eq!(validated.permissions, vec!["audit:view".to_string()]);

        let missing_name = AdminRoleCreateParam {
            code: Some("auditor".to_string()),
            ..Default::default()
        };
        assert_eq!(
            validate_role_create(&missing_name)
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.admin_role.name.required")
        );

        let invalid_code = AdminRoleCreateParam {
            name: Some("Auditor".to_string()),
            code: Some("Auditor".to_string()),
            ..Default::default()
        };
        assert_eq!(
            validate_role_create(&invalid_code)
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.admin_role.code.invalid")
        );

        let unknown = AdminRoleCreateParam {
            name: Some("Auditor".to_string()),
            code: Some("auditor".to_string()),
            permission_codes: Some(vec!["missing:permission".to_string()]),
            ..Default::default()
        };
        assert!(
            validate_role_create(&unknown)
                .unwrap_err()
                .description()
                .contains("missing:permission")
        );

        let wildcard = AdminRoleCreateParam {
            name: Some("Auditor".to_string()),
            code: Some("auditor".to_string()),
            permission_codes: Some(vec!["*".to_string()]),
            ..Default::default()
        };
        assert_eq!(
            validate_role_create(&wildcard).unwrap_err().description(),
            &Messages::get0("validation.mgt.admin_role.permission.wildcard_forbidden")
        );
    }

    #[test]
    fn role_update_requires_super_admin_to_keep_wildcard_permission() {
        let param = AdminRoleUpdateParam {
            name: Some("Super".to_string()),
            description: None,
            permission_codes: Some(vec!["dashboard:view".to_string()]),
        };
        let error = validate_role_update(SUPER_ADMIN_ROLE_ID, SUPER_ADMIN_ROLE_CODE, true, &param)
            .unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("validation.mgt.admin_role.permission.super_admin_required")
        );

        let param = AdminRoleUpdateParam {
            name: Some("Super".to_string()),
            description: None,
            permission_codes: Some(vec!["*".to_string()]),
        };
        let validated =
            validate_role_update(SUPER_ADMIN_ROLE_ID, SUPER_ADMIN_ROLE_CODE, true, &param).unwrap();
        assert_eq!(validated.permissions, vec!["*".to_string()]);

        let custom = AdminRoleUpdateParam {
            name: Some("Reader".to_string()),
            description: None,
            permission_codes: Some(vec!["app:view".to_string()]),
        };
        let validated = validate_role_update("r1", "reader", false, &custom).unwrap();
        assert_eq!(validated.permissions, vec!["app:view".to_string()]);
    }

    #[test]
    fn administrator_role_ids_default_to_super_admin_and_reject_empty_values() {
        assert_eq!(
            resolve_initial_role_ids(None).unwrap(),
            vec![SUPER_ADMIN_ROLE_ID.to_string()]
        );
        assert_eq!(
            resolve_initial_role_ids(Some(&[]))
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.administrator.role_ids.required")
        );
        assert_eq!(
            resolve_initial_role_ids(Some(&[" ".to_string()]))
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.administrator.role_ids.required")
        );
        assert_eq!(
            resolve_initial_role_ids(Some(&[
                " r1 ".to_string(),
                "r1".to_string(),
                "r2".to_string()
            ]))
            .unwrap(),
            vec!["r1".to_string(), "r2".to_string()]
        );
    }

    #[test]
    fn assignment_requires_an_administrator_and_at_least_one_role() {
        let missing_user = AdministratorAssignRolesParam {
            user_id: None,
            role_ids: Some(vec!["r1".to_string()]),
        };
        assert_eq!(
            validate_assign_roles_param(&missing_user)
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.administrator.user_id.required")
        );

        let missing_roles = AdministratorAssignRolesParam {
            user_id: Some("u1".to_string()),
            role_ids: Some(Vec::new()),
        };
        assert_eq!(
            validate_assign_roles_param(&missing_roles)
                .unwrap_err()
                .description(),
            &Messages::get0("validation.mgt.administrator.role_ids.required")
        );

        let valid = AdministratorAssignRolesParam {
            user_id: Some(" u1 ".to_string()),
            role_ids: Some(vec![" r1 ".to_string(), "r1".to_string()]),
        };
        assert_eq!(
            validate_assign_roles_param(&valid).unwrap(),
            ("u1".to_string(), vec!["r1".to_string()])
        );
    }

    #[test]
    fn role_create_rejects_overlong_names_and_unknown_groups_are_localized() {
        let overlong = AdminRoleCreateParam {
            name: Some("a".repeat(129)),
            code: Some("auditor".to_string()),
            ..Default::default()
        };
        assert_eq!(
            validate_role_create(&overlong).unwrap_err().description(),
            &Messages::get0("validation.mgt.admin_role.name.too_long")
        );
        let catalog = permission_catalog();
        assert_eq!(catalog.len(), ADMIN_PERMISSION_GROUPS.len());
        let total: usize = catalog.iter().map(|group| group.permissions.len()).sum();
        assert_eq!(total, ADMIN_PERMISSIONS.len());
        assert!(
            catalog
                .iter()
                .all(|group| !group.group.starts_with("display."))
        );
        assert!(catalog.iter().all(|group| !group.permissions.is_empty()));
        assert!(catalog.iter().flat_map(|group| &group.permissions).all(
            |permission| permission.name != permission.code && !permission.name.is_empty()
        ));
    }

    #[test]
    fn super_admin_assignment_forbidden_uses_403_without_changing_action_error() {
        let error = super_admin_assignment_forbidden();
        assert_eq!(error.http_status(), 403);
        assert_eq!(
            error.description(),
            &Messages::get0("error.mgt.authorization.forbidden")
        );
        assert_eq!(super_admin_action_forbidden().http_status(), 400);
    }

    #[tokio::test]
    async fn non_super_admin_initial_roles_reject_default_and_explicit_super_admin() {
        let pool = sqlx::postgres::PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .unwrap();

        let omitted = resolve_initial_admin_role_ids(&pool, None, false, &[])
            .await
            .unwrap_err();
        let AdminRoleError::Domain(omitted) = omitted else {
            panic!("expected domain error for omitted roleIds");
        };
        assert_eq!(
            omitted.error_code(),
            brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION
        );
        assert_eq!(
            omitted.description(),
            &Messages::get0("validation.mgt.administrator.role_ids.required")
        );

        let explicit_ids = vec![format!(" {SUPER_ADMIN_ROLE_ID} ")];
        let explicit = resolve_initial_admin_role_ids(&pool, Some(&explicit_ids), false, &[])
            .await
            .unwrap_err();
        let AdminRoleError::Domain(explicit) = explicit else {
            panic!("expected domain error for explicit super admin roleId");
        };
        assert_eq!(explicit.http_status(), 403);

        assert_eq!(
            resolve_initial_role_ids(None).unwrap(),
            vec![SUPER_ADMIN_ROLE_ID.to_string()]
        );
    }

    #[test]
    fn caller_only_covers_permissions_it_holds() {
        let held = vec!["app:view".to_string(), "audit:view".to_string()];
        assert!(caller_covers_permissions(
            false,
            &held,
            &["app:view".to_string()]
        ));
        assert!(!caller_covers_permissions(
            false,
            &held,
            &["system:write".to_string()]
        ));
        assert!(!caller_covers_permissions(false, &held, &["*".to_string()]));
        assert!(caller_covers_permissions(
            true,
            &held,
            &["system:write".to_string()]
        ));
    }
}
