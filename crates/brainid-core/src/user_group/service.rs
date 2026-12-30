use std::collections::{HashMap, HashSet};

use chrono::{NaiveDateTime, Utc};
use serde::Serialize;
use sqlx::{PgConnection, PgPool, Row};
use uuid::Uuid;

use crate::user_group::GROUP_TYPE_DYNAMIC;
use crate::user_group::error::DynamicGroupError;
use crate::user_group::evaluation::{CandidateOrganization, UserCandidate, evaluate_rule};
use crate::user_group::rule::{GroupRule, parse_rule, validate_rule};
use crate::user_group::time::utc_to_shanghai_naive;

const SYSTEM_ACTOR: &str = "SYSTEM";
const PREVIEW_LIMIT: usize = 20;

const USER_CANDIDATE_SQL: &str = "SELECT id_, username_, full_name, nick_name, email_, phone_, data_origin, identity_source_id, status_, email_verified, phone_verified, auth_total, create_time, last_auth_time, expire_date, avatar_, expand_ FROM brainid_user WHERE (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY id_";

const ORGANIZATION_MEMBERSHIP_SQL: &str = "SELECT om.user_id, o.id_ AS org_id, o.path_ AS org_path, o.display_path AS org_display_path FROM brainid_organization_member om JOIN brainid_organization o ON o.id_ = om.org_id WHERE (om.is_deleted IS NULL OR om.is_deleted = FALSE) AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) ORDER BY om.user_id, o.display_path NULLS LAST, o.id_";

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct RulePreview {
    pub total: i64,
    pub users: Vec<PreviewUser>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct PreviewUser {
    pub id: String,
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub avatar: Option<String>,
    pub org_display_path: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct RefreshResult {
    pub total: i64,
    pub added: i64,
    pub removed: i64,
    pub last_refresh_time: NaiveDateTime,
}

pub async fn preview_rule(
    pool: &PgPool,
    rule: &GroupRule,
) -> Result<RulePreview, DynamicGroupError> {
    validate_rule(rule)?;
    let mut connection = pool.acquire().await?;
    let candidates = load_candidates(&mut connection).await?;
    let now = Utc::now();
    let mut matched: Vec<&UserCandidate> = candidates
        .iter()
        .filter(|candidate| evaluate_rule(rule, candidate, now))
        .collect();
    matched.sort_by(|left, right| left.id.cmp(&right.id));
    let total = to_count(matched.len());
    let users = matched
        .into_iter()
        .take(PREVIEW_LIMIT)
        .map(preview_user)
        .collect();
    Ok(RulePreview { total, users })
}

pub async fn refresh_group(
    pool: &PgPool,
    group_id: &str,
) -> Result<RefreshResult, DynamicGroupError> {
    let mut tx = pool.begin().await?;
    let result = refresh_group_in_transaction(&mut tx, group_id).await?;
    tx.commit().await?;
    Ok(result)
}

pub async fn refresh_group_in_transaction(
    conn: &mut PgConnection,
    group_id: &str,
) -> Result<RefreshResult, DynamicGroupError> {
    let group = sqlx::query(
        "SELECT group_type, filter_rule, is_enabled FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) FOR UPDATE",
    )
    .bind(group_id)
    .fetch_optional(&mut *conn)
    .await?
    .ok_or_else(|| DynamicGroupError::NotFound(group_id.to_string()))?;
    let group_type: String = group.try_get("group_type")?;
    if group_type != GROUP_TYPE_DYNAMIC {
        return Err(DynamicGroupError::NotDynamic(group_id.to_string()));
    }
    let is_enabled: bool = group.try_get("is_enabled")?;
    if !is_enabled {
        return Err(DynamicGroupError::Disabled(group_id.to_string()));
    }
    let filter_rule: Option<String> = group.try_get("filter_rule")?;
    let Some(filter_rule) = filter_rule else {
        return Err(DynamicGroupError::InvalidRule(
            "dynamic user group has no filter rule".to_string(),
        ));
    };
    let rule = parse_rule(&filter_rule)?;
    validate_rule(&rule)?;
    let now = Utc::now();
    let last_refresh_time = utc_to_shanghai_naive(now);
    let candidates = load_candidates(&mut *conn).await?;
    let mut matched: HashSet<String> = candidates
        .iter()
        .filter(|candidate| evaluate_rule(&rule, candidate, now))
        .map(|candidate| candidate.id.clone())
        .collect();
    let exception_rows = sqlx::query(
        "SELECT user_id, exception_type FROM brainid_user_group_exception WHERE group_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(group_id)
    .fetch_all(&mut *conn)
    .await?;
    let candidate_ids: HashSet<&str> = candidates
        .iter()
        .map(|candidate| candidate.id.as_str())
        .collect();
    let mut included: Vec<String> = Vec::new();
    let mut excluded: HashSet<String> = HashSet::new();
    for row in &exception_rows {
        let user_id: String = row.try_get("user_id")?;
        let exception_type: String = row.try_get("exception_type")?;
        match exception_type.as_str() {
            "include" => {
                if candidate_ids.contains(user_id.as_str()) {
                    included.push(user_id);
                }
            }
            "exclude" => {
                excluded.insert(user_id);
            }
            _ => {}
        }
    }
    matched.extend(included);
    matched.retain(|user_id| !excluded.contains(user_id));
    let active_rows = sqlx::query(
        "SELECT user_id FROM brainid_user_group_member WHERE group_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(group_id)
    .fetch_all(&mut *conn)
    .await?;
    let active: HashSet<String> = active_rows
        .iter()
        .map(|row| row.try_get::<String, _>("user_id"))
        .collect::<Result<_, sqlx::Error>>()?;
    let mut added: Vec<String> = matched.difference(&active).cloned().collect();
    let mut removed: Vec<String> = active.difference(&matched).cloned().collect();
    added.sort();
    removed.sort();
    if !removed.is_empty() {
        sqlx::query(
            "DELETE FROM brainid_user_group_member WHERE group_id = $1 AND user_id = ANY($2)",
        )
        .bind(group_id)
        .bind(&removed)
        .execute(&mut *conn)
        .await?;
    }
    if !added.is_empty() {
        sqlx::query(
            "DELETE FROM brainid_user_group_member WHERE group_id = $1 AND user_id = ANY($2)",
        )
        .bind(group_id)
        .bind(&added)
        .execute(&mut *conn)
        .await?;
        let member_ids: Vec<String> = (0..added.len())
            .map(|_| Uuid::new_v4().to_string())
            .collect();
        sqlx::query(
            "INSERT INTO brainid_user_group_member (id_, group_id, user_id, create_by, update_by, is_deleted, create_time, update_time) SELECT new_member.member_id, $2, new_member.user_id, $3, $3, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM UNNEST($1::text[], $4::text[]) AS new_member(member_id, user_id)",
        )
        .bind(&member_ids)
        .bind(group_id)
        .bind(SYSTEM_ACTOR)
        .bind(&added)
        .execute(&mut *conn)
        .await?;
    }
    sqlx::query("UPDATE brainid_user_group SET last_refresh_time = $1 WHERE id_ = $2")
        .bind(last_refresh_time)
        .bind(group_id)
        .execute(&mut *conn)
        .await?;
    Ok(RefreshResult {
        total: to_count(matched.len()),
        added: to_count(added.len()),
        removed: to_count(removed.len()),
        last_refresh_time,
    })
}

pub async fn refresh_all_dynamic_groups(pool: &PgPool) -> Result<(), DynamicGroupError> {
    let group_ids: Vec<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_user_group WHERE group_type = $1 AND is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY id_",
    )
    .bind(GROUP_TYPE_DYNAMIC)
    .fetch_all(pool)
    .await?;
    let mut first_error = None;
    for group_id in &group_ids {
        if let Err(error) = refresh_group(pool, group_id).await {
            tracing::error!(group_id = %group_id, error = %error);
            if first_error.is_none() {
                first_error = Some(error);
            }
        }
    }
    match first_error {
        Some(error) => Err(error),
        None => Ok(()),
    }
}

async fn load_candidates(connection: &mut PgConnection) -> Result<Vec<UserCandidate>, sqlx::Error> {
    let rows = sqlx::query(USER_CANDIDATE_SQL)
        .fetch_all(&mut *connection)
        .await?;
    let mut candidates = Vec::with_capacity(rows.len());
    let mut index = HashMap::with_capacity(rows.len());
    for row in &rows {
        let candidate = UserCandidate {
            id: row.try_get("id_")?,
            username: row.try_get("username_")?,
            full_name: row.try_get("full_name")?,
            nick_name: row.try_get("nick_name")?,
            email: row.try_get("email_")?,
            phone: row.try_get("phone_")?,
            data_origin: row.try_get("data_origin")?,
            identity_source_id: row.try_get("identity_source_id")?,
            status: row.try_get("status_")?,
            email_verified: row.try_get("email_verified")?,
            phone_verified: row.try_get("phone_verified")?,
            has_identity_binding: false,
            auth_total: row.try_get("auth_total")?,
            create_time: row.try_get("create_time")?,
            last_auth_time: row.try_get("last_auth_time")?,
            expire_date: row.try_get("expire_date")?,
            avatar: row.try_get("avatar_")?,
            organizations: Vec::new(),
            user_group_ids: HashSet::new(),
            position_ids: HashSet::new(),
            expand: row.try_get("expand_")?,
        };
        index.insert(candidate.id.clone(), candidates.len());
        candidates.push(candidate);
    }
    let memberships = sqlx::query(ORGANIZATION_MEMBERSHIP_SQL)
        .fetch_all(&mut *connection)
        .await?;
    for row in &memberships {
        let user_id: String = row.try_get("user_id")?;
        if let Some(position) = index.get(user_id.as_str()) {
            candidates[*position]
                .organizations
                .push(CandidateOrganization {
                    id: row.try_get("org_id")?,
                    path: row.try_get("org_path")?,
                    display_path: row.try_get("org_display_path")?,
                });
        }
    }
    let bound_users: Vec<String> = sqlx::query_scalar(
        "SELECT DISTINCT b.user_id FROM brainid_user_idp_bind b JOIN brainid_third_party_user t ON t.id_ = b.third_party_user_id WHERE (b.is_deleted IS NULL OR b.is_deleted = FALSE) AND (t.is_deleted IS NULL OR t.is_deleted = FALSE)",
    )
    .fetch_all(&mut *connection)
    .await?;
    for user_id in bound_users {
        if let Some(position) = index.get(user_id.as_str()) {
            candidates[*position].has_identity_binding = true;
        }
    }
    let group_memberships = sqlx::query(
        "SELECT m.user_id, m.group_id FROM brainid_user_group_member m JOIN brainid_user_group g ON g.id_ = m.group_id AND (g.is_deleted IS NULL OR g.is_deleted = FALSE) WHERE (m.is_deleted IS NULL OR m.is_deleted = FALSE)",
    )
    .fetch_all(&mut *connection)
    .await?;
    for row in &group_memberships {
        let user_id: String = row.try_get("user_id")?;
        if let Some(position) = index.get(user_id.as_str()) {
            let group_id: String = row.try_get("group_id")?;
            candidates[*position].user_group_ids.insert(group_id);
        }
    }
    let position_memberships = sqlx::query(
        "SELECT m.user_id, m.position_id FROM brainid_position_member m JOIN brainid_position p ON p.id_ = m.position_id AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.is_enabled = TRUE WHERE (m.is_deleted IS NULL OR m.is_deleted = FALSE)",
    )
    .fetch_all(&mut *connection)
    .await?;
    for row in &position_memberships {
        let user_id: String = row.try_get("user_id")?;
        if let Some(position) = index.get(user_id.as_str()) {
            let position_id: String = row.try_get("position_id")?;
            candidates[*position].position_ids.insert(position_id);
        }
    }
    Ok(candidates)
}

fn preview_user(candidate: &UserCandidate) -> PreviewUser {
    PreviewUser {
        id: candidate.id.clone(),
        username: candidate.username.clone(),
        full_name: candidate.full_name.clone(),
        email: candidate.email.clone(),
        phone: candidate.phone.clone(),
        avatar: candidate.avatar.clone(),
        org_display_path: candidate.org_display_path(),
    }
}

fn to_count(value: usize) -> i64 {
    i64::try_from(value).unwrap_or(i64::MAX)
}
