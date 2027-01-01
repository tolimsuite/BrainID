use std::collections::{BTreeSet, HashMap};

use brainid_communal::entity::password_policy::{
    PasswordPolicyEntity, PasswordPolicySubjectEntity,
};
use brainid_communal::enums::authn::{
    AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
};
use brainid_support::repository::base::BaseEntity;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

use crate::error::CoreError;
use crate::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_ACCOUNT_CHECK, PASSWORD_POLICY_BIGGEST_LENGTH, PASSWORD_POLICY_COMPLEXITY,
    PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, PASSWORD_POLICY_DEFAULT_SETTINGS,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
    PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK, PASSWORD_POLICY_KEYS, PASSWORD_POLICY_LEAST_LENGTH,
    PASSWORD_POLICY_NOT_SAME_CHARS, PASSWORD_POLICY_VALID_DAYS,
    PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS, PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
};

pub const DEFAULT_PASSWORD_POLICY_PRIORITY: i32 = 100;

const POLICY_COLUMNS: &str = "id_, name_, priority_, user_scope, password_biggest_length, password_least_length, password_complexity, custom_weak_password, weak_password_check, include_account_check, not_same_chars, history_password_check, history_password_check_count, illegal_sequence_check, password_valid_days, password_valid_warn_before_days, is_enabled, create_by, update_by, remark_, create_time, update_time";
const SUBJECT_COLUMNS: &str = "id_, policy_id, subject_type, subject_id, excluded, create_by, update_by, remark_, create_time, update_time";

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct PasswordPolicyMembership {
    pub user_id: String,
    pub user_group_ids: BTreeSet<String>,
    pub organization_ids: BTreeSet<String>,
    pub position_ids: BTreeSet<String>,
}

pub fn subject_matches_membership(
    subject: &PasswordPolicySubjectEntity,
    membership: &PasswordPolicyMembership,
) -> bool {
    let Some(subject_id) = subject.subject_id.as_deref() else {
        return false;
    };
    match subject.subject_type {
        Some(AuthenticationPolicySubjectType::User) => subject_id == membership.user_id,
        Some(AuthenticationPolicySubjectType::UserGroup) => {
            membership.user_group_ids.contains(subject_id)
        }
        Some(AuthenticationPolicySubjectType::Organization) => {
            membership.organization_ids.contains(subject_id)
        }
        Some(AuthenticationPolicySubjectType::Position) => {
            membership.position_ids.contains(subject_id)
        }
        None => false,
    }
}

pub fn policy_matches_membership(
    policy: &PasswordPolicyEntity,
    subjects: &[PasswordPolicySubjectEntity],
    membership: &PasswordPolicyMembership,
) -> bool {
    let Some(policy_id) = policy.base.id.as_deref() else {
        return false;
    };
    let mut included_match = false;
    for subject in subjects
        .iter()
        .filter(|subject| subject.policy_id.as_deref() == Some(policy_id))
    {
        if !subject_matches_membership(subject, membership) {
            continue;
        }
        if subject.excluded == Some(true) {
            return false;
        }
        included_match = true;
    }
    match policy.user_scope {
        Some(AuthenticationPolicyUserScope::AllUsers) => true,
        Some(AuthenticationPolicyUserScope::Custom) => included_match,
        None => false,
    }
}

pub fn select_password_policy<'a>(
    policies: &'a [PasswordPolicyEntity],
    subjects: &[PasswordPolicySubjectEntity],
    membership: &PasswordPolicyMembership,
) -> Option<&'a PasswordPolicyEntity> {
    let mut ordered: Vec<&PasswordPolicyEntity> = policies.iter().collect();
    ordered.sort_by(|left, right| {
        let left_priority = left.priority.unwrap_or(DEFAULT_PASSWORD_POLICY_PRIORITY);
        let right_priority = right.priority.unwrap_or(DEFAULT_PASSWORD_POLICY_PRIORITY);
        left_priority
            .cmp(&right_priority)
            .then_with(|| left.base.create_time.cmp(&right.base.create_time))
            .then_with(|| left.base.id.cmp(&right.base.id))
    });
    ordered
        .into_iter()
        .find(|policy| policy_matches_membership(policy, subjects, membership))
}

fn insert_i32_setting(values: &mut HashMap<String, String>, key: &str, value: Option<i32>) {
    if let Some(value) = value {
        values.insert(key.to_string(), value.to_string());
    }
}

fn insert_bool_setting(values: &mut HashMap<String, String>, key: &str, value: Option<bool>) {
    if let Some(value) = value {
        values.insert(key.to_string(), value.to_string());
    }
}

pub fn effective_settings_from_policy(
    global_settings: &HashMap<String, String>,
    policy: Option<&PasswordPolicyEntity>,
) -> HashMap<String, String> {
    let mut values: HashMap<String, String> = PASSWORD_POLICY_DEFAULT_SETTINGS
        .iter()
        .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
        .collect();
    for (key, value) in global_settings {
        if PASSWORD_POLICY_KEYS.contains(&key.as_str()) {
            values.insert(key.clone(), value.clone());
        }
    }
    let Some(policy) = policy else {
        return values;
    };
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_BIGGEST_LENGTH,
        policy.password_biggest_length,
    );
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_LEAST_LENGTH,
        policy.password_least_length,
    );
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_NOT_SAME_CHARS,
        policy.not_same_chars,
    );
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
        policy.history_password_check_count,
    );
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_VALID_DAYS,
        policy.password_valid_days,
    );
    insert_i32_setting(
        &mut values,
        PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
        policy.password_valid_warn_before_days,
    );
    insert_bool_setting(
        &mut values,
        PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
        policy.weak_password_check,
    );
    insert_bool_setting(
        &mut values,
        PASSWORD_POLICY_ACCOUNT_CHECK,
        policy.include_account_check,
    );
    insert_bool_setting(
        &mut values,
        PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
        policy.history_password_check,
    );
    insert_bool_setting(
        &mut values,
        PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK,
        policy.illegal_sequence_check,
    );
    if let Some(value) = policy.password_complexity.as_deref() {
        values.insert(PASSWORD_POLICY_COMPLEXITY.to_string(), value.to_string());
    }
    if let Some(value) = policy.custom_weak_password.as_deref() {
        values.insert(
            PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD.to_string(),
            value.to_string(),
        );
    }
    values
}

pub fn resolve_effective_settings(
    policies: &[PasswordPolicyEntity],
    subjects: &[PasswordPolicySubjectEntity],
    membership: &PasswordPolicyMembership,
    global_settings: &HashMap<String, String>,
) -> HashMap<String, String> {
    let matched = select_password_policy(policies, subjects, membership);
    effective_settings_from_policy(global_settings, matched)
}

fn policy_from_row(row: &PgRow) -> Result<PasswordPolicyEntity, sqlx::Error> {
    let user_scope: Option<String> = row.try_get("user_scope")?;
    Ok(PasswordPolicyEntity {
        base: BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        priority: row.try_get("priority_")?,
        user_scope: user_scope
            .as_deref()
            .and_then(AuthenticationPolicyUserScope::from_code),
        password_biggest_length: row.try_get("password_biggest_length")?,
        password_least_length: row.try_get("password_least_length")?,
        password_complexity: row.try_get("password_complexity")?,
        custom_weak_password: row.try_get("custom_weak_password")?,
        weak_password_check: row.try_get("weak_password_check")?,
        include_account_check: row.try_get("include_account_check")?,
        not_same_chars: row.try_get("not_same_chars")?,
        history_password_check: row.try_get("history_password_check")?,
        history_password_check_count: row.try_get("history_password_check_count")?,
        illegal_sequence_check: row.try_get("illegal_sequence_check")?,
        password_valid_days: row.try_get("password_valid_days")?,
        password_valid_warn_before_days: row.try_get("password_valid_warn_before_days")?,
        enabled: row.try_get("is_enabled")?,
    })
}

fn subject_from_row(row: &PgRow) -> Result<PasswordPolicySubjectEntity, sqlx::Error> {
    let subject_type: Option<String> = row.try_get("subject_type")?;
    Ok(PasswordPolicySubjectEntity {
        base: BaseEntity {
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

async fn load_global_settings(pool: &PgPool) -> Result<HashMap<String, String>, CoreError> {
    let keys: Vec<String> = PASSWORD_POLICY_KEYS
        .iter()
        .map(|key| (*key).to_string())
        .collect();
    let rows = sqlx::query(
        "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(&keys)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    let mut values = HashMap::new();
    for row in rows {
        let name: Option<String> = row.try_get("name_").map_err(CoreError::dependency)?;
        let value: Option<String> = row.try_get("value_").map_err(CoreError::dependency)?;
        if let (Some(name), Some(value)) = (name, value) {
            values.insert(name, value);
        }
    }
    Ok(values)
}

async fn load_enabled_policies(pool: &PgPool) -> Result<Vec<PasswordPolicyEntity>, CoreError> {
    let rows = sqlx::query(&format!(
        "SELECT {POLICY_COLUMNS} FROM brainid_password_policies WHERE is_enabled = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY priority_ ASC, create_time ASC"
    ))
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    rows.iter()
        .map(policy_from_row)
        .collect::<Result<_, _>>()
        .map_err(CoreError::dependency)
}

async fn load_subjects(
    pool: &PgPool,
    policy_ids: &[String],
) -> Result<Vec<PasswordPolicySubjectEntity>, CoreError> {
    if policy_ids.is_empty() {
        return Ok(Vec::new());
    }
    let rows = sqlx::query(&format!(
        "SELECT {SUBJECT_COLUMNS} FROM brainid_password_policy_subjects WHERE policy_id = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)"
    ))
    .bind(policy_ids)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    rows.iter()
        .map(subject_from_row)
        .collect::<Result<_, _>>()
        .map_err(CoreError::dependency)
}

async fn load_group_memberships(
    pool: &PgPool,
    user_ids: &[String],
) -> Result<HashMap<String, BTreeSet<String>>, CoreError> {
    let rows = sqlx::query(
        "SELECT m.user_id, m.group_id FROM brainid_user_group_member m INNER JOIN brainid_user_group g ON g.id_ = m.group_id WHERE m.user_id = ANY($1) AND (m.is_deleted IS NULL OR m.is_deleted = FALSE) AND (g.is_deleted IS NULL OR g.is_deleted = FALSE) AND g.is_enabled = TRUE",
    )
    .bind(user_ids)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    let mut memberships: HashMap<String, BTreeSet<String>> = HashMap::new();
    for row in rows {
        let user_id: Option<String> = row.try_get("user_id").map_err(CoreError::dependency)?;
        let group_id: Option<String> = row.try_get("group_id").map_err(CoreError::dependency)?;
        if let (Some(user_id), Some(group_id)) = (user_id, group_id) {
            memberships.entry(user_id).or_default().insert(group_id);
        }
    }
    Ok(memberships)
}

async fn load_organization_memberships(
    pool: &PgPool,
    user_ids: &[String],
) -> Result<HashMap<String, BTreeSet<String>>, CoreError> {
    let rows = sqlx::query(
        "SELECT m.user_id, m.org_id FROM brainid_organization_member m INNER JOIN brainid_organization o ON o.id_ = m.org_id WHERE m.user_id = ANY($1) AND (m.is_deleted IS NULL OR m.is_deleted = FALSE) AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) AND o.is_enabled = TRUE",
    )
    .bind(user_ids)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    let mut memberships: HashMap<String, BTreeSet<String>> = HashMap::new();
    for row in rows {
        let user_id: Option<String> = row.try_get("user_id").map_err(CoreError::dependency)?;
        let org_id: Option<String> = row.try_get("org_id").map_err(CoreError::dependency)?;
        if let (Some(user_id), Some(org_id)) = (user_id, org_id) {
            memberships.entry(user_id).or_default().insert(org_id);
        }
    }
    Ok(memberships)
}

async fn load_position_memberships(
    pool: &PgPool,
    user_ids: &[String],
) -> Result<HashMap<String, BTreeSet<String>>, CoreError> {
    let rows = sqlx::query(
        "SELECT m.user_id, m.position_id FROM brainid_position_member m INNER JOIN brainid_position p ON p.id_ = m.position_id WHERE m.user_id = ANY($1) AND (m.is_deleted IS NULL OR m.is_deleted = FALSE) AND (p.is_deleted IS NULL OR p.is_deleted = FALSE) AND p.is_enabled = TRUE",
    )
    .bind(user_ids)
    .fetch_all(pool)
    .await
    .map_err(CoreError::dependency)?;
    let mut memberships: HashMap<String, BTreeSet<String>> = HashMap::new();
    for row in rows {
        let user_id: Option<String> = row.try_get("user_id").map_err(CoreError::dependency)?;
        let position_id: Option<String> =
            row.try_get("position_id").map_err(CoreError::dependency)?;
        if let (Some(user_id), Some(position_id)) = (user_id, position_id) {
            memberships.entry(user_id).or_default().insert(position_id);
        }
    }
    Ok(memberships)
}

pub async fn global_password_policy_settings(
    pool: &PgPool,
) -> Result<HashMap<String, String>, CoreError> {
    let global = load_global_settings(pool).await?;
    Ok(effective_settings_from_policy(&global, None))
}

pub async fn effective_password_policy_settings_for_users(
    pool: &PgPool,
    user_ids: &[String],
) -> Result<HashMap<String, HashMap<String, String>>, CoreError> {
    if user_ids.is_empty() {
        return Ok(HashMap::new());
    }
    let global = load_global_settings(pool).await?;
    let policies = load_enabled_policies(pool).await?;
    if policies.is_empty() {
        let defaults = effective_settings_from_policy(&global, None);
        return Ok(user_ids
            .iter()
            .map(|user_id| (user_id.clone(), defaults.clone()))
            .collect());
    }
    let policy_ids: Vec<String> = policies
        .iter()
        .filter_map(|policy| policy.base.id.clone())
        .collect();
    let subjects = load_subjects(pool, &policy_ids).await?;
    let group_memberships = load_group_memberships(pool, user_ids).await?;
    let organization_memberships = load_organization_memberships(pool, user_ids).await?;
    let position_memberships = load_position_memberships(pool, user_ids).await?;
    let mut result = HashMap::with_capacity(user_ids.len());
    for user_id in user_ids {
        let membership = PasswordPolicyMembership {
            user_id: user_id.clone(),
            user_group_ids: group_memberships.get(user_id).cloned().unwrap_or_default(),
            organization_ids: organization_memberships
                .get(user_id)
                .cloned()
                .unwrap_or_default(),
            position_ids: position_memberships
                .get(user_id)
                .cloned()
                .unwrap_or_default(),
        };
        let values = resolve_effective_settings(&policies, &subjects, &membership, &global);
        result.insert(user_id.clone(), values);
    }
    Ok(result)
}

pub async fn effective_password_policy_settings_for_membership(
    pool: &PgPool,
    membership: &PasswordPolicyMembership,
) -> Result<HashMap<String, String>, CoreError> {
    let global = load_global_settings(pool).await?;
    let policies = load_enabled_policies(pool).await?;
    if policies.is_empty() {
        return Ok(effective_settings_from_policy(&global, None));
    }
    let policy_ids: Vec<String> = policies
        .iter()
        .filter_map(|policy| policy.base.id.clone())
        .collect();
    let subjects = load_subjects(pool, &policy_ids).await?;
    Ok(resolve_effective_settings(
        &policies, &subjects, membership, &global,
    ))
}

pub async fn effective_password_policy_settings(
    pool: &PgPool,
    user_id: &str,
) -> Result<HashMap<String, String>, CoreError> {
    effective_password_policy_settings_for_optional_user(pool, Some(user_id)).await
}

pub async fn effective_password_policy_settings_for_optional_user(
    pool: &PgPool,
    user_id: Option<&str>,
) -> Result<HashMap<String, String>, CoreError> {
    let user_id = user_id.map(str::trim).unwrap_or_default();
    let mut resolved =
        effective_password_policy_settings_for_users(pool, &[user_id.to_string()]).await?;
    Ok(resolved.remove(user_id).unwrap_or_default())
}

#[cfg(test)]
mod tests {
    use brainid_communal::entity::password_policy::{
        PasswordPolicyEntity, PasswordPolicySubjectEntity,
    };
    use brainid_communal::enums::authn::{
        AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
    };
    use brainid_support::repository::base::BaseEntity;
    use chrono::{NaiveDate, NaiveDateTime};

    use super::*;

    fn time(day: u32) -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 1, day)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap()
    }

    fn policy(
        id: &str,
        priority: i32,
        user_scope: AuthenticationPolicyUserScope,
    ) -> PasswordPolicyEntity {
        PasswordPolicyEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                create_time: Some(time(1)),
                ..Default::default()
            },
            name: Some(id.to_string()),
            priority: Some(priority),
            user_scope: Some(user_scope),
            ..Default::default()
        }
    }

    fn subject(
        policy_id: &str,
        subject_type: AuthenticationPolicySubjectType,
        subject_id: &str,
        excluded: bool,
    ) -> PasswordPolicySubjectEntity {
        PasswordPolicySubjectEntity {
            policy_id: Some(policy_id.to_string()),
            subject_type: Some(subject_type),
            subject_id: Some(subject_id.to_string()),
            excluded: Some(excluded),
            ..Default::default()
        }
    }

    fn membership(
        user_id: &str,
        groups: &[&str],
        organizations: &[&str],
    ) -> PasswordPolicyMembership {
        PasswordPolicyMembership {
            user_id: user_id.to_string(),
            user_group_ids: groups.iter().map(|id| (*id).to_string()).collect(),
            organization_ids: organizations.iter().map(|id| (*id).to_string()).collect(),
            position_ids: BTreeSet::new(),
        }
    }

    fn membership_with_positions(user_id: &str, positions: &[&str]) -> PasswordPolicyMembership {
        PasswordPolicyMembership {
            position_ids: positions.iter().map(|id| (*id).to_string()).collect(),
            ..membership(user_id, &[], &[])
        }
    }

    #[test]
    fn all_users_policy_matches_everyone_except_excluded_users() {
        let policies = [policy("all", 10, AuthenticationPolicyUserScope::AllUsers)];
        let subjects = vec![subject(
            "all",
            AuthenticationPolicySubjectType::User,
            "user-2",
            true,
        )];
        assert!(policy_matches_membership(
            &policies[0],
            &subjects,
            &membership("user-1", &[], &[])
        ));
        assert!(!policy_matches_membership(
            &policies[0],
            &subjects,
            &membership("user-2", &[], &[])
        ));
    }

    #[test]
    fn custom_policy_matches_user_group_and_organization_memberships() {
        let custom = policy("custom", 10, AuthenticationPolicyUserScope::Custom);
        let subjects = vec![
            subject(
                "custom",
                AuthenticationPolicySubjectType::User,
                "user-direct",
                false,
            ),
            subject(
                "custom",
                AuthenticationPolicySubjectType::UserGroup,
                "group-1",
                false,
            ),
            subject(
                "custom",
                AuthenticationPolicySubjectType::Organization,
                "org-1",
                false,
            ),
        ];
        assert!(policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-direct", &[], &[])
        ));
        assert!(policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-group", &["group-1"], &[])
        ));
        assert!(policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-org", &[], &["org-1"])
        ));
        assert!(!policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-other", &["group-2"], &["org-2"])
        ));
    }

    #[test]
    fn custom_policy_matches_position_membership() {
        let custom = policy("custom", 10, AuthenticationPolicyUserScope::Custom);
        let subjects = vec![subject(
            "custom",
            AuthenticationPolicySubjectType::Position,
            "position-1",
            false,
        )];
        assert!(policy_matches_membership(
            &custom,
            &subjects,
            &membership_with_positions("user-position", &["position-1"])
        ));
        assert!(!policy_matches_membership(
            &custom,
            &subjects,
            &membership_with_positions("user-other", &["position-2"])
        ));
        let excluded = vec![
            subject(
                "custom",
                AuthenticationPolicySubjectType::Position,
                "position-1",
                false,
            ),
            subject(
                "custom",
                AuthenticationPolicySubjectType::Position,
                "position-1",
                true,
            ),
        ];
        assert!(!policy_matches_membership(
            &custom,
            &excluded,
            &membership_with_positions("user-position", &["position-1"])
        ));
    }

    #[test]
    fn custom_policy_exclusion_overrides_included_membership() {
        let custom = policy("custom", 10, AuthenticationPolicyUserScope::Custom);
        let subjects = vec![
            subject(
                "custom",
                AuthenticationPolicySubjectType::UserGroup,
                "group-1",
                false,
            ),
            subject(
                "custom",
                AuthenticationPolicySubjectType::User,
                "user-1",
                true,
            ),
        ];
        assert!(!policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-1", &["group-1"], &[])
        ));
        assert!(policy_matches_membership(
            &custom,
            &subjects,
            &membership("user-2", &["group-1"], &[])
        ));
    }

    #[test]
    fn first_matching_policy_wins_by_priority_then_creation_time() {
        let mut later = policy("later", 20, AuthenticationPolicyUserScope::AllUsers);
        later.base.create_time = Some(time(1));
        let mut earliest = policy("earliest", 10, AuthenticationPolicyUserScope::AllUsers);
        earliest.base.create_time = Some(time(1));
        let mut newer = policy("newer", 10, AuthenticationPolicyUserScope::AllUsers);
        newer.base.create_time = Some(time(2));
        let policies = vec![later, newer, earliest];
        let membership = membership("user-1", &[], &[]);
        let selected = select_password_policy(&policies, &[], &membership).unwrap();
        assert_eq!(selected.base.id.as_deref(), Some("earliest"));
    }

    #[test]
    fn selection_skips_non_matching_policies_before_picking_the_first_match() {
        let custom = policy("custom", 5, AuthenticationPolicyUserScope::Custom);
        let all = policy("all", 10, AuthenticationPolicyUserScope::AllUsers);
        let subjects = vec![subject(
            "custom",
            AuthenticationPolicySubjectType::Organization,
            "org-1",
            false,
        )];
        let policies = vec![custom, all];
        let selected =
            select_password_policy(&policies, &subjects, &membership("user-1", &[], &["org-2"]))
                .unwrap();
        assert_eq!(selected.base.id.as_deref(), Some("all"));
    }

    #[test]
    fn effective_settings_overlay_policy_fields_and_fall_back_for_null_fields() {
        let global = HashMap::from([
            (PASSWORD_POLICY_LEAST_LENGTH.to_string(), "8".to_string()),
            (
                PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD.to_string(),
                "globalweak".to_string(),
            ),
            (PASSWORD_POLICY_VALID_DAYS.to_string(), "90".to_string()),
        ]);
        let mut matched = policy("strict", 1, AuthenticationPolicyUserScope::AllUsers);
        matched.password_least_length = Some(12);
        matched.password_complexity = Some("3".to_string());
        matched.password_valid_days = Some(30);
        matched.weak_password_check = Some(true);
        let effective = effective_settings_from_policy(&global, Some(&matched));
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_LEAST_LENGTH)
                .map(String::as_str),
            Some("12")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_COMPLEXITY)
                .map(String::as_str),
            Some("3")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_VALID_DAYS)
                .map(String::as_str),
            Some("30")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_WEAK_PASSWORD_CHECK)
                .map(String::as_str),
            Some("true")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)
                .map(String::as_str),
            Some("globalweak")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_BIGGEST_LENGTH)
                .map(String::as_str),
            Some("20")
        );
    }

    #[test]
    fn resolve_effective_settings_falls_back_to_global_when_no_policy_matches() {
        let policies = vec![policy("custom", 10, AuthenticationPolicyUserScope::Custom)];
        let subjects = vec![subject(
            "custom",
            AuthenticationPolicySubjectType::User,
            "user-2",
            false,
        )];
        let global = HashMap::from([(PASSWORD_POLICY_VALID_DAYS.to_string(), "45".to_string())]);
        let effective = resolve_effective_settings(
            &policies,
            &subjects,
            &membership("user-1", &[], &[]),
            &global,
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_VALID_DAYS)
                .map(String::as_str),
            Some("45")
        );
        assert_eq!(
            effective
                .get(PASSWORD_POLICY_BIGGEST_LENGTH)
                .map(String::as_str),
            Some("20")
        );
    }
}
