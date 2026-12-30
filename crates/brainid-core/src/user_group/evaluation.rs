use std::collections::HashSet;

use chrono::{DateTime, NaiveDate, NaiveDateTime, TimeDelta, Utc};
use serde_json::Value;

use crate::user_group::rule::{
    GroupRule, MAX_WITHIN_DAYS, RuleCondition, RuleField, RuleMatch, RuleNode, RuleOperator,
};
use crate::user_group::time::{date_shanghai_to_utc, naive_shanghai_to_utc, parse_rule_time};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct UserCandidate {
    pub id: String,
    pub username: Option<String>,
    pub full_name: Option<String>,
    pub nick_name: Option<String>,
    pub email: Option<String>,
    pub phone: Option<String>,
    pub data_origin: Option<String>,
    pub identity_source_id: Option<String>,
    pub status: Option<String>,
    pub email_verified: Option<bool>,
    pub phone_verified: Option<bool>,
    pub has_identity_binding: bool,
    pub auth_total: Option<i64>,
    pub create_time: Option<NaiveDateTime>,
    pub last_auth_time: Option<NaiveDateTime>,
    pub expire_date: Option<NaiveDate>,
    pub avatar: Option<String>,
    pub organizations: Vec<CandidateOrganization>,
    pub user_group_ids: HashSet<String>,
    pub position_ids: HashSet<String>,
    pub expand: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct CandidateOrganization {
    pub id: String,
    pub path: Option<String>,
    pub display_path: Option<String>,
}

impl UserCandidate {
    pub fn org_display_path(&self) -> Option<String> {
        let paths: Vec<&str> = self
            .organizations
            .iter()
            .filter_map(|organization| organization.display_path.as_deref())
            .filter(|path| !path.is_empty())
            .collect();
        if paths.is_empty() {
            None
        } else {
            Some(paths.join(","))
        }
    }
}

impl CandidateOrganization {
    pub fn path_ids(&self) -> impl Iterator<Item = &str> {
        self.path
            .as_deref()
            .unwrap_or_default()
            .split('/')
            .filter(|segment| !segment.is_empty())
    }
}

pub fn evaluate_rule(rule: &GroupRule, candidate: &UserCandidate, now: DateTime<Utc>) -> bool {
    evaluate_group(rule, candidate, now)
}

fn evaluate_group(rule: &GroupRule, candidate: &UserCandidate, now: DateTime<Utc>) -> bool {
    match rule.r#match {
        RuleMatch::All => rule
            .conditions
            .iter()
            .all(|node| evaluate_node(node, candidate, now)),
        RuleMatch::Any => rule
            .conditions
            .iter()
            .any(|node| evaluate_node(node, candidate, now)),
    }
}

fn evaluate_node(node: &RuleNode, candidate: &UserCandidate, now: DateTime<Utc>) -> bool {
    match node {
        RuleNode::Group(group) => evaluate_group(group, candidate, now),
        RuleNode::Condition(condition) => evaluate_condition(condition, candidate, now),
    }
}

fn evaluate_condition(
    condition: &RuleCondition,
    candidate: &UserCandidate,
    now: DateTime<Utc>,
) -> bool {
    let operator = condition.operator;
    let value = condition.value.as_ref();
    match condition.field {
        RuleField::Username => evaluate_text(operator, candidate.username.as_deref(), value),
        RuleField::FullName => evaluate_text(operator, candidate.full_name.as_deref(), value),
        RuleField::NickName => evaluate_text(operator, candidate.nick_name.as_deref(), value),
        RuleField::Email => evaluate_text(operator, candidate.email.as_deref(), value),
        RuleField::Phone => evaluate_text(operator, candidate.phone.as_deref(), value),
        RuleField::DataOrigin => evaluate_text(operator, candidate.data_origin.as_deref(), value),
        RuleField::IdentitySourceId => {
            evaluate_text(operator, candidate.identity_source_id.as_deref(), value)
        }
        RuleField::Status => evaluate_status(operator, candidate.status.as_deref(), value),
        RuleField::EmailVerified => evaluate_bool(operator, candidate.email_verified, value),
        RuleField::PhoneVerified => evaluate_bool(operator, candidate.phone_verified, value),
        RuleField::IdentityBound => {
            evaluate_bool(operator, Some(candidate.has_identity_binding), value)
        }
        RuleField::AuthTotal => evaluate_number(operator, candidate.auth_total, value),
        RuleField::CreateTime => evaluate_time(
            operator,
            candidate.create_time.map(naive_shanghai_to_utc),
            value,
            now,
        ),
        RuleField::LastAuthTime => evaluate_time(
            operator,
            candidate.last_auth_time.map(naive_shanghai_to_utc),
            value,
            now,
        ),
        RuleField::ExpireDate => evaluate_time(
            operator,
            candidate.expire_date.map(date_shanghai_to_utc),
            value,
            now,
        ),
        RuleField::Organization => evaluate_organization(operator, &candidate.organizations, value),
        RuleField::UserGroup => evaluate_membership_ids(operator, &candidate.user_group_ids, value),
        RuleField::Position => evaluate_membership_ids(operator, &candidate.position_ids, value),
        RuleField::CustomField => evaluate_custom_field(condition, candidate),
    }
}

fn is_negating(operator: RuleOperator) -> bool {
    matches!(
        operator,
        RuleOperator::Ne
            | RuleOperator::NotContains
            | RuleOperator::NotIn
            | RuleOperator::NotInSubtree
            | RuleOperator::NotWithinDays
    )
}

fn evaluate_text(operator: RuleOperator, actual: Option<&str>, value: Option<&Value>) -> bool {
    match operator {
        RuleOperator::IsEmpty => actual.is_none_or(|text| text.trim().is_empty()),
        RuleOperator::IsNotEmpty => actual.is_some_and(|text| !text.trim().is_empty()),
        _ => {
            let Some(actual) = actual else {
                return is_negating(operator);
            };
            let Some(expected) = value.and_then(Value::as_str).map(str::trim) else {
                return false;
            };
            let actual = actual.to_lowercase();
            let expected = expected.to_lowercase();
            match operator {
                RuleOperator::Eq => actual == expected,
                RuleOperator::Ne => actual != expected,
                RuleOperator::Contains => actual.contains(&expected),
                RuleOperator::NotContains => !actual.contains(&expected),
                RuleOperator::StartsWith => actual.starts_with(&expected),
                RuleOperator::EndsWith => actual.ends_with(&expected),
                _ => false,
            }
        }
    }
}

fn evaluate_status(operator: RuleOperator, actual: Option<&str>, value: Option<&Value>) -> bool {
    let matched = actual.is_some_and(|status| {
        value.and_then(Value::as_array).is_some_and(|items| {
            items
                .iter()
                .filter_map(Value::as_str)
                .any(|candidate| candidate == status)
        })
    });
    match operator {
        RuleOperator::In => matched,
        RuleOperator::NotIn => !matched,
        _ => false,
    }
}

fn evaluate_bool(operator: RuleOperator, actual: Option<bool>, value: Option<&Value>) -> bool {
    match operator {
        RuleOperator::Eq => {
            actual.is_some_and(|actual| value.and_then(Value::as_bool) == Some(actual))
        }
        _ => false,
    }
}

fn evaluate_number(operator: RuleOperator, actual: Option<i64>, value: Option<&Value>) -> bool {
    let Some(actual) = actual else {
        return false;
    };
    let Some(expected) = value.and_then(Value::as_i64) else {
        return false;
    };
    match operator {
        RuleOperator::Eq => actual == expected,
        RuleOperator::Gt => actual > expected,
        RuleOperator::Gte => actual >= expected,
        RuleOperator::Lt => actual < expected,
        RuleOperator::Lte => actual <= expected,
        _ => false,
    }
}

fn evaluate_time(
    operator: RuleOperator,
    actual: Option<DateTime<Utc>>,
    value: Option<&Value>,
    now: DateTime<Utc>,
) -> bool {
    match operator {
        RuleOperator::IsEmpty => actual.is_none(),
        RuleOperator::IsNotEmpty => actual.is_some(),
        RuleOperator::After | RuleOperator::Before => {
            let Some(actual) = actual else {
                return false;
            };
            let Some(expected) = value.and_then(Value::as_str).and_then(parse_rule_time) else {
                return false;
            };
            if operator == RuleOperator::After {
                actual > expected
            } else {
                actual < expected
            }
        }
        RuleOperator::WithinDays | RuleOperator::NotWithinDays => {
            let within = match (actual, value.and_then(Value::as_i64)) {
                (Some(actual), Some(days)) => within_days(actual, days, now),
                _ => false,
            };
            if operator == RuleOperator::NotWithinDays {
                !within
            } else {
                within
            }
        }
        _ => false,
    }
}

fn within_days(actual: DateTime<Utc>, days: i64, now: DateTime<Utc>) -> bool {
    if !(0..=MAX_WITHIN_DAYS).contains(&days) {
        return false;
    }
    let Some(window) = TimeDelta::try_days(days) else {
        return false;
    };
    let Some(window_start) = now.checked_sub_signed(window) else {
        return false;
    };
    actual >= window_start && actual <= now
}

fn evaluate_membership_ids(
    operator: RuleOperator,
    membership_ids: &HashSet<String>,
    value: Option<&Value>,
) -> bool {
    let Some(items) = value.and_then(Value::as_array) else {
        return false;
    };
    let targets: Vec<&str> = items
        .iter()
        .filter_map(Value::as_str)
        .map(str::trim)
        .filter(|id| !id.is_empty())
        .collect();
    if targets.is_empty() {
        return false;
    }
    let belongs = targets
        .iter()
        .any(|target| membership_ids.contains(*target));
    match operator {
        RuleOperator::In => belongs,
        RuleOperator::NotIn => !belongs,
        _ => false,
    }
}

fn evaluate_custom_field(condition: &RuleCondition, candidate: &UserCandidate) -> bool {
    let Some(key) = condition
        .key
        .as_deref()
        .map(str::trim)
        .filter(|key| !key.is_empty())
    else {
        return false;
    };
    let actual = custom_field_value(candidate.expand.as_deref(), key);
    evaluate_text(
        condition.operator,
        actual.as_deref(),
        condition.value.as_ref(),
    )
}

fn custom_field_value(expand: Option<&str>, key: &str) -> Option<String> {
    let value: Value = serde_json::from_str(expand?).ok()?;
    let mut current = &value;
    for segment in key.trim().split('.') {
        current = current.as_object()?.get(segment)?;
    }
    match current {
        Value::String(text) => Some(text.clone()),
        Value::Number(number) => Some(number.to_string()),
        Value::Bool(flag) => Some(flag.to_string()),
        _ => None,
    }
}

fn evaluate_organization(
    operator: RuleOperator,
    organizations: &[CandidateOrganization],
    value: Option<&Value>,
) -> bool {
    let Some(items) = value.and_then(Value::as_array) else {
        return false;
    };
    let targets: Vec<&str> = items
        .iter()
        .filter_map(Value::as_str)
        .map(str::trim)
        .filter(|id| !id.is_empty())
        .collect();
    if targets.is_empty() {
        return false;
    }
    let belongs = organizations
        .iter()
        .any(|organization| targets.contains(&organization.id.as_str()));
    let belongs_to_subtree = organizations.iter().any(|organization| {
        targets.contains(&organization.id.as_str())
            || organization
                .path_ids()
                .any(|ancestor| targets.contains(&ancestor))
    });
    match operator {
        RuleOperator::In => belongs,
        RuleOperator::NotIn => !belongs,
        RuleOperator::InSubtree => belongs_to_subtree,
        RuleOperator::NotInSubtree => !belongs_to_subtree,
        _ => false,
    }
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;
    use crate::user_group::rule::{parse_rule, validate_rule};
    use crate::user_group::time::utc_to_shanghai_naive;

    fn now() -> DateTime<Utc> {
        DateTime::parse_from_rfc3339("2026-06-01T00:00:00Z")
            .expect("valid fixture time")
            .with_timezone(&Utc)
    }

    fn shanghai(value: &str) -> NaiveDateTime {
        NaiveDateTime::parse_from_str(value, "%Y-%m-%d %H:%M:%S").expect("valid fixture datetime")
    }

    fn single(field: RuleField, operator: RuleOperator, value: Value) -> GroupRule {
        GroupRule {
            r#match: RuleMatch::All,
            conditions: vec![RuleNode::Condition(RuleCondition {
                field,
                operator,
                key: None,
                value: Some(value),
            })],
        }
    }

    fn without(field: RuleField, operator: RuleOperator) -> GroupRule {
        GroupRule {
            r#match: RuleMatch::All,
            conditions: vec![RuleNode::Condition(RuleCondition {
                field,
                operator,
                key: None,
                value: None,
            })],
        }
    }

    fn matches(rule: &GroupRule, candidate: &UserCandidate) -> bool {
        validate_rule(rule).expect("fixture rule is valid");
        evaluate_rule(rule, candidate, now())
    }

    fn text_cases() -> Vec<(RuleField, &'static str)> {
        vec![
            (RuleField::Username, "Alice"),
            (RuleField::FullName, "Alice Chen"),
            (RuleField::NickName, "Ali"),
            (RuleField::Email, "Alice@Example.com"),
            (RuleField::Phone, "13800000000"),
            (RuleField::DataOrigin, "DingTalk"),
            (RuleField::IdentitySourceId, "Source-1"),
        ]
    }

    fn text_candidate() -> UserCandidate {
        UserCandidate {
            username: Some("Alice".to_string()),
            full_name: Some("Alice Chen".to_string()),
            nick_name: Some("Ali".to_string()),
            email: Some("Alice@Example.com".to_string()),
            phone: Some("13800000000".to_string()),
            data_origin: Some("DingTalk".to_string()),
            identity_source_id: Some("Source-1".to_string()),
            ..Default::default()
        }
    }

    #[test]
    fn every_text_field_supports_the_text_operators_case_insensitively() {
        let candidate = text_candidate();
        for (field, value) in text_cases() {
            let lower = value.to_lowercase();
            let prefix: String = lower.chars().take(2).collect();
            let suffix = &lower[lower.len() - 2..];
            assert!(matches(
                &single(field, RuleOperator::Eq, json!(value.to_uppercase())),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::Eq, json!("definitely-not-it")),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::Ne, json!("definitely-not-it")),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::Ne, json!(value.to_uppercase())),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::Contains, json!(prefix.to_uppercase())),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::Contains, json!("zzzzzz")),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::NotContains, json!(prefix)),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::NotContains, json!("zzzzzz")),
                &candidate
            ));
            assert!(matches(
                &single(
                    field,
                    RuleOperator::StartsWith,
                    json!(prefix.to_uppercase())
                ),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::EndsWith, json!(suffix.to_uppercase())),
                &candidate
            ));
            assert!(!matches(&without(field, RuleOperator::IsEmpty), &candidate));
            assert!(matches(
                &without(field, RuleOperator::IsNotEmpty),
                &candidate
            ));
        }
    }

    #[test]
    fn null_text_values_follow_the_negation_rules() {
        let candidate = UserCandidate::default();
        for (field, _) in text_cases() {
            assert!(matches(&without(field, RuleOperator::IsEmpty), &candidate));
            assert!(!matches(
                &without(field, RuleOperator::IsNotEmpty),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::Eq, json!("x")),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::Ne, json!("x")),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::Contains, json!("x")),
                &candidate
            ));
            assert!(matches(
                &single(field, RuleOperator::NotContains, json!("x")),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::StartsWith, json!("x")),
                &candidate
            ));
            assert!(!matches(
                &single(field, RuleOperator::EndsWith, json!("x")),
                &candidate
            ));
        }
        let blank = UserCandidate {
            username: Some("   ".to_string()),
            ..Default::default()
        };
        assert!(matches(
            &without(RuleField::Username, RuleOperator::IsEmpty),
            &blank
        ));
    }

    #[test]
    fn status_in_and_not_in_operators_respect_null_statuses() {
        let enabled = UserCandidate {
            status: Some("enabled".to_string()),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::Status, RuleOperator::In, json!(["enabled"])),
            &enabled
        ));
        assert!(!matches(
            &single(RuleField::Status, RuleOperator::In, json!(["disabled"])),
            &enabled
        ));
        assert!(matches(
            &single(RuleField::Status, RuleOperator::NotIn, json!(["disabled"])),
            &enabled
        ));
        assert!(!matches(
            &single(RuleField::Status, RuleOperator::NotIn, json!(["enabled"])),
            &enabled
        ));
        let unknown = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::Status, RuleOperator::In, json!(["enabled"])),
            &unknown
        ));
        assert!(matches(
            &single(RuleField::Status, RuleOperator::NotIn, json!(["enabled"])),
            &unknown
        ));
    }

    #[test]
    fn boolean_fields_only_support_eq_and_do_not_match_null() {
        let candidate = UserCandidate {
            email_verified: Some(true),
            phone_verified: Some(false),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::EmailVerified, RuleOperator::Eq, json!(true)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::EmailVerified, RuleOperator::Eq, json!(false)),
            &candidate
        ));
        assert!(matches(
            &single(RuleField::PhoneVerified, RuleOperator::Eq, json!(false)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::PhoneVerified, RuleOperator::Eq, json!(true)),
            &candidate
        ));
        let empty = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::EmailVerified, RuleOperator::Eq, json!(false)),
            &empty
        ));
        assert!(!matches(
            &single(RuleField::PhoneVerified, RuleOperator::Eq, json!(false)),
            &empty
        ));
    }

    #[test]
    fn auth_total_supports_the_numeric_operators() {
        let candidate = UserCandidate {
            auth_total: Some(7),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::AuthTotal, RuleOperator::Eq, json!(7)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Eq, json!(6)),
            &candidate
        ));
        assert!(matches(
            &single(RuleField::AuthTotal, RuleOperator::Gt, json!(6)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Gt, json!(7)),
            &candidate
        ));
        assert!(matches(
            &single(RuleField::AuthTotal, RuleOperator::Gte, json!(7)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Gte, json!(8)),
            &candidate
        ));
        assert!(matches(
            &single(RuleField::AuthTotal, RuleOperator::Lt, json!(8)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Lt, json!(7)),
            &candidate
        ));
        assert!(matches(
            &single(RuleField::AuthTotal, RuleOperator::Lte, json!(7)),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Lte, json!(6)),
            &candidate
        ));
        let empty = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::AuthTotal, RuleOperator::Lte, json!(99)),
            &empty
        ));
    }

    #[test]
    fn time_operators_compare_utc_values_with_shanghai_wall_clock_timestamps() {
        let created = UserCandidate {
            create_time: Some(shanghai("2026-05-15 12:00:00")),
            ..Default::default()
        };
        assert!(matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::After,
                json!("2026-05-15T03:59:59Z")
            ),
            &created
        ));
        assert!(!matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::After,
                json!("2026-05-15T04:00:00Z")
            ),
            &created
        ));
        assert!(matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::Before,
                json!("2026-05-15T04:00:01Z")
            ),
            &created
        ));
        assert!(!matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::Before,
                json!("2026-05-15T04:00:00Z")
            ),
            &created
        ));
        assert!(!matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::After,
                json!("2026-05-15 12:00:00")
            ),
            &created
        ));
        assert!(matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::After,
                json!("2026-05-15")
            ),
            &created
        ));
        assert!(!matches(
            &single(
                RuleField::CreateTime,
                RuleOperator::Before,
                json!("2026-05-15")
            ),
            &created
        ));
    }

    #[test]
    fn within_days_uses_an_inclusive_rolling_window() {
        let exact = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(now() - chrono::Duration::days(30))),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::LastAuthTime, RuleOperator::WithinDays, json!(30)),
            &exact
        ));
        assert!(!matches(
            &single(RuleField::LastAuthTime, RuleOperator::WithinDays, json!(29)),
            &exact
        ));
        assert!(matches(
            &single(
                RuleField::LastAuthTime,
                RuleOperator::NotWithinDays,
                json!(29)
            ),
            &exact
        ));
        let slightly_old = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(
                now() - chrono::Duration::days(30) - chrono::Duration::seconds(1),
            )),
            ..Default::default()
        };
        assert!(!matches(
            &single(RuleField::LastAuthTime, RuleOperator::WithinDays, json!(30)),
            &slightly_old
        ));
        assert!(matches(
            &single(
                RuleField::LastAuthTime,
                RuleOperator::NotWithinDays,
                json!(30)
            ),
            &slightly_old
        ));
        let future = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(now() + chrono::Duration::seconds(1))),
            ..Default::default()
        };
        assert!(!matches(
            &single(RuleField::LastAuthTime, RuleOperator::WithinDays, json!(30)),
            &future
        ));
        let now_exact = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(now())),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::LastAuthTime, RuleOperator::WithinDays, json!(0)),
            &now_exact
        ));
    }

    #[test]
    fn within_days_out_of_range_never_panics_and_does_not_match() {
        let candidate = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(now())),
            ..Default::default()
        };
        for days in [MAX_WITHIN_DAYS + 1, 100_000_000, i64::MAX, i64::MIN, -1] {
            assert!(!evaluate_rule(
                &single(
                    RuleField::LastAuthTime,
                    RuleOperator::WithinDays,
                    json!(days)
                ),
                &candidate,
                now(),
            ));
            assert!(evaluate_rule(
                &single(
                    RuleField::LastAuthTime,
                    RuleOperator::NotWithinDays,
                    json!(days),
                ),
                &candidate,
                now(),
            ));
        }
    }

    #[test]
    fn within_days_accepts_the_maximum_window_boundary() {
        let window = chrono::TimeDelta::try_days(MAX_WITHIN_DAYS).expect("maximum window is valid");
        let boundary = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(now() - window)),
            ..Default::default()
        };
        assert!(matches(
            &single(
                RuleField::LastAuthTime,
                RuleOperator::WithinDays,
                json!(MAX_WITHIN_DAYS)
            ),
            &boundary
        ));
        let outside = UserCandidate {
            last_auth_time: Some(utc_to_shanghai_naive(
                now() - window - chrono::Duration::seconds(1),
            )),
            ..Default::default()
        };
        assert!(!matches(
            &single(
                RuleField::LastAuthTime,
                RuleOperator::WithinDays,
                json!(MAX_WITHIN_DAYS)
            ),
            &outside
        ));
    }

    #[test]
    fn null_timestamps_follow_the_negation_rules() {
        let empty = UserCandidate::default();
        for field in [
            RuleField::CreateTime,
            RuleField::LastAuthTime,
            RuleField::ExpireDate,
        ] {
            assert!(matches(&without(field, RuleOperator::IsEmpty), &empty));
            assert!(!matches(&without(field, RuleOperator::IsNotEmpty), &empty));
            assert!(!matches(
                &single(field, RuleOperator::After, json!("2020-01-01")),
                &empty
            ));
            assert!(!matches(
                &single(field, RuleOperator::Before, json!("2030-01-01")),
                &empty
            ));
            assert!(!matches(
                &single(field, RuleOperator::WithinDays, json!(30)),
                &empty
            ));
            assert!(matches(
                &single(field, RuleOperator::NotWithinDays, json!(30)),
                &empty
            ));
        }
    }

    #[test]
    fn expire_date_is_a_shanghai_calendar_day() {
        let expiring = UserCandidate {
            expire_date: Some(NaiveDate::from_ymd_opt(2026, 1, 15).expect("valid date")),
            ..Default::default()
        };
        assert!(matches(
            &single(
                RuleField::ExpireDate,
                RuleOperator::After,
                json!("2026-01-14T15:59:59Z")
            ),
            &expiring
        ));
        assert!(!matches(
            &single(
                RuleField::ExpireDate,
                RuleOperator::After,
                json!("2026-01-14T16:00:00Z")
            ),
            &expiring
        ));
        assert!(!matches(
            &single(
                RuleField::ExpireDate,
                RuleOperator::Before,
                json!("2026-01-15")
            ),
            &expiring
        ));
        assert!(matches(
            &single(
                RuleField::ExpireDate,
                RuleOperator::Before,
                json!("2026-01-16")
            ),
            &expiring
        ));
        assert!(!matches(
            &single(RuleField::ExpireDate, RuleOperator::WithinDays, json!(30)),
            &expiring
        ));
        assert!(matches(
            &single(
                RuleField::ExpireDate,
                RuleOperator::NotWithinDays,
                json!(30)
            ),
            &expiring
        ));
    }

    fn organization(id: &str, path: &str) -> CandidateOrganization {
        CandidateOrganization {
            id: id.to_string(),
            path: Some(path.to_string()),
            display_path: None,
        }
    }

    #[test]
    fn organization_operators_match_direct_membership_and_ancestor_paths() {
        let candidate = UserCandidate {
            organizations: vec![organization("org-20", "/org-1/org-2/org-20")],
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::Organization, RuleOperator::In, json!(["org-20"])),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::Organization, RuleOperator::In, json!(["org-1"])),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-1"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-2"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-20"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotIn,
                json!(["org-1"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotIn,
                json!(["org-20"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotInSubtree,
                json!(["org-2"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotInSubtree,
                json!(["org-9"])
            ),
            &candidate
        ));
        let empty = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::Organization, RuleOperator::In, json!(["org-1"])),
            &empty
        ));
        assert!(!matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-1"])
            ),
            &empty
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotIn,
                json!(["org-1"])
            ),
            &empty
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::NotInSubtree,
                json!(["org-1"])
            ),
            &empty
        ));
    }

    #[test]
    fn organization_subtree_matches_whole_path_segments_only() {
        let candidate = UserCandidate {
            organizations: vec![organization("org-100", "/org-10/org-100")],
            ..Default::default()
        };
        assert!(!matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-1"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-10"])
            ),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Organization,
                RuleOperator::InSubtree,
                json!(["org-100"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::Organization, RuleOperator::In, json!(["org-10"])),
            &candidate
        ));
    }

    #[test]
    fn nested_and_or_groups_apply_the_design_example() {
        let raw = r#"{"match":"all","conditions":[{"field":"status","operator":"in","value":["enabled"]},{"field":"organization","operator":"in_subtree","value":["org-1"]},{"match":"any","conditions":[{"field":"emailVerified","operator":"eq","value":true},{"field":"lastAuthTime","operator":"within_days","value":30}]}]}"#;
        let rule = parse_rule(raw).expect("example rule parses");
        let mut candidate = UserCandidate {
            status: Some("enabled".to_string()),
            email_verified: Some(true),
            last_auth_time: Some(utc_to_shanghai_naive(now() - chrono::Duration::days(5))),
            organizations: vec![organization("org-20", "/org-1/org-2/org-20")],
            ..Default::default()
        };
        assert!(validate_rule(&rule).is_ok());
        assert!(evaluate_rule(&rule, &candidate, now()));
        let mut recent_only = candidate.clone();
        recent_only.email_verified = Some(false);
        assert!(evaluate_rule(&rule, &recent_only, now()));
        recent_only.last_auth_time =
            Some(utc_to_shanghai_naive(now() - chrono::Duration::days(60)));
        assert!(!evaluate_rule(&rule, &recent_only, now()));
        candidate.status = Some("disabled".to_string());
        assert!(!evaluate_rule(&rule, &candidate, now()));
    }

    #[test]
    fn any_groups_match_when_a_single_nested_condition_matches() {
        let rule = GroupRule {
            r#match: RuleMatch::Any,
            conditions: vec![
                RuleNode::Condition(RuleCondition {
                    field: RuleField::Email,
                    operator: RuleOperator::Eq,
                    key: None,
                    value: Some(json!("nobody@example.com")),
                }),
                RuleNode::Group(GroupRule {
                    r#match: RuleMatch::All,
                    conditions: vec![
                        RuleNode::Condition(RuleCondition {
                            field: RuleField::Username,
                            operator: RuleOperator::Eq,
                            key: None,
                            value: Some(json!("alice")),
                        }),
                        RuleNode::Condition(RuleCondition {
                            field: RuleField::EmailVerified,
                            operator: RuleOperator::Eq,
                            key: None,
                            value: Some(json!(true)),
                        }),
                    ],
                }),
            ],
        };
        let candidate = UserCandidate {
            username: Some("Alice".to_string()),
            email_verified: Some(true),
            ..Default::default()
        };
        assert!(matches(&rule, &candidate));
        let no_verification = UserCandidate {
            email_verified: None,
            ..candidate
        };
        assert!(!matches(&rule, &no_verification));
    }

    #[test]
    fn identity_bound_only_supports_eq_against_the_binding_flag() {
        let bound = UserCandidate {
            has_identity_binding: true,
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::IdentityBound, RuleOperator::Eq, json!(true)),
            &bound
        ));
        assert!(!matches(
            &single(RuleField::IdentityBound, RuleOperator::Eq, json!(false)),
            &bound
        ));
        let unbound = UserCandidate::default();
        assert!(matches(
            &single(RuleField::IdentityBound, RuleOperator::Eq, json!(false)),
            &unbound
        ));
        assert!(!matches(
            &single(RuleField::IdentityBound, RuleOperator::Eq, json!(true)),
            &unbound
        ));
    }

    #[test]
    fn org_display_path_joins_every_display_path() {
        let candidate = UserCandidate {
            organizations: vec![
                CandidateOrganization {
                    id: "a".to_string(),
                    path: Some("/a".to_string()),
                    display_path: Some("/Root/A".to_string()),
                },
                CandidateOrganization {
                    id: "b".to_string(),
                    path: Some("/b".to_string()),
                    display_path: Some("/Root/B".to_string()),
                },
            ],
            ..Default::default()
        };
        assert_eq!(
            candidate.org_display_path().as_deref(),
            Some("/Root/A,/Root/B")
        );
        assert_eq!(UserCandidate::default().org_display_path(), None);
    }

    fn custom(operator: RuleOperator, key: &str, value: Option<Value>) -> GroupRule {
        GroupRule {
            r#match: RuleMatch::All,
            conditions: vec![RuleNode::Condition(RuleCondition {
                field: RuleField::CustomField,
                operator,
                key: Some(key.to_string()),
                value,
            })],
        }
    }

    #[test]
    fn user_group_operators_use_current_memberships() {
        let candidate = UserCandidate {
            user_group_ids: HashSet::from(["group-a".to_string(), "group-b".to_string()]),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::UserGroup, RuleOperator::In, json!(["group-a"])),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::UserGroup,
                RuleOperator::In,
                json!(["group-c", "group-b"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::UserGroup, RuleOperator::In, json!(["group-c"])),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::UserGroup,
                RuleOperator::NotIn,
                json!(["group-c"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(
                RuleField::UserGroup,
                RuleOperator::NotIn,
                json!(["group-b"])
            ),
            &candidate
        ));
        let none = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::UserGroup, RuleOperator::In, json!(["group-a"])),
            &none
        ));
        assert!(matches(
            &single(
                RuleField::UserGroup,
                RuleOperator::NotIn,
                json!(["group-a"])
            ),
            &none
        ));
    }

    #[test]
    fn position_operators_use_current_memberships() {
        let candidate = UserCandidate {
            position_ids: HashSet::from(["position-a".to_string(), "position-b".to_string()]),
            ..Default::default()
        };
        assert!(matches(
            &single(RuleField::Position, RuleOperator::In, json!(["position-a"])),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Position,
                RuleOperator::In,
                json!(["position-c", "position-b"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(RuleField::Position, RuleOperator::In, json!(["position-c"])),
            &candidate
        ));
        assert!(matches(
            &single(
                RuleField::Position,
                RuleOperator::NotIn,
                json!(["position-c"])
            ),
            &candidate
        ));
        assert!(!matches(
            &single(
                RuleField::Position,
                RuleOperator::NotIn,
                json!(["position-b"])
            ),
            &candidate
        ));
        let none = UserCandidate::default();
        assert!(!matches(
            &single(RuleField::Position, RuleOperator::In, json!(["position-a"])),
            &none
        ));
        assert!(matches(
            &single(
                RuleField::Position,
                RuleOperator::NotIn,
                json!(["position-a"])
            ),
            &none
        ));
    }

    #[test]
    fn custom_field_reads_dotted_paths_from_expand_json() {
        let candidate = UserCandidate {
            expand: Some(
                r#"{"department":{"code":"MKT"},"level":3,"vip":true,"score":1.5,"tags":["a"],"blank":null,"name":"Alice"}"#.to_string(),
            ),
            ..Default::default()
        };
        assert!(matches(
            &custom(RuleOperator::Eq, "department.code", Some(json!("mkt"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::Contains, "department.code", Some(json!("KT"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::Eq, "level", Some(json!("3"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::Eq, "vip", Some(json!("true"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::Eq, "score", Some(json!("1.5"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::StartsWith, "name", Some(json!("ali"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::IsNotEmpty, "department.code", None),
            &candidate
        ));
        for key in [
            "missing",
            "tags",
            "blank",
            "department",
            "department.missing",
            "department.code.deeper",
        ] {
            assert!(matches(
                &custom(RuleOperator::IsEmpty, key, None),
                &candidate
            ));
            assert!(!matches(
                &custom(RuleOperator::IsNotEmpty, key, None),
                &candidate
            ));
        }
        assert!(matches(
            &custom(RuleOperator::Ne, "department.code", Some(json!("sales"))),
            &candidate
        ));
        assert!(!matches(
            &custom(RuleOperator::Ne, "department.code", Some(json!("mkt"))),
            &candidate
        ));
        assert!(matches(
            &custom(RuleOperator::Ne, "missing", Some(json!("x"))),
            &candidate
        ));
        let invalid_json = UserCandidate {
            expand: Some("not json".to_string()),
            ..Default::default()
        };
        assert!(matches(
            &custom(RuleOperator::IsEmpty, "department.code", None),
            &invalid_json
        ));
        assert!(matches(
            &custom(RuleOperator::IsEmpty, "department.code", None),
            &UserCandidate::default()
        ));
        let array_root = UserCandidate {
            expand: Some("[1,2]".to_string()),
            ..Default::default()
        };
        assert!(matches(
            &custom(RuleOperator::IsEmpty, "0", None),
            &array_root
        ));
    }
}
