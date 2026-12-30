use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::user_group::error::DynamicGroupError;
use crate::user_group::time::parse_rule_time;

pub const MAX_CONDITIONS: usize = 50;
pub const MAX_NESTING_DEPTH: usize = 5;
pub const MAX_WITHIN_DAYS: i64 = 36_500;
pub const MAX_CUSTOM_FIELD_KEY_CHARS: usize = 200;

pub const ACCOUNT_STATUSES: [&str; 5] = [
    "enabled",
    "disabled",
    "locked",
    "expired_locked",
    "password_expired_locked",
];

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum RuleMatch {
    All,
    Any,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct GroupRule {
    #[serde(rename = "match")]
    pub r#match: RuleMatch,
    pub conditions: Vec<RuleNode>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(untagged)]
pub enum RuleNode {
    Group(GroupRule),
    Condition(RuleCondition),
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct RuleCondition {
    pub field: RuleField,
    pub operator: RuleOperator,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub key: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub value: Option<Value>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum RuleField {
    Username,
    FullName,
    NickName,
    Email,
    Phone,
    DataOrigin,
    IdentitySourceId,
    IdentityBound,
    Status,
    EmailVerified,
    PhoneVerified,
    AuthTotal,
    CreateTime,
    LastAuthTime,
    ExpireDate,
    Organization,
    UserGroup,
    Position,
    CustomField,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum RuleOperator {
    Eq,
    Ne,
    Contains,
    NotContains,
    StartsWith,
    EndsWith,
    IsEmpty,
    IsNotEmpty,
    In,
    NotIn,
    InSubtree,
    NotInSubtree,
    Gt,
    Gte,
    Lt,
    Lte,
    After,
    Before,
    WithinDays,
    NotWithinDays,
}

pub fn parse_rule(raw: &str) -> Result<GroupRule, DynamicGroupError> {
    serde_json::from_str(raw)
        .map_err(|error| DynamicGroupError::InvalidRule(format!("invalid rule JSON: {error}")))
}

pub fn validate_rule(rule: &GroupRule) -> Result<(), DynamicGroupError> {
    let mut condition_count = 0;
    validate_group(rule, "rule", 1, &mut condition_count)
}

fn invalid(message: String) -> DynamicGroupError {
    DynamicGroupError::InvalidRule(message)
}

fn validate_group(
    group: &GroupRule,
    path: &str,
    depth: usize,
    condition_count: &mut usize,
) -> Result<(), DynamicGroupError> {
    if depth > MAX_NESTING_DEPTH {
        return Err(invalid(format!(
            "{path}: nesting depth exceeds {MAX_NESTING_DEPTH} levels"
        )));
    }
    if group.conditions.is_empty() {
        return Err(invalid(format!("{path}: conditions must not be empty")));
    }
    for (index, node) in group.conditions.iter().enumerate() {
        let node_path = format!("{path}.conditions[{index}]");
        match node {
            RuleNode::Group(group) => {
                validate_group(group, &node_path, depth + 1, condition_count)?;
            }
            RuleNode::Condition(condition) => {
                *condition_count += 1;
                if *condition_count > MAX_CONDITIONS {
                    return Err(invalid(format!(
                        "rule: at most {MAX_CONDITIONS} conditions are allowed"
                    )));
                }
                validate_condition(condition, &node_path)?;
            }
        }
    }
    Ok(())
}

fn validate_condition(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    validate_condition_key(condition, path)?;
    if !supports(condition.field, condition.operator) {
        return Err(invalid(format!(
            "{path}: operator `{}` is not supported for field `{}`",
            operator_name(condition.operator),
            field_name(condition.field),
        )));
    }
    match condition.field {
        RuleField::Username
        | RuleField::FullName
        | RuleField::NickName
        | RuleField::Email
        | RuleField::Phone
        | RuleField::DataOrigin
        | RuleField::IdentitySourceId
        | RuleField::CustomField => validate_text_value(condition, path),
        RuleField::Status => validate_status_value(condition, path),
        RuleField::EmailVerified | RuleField::PhoneVerified | RuleField::IdentityBound => {
            validate_bool_value(condition, path)
        }
        RuleField::AuthTotal => validate_number_value(condition, path),
        RuleField::CreateTime | RuleField::LastAuthTime | RuleField::ExpireDate => {
            validate_time_value(condition, path)
        }
        RuleField::Organization => validate_organization_value(condition, path),
        RuleField::UserGroup => validate_user_group_value(condition, path),
        RuleField::Position => validate_position_value(condition, path),
    }
}

fn supports(field: RuleField, operator: RuleOperator) -> bool {
    use RuleOperator::{
        After, Before, Contains, EndsWith, Eq, Gt, Gte, In, InSubtree, IsEmpty, IsNotEmpty, Lt,
        Lte, Ne, NotContains, NotIn, NotInSubtree, NotWithinDays, StartsWith, WithinDays,
    };
    match field {
        RuleField::Username
        | RuleField::FullName
        | RuleField::NickName
        | RuleField::Email
        | RuleField::Phone
        | RuleField::DataOrigin
        | RuleField::IdentitySourceId
        | RuleField::CustomField => matches!(
            operator,
            Eq | Ne | Contains | NotContains | StartsWith | EndsWith | IsEmpty | IsNotEmpty
        ),
        RuleField::Status => matches!(operator, In | NotIn),
        RuleField::EmailVerified | RuleField::PhoneVerified | RuleField::IdentityBound => {
            operator == Eq
        }
        RuleField::AuthTotal => matches!(operator, Eq | Gt | Gte | Lt | Lte),
        RuleField::CreateTime | RuleField::LastAuthTime | RuleField::ExpireDate => matches!(
            operator,
            After | Before | WithinDays | NotWithinDays | IsEmpty | IsNotEmpty
        ),
        RuleField::Organization => matches!(operator, In | NotIn | InSubtree | NotInSubtree),
        RuleField::UserGroup | RuleField::Position => matches!(operator, In | NotIn),
    }
}

fn validate_text_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    if matches!(
        condition.operator,
        RuleOperator::IsEmpty | RuleOperator::IsNotEmpty
    ) {
        return absent_value(condition, path);
    }
    let value = present_value(condition, path)?;
    let Some(text) = value.as_str() else {
        return Err(invalid(format!(
            "{path}: value for field `{}` must be a string",
            field_name(condition.field)
        )));
    };
    if text.trim().is_empty() {
        return Err(invalid(format!(
            "{path}: value for field `{}` must not be blank",
            field_name(condition.field)
        )));
    }
    Ok(())
}

fn validate_status_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    let Some(items) = value.as_array() else {
        return Err(invalid(format!(
            "{path}: value for field `status` must be an array of account statuses"
        )));
    };
    if items.is_empty() {
        return Err(invalid(format!(
            "{path}: value for field `status` must not be empty"
        )));
    }
    for item in items {
        let Some(status) = item.as_str() else {
            return Err(invalid(format!("{path}: account status must be a string")));
        };
        if !ACCOUNT_STATUSES.contains(&status) {
            return Err(invalid(format!(
                "{path}: unknown account status `{status}`"
            )));
        }
    }
    Ok(())
}

fn validate_bool_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    if !value.is_boolean() {
        return Err(invalid(format!(
            "{path}: value for field `{}` must be a boolean",
            field_name(condition.field)
        )));
    }
    Ok(())
}

fn validate_number_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    if value.as_i64().is_none() {
        return Err(invalid(format!(
            "{path}: value for field `{}` must be an integer",
            field_name(condition.field)
        )));
    }
    Ok(())
}

fn validate_time_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    match condition.operator {
        RuleOperator::IsEmpty | RuleOperator::IsNotEmpty => absent_value(condition, path),
        RuleOperator::After | RuleOperator::Before => {
            let value = present_value(condition, path)?;
            let Some(text) = value.as_str() else {
                return Err(invalid(format!(
                    "{path}: value must be an ISO 8601 date or datetime string"
                )));
            };
            if parse_rule_time(text).is_none() {
                return Err(invalid(format!(
                    "{path}: value `{text}` is not an ISO 8601 date or datetime"
                )));
            }
            Ok(())
        }
        RuleOperator::WithinDays | RuleOperator::NotWithinDays => {
            let value = present_value(condition, path)?;
            let valid = value
                .as_i64()
                .is_some_and(|days| (0..=MAX_WITHIN_DAYS).contains(&days));
            if !valid {
                return Err(invalid(format!(
                    "{path}: value must be an integer between 0 and {MAX_WITHIN_DAYS} days"
                )));
            }
            Ok(())
        }
        _ => unreachable!("operator support is checked before value validation"),
    }
}

fn validate_organization_value(
    condition: &RuleCondition,
    path: &str,
) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    let Some(items) = value.as_array() else {
        return Err(invalid(format!(
            "{path}: value for field `organization` must be an array of organization ids"
        )));
    };
    if items.is_empty() {
        return Err(invalid(format!(
            "{path}: value for field `organization` must not be empty"
        )));
    }
    for item in items {
        let Some(id) = item.as_str() else {
            return Err(invalid(format!("{path}: organization id must be a string")));
        };
        if id.trim().is_empty() {
            return Err(invalid(format!(
                "{path}: organization id must not be blank"
            )));
        }
    }
    Ok(())
}

fn validate_condition_key(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    match (condition.field, condition.key.as_deref()) {
        (RuleField::CustomField, Some(key)) => {
            let key = key.trim();
            if key.is_empty() {
                return Err(invalid(format!(
                    "{path}: customField requires a non-empty key"
                )));
            }
            if key.chars().count() > MAX_CUSTOM_FIELD_KEY_CHARS {
                return Err(invalid(format!(
                    "{path}: customField key must not exceed {MAX_CUSTOM_FIELD_KEY_CHARS} characters"
                )));
            }
            Ok(())
        }
        (RuleField::CustomField, None) => Err(invalid(format!(
            "{path}: customField requires a non-empty key"
        ))),
        (_, Some(_)) => Err(invalid(format!(
            "{path}: key is only allowed for field `customField`"
        ))),
        (_, None) => Ok(()),
    }
}

fn validate_user_group_value(
    condition: &RuleCondition,
    path: &str,
) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    let Some(items) = value.as_array() else {
        return Err(invalid(format!(
            "{path}: value for field `userGroup` must be an array of user group ids"
        )));
    };
    if items.is_empty() {
        return Err(invalid(format!(
            "{path}: value for field `userGroup` must not be empty"
        )));
    }
    for item in items {
        let Some(id) = item.as_str() else {
            return Err(invalid(format!("{path}: user group id must be a string")));
        };
        if id.trim().is_empty() {
            return Err(invalid(format!("{path}: user group id must not be blank")));
        }
    }
    Ok(())
}

fn validate_position_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    let value = present_value(condition, path)?;
    let Some(items) = value.as_array() else {
        return Err(invalid(format!(
            "{path}: value for field `position` must be an array of position ids"
        )));
    };
    if items.is_empty() {
        return Err(invalid(format!(
            "{path}: value for field `position` must not be empty"
        )));
    }
    for item in items {
        let Some(id) = item.as_str() else {
            return Err(invalid(format!("{path}: position id must be a string")));
        };
        if id.trim().is_empty() {
            return Err(invalid(format!("{path}: position id must not be blank")));
        }
    }
    Ok(())
}

fn present_value<'a>(
    condition: &'a RuleCondition,
    path: &str,
) -> Result<&'a Value, DynamicGroupError> {
    condition
        .value
        .as_ref()
        .filter(|value| !value.is_null())
        .ok_or_else(|| {
            invalid(format!(
                "{path}: a value is required for operator `{}`",
                operator_name(condition.operator)
            ))
        })
}

fn absent_value(condition: &RuleCondition, path: &str) -> Result<(), DynamicGroupError> {
    if matches!(&condition.value, None | Some(Value::Null)) {
        Ok(())
    } else {
        Err(invalid(format!(
            "{path}: no value is allowed for operator `{}`",
            operator_name(condition.operator)
        )))
    }
}

fn field_name(field: RuleField) -> String {
    serde_json::to_value(field)
        .ok()
        .and_then(|value| value.as_str().map(str::to_string))
        .unwrap_or_else(|| format!("{field:?}"))
}

fn operator_name(operator: RuleOperator) -> String {
    serde_json::to_value(operator)
        .ok()
        .and_then(|value| value.as_str().map(str::to_string))
        .unwrap_or_else(|| format!("{operator:?}"))
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    fn condition(field: RuleField, operator: RuleOperator, value: Option<Value>) -> RuleNode {
        RuleNode::Condition(RuleCondition {
            field,
            operator,
            key: None,
            value,
        })
    }

    fn group(rule_match: RuleMatch, conditions: Vec<RuleNode>) -> GroupRule {
        GroupRule {
            r#match: rule_match,
            conditions,
        }
    }

    fn error(rule: &GroupRule) -> String {
        match validate_rule(rule).expect_err("rule must be invalid") {
            DynamicGroupError::InvalidRule(message) => message,
            other => panic!("unexpected error: {other}"),
        }
    }

    fn count_conditions(rule: &GroupRule) -> usize {
        rule.conditions
            .iter()
            .map(|node| match node {
                RuleNode::Group(group) => count_conditions(group),
                RuleNode::Condition(_) => 1,
            })
            .sum()
    }

    #[test]
    fn parses_and_serializes_the_nested_example_rule() {
        let raw = r#"{"match":"all","conditions":[{"field":"status","operator":"in","value":["enabled"]},{"field":"organization","operator":"in_subtree","value":["org-id-1"]},{"match":"any","conditions":[{"field":"emailVerified","operator":"eq","value":true},{"field":"lastAuthTime","operator":"within_days","value":30}]}]}"#;
        let rule = parse_rule(raw).expect("rule parses");
        validate_rule(&rule).expect("example rule is valid");
        assert_eq!(rule.r#match, RuleMatch::All);
        assert_eq!(rule.conditions.len(), 3);
        let expected: Value = serde_json::from_str(raw).expect("valid json");
        assert_eq!(
            serde_json::to_value(&rule).expect("rule serializes"),
            expected
        );
    }

    #[test]
    fn round_trips_every_field_name_from_the_contract() {
        for name in [
            "username",
            "fullName",
            "nickName",
            "email",
            "phone",
            "dataOrigin",
            "identitySourceId",
            "identityBound",
            "status",
            "emailVerified",
            "phoneVerified",
            "authTotal",
            "createTime",
            "lastAuthTime",
            "expireDate",
            "organization",
            "userGroup",
            "position",
            "customField",
        ] {
            let field: RuleField = serde_json::from_value(json!(name)).expect("known field");
            assert_eq!(serde_json::to_value(field).unwrap(), json!(name));
        }
    }

    #[test]
    fn round_trips_every_operator_name_from_the_contract() {
        for name in [
            "eq",
            "ne",
            "contains",
            "not_contains",
            "starts_with",
            "ends_with",
            "is_empty",
            "is_not_empty",
            "in",
            "not_in",
            "in_subtree",
            "not_in_subtree",
            "gt",
            "gte",
            "lt",
            "lte",
            "after",
            "before",
            "within_days",
            "not_within_days",
        ] {
            let operator: RuleOperator =
                serde_json::from_value(json!(name)).expect("known operator");
            assert_eq!(serde_json::to_value(operator).unwrap(), json!(name));
        }
    }

    #[test]
    fn rejects_an_empty_root_group() {
        let message = error(&group(RuleMatch::All, vec![]));
        assert!(message.contains("conditions must not be empty"));
    }

    #[test]
    fn rejects_an_empty_nested_group_with_its_path() {
        let rule = group(
            RuleMatch::All,
            vec![
                condition(RuleField::Username, RuleOperator::IsNotEmpty, None),
                condition(RuleField::Email, RuleOperator::Eq, Some(json!("a@b.c"))),
                RuleNode::Group(group(RuleMatch::Any, vec![])),
            ],
        );
        let message = error(&rule);
        assert!(message.contains("rule.conditions[2]"), "{message}");
        assert!(message.contains("must not be empty"), "{message}");
    }

    #[test]
    fn rejects_more_than_fifty_conditions_including_nested_ones() {
        let condition = || condition(RuleField::Username, RuleOperator::IsNotEmpty, None);
        let allowed = group(RuleMatch::All, (0..50).map(|_| condition()).collect());
        validate_rule(&allowed).expect("fifty conditions are allowed");
        let mut too_many: Vec<RuleNode> = (0..49).map(|_| condition()).collect();
        too_many.push(RuleNode::Group(group(
            RuleMatch::Any,
            vec![condition(), condition()],
        )));
        assert_eq!(
            count_conditions(&group(RuleMatch::All, too_many.clone())),
            51
        );
        let message = error(&group(RuleMatch::All, too_many));
        assert!(message.contains("at most 50 conditions"), "{message}");
    }

    #[test]
    fn rejects_nesting_deeper_than_five_levels() {
        let leaf = || condition(RuleField::Username, RuleOperator::IsNotEmpty, None);
        let mut rule = group(RuleMatch::All, vec![leaf()]);
        for _ in 1..5 {
            rule = group(RuleMatch::All, vec![RuleNode::Group(rule)]);
        }
        validate_rule(&rule).expect("five levels are allowed");
        let deeper = group(RuleMatch::All, vec![RuleNode::Group(rule)]);
        let message = error(&deeper);
        assert!(message.contains("nesting depth exceeds 5"), "{message}");
    }

    #[test]
    fn rejects_unknown_fields_and_operators() {
        let unknown_field =
            r#"{"match":"all","conditions":[{"field":"unknown","operator":"eq","value":"x"}]}"#;
        let error = parse_rule(unknown_field).expect_err("unknown field is rejected");
        assert!(matches!(error, DynamicGroupError::InvalidRule(_)));
        let unknown_operator =
            r#"{"match":"all","conditions":[{"field":"email","operator":"like","value":"x"}]}"#;
        let error = parse_rule(unknown_operator).expect_err("unknown operator is rejected");
        assert!(matches!(error, DynamicGroupError::InvalidRule(_)));
        let malformed = parse_rule("{not json");
        assert!(matches!(malformed, Err(DynamicGroupError::InvalidRule(_))));
    }

    #[test]
    fn rejects_an_operator_that_does_not_belong_to_the_field() {
        let rule = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Email,
                RuleOperator::Gt,
                Some(json!(3)),
            )],
        );
        let message = error(&rule);
        assert!(
            message.contains("not supported for field `email`"),
            "{message}"
        );
        assert!(message.contains("operator `gt`"), "{message}");
    }

    #[test]
    fn rejects_text_values_that_are_not_non_blank_strings() {
        for value in [json!(3), json!(true), json!(["x"]), json!("   "), json!("")] {
            let rule = group(
                RuleMatch::All,
                vec![condition(RuleField::Email, RuleOperator::Eq, Some(value))],
            );
            assert!(validate_rule(&rule).is_err());
        }
        let missing = group(
            RuleMatch::All,
            vec![condition(RuleField::Email, RuleOperator::Eq, None)],
        );
        assert!(error(&missing).contains("a value is required"));
        let padded = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Email,
                RuleOperator::Eq,
                Some(json!(" a@b.c ")),
            )],
        );
        validate_rule(&padded).expect("a padded non-blank value is valid");
    }

    #[test]
    fn rejects_values_on_is_empty_operators() {
        let rule = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Email,
                RuleOperator::IsEmpty,
                Some(json!("x")),
            )],
        );
        assert!(error(&rule).contains("no value is allowed"));
        let omitted = group(
            RuleMatch::All,
            vec![condition(RuleField::Email, RuleOperator::IsEmpty, None)],
        );
        validate_rule(&omitted).expect("is_empty needs no value");
        let null = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Email,
                RuleOperator::IsEmpty,
                Some(Value::Null),
            )],
        );
        validate_rule(&null).expect("a null value counts as omitted");
    }

    #[test]
    fn validates_status_values_as_a_non_empty_array_of_known_statuses() {
        for value in [
            json!("enabled"),
            json!([]),
            json!(["active"]),
            json!(["enabled", 1]),
        ] {
            let rule = group(
                RuleMatch::All,
                vec![condition(RuleField::Status, RuleOperator::In, Some(value))],
            );
            assert!(validate_rule(&rule).is_err());
        }
        for status in ACCOUNT_STATUSES {
            let rule = group(
                RuleMatch::All,
                vec![condition(
                    RuleField::Status,
                    RuleOperator::In,
                    Some(json!([status])),
                )],
            );
            validate_rule(&rule).expect("known status is accepted");
        }
    }

    #[test]
    fn validates_boolean_values() {
        for value in [json!("true"), json!(1), json!(null)] {
            let rule = group(
                RuleMatch::All,
                vec![condition(
                    RuleField::EmailVerified,
                    RuleOperator::Eq,
                    Some(value),
                )],
            );
            assert!(validate_rule(&rule).is_err());
        }
        let ok = group(
            RuleMatch::All,
            vec![condition(
                RuleField::EmailVerified,
                RuleOperator::Eq,
                Some(json!(false)),
            )],
        );
        validate_rule(&ok).expect("boolean value is accepted");
    }

    #[test]
    fn validates_numeric_values_as_integers() {
        for value in [json!("5"), json!(1.5), json!(true)] {
            let rule = group(
                RuleMatch::All,
                vec![condition(
                    RuleField::AuthTotal,
                    RuleOperator::Gte,
                    Some(value),
                )],
            );
            assert!(validate_rule(&rule).is_err());
        }
        let ok = group(
            RuleMatch::All,
            vec![condition(
                RuleField::AuthTotal,
                RuleOperator::Gte,
                Some(json!(0)),
            )],
        );
        validate_rule(&ok).expect("integer value is accepted");
    }

    #[test]
    fn validates_time_operator_values() {
        let within = |value: Value| {
            group(
                RuleMatch::All,
                vec![condition(
                    RuleField::LastAuthTime,
                    RuleOperator::WithinDays,
                    Some(value),
                )],
            )
        };
        for value in [json!(-1), json!("30"), json!(1.5)] {
            assert!(validate_rule(&within(value)).is_err());
        }
        validate_rule(&within(json!(30))).expect("non-negative integer is accepted");
        validate_rule(&within(json!(0))).expect("zero days is accepted");
        let after = |value: Value| {
            group(
                RuleMatch::All,
                vec![condition(
                    RuleField::CreateTime,
                    RuleOperator::After,
                    Some(value),
                )],
            )
        };
        for value in [json!("yesterday"), json!(123), json!("2026-13-01")] {
            assert!(validate_rule(&after(value)).is_err());
        }
        for value in [
            json!("2026-01-01"),
            json!("2026-01-01T10:00:00"),
            json!("2026-01-01T10:00:00+08:00"),
            json!("2026-01-01T10:00:00Z"),
        ] {
            validate_rule(&after(value)).expect("ISO 8601 value is accepted");
        }
    }

    #[test]
    fn rejects_within_days_values_above_the_supported_range() {
        let with_days = |operator: RuleOperator, days: i64| {
            group(
                RuleMatch::All,
                vec![condition(
                    RuleField::LastAuthTime,
                    operator,
                    Some(json!(days)),
                )],
            )
        };
        validate_rule(&with_days(RuleOperator::WithinDays, 0)).expect("zero days is allowed");
        validate_rule(&with_days(RuleOperator::WithinDays, MAX_WITHIN_DAYS))
            .expect("the maximum window is allowed");
        for operator in [RuleOperator::WithinDays, RuleOperator::NotWithinDays] {
            for days in [MAX_WITHIN_DAYS + 1, 100_000_000, i64::MAX] {
                let message = error(&with_days(operator, days));
                assert!(message.contains("between 0 and 36500"), "{message}");
            }
        }
    }

    #[test]
    fn validates_organization_ids_as_a_non_empty_array_of_non_blank_strings() {
        for value in [
            json!("org-1"),
            json!([]),
            json!(["org-1", 2]),
            json!(["  "]),
        ] {
            let rule = group(
                RuleMatch::All,
                vec![condition(
                    RuleField::Organization,
                    RuleOperator::In,
                    Some(value),
                )],
            );
            assert!(validate_rule(&rule).is_err());
        }
        let ok = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Organization,
                RuleOperator::InSubtree,
                Some(json!(["org-1", "org-2"])),
            )],
        );
        validate_rule(&ok).expect("organization ids are accepted");
    }

    #[test]
    fn validates_identity_bound_as_an_eq_only_boolean_field() {
        let with = |operator: RuleOperator, value: Value| {
            group(
                RuleMatch::All,
                vec![condition(RuleField::IdentityBound, operator, Some(value))],
            )
        };
        validate_rule(&with(RuleOperator::Eq, json!(true)))
            .expect("identityBound eq true is valid");
        validate_rule(&with(RuleOperator::Eq, json!(false)))
            .expect("identityBound eq false is valid");
        for (operator, value) in [
            (RuleOperator::Ne, json!(true)),
            (RuleOperator::In, json!([true])),
            (RuleOperator::Eq, json!("true")),
            (RuleOperator::Eq, json!(1)),
        ] {
            assert!(validate_rule(&with(operator, value)).is_err());
        }
    }

    #[test]
    fn accepts_every_operator_for_its_field_with_a_matching_value() {
        let text = |operator| {
            condition(
                RuleField::Username,
                operator,
                match operator {
                    RuleOperator::IsEmpty | RuleOperator::IsNotEmpty => None,
                    _ => Some(json!("alice")),
                },
            )
        };
        let text_rule = group(
            RuleMatch::All,
            vec![
                text(RuleOperator::Eq),
                text(RuleOperator::Ne),
                text(RuleOperator::Contains),
                text(RuleOperator::NotContains),
                text(RuleOperator::StartsWith),
                text(RuleOperator::EndsWith),
                text(RuleOperator::IsEmpty),
                text(RuleOperator::IsNotEmpty),
            ],
        );
        validate_rule(&text_rule).expect("all text operators are valid");
        let other = group(
            RuleMatch::All,
            vec![
                condition(
                    RuleField::Status,
                    RuleOperator::NotIn,
                    Some(json!(["locked"])),
                ),
                condition(
                    RuleField::PhoneVerified,
                    RuleOperator::Eq,
                    Some(json!(true)),
                ),
                condition(
                    RuleField::IdentityBound,
                    RuleOperator::Eq,
                    Some(json!(true)),
                ),
                condition(RuleField::AuthTotal, RuleOperator::Gt, Some(json!(1))),
                condition(RuleField::AuthTotal, RuleOperator::Lte, Some(json!(4))),
                condition(
                    RuleField::ExpireDate,
                    RuleOperator::Before,
                    Some(json!("2027-01-01")),
                ),
                condition(
                    RuleField::ExpireDate,
                    RuleOperator::NotWithinDays,
                    Some(json!(30)),
                ),
                condition(
                    RuleField::Organization,
                    RuleOperator::NotInSubtree,
                    Some(json!(["org-1"])),
                ),
            ],
        );
        validate_rule(&other).expect("remaining operators are valid");
    }

    #[test]
    fn validates_user_group_reference_arrays_and_operators() {
        let with = |operator: RuleOperator, value: Value| {
            group(
                RuleMatch::All,
                vec![condition(RuleField::UserGroup, operator, Some(value))],
            )
        };
        validate_rule(&with(RuleOperator::In, json!(["group-1"]))).expect("in with ids is valid");
        validate_rule(&with(RuleOperator::NotIn, json!(["group-1", "group-2"])))
            .expect("not_in with ids is valid");
        for value in [
            json!("group-1"),
            json!([]),
            json!(["group-1", 2]),
            json!(["  "]),
        ] {
            assert!(validate_rule(&with(RuleOperator::In, value)).is_err());
        }
        assert!(validate_rule(&with(RuleOperator::Eq, json!(["group-1"]))).is_err());
    }

    #[test]
    fn validates_position_reference_arrays_and_operators() {
        let with = |operator: RuleOperator, value: Value| {
            group(
                RuleMatch::All,
                vec![condition(RuleField::Position, operator, Some(value))],
            )
        };
        validate_rule(&with(RuleOperator::In, json!(["position-1"])))
            .expect("in with ids is valid");
        validate_rule(&with(
            RuleOperator::NotIn,
            json!(["position-1", "position-2"]),
        ))
        .expect("not_in with ids is valid");
        for value in [
            json!("position-1"),
            json!([]),
            json!(["position-1", 2]),
            json!(["  "]),
        ] {
            assert!(validate_rule(&with(RuleOperator::In, value)).is_err());
        }
        assert!(validate_rule(&with(RuleOperator::Eq, json!(["position-1"]))).is_err());
    }

    #[test]
    fn requires_a_bounded_key_only_for_custom_fields() {
        let custom = |key: Option<&str>, operator: RuleOperator, value: Option<Value>| {
            RuleNode::Condition(RuleCondition {
                field: RuleField::CustomField,
                operator,
                key: key.map(str::to_string),
                value,
            })
        };
        validate_rule(&group(
            RuleMatch::All,
            vec![custom(
                Some("department.code"),
                RuleOperator::Eq,
                Some(json!("mkt")),
            )],
        ))
        .expect("customField with a key is valid");
        let allowed = "a".repeat(MAX_CUSTOM_FIELD_KEY_CHARS);
        validate_rule(&group(
            RuleMatch::All,
            vec![custom(Some(&allowed), RuleOperator::IsEmpty, None)],
        ))
        .expect("a key at the limit is valid");
        for key in [None, Some(""), Some("   ")] {
            let rule = group(
                RuleMatch::All,
                vec![custom(key, RuleOperator::Eq, Some(json!("x")))],
            );
            assert!(validate_rule(&rule).is_err());
        }
        let too_long = "a".repeat(MAX_CUSTOM_FIELD_KEY_CHARS + 1);
        let rule = group(
            RuleMatch::All,
            vec![custom(Some(&too_long), RuleOperator::Eq, Some(json!("x")))],
        );
        assert!(error(&rule).contains("must not exceed 200 characters"));
        let keyed_username = group(
            RuleMatch::All,
            vec![RuleNode::Condition(RuleCondition {
                field: RuleField::Username,
                operator: RuleOperator::Eq,
                key: Some("department.code".to_string()),
                value: Some(json!("alice")),
            })],
        );
        assert!(error(&keyed_username).contains("key is only allowed"));
        let numeric_custom = group(
            RuleMatch::All,
            vec![custom(Some("level"), RuleOperator::Gt, Some(json!(3)))],
        );
        assert!(error(&numeric_custom).contains("not supported"));
    }

    #[test]
    fn round_trips_a_custom_field_condition_with_its_key() {
        let raw = r#"{"match":"all","conditions":[{"field":"customField","operator":"eq","key":"department.code","value":"MKT"}]}"#;
        let rule = parse_rule(raw).expect("custom field rule parses");
        validate_rule(&rule).expect("custom field rule is valid");
        let expected: Value = serde_json::from_str(raw).expect("valid json");
        assert_eq!(
            serde_json::to_value(&rule).expect("rule serializes"),
            expected
        );
        let plain = group(
            RuleMatch::All,
            vec![condition(
                RuleField::Username,
                RuleOperator::Eq,
                Some(json!("alice")),
            )],
        );
        let serialized = serde_json::to_value(&plain).expect("rule serializes");
        assert!(serialized["conditions"][0].get("key").is_none());
    }
}
