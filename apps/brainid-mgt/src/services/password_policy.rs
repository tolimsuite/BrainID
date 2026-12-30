use brainid_communal::entity::password_policy::{
    PasswordPolicyEntity, PasswordPolicySubjectEntity,
};
use brainid_communal::enums::authn::{
    AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::password::PasswordComplexityRule;

use crate::models::password_policy::{
    PasswordPolicyResult, PasswordPolicySaveParam, PasswordPolicySubjectResult,
};
use crate::services::setting::{constraint_violation, normalize_custom_weak_passwords};

pub const PASSWORD_POLICY_SORT_STEP: i32 = 10;
pub const MAX_NAME_LENGTH: usize = 128;
pub const MAX_SUBJECT_ID_LENGTH: usize = 64;

fn validation_error(key: &str) -> BrainIdException {
    constraint_violation(&[Messages::get0(key)])
}

pub fn validate_password_policy(param: &PasswordPolicySaveParam) -> Result<(), BrainIdException> {
    let name = param.name.as_deref().map(str::trim).unwrap_or_default();
    if name.is_empty() {
        return Err(validation_error(
            "validation.mgt.password_policy.name.required",
        ));
    }
    if name.chars().count() > MAX_NAME_LENGTH {
        return Err(validation_error(
            "validation.mgt.password_policy.name.too_long",
        ));
    }
    let Some(user_scope) = param.user_scope else {
        return Err(validation_error(
            "validation.mgt.password_policy.user_scope.required",
        ));
    };
    if let Some(subjects) = &param.subjects {
        for subject in subjects {
            if subject.subject_type.is_none() {
                return Err(validation_error(
                    "validation.mgt.password_policy.subject_type.required",
                ));
            }
            let Some(subject_id) = subject
                .subject_id
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
            else {
                return Err(validation_error(
                    "validation.mgt.password_policy.subject_id.required",
                ));
            };
            if subject_id.chars().count() > MAX_SUBJECT_ID_LENGTH {
                return Err(validation_error(
                    "validation.mgt.password_policy.subject_id.too_long",
                ));
            }
        }
    }
    if user_scope == AuthenticationPolicyUserScope::Custom
        && param.subjects.as_ref().is_none_or(Vec::is_empty)
    {
        return Err(validation_error(
            "validation.mgt.password_policy.subjects.required",
        ));
    }
    if let Some(priority) = param.priority
        && !(0..=10000).contains(&priority)
    {
        return Err(validation_error(
            "validation.mgt.password_policy.priority.range",
        ));
    }
    if let Some(complexity) = param.password_complexity.as_deref()
        && PasswordComplexityRule::from_code(complexity.trim()).is_err()
    {
        return Err(validation_error(
            "validation.mgt.password_policy.complexity.invalid",
        ));
    }
    let numeric_values = [
        param.password_biggest_length,
        param.password_least_length,
        param.not_same_chars,
        param.history_password_check_count,
        param.password_valid_days,
        param.password_valid_warn_before_days,
    ];
    if numeric_values.into_iter().flatten().any(|value| value < 0) {
        return Err(validation_error(
            "validation.mgt.password_policy.value.non_negative",
        ));
    }
    if let (Some(least), Some(biggest)) =
        (param.password_least_length, param.password_biggest_length)
        && least > biggest
    {
        return Err(validation_error(
            "validation.mgt.password_policy.length_range",
        ));
    }
    Ok(())
}

pub fn build_password_policy(
    param: &PasswordPolicySaveParam,
    existing: Option<&PasswordPolicyEntity>,
) -> PasswordPolicyEntity {
    let mut entity = existing.cloned().unwrap_or_default();
    entity.name = param.name.as_deref().map(str::trim).map(str::to_string);
    entity.base.remark = param
        .description
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    entity.priority = Some(
        param
            .priority
            .or(existing.and_then(|item| item.priority))
            .unwrap_or(
                brainid_core::security::password::resolution::DEFAULT_PASSWORD_POLICY_PRIORITY,
            ),
    );
    entity.user_scope = param.user_scope;
    entity.password_biggest_length = param.password_biggest_length;
    entity.password_least_length = param.password_least_length;
    entity.password_complexity = param
        .password_complexity
        .as_deref()
        .map(str::trim)
        .map(str::to_string);
    entity.custom_weak_password = param
        .custom_weak_password
        .as_deref()
        .map(normalize_custom_weak_passwords);
    entity.weak_password_check = param.weak_password_check;
    entity.include_account_check = param.include_account_check;
    entity.not_same_chars = param.not_same_chars;
    entity.history_password_check = param.history_password_check;
    entity.history_password_check_count = param.history_password_check_count;
    entity.illegal_sequence_check = param.illegal_sequence_check;
    entity.password_valid_days = param.password_valid_days;
    entity.password_valid_warn_before_days = param.password_valid_warn_before_days;
    entity
}

pub fn password_policy_condition_entities(
    policy_id: &str,
    param: &PasswordPolicySaveParam,
) -> Vec<PasswordPolicySubjectEntity> {
    let mut subjects = Vec::new();
    if param.user_scope == Some(AuthenticationPolicyUserScope::Custom)
        && let Some(items) = &param.subjects
    {
        let mut seen: Vec<(AuthenticationPolicySubjectType, String)> = Vec::new();
        for subject in items {
            let Some(subject_type) = subject.subject_type else {
                continue;
            };
            let Some(subject_id) = subject
                .subject_id
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
            else {
                continue;
            };
            if seen
                .iter()
                .any(|(kind, id)| *kind == subject_type && id == subject_id)
            {
                continue;
            }
            seen.push((subject_type, subject_id.to_string()));
            subjects.push(PasswordPolicySubjectEntity {
                base: BaseEntity::default(),
                policy_id: Some(policy_id.to_string()),
                subject_type: Some(subject_type),
                subject_id: Some(subject_id.to_string()),
                excluded: Some(false),
            });
        }
    }
    if let Some(excluded) = &param.excluded_user_ids {
        let mut seen: Vec<String> = Vec::new();
        for user_id in excluded {
            let user_id = user_id.trim();
            if user_id.is_empty() || seen.iter().any(|existing| existing == user_id) {
                continue;
            }
            seen.push(user_id.to_string());
            subjects.push(PasswordPolicySubjectEntity {
                base: BaseEntity::default(),
                policy_id: Some(policy_id.to_string()),
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some(user_id.to_string()),
                excluded: Some(true),
            });
        }
    }
    subjects
}

fn newline_custom_weak_password(value: &str) -> String {
    value
        .split(',')
        .map(str::trim)
        .filter(|item| !item.is_empty())
        .collect::<Vec<_>>()
        .join("\n")
}

pub fn password_policy_result(
    entity: &PasswordPolicyEntity,
    subjects: &[PasswordPolicySubjectEntity],
) -> PasswordPolicyResult {
    PasswordPolicyResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        description: entity.base.remark.clone(),
        priority: entity.priority,
        user_scope: entity.user_scope,
        subjects: subjects
            .iter()
            .filter(|subject| subject.excluded != Some(true))
            .map(|subject| PasswordPolicySubjectResult {
                subject_type: subject.subject_type,
                subject_id: subject.subject_id.clone(),
            })
            .collect(),
        excluded_user_ids: subjects
            .iter()
            .filter(|subject| subject.excluded == Some(true))
            .filter_map(|subject| subject.subject_id.clone())
            .collect(),
        enabled: entity.enabled,
        create_time: entity.base.create_time,
        update_time: entity.base.update_time,
        password_biggest_length: entity.password_biggest_length,
        password_least_length: entity.password_least_length,
        password_complexity: entity
            .password_complexity
            .as_deref()
            .and_then(|code| PasswordComplexityRule::from_code(code).ok()),
        custom_weak_password: entity
            .custom_weak_password
            .as_deref()
            .map(newline_custom_weak_password),
        weak_password_check: entity.weak_password_check,
        include_account_check: entity.include_account_check,
        not_same_chars: entity.not_same_chars,
        history_password_check: entity.history_password_check,
        history_password_check_count: entity.history_password_check_count,
        illegal_sequence_check: entity.illegal_sequence_check,
        password_valid_days: entity.password_valid_days,
        password_valid_warn_before_days: entity.password_valid_warn_before_days,
    }
}

pub fn sort_priority_ids(ids: &[String]) -> Vec<(String, i32)> {
    let mut seen: Vec<String> = Vec::new();
    let mut result = Vec::new();
    for id in ids {
        let id = id.trim();
        if id.is_empty() || seen.iter().any(|existing| existing == id) {
            continue;
        }
        seen.push(id.to_string());
        let priority = (result.len() as i32 + 1) * PASSWORD_POLICY_SORT_STEP;
        result.push((id.to_string(), priority));
    }
    result
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::authn::{
        AuthenticationPolicySubjectType, AuthenticationPolicyUserScope,
    };
    use brainid_support::repository::base::BaseEntity;

    use super::*;
    use crate::models::password_policy::PasswordPolicySubjectParam;

    fn valid_param() -> PasswordPolicySaveParam {
        PasswordPolicySaveParam {
            name: Some(" Office ".to_string()),
            description: Some(" desc ".to_string()),
            priority: Some(10),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            ..Default::default()
        }
    }

    #[test]
    fn valid_policy_passes_validation_and_trims_name() {
        let param = valid_param();
        assert!(validate_password_policy(&param).is_ok());
        let entity = build_password_policy(&param, None);
        assert_eq!(entity.name.as_deref(), Some("Office"));
        assert_eq!(entity.base.remark.as_deref(), Some("desc"));
        assert_eq!(entity.priority, Some(10));
    }

    #[test]
    fn name_and_user_scope_are_required() {
        let mut param = valid_param();
        param.name = Some("   ".to_string());
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.name.required")
        );
        param.name = Some("x".repeat(129));
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.name.too_long")
        );
        param.name = Some("Office".to_string());
        param.user_scope = None;
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.user_scope.required")
        );
    }

    #[test]
    fn custom_user_scope_requires_valid_subjects() {
        let mut param = valid_param();
        param.user_scope = Some(AuthenticationPolicyUserScope::Custom);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.subjects.required")
        );
        param.subjects = Some(vec![PasswordPolicySubjectParam {
            subject_type: None,
            subject_id: Some("u-1".to_string()),
        }]);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.subject_type.required")
        );
        param.subjects = Some(vec![PasswordPolicySubjectParam {
            subject_type: Some(AuthenticationPolicySubjectType::User),
            subject_id: Some(" ".to_string()),
        }]);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.subject_id.required")
        );
        param.subjects = Some(vec![PasswordPolicySubjectParam {
            subject_type: Some(AuthenticationPolicySubjectType::User),
            subject_id: Some("u-1".to_string()),
        }]);
        assert!(validate_password_policy(&param).is_ok());
    }

    #[test]
    fn numeric_policy_fields_are_validated() {
        let mut param = valid_param();
        param.priority = Some(10001);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.priority.range")
        );
        param.priority = Some(0);
        param.password_complexity = Some("9".to_string());
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.complexity.invalid")
        );
        param.password_complexity = Some("3".to_string());
        param.password_valid_days = Some(-1);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.value.non_negative")
        );
        param.password_valid_days = Some(30);
        param.password_least_length = Some(12);
        param.password_biggest_length = Some(8);
        assert_eq!(
            validate_password_policy(&param).unwrap_err().description(),
            &Messages::get0("validation.mgt.password_policy.length_range")
        );
        param.password_biggest_length = Some(16);
        assert!(validate_password_policy(&param).is_ok());
    }

    #[test]
    fn conditions_dedup_subjects_and_excluded_users() {
        let mut param = valid_param();
        param.user_scope = Some(AuthenticationPolicyUserScope::Custom);
        param.subjects = Some(vec![
            PasswordPolicySubjectParam {
                subject_type: Some(AuthenticationPolicySubjectType::UserGroup),
                subject_id: Some("group-1".to_string()),
            },
            PasswordPolicySubjectParam {
                subject_type: Some(AuthenticationPolicySubjectType::UserGroup),
                subject_id: Some(" group-1 ".to_string()),
            },
            PasswordPolicySubjectParam {
                subject_type: Some(AuthenticationPolicySubjectType::Organization),
                subject_id: Some("org-1".to_string()),
            },
        ]);
        param.excluded_user_ids = Some(vec![
            "u-1".to_string(),
            " u-1 ".to_string(),
            "".to_string(),
            "u-2".to_string(),
        ]);
        let subjects = password_policy_condition_entities("p-1", &param);
        assert_eq!(subjects.len(), 4);
        assert_eq!(subjects[0].excluded, Some(false));
        assert_eq!(subjects[0].subject_id.as_deref(), Some("group-1"));
        assert_eq!(subjects[1].subject_id.as_deref(), Some("org-1"));
        assert_eq!(subjects[2].excluded, Some(true));
        assert_eq!(subjects[2].subject_id.as_deref(), Some("u-1"));
        assert_eq!(subjects[3].subject_id.as_deref(), Some("u-2"));
    }

    #[test]
    fn result_splits_subjects_and_exclusions_and_converts_custom_weak_passwords() {
        let entity = PasswordPolicyEntity {
            base: BaseEntity {
                id: Some("p-1".to_string()),
                remark: Some("desc".to_string()),
                ..Default::default()
            },
            name: Some("Policy".to_string()),
            priority: Some(10),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            password_complexity: Some("2".to_string()),
            custom_weak_password: Some("weak1,weak2".to_string()),
            enabled: Some(true),
            ..Default::default()
        };
        let subjects = vec![
            PasswordPolicySubjectEntity {
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some("u-1".to_string()),
                excluded: Some(false),
                ..Default::default()
            },
            PasswordPolicySubjectEntity {
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some("u-2".to_string()),
                excluded: Some(true),
                ..Default::default()
            },
        ];
        let result = password_policy_result(&entity, &subjects);
        assert_eq!(result.subjects.len(), 1);
        assert_eq!(result.excluded_user_ids, vec!["u-2".to_string()]);
        assert_eq!(
            result.password_complexity,
            Some(PasswordComplexityRule::MustNumbersAndCapitalLetters)
        );
        assert_eq!(result.custom_weak_password.as_deref(), Some("weak1\nweak2"));
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["passwordComplexity"], "2");
        assert_eq!(value["userScope"], "ALL_USERS");
        assert_eq!(value["excludedUserIds"], serde_json::json!(["u-2"]));
    }

    #[test]
    fn sort_priority_ids_dedups_and_assigns_ascending_priorities() {
        let ids = vec![
            " p-2 ".to_string(),
            "p-1".to_string(),
            "p-2".to_string(),
            "".to_string(),
        ];
        assert_eq!(
            sort_priority_ids(&ids),
            vec![("p-2".to_string(), 10), ("p-1".to_string(), 20),]
        );
    }
}
