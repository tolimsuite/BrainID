use brainid_communal::entity::authn::{
    AuthenticationPolicyEntity, AuthenticationPolicyRegionEntity,
    AuthenticationPolicySubjectEntity, IdentityProviderEntity,
};
use brainid_communal::enums::authn::{
    AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicySubjectType,
    AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope, MfaMethod,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::models::authn::{
    AuthenticationPolicyResult, AuthenticationPolicySaveParam, AuthenticationPolicySubjectResult,
    IdentityProviderConfig, IdentityProviderCreateParam, IdentityProviderListResult,
    IdentityProviderResult, MfaConfigurationResult, RegionOptionResult,
};

pub const REGION_CODES: &[&str] = &[
    "110000", "120000", "130000", "140000", "150000", "210000", "220000", "230000", "310000",
    "320000", "330000", "340000", "350000", "360000", "370000", "410000", "420000", "430000",
    "440000", "450000", "460000", "500000", "510000", "520000", "530000", "540000", "610000",
    "620000", "630000", "640000", "650000", "710000", "810000", "820000",
];

pub const SUPPORTED_MFA_METHODS: &[MfaMethod] = &[MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp];

pub fn contains_region(code: &str) -> bool {
    REGION_CODES.contains(&code)
}

pub fn region_options() -> Vec<RegionOptionResult> {
    REGION_CODES
        .iter()
        .map(|code| RegionOptionResult {
            code: Some((*code).to_string()),
            name: Some(Messages::get0(&format!("display.authn.region.{code}"))),
        })
        .collect()
}

fn bad_request(key: &str) -> BrainIdException {
    BrainIdException::with_status(Messages::get0(key), 400)
}

pub fn validate_authentication_policy(
    param: &AuthenticationPolicySaveParam,
) -> Result<(), BrainIdException> {
    if param.user_scope == Some(AuthenticationPolicyUserScope::Custom)
        && param.subjects.as_ref().is_none_or(Vec::is_empty)
    {
        return Err(bad_request(
            "error.mgt.authentication_policy.subjects_required",
        ));
    }
    if param.time_scope == Some(AuthenticationPolicyTimeScope::Custom) {
        let (Some(start), Some(end)) = (param.start_time, param.end_time) else {
            return Err(bad_request(
                "error.mgt.authentication_policy.time_range_required",
            ));
        };
        if start >= end {
            return Err(bad_request(
                "error.mgt.authentication_policy.time_range_invalid",
            ));
        }
    }
    if param
        .region_scope
        .is_some_and(|scope| scope != AuthenticationPolicyRegionScope::Unlimited)
    {
        let Some(codes) = &param.region_codes else {
            return Err(bad_request(
                "error.mgt.authentication_policy.region_required",
            ));
        };
        if codes.is_empty() {
            return Err(bad_request(
                "error.mgt.authentication_policy.region_required",
            ));
        }
        let mut seen = Vec::new();
        for code in codes {
            if seen.iter().any(|existing| existing == code) || !contains_region(code) {
                return Err(bad_request(
                    "error.mgt.authentication_policy.region_invalid",
                ));
            }
            seen.push(code.clone());
        }
    }
    if param.effect == Some(AuthenticationPolicyEffect::Deny) {
        if param.require_mfa == Some(true) {
            return Err(bad_request(
                "error.mgt.authentication_policy.deny_requires_mfa",
            ));
        }
        if !param.mfa_methods.is_empty() {
            return Err(bad_request(
                "error.mgt.authentication_policy.deny_mfa_methods_not_allowed",
            ));
        }
    }
    for method in &param.mfa_methods {
        if !SUPPORTED_MFA_METHODS.contains(method) {
            return Err(BrainIdException::with_status(
                Messages::get(
                    "error.mgt.authentication_policy.mfa_method_not_supported",
                    &[method.code_str().to_string()],
                ),
                400,
            ));
        }
    }
    Ok(())
}

pub fn normalize_policy_mfa_methods(param: &AuthenticationPolicySaveParam) -> Vec<MfaMethod> {
    if param.require_mfa != Some(true) {
        return Vec::new();
    }
    sort_mfa_methods_dedup(&param.mfa_methods)
}

pub fn build_authentication_policy(
    param: &AuthenticationPolicySaveParam,
    existing: Option<&AuthenticationPolicyEntity>,
) -> AuthenticationPolicyEntity {
    let mut entity = existing.cloned().unwrap_or_default();
    entity.name = param.name.as_deref().map(str::trim).map(str::to_string);
    entity.base.remark = param
        .description
        .as_deref()
        .map(str::trim)
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    entity.priority = param.priority;
    entity.effect = param.effect;
    entity.user_scope = param.user_scope;
    entity.time_scope = param.time_scope;
    let custom_time = param.time_scope == Some(AuthenticationPolicyTimeScope::Custom);
    entity.start_time = if custom_time { param.start_time } else { None };
    entity.end_time = if custom_time { param.end_time } else { None };
    entity.region_scope = param.region_scope;
    entity.require_mfa = Some(param.require_mfa == Some(true));
    entity.mfa_methods = normalize_policy_mfa_methods(param);
    entity
}

pub fn policy_condition_entities(
    policy_id: &str,
    param: &AuthenticationPolicySaveParam,
) -> (
    Vec<AuthenticationPolicySubjectEntity>,
    Vec<AuthenticationPolicyRegionEntity>,
) {
    let mut subjects = Vec::new();
    if param.user_scope == Some(AuthenticationPolicyUserScope::Custom)
        && let Some(items) = &param.subjects
    {
        for subject in items {
            subjects.push(AuthenticationPolicySubjectEntity {
                base: brainid_support::repository::base::BaseEntity::default(),
                policy_id: Some(policy_id.to_string()),
                subject_type: subject.subject_type,
                subject_id: subject.subject_id.clone(),
                excluded: Some(false),
            });
        }
    }
    if let Some(excluded) = &param.excluded_user_ids {
        for user_id in excluded {
            subjects.push(AuthenticationPolicySubjectEntity {
                base: brainid_support::repository::base::BaseEntity::default(),
                policy_id: Some(policy_id.to_string()),
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some(user_id.clone()),
                excluded: Some(true),
            });
        }
    }
    let mut region_codes: Vec<String> = Vec::new();
    if param
        .region_scope
        .is_some_and(|scope| scope != AuthenticationPolicyRegionScope::Unlimited)
        && let Some(codes) = &param.region_codes
    {
        for code in codes {
            if !region_codes.iter().any(|existing| existing == code) {
                region_codes.push(code.clone());
            }
        }
    }
    let regions = region_codes
        .into_iter()
        .map(|code| AuthenticationPolicyRegionEntity {
            base: brainid_support::repository::base::BaseEntity::default(),
            policy_id: Some(policy_id.to_string()),
            region_code: Some(code),
        })
        .collect();
    (subjects, regions)
}

pub fn authentication_policy_result(
    entity: &AuthenticationPolicyEntity,
    subjects: &[AuthenticationPolicySubjectEntity],
    regions: &[AuthenticationPolicyRegionEntity],
) -> AuthenticationPolicyResult {
    AuthenticationPolicyResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        description: entity.base.remark.clone(),
        priority: entity.priority,
        effect: entity.effect,
        user_scope: entity.user_scope,
        subjects: subjects
            .iter()
            .filter(|subject| subject.excluded != Some(true))
            .map(|subject| AuthenticationPolicySubjectResult {
                subject_type: subject.subject_type,
                subject_id: subject.subject_id.clone(),
            })
            .collect(),
        excluded_user_ids: subjects
            .iter()
            .filter(|subject| subject.excluded == Some(true))
            .filter_map(|subject| subject.subject_id.clone())
            .collect(),
        time_scope: entity.time_scope,
        start_time: entity.start_time,
        end_time: entity.end_time,
        region_scope: entity.region_scope,
        region_codes: regions
            .iter()
            .filter_map(|region| region.region_code.clone())
            .collect(),
        require_mfa: entity.require_mfa,
        mfa_methods: entity.mfa_methods.clone(),
        enabled: entity.enabled,
        create_time: entity.base.create_time,
        update_time: entity.base.update_time,
    }
}

pub fn sort_mfa_methods(methods: &[MfaMethod]) -> Vec<MfaMethod> {
    let mut sorted = methods.to_vec();
    sorted.sort_by_key(|method| {
        SUPPORTED_MFA_METHODS
            .iter()
            .position(|supported| supported == method)
            .unwrap_or(usize::MAX)
    });
    sorted
}

pub fn sort_mfa_methods_dedup(methods: &[MfaMethod]) -> Vec<MfaMethod> {
    let mut sorted = sort_mfa_methods(methods);
    sorted.dedup();
    sorted
}

pub fn mfa_configuration(enabled: &[MfaMethod]) -> MfaConfigurationResult {
    MfaConfigurationResult {
        enabled_methods: sort_mfa_methods(enabled),
        supported_methods: SUPPORTED_MFA_METHODS.to_vec(),
    }
}

pub struct IdentityProviderType {
    pub value: &'static str,
    pub name: &'static str,
    pub desc: &'static str,
}

pub const IDENTITY_PROVIDER_TYPES: &[IdentityProviderType] = &[
    IdentityProviderType {
        value: "feishu_oauth",
        name: "Feishu authentication",
        desc: "Authenticate with Feishu",
    },
    IdentityProviderType {
        value: "dingtalk_oauth",
        name: "DingTalk authentication",
        desc: "Authenticate with DingTalk",
    },
    IdentityProviderType {
        value: "sms",
        name: "SMS code",
        desc: "Authenticate with an SMS verification code",
    },
    IdentityProviderType {
        value: "mail",
        name: "Email code",
        desc: "Authenticate with an email verification code",
    },
    IdentityProviderType {
        value: "username_password",
        name: "Account password",
        desc: "Authenticate with username and password",
    },
    IdentityProviderType {
        value: "form",
        name: "Form",
        desc: "Authenticate with a form submission",
    },
    IdentityProviderType {
        value: "jwt",
        name: "JWT",
        desc: "Authenticate with a JWT",
    },
];

pub fn identity_provider_type(value: &str) -> Option<&'static IdentityProviderType> {
    IDENTITY_PROVIDER_TYPES
        .iter()
        .find(|kind| kind.value == value)
}

pub fn identity_provider_login_path(kind: &IdentityProviderType) -> String {
    format!("{}/login/{}", brainid_core::web::API_PREFIX, kind.value)
}

pub fn identity_provider_list_result(
    entity: &IdentityProviderEntity,
) -> Result<IdentityProviderListResult, BrainIdException> {
    let kind = entity
        .r#type
        .as_deref()
        .and_then(identity_provider_type)
        .ok_or_else(|| {
            BrainIdException::new(Messages::get0("error.authentication.idp.unknown_type"))
        })?;
    Ok(IdentityProviderListResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        r#type: entity.r#type.clone(),
        enabled: entity.enabled,
        desc: Some(kind.desc.to_string()),
        remark: entity.base.remark.clone(),
    })
}

pub fn identity_provider_config_from_map(
    provider_type: &str,
    map: &serde_json::Map<String, serde_json::Value>,
) -> Result<IdentityProviderConfig, BrainIdException> {
    let text = |key: &str| {
        map.get(key)
            .and_then(serde_json::Value::as_str)
            .map(str::to_string)
    };
    let app_secret = text("appSecret")
        .filter(|value| !crate::services::secret_mask::is_unchanged_secret(Some(value.as_str())));
    let mut messages = Vec::new();
    let config = match provider_type {
        "dingtalk_oauth" => {
            let app_key = text("appKey");
            if app_key
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            {
                messages.push(Messages::get0(
                    "validation.authentication.dingtalk_config.app_key.required",
                ));
            }
            if app_secret
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            {
                messages.push(Messages::get0(
                    "validation.authentication.oauth2_config.app_secret.required",
                ));
            }
            IdentityProviderConfig {
                app_key,
                app_secret,
                corp_id: text("corpId"),
                ..Default::default()
            }
        }
        "feishu_oauth" => {
            let app_id = text("appId");
            if app_id
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            {
                messages.push(Messages::get0(
                    "validation.authentication.feishu_config.app_id.required",
                ));
            }
            if app_secret
                .as_deref()
                .is_none_or(|value| value.trim().is_empty())
            {
                messages.push(Messages::get0(
                    "validation.authentication.oauth2_config.app_secret.required",
                ));
            }
            IdentityProviderConfig {
                app_id,
                app_secret,
                ..Default::default()
            }
        }
        _ => {
            return Err(BrainIdException::new(Messages::get0(
                "error.mgt.identity_provider.unsupported",
            )));
        }
    };
    if !messages.is_empty() {
        return Err(crate::services::setting::constraint_violation(&messages));
    }
    Ok(config)
}

pub fn validate_identity_provider_category(
    param: &IdentityProviderCreateParam,
) -> Result<(), BrainIdException> {
    let category = param.category.as_deref().unwrap_or_default();
    let provider_type = param.r#type.as_deref().unwrap_or_default();
    let allowed: &[&str] = match category {
        "enterprise" => &["dingtalk_oauth", "feishu_oauth"],
        "social" => &[],
        _ => &[],
    };
    if !allowed.contains(&provider_type) {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.identity_provider.type_category_mismatch",
        )));
    }
    Ok(())
}

pub fn identity_provider_detail_result(
    entity: &IdentityProviderEntity,
    auth_public_base_url: &str,
) -> Result<IdentityProviderResult, BrainIdException> {
    let provider_type = entity.r#type.as_deref().unwrap_or_default();
    let kind = identity_provider_type(provider_type).ok_or_else(|| {
        BrainIdException::new(Messages::get0("error.authentication.idp.unknown_type"))
    })?;
    let mut config = entity
        .config
        .as_deref()
        .map(serde_json::from_str::<IdentityProviderConfig>)
        .transpose()
        .map_err(|_| {
            BrainIdException::new(Messages::get0("error.mgt.identity_provider.parse_failed"))
        })?;
    let (masked_secret, has_secret) = crate::services::secret_mask::mask_secret_field(
        config
            .as_ref()
            .and_then(|value| value.app_secret.as_deref()),
    );
    if let Some(config) = config.as_mut() {
        config.app_secret = masked_secret;
    }
    Ok(IdentityProviderResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        r#type: entity.r#type.clone(),
        config,
        displayed: entity.displayed,
        remark: entity.base.remark.clone(),
        redirect_uri: Some(format!(
            "{}{}/{}",
            auth_public_base_url.trim_end_matches('/'),
            identity_provider_login_path(kind),
            entity.code.as_deref().unwrap_or_default()
        )),
        has_secret: Some(has_secret),
    })
}

/// Fills in the previously stored `appSecret` when an update submits an empty or masked value.
pub fn preserve_existing_idp_secret(
    map: &mut serde_json::Map<String, serde_json::Value>,
    existing_config: Option<&str>,
) {
    let incoming = map.get("appSecret").and_then(serde_json::Value::as_str);
    if !crate::services::secret_mask::is_unchanged_secret(incoming) {
        return;
    }
    let stored = existing_config
        .and_then(|raw| serde_json::from_str::<serde_json::Value>(raw).ok())
        .and_then(|value| {
            value
                .get("appSecret")
                .and_then(serde_json::Value::as_str)
                .map(str::to_string)
        })
        .filter(|value| !value.trim().is_empty());
    match stored {
        Some(secret) => {
            map.insert("appSecret".to_string(), serde_json::Value::String(secret));
        }
        None => {
            map.remove("appSecret");
        }
    }
}

#[cfg(test)]
mod tests {
    use chrono::{TimeZone, Utc};

    use super::*;

    fn valid_policy() -> AuthenticationPolicySaveParam {
        AuthenticationPolicySaveParam {
            name: Some(" Office ".to_string()),
            description: Some(" desc ".to_string()),
            priority: Some(10),
            effect: Some(AuthenticationPolicyEffect::Allow),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            time_scope: Some(AuthenticationPolicyTimeScope::Unlimited),
            region_scope: Some(AuthenticationPolicyRegionScope::Unlimited),
            require_mfa: Some(false),
            ..Default::default()
        }
    }

    #[test]
    fn region_catalog_matches_the_legacy_codes() {
        assert_eq!(REGION_CODES.len(), 34);
        assert!(contains_region("110000"));
        assert!(!contains_region("999999"));
        let options = region_options();
        assert_eq!(options.len(), 34);
        assert_eq!(options[0].name.as_deref(), Some("北京"));
        assert_eq!(options[33].code.as_deref(), Some("820000"));
    }

    #[test]
    fn custom_user_scope_requires_subjects() {
        let mut param = valid_policy();
        param.user_scope = Some(AuthenticationPolicyUserScope::Custom);
        let error = validate_authentication_policy(&param).unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get0("error.mgt.authentication_policy.subjects_required")
        );
    }

    #[test]
    fn custom_time_requires_start_before_end() {
        let mut param = valid_policy();
        param.time_scope = Some(AuthenticationPolicyTimeScope::Custom);
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .http_status(),
            400
        );
        param.start_time = Some(Utc.with_ymd_and_hms(2026, 1, 2, 0, 0, 0).unwrap());
        param.end_time = Some(Utc.with_ymd_and_hms(2026, 1, 1, 0, 0, 0).unwrap());
        let error = validate_authentication_policy(&param).unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("error.mgt.authentication_policy.time_range_invalid")
        );
    }

    #[test]
    fn region_scope_rejects_invalid_and_duplicate_codes() {
        let mut param = valid_policy();
        param.region_scope = Some(AuthenticationPolicyRegionScope::Inside);
        param.region_codes = Some(vec!["110000".to_string(), "110000".to_string()]);
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .http_status(),
            400
        );
        param.region_codes = Some(vec!["999999".to_string()]);
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .http_status(),
            400
        );
        param.region_codes = Some(vec!["110000".to_string()]);
        assert!(validate_authentication_policy(&param).is_ok());
    }

    #[test]
    fn deny_policy_cannot_require_mfa() {
        let mut param = valid_policy();
        param.effect = Some(AuthenticationPolicyEffect::Deny);
        param.require_mfa = Some(true);
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .description(),
            &Messages::get0("error.mgt.authentication_policy.deny_requires_mfa")
        );
    }

    #[test]
    fn policy_mfa_methods_reject_unsupported_and_deny_combinations() {
        let mut param = valid_policy();
        param.require_mfa = Some(true);
        param.mfa_methods = vec![MfaMethod::Face];
        let error = validate_authentication_policy(&param).unwrap_err();
        assert_eq!(error.http_status(), 400);
        assert_eq!(
            error.description(),
            &Messages::get(
                "error.mgt.authentication_policy.mfa_method_not_supported",
                &["FACE".to_string()]
            )
        );
        param.mfa_methods = vec![MfaMethod::Fingerprint];
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .http_status(),
            400
        );
        param.effect = Some(AuthenticationPolicyEffect::Deny);
        param.require_mfa = Some(false);
        param.mfa_methods = vec![MfaMethod::Sms];
        assert_eq!(
            validate_authentication_policy(&param)
                .unwrap_err()
                .description(),
            &Messages::get0("error.mgt.authentication_policy.deny_mfa_methods_not_allowed")
        );
    }

    #[test]
    fn build_policy_normalizes_and_clears_mfa_methods() {
        let mut param = valid_policy();
        param.require_mfa = Some(true);
        param.mfa_methods = vec![MfaMethod::Otp, MfaMethod::Sms, MfaMethod::Otp];
        let entity = build_authentication_policy(&param, None);
        assert_eq!(entity.mfa_methods, vec![MfaMethod::Sms, MfaMethod::Otp]);
        param.require_mfa = Some(false);
        let entity = build_authentication_policy(&param, None);
        assert!(entity.mfa_methods.is_empty());
    }

    #[test]
    fn policy_result_exposes_mfa_methods() {
        let entity = AuthenticationPolicyEntity {
            require_mfa: Some(true),
            mfa_methods: vec![MfaMethod::Sms, MfaMethod::Otp],
            ..Default::default()
        };
        let result = authentication_policy_result(&entity, &[], &[]);
        assert_eq!(result.mfa_methods, vec![MfaMethod::Sms, MfaMethod::Otp]);
    }

    #[test]
    fn policy_mfa_storage_round_trips_supported_method_codes() {
        let methods = vec![MfaMethod::Sms, MfaMethod::Email, MfaMethod::Otp];
        let stored = MfaMethod::format_storage_list(&methods);
        assert_eq!(stored.as_deref(), Some("SMS,EMAIL,OTP"));
        assert_eq!(
            MfaMethod::parse_storage_list(stored.as_deref()).unwrap(),
            methods
        );
        assert_eq!(MfaMethod::format_storage_list(&[]), None);
    }

    #[test]
    fn build_policy_trims_name_and_only_keeps_custom_time_range() {
        let mut param = valid_policy();
        let entity = build_authentication_policy(&param, None);
        assert_eq!(entity.name.as_deref(), Some("Office"));
        assert_eq!(entity.base.remark.as_deref(), Some("desc"));
        assert_eq!(entity.start_time, None);
        param.time_scope = Some(AuthenticationPolicyTimeScope::Custom);
        param.start_time = Some(Utc.with_ymd_and_hms(2026, 1, 1, 0, 0, 0).unwrap());
        param.end_time = Some(Utc.with_ymd_and_hms(2026, 1, 2, 0, 0, 0).unwrap());
        let entity = build_authentication_policy(&param, None);
        assert!(entity.start_time.is_some());
        assert!(entity.end_time.is_some());
    }

    #[test]
    fn conditions_split_included_and_excluded_subjects() {
        let mut param = valid_policy();
        param.user_scope = Some(AuthenticationPolicyUserScope::Custom);
        param.subjects = Some(vec![
            crate::models::authn::AuthenticationPolicySubjectParam {
                subject_type: Some(AuthenticationPolicySubjectType::Organization),
                subject_id: Some("org-1".to_string()),
            },
        ]);
        param.excluded_user_ids = Some(vec!["u-1".to_string()]);
        param.region_scope = Some(AuthenticationPolicyRegionScope::Outside);
        param.region_codes = Some(vec!["110000".to_string(), "110000".to_string()]);
        let (subjects, regions) = policy_condition_entities("p-1", &param);
        assert_eq!(subjects.len(), 2);
        assert_eq!(subjects[0].excluded, Some(false));
        assert_eq!(subjects[1].excluded, Some(true));
        assert_eq!(
            subjects[1].subject_type,
            Some(AuthenticationPolicySubjectType::User)
        );
        assert_eq!(regions.len(), 1);
    }

    #[test]
    fn policy_result_splits_subjects_and_exclusions() {
        let entity = AuthenticationPolicyEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("p-1".to_string()),
                ..Default::default()
            },
            name: Some("Office".to_string()),
            enabled: Some(true),
            ..Default::default()
        };
        let subjects = vec![
            AuthenticationPolicySubjectEntity {
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some("u-1".to_string()),
                excluded: Some(false),
                ..Default::default()
            },
            AuthenticationPolicySubjectEntity {
                subject_type: Some(AuthenticationPolicySubjectType::User),
                subject_id: Some("u-2".to_string()),
                excluded: Some(true),
                ..Default::default()
            },
        ];
        let result = authentication_policy_result(&entity, &subjects, &[]);
        assert_eq!(result.subjects.len(), 1);
        assert_eq!(result.excluded_user_ids, vec!["u-2".to_string()]);
    }

    #[test]
    fn mfa_configuration_sorts_enabled_methods_and_exposes_supported() {
        let result = mfa_configuration(&[MfaMethod::Otp, MfaMethod::Sms]);
        assert_eq!(result.enabled_methods, vec![MfaMethod::Sms, MfaMethod::Otp]);
        assert_eq!(result.supported_methods, SUPPORTED_MFA_METHODS.to_vec());
    }

    #[test]
    fn identity_provider_category_must_support_the_type() {
        let param = IdentityProviderCreateParam {
            name: Some("Ding".to_string()),
            r#type: Some("dingtalk_oauth".to_string()),
            category: Some("enterprise".to_string()),
            config: None,
            displayed: Some(true),
            remark: None,
        };
        assert!(validate_identity_provider_category(&param).is_ok());
        let wrong = IdentityProviderCreateParam {
            r#type: Some("dingtalk_oauth".to_string()),
            category: Some("social".to_string()),
            ..Default::default()
        };
        assert!(validate_identity_provider_category(&wrong).is_err());
    }

    #[test]
    fn identity_provider_config_requires_provider_specific_fields() {
        let mut map = serde_json::Map::new();
        map.insert("appKey".to_string(), serde_json::json!("k"));
        map.insert("appSecret".to_string(), serde_json::json!("s"));
        let config = identity_provider_config_from_map("dingtalk_oauth", &map).unwrap();
        assert_eq!(config.app_key.as_deref(), Some("k"));
        let error = identity_provider_config_from_map("feishu_oauth", &map).unwrap_err();
        assert_eq!(error.error_code(), "constraint_violation_exception");
        assert_eq!(error.http_status(), 400);
    }

    #[test]
    fn identity_provider_detail_builds_redirect_uri() {
        let entity = IdentityProviderEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("idp-1".to_string()),
                ..Default::default()
            },
            name: Some("Feishu".to_string()),
            code: Some("abc".to_string()),
            r#type: Some("feishu_oauth".to_string()),
            config: Some("{\"appId\":\"a\",\"appSecret\":\"b\"}".to_string()),
            ..Default::default()
        };
        let result = identity_provider_detail_result(&entity, "https://auth.example.com/").unwrap();
        assert_eq!(
            result.redirect_uri.as_deref(),
            Some(concat!(
                "https://auth.example.com",
                "/apis/brainid.tolim.cn/v1",
                "/login/feishu_oauth/abc"
            ))
        );
        let config = result.config.unwrap();
        assert_eq!(config.app_id.as_deref(), Some("a"));
        assert_eq!(
            config.app_secret.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
        assert_eq!(result.has_secret, Some(true));
    }

    #[test]
    fn idp_config_rejects_masked_secret_as_new_value() {
        let mut map = serde_json::Map::new();
        map.insert("appId".to_string(), serde_json::json!("a"));
        map.insert(
            "appSecret".to_string(),
            serde_json::json!(crate::services::secret_mask::SECRET_MASK),
        );
        let error = identity_provider_config_from_map("feishu_oauth", &map).unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("validation.authentication.oauth2_config.app_secret.required")
        );
    }

    #[test]
    fn idp_update_keeps_stored_secret_when_masked_or_empty() {
        let mut map = serde_json::Map::new();
        map.insert("appId".to_string(), serde_json::json!("a"));
        map.insert(
            "appSecret".to_string(),
            serde_json::json!(crate::services::secret_mask::SECRET_MASK),
        );
        preserve_existing_idp_secret(
            &mut map,
            Some(r#"{"appId":"a","appSecret":"stored-secret"}"#),
        );
        let config = identity_provider_config_from_map("feishu_oauth", &map).unwrap();
        assert_eq!(config.app_secret.as_deref(), Some("stored-secret"));
        let mut empty = serde_json::Map::new();
        empty.insert("appId".to_string(), serde_json::json!("a"));
        empty.insert("appSecret".to_string(), serde_json::json!(""));
        preserve_existing_idp_secret(&mut empty, Some(r#"{"appSecret":"stored-secret"}"#));
        let config = identity_provider_config_from_map("feishu_oauth", &empty).unwrap();
        assert_eq!(config.app_secret.as_deref(), Some("stored-secret"));
    }
}
