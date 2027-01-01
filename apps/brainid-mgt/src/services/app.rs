use std::collections::BTreeSet;
use std::sync::Arc;

use brainid_application_all::brainid_application_core::ApplicationService;
use brainid_application_all::brainid_application_core::ApplicationServiceLoader;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_communal::entity::app::{AppEntity, AppGroupEntity};
use brainid_communal::enums::app::{AppType, OpenApiScope};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::models::app::{
    AppCreateParam, AppGetResult, AppGroupCreateParam, AppGroupGetResult, AppGroupListResult,
    AppGroupUpdateParam, AppListResult, AppTemplateResult, AppUpdateParam,
};

fn non_blank(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.trim().is_empty())
}

pub fn app_list_result(
    entity: &AppEntity,
    icon_fallback: Option<&str>,
    description_fallback: Option<&str>,
) -> AppListResult {
    let icon = if non_blank(entity.icon.as_deref()) {
        entity.icon.clone()
    } else {
        icon_fallback.map(str::to_string)
    };
    let remark = if non_blank(entity.base.remark.as_deref()) {
        entity.base.remark.clone()
    } else {
        description_fallback.map(str::to_string)
    };
    AppListResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        r#type: entity.r#type,
        icon,
        template: entity.template.clone(),
        protocol: entity.protocol,
        enabled: entity.enabled,
        remark,
    }
}

pub fn app_get_result(
    entity: &AppEntity,
    group_ids: Vec<String>,
    protocol_name: Option<String>,
    icon_fallback: Option<&str>,
) -> AppGetResult {
    let icon = if non_blank(entity.icon.as_deref()) {
        entity.icon.clone()
    } else {
        icon_fallback.map(str::to_string)
    };
    AppGetResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        code: entity.code.clone(),
        client_id: entity.client_id.clone(),
        client_secret: entity.client_secret.clone(),
        r#type: entity.r#type,
        icon,
        template: entity.template.clone(),
        protocol: entity.protocol,
        authorization_type: entity.authorization_type,
        require_auth_consent: entity.require_auth_consent,
        protocol_name,
        enabled: entity.enabled,
        create_time: entity.base.create_time,
        remark: entity.base.remark.clone(),
        group_ids: Some(group_ids),
        open_api_scopes: Some(entity.open_api_scopes.iter().cloned().collect()),
        open_api_organization_ids: Some(entity.open_api_organization_ids.iter().cloned().collect()),
        logout_notification_url: None,
    }
}

pub fn app_update_patch(param: &AppUpdateParam) -> AppEntity {
    AppEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: param.id.clone(),
            remark: param.remark.clone(),
            ..Default::default()
        },
        name: param.name.clone(),
        icon: param.icon.clone(),
        authorization_type: param.authorization_type,
        require_auth_consent: param.require_auth_consent,
        open_api_scopes: param
            .open_api_scopes
            .clone()
            .map(|values| values.into_iter().collect())
            .unwrap_or_default(),
        open_api_organization_ids: param
            .open_api_organization_ids
            .clone()
            .map(|values| values.into_iter().collect())
            .unwrap_or_default(),
        ..Default::default()
    }
}

pub fn validate_open_api_scopes(scopes: &BTreeSet<String>) -> Result<(), BrainIdException> {
    for scope in scopes {
        if !OpenApiScope::is_valid_code(scope) {
            return Err(BrainIdException::new(Messages::get(
                "error.mgt.app.invalid_open_api_scope",
                std::slice::from_ref(scope),
            )));
        }
    }
    Ok(())
}

pub fn merge_app_update(
    app: &AppEntity,
    param: &AppUpdateParam,
) -> Result<AppEntity, BrainIdException> {
    if let Some(scopes) = &param.open_api_scopes {
        validate_open_api_scopes(scopes)?;
    }
    let patch = app_update_patch(param);
    let mut merged = app.clone();
    if patch.name.is_some() {
        merged.name = patch.name;
    }
    if patch.icon.is_some() {
        merged.icon = patch.icon;
    }
    if patch.authorization_type.is_some() {
        merged.authorization_type = patch.authorization_type;
    }
    if patch.require_auth_consent.is_some() {
        merged.require_auth_consent = patch.require_auth_consent;
    }
    if param.remark.is_some() {
        merged.base.remark = patch.base.remark;
    }
    if let Some(scopes) = &param.open_api_scopes {
        merged.open_api_scopes = scopes.iter().cloned().collect();
    }
    if let Some(org_ids) = &param.open_api_organization_ids {
        merged.open_api_organization_ids = org_ids.iter().cloned().collect();
    }
    Ok(merged)
}

const LOGOUT_NOTIFICATION_URL_MAX_LENGTH: usize = 500;

pub fn normalize_logout_notification_url(raw: &str) -> Result<Option<String>, BrainIdException> {
    normalize_logout_notification_url_with_policy(
        raw,
        brainid_support::security::outbound::OutboundPolicy::from_env(),
    )
}

fn normalize_logout_notification_url_with_policy(
    raw: &str,
    policy: brainid_support::security::outbound::OutboundPolicy,
) -> Result<Option<String>, BrainIdException> {
    let value = raw.trim();
    if value.is_empty() {
        return Ok(None);
    }
    if value.chars().count() > LOGOUT_NOTIFICATION_URL_MAX_LENGTH {
        return Err(logout_notification_url_violation(
            "validation.mgt.app.logout_notification_url.too_long",
        ));
    }
    brainid_support::security::outbound::validate_outbound_url_blocking(value, policy).map_err(
        |_| logout_notification_url_violation("validation.mgt.app.logout_notification_url.invalid"),
    )?;
    Ok(Some(value.to_string()))
}

fn logout_notification_url_violation(key: &str) -> BrainIdException {
    crate::services::setting::constraint_violation(&[Messages::get0(key)])
}

pub fn app_group_association_diff(
    existing: &[String],
    requested: &[String],
) -> (Vec<String>, Vec<String>) {
    let mut add = Vec::new();
    for id in requested {
        if !existing.iter().any(|value| value == id)
            && !add.iter().any(|value: &String| value == id)
        {
            add.push(id.clone());
        }
    }
    let mut remove = Vec::new();
    for id in existing {
        if !requested.iter().any(|value| value == id)
            && !remove.iter().any(|value: &String| value == id)
        {
            remove.push(id.clone());
        }
    }
    (add, remove)
}

pub fn app_group_list_result(po: &AppGroupRow) -> AppGroupListResult {
    AppGroupListResult {
        id: po.entity.base.id.clone(),
        name: po.entity.name.clone(),
        code: po.entity.code.clone(),
        app_count: po
            .app_count
            .as_deref()
            .and_then(|value| value.parse::<i32>().ok()),
        r#type: po.entity.r#type,
        create_time: po.entity.base.create_time,
        remark: po.entity.base.remark.clone(),
    }
}

pub fn app_group_get_result(entity: &AppGroupEntity) -> AppGroupGetResult {
    AppGroupGetResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        code: entity.code.clone(),
        create_time: entity.base.create_time,
        remark: entity.base.remark.clone(),
    }
}

pub fn app_group_create_entity(param: &AppGroupCreateParam) -> AppGroupEntity {
    AppGroupEntity {
        base: brainid_support::repository::base::BaseEntity {
            remark: param.remark.clone(),
            ..Default::default()
        },
        name: param.name.clone(),
        code: param.code.clone(),
        ..Default::default()
    }
}

pub fn apply_app_group_update(
    entity: &AppGroupEntity,
    param: &AppGroupUpdateParam,
) -> AppGroupEntity {
    let mut merged = entity.clone();
    if param.name.is_some() {
        merged.name = param.name.clone();
    }
    if param.code.is_some() {
        merged.code = param.code.clone();
    }
    if param.remark.is_some() {
        merged.base.remark = param.remark.clone();
    }
    merged
}

pub fn app_templates(
    services: &[Arc<dyn ApplicationService>],
    app_type: AppType,
    name: Option<&str>,
) -> Vec<AppTemplateResult> {
    let name_filter = name.filter(|value| non_blank(Some(value)));
    services
        .iter()
        .filter(|service| service.app_type() == app_type)
        .filter(|service| name_filter.is_none_or(|value| service.name().contains(value)))
        .map(|service| AppTemplateResult {
            code: Some(service.code()),
            protocol: Some(service.protocol()),
            r#type: Some(service.app_type()),
            name: Some(service.name()),
            icon: Some(service.base64_icon()),
            desc: Some(service.description()),
        })
        .collect()
}

pub fn app_template_form_schema(
    loader: &ApplicationServiceLoader,
    code: &str,
) -> serde_json::Value {
    match loader.get_application_service(code) {
        Ok(service) => service.form_schema().unwrap_or(serde_json::Value::Null),
        Err(_) => serde_json::Value::Array(Vec::new()),
    }
}

pub fn app_create_validation(param: &AppCreateParam) -> Result<(), BrainIdException> {
    if !non_blank(param.name.as_deref()) {
        return Err(brainid_support::exception::BrainIdException::with_status(
            Messages::get0("validation.mgt.app_name.required"),
            400,
        ));
    }
    if !non_blank(param.template.as_deref()) {
        return Err(brainid_support::exception::BrainIdException::with_status(
            Messages::get0("validation.mgt.app_template.required"),
            400,
        ));
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::app::{AppProtocol, AuthorizationType};

    use super::*;

    #[test]
    fn app_get_result_uses_database_sets_and_group_ids() {
        let entity = AppEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("app-1".to_string()),
                ..Default::default()
            },
            name: Some("Console".to_string()),
            protocol: Some(AppProtocol::Oidc),
            open_api_scopes: vec!["user:read".to_string()],
            open_api_organization_ids: vec!["org-1".to_string()],
            ..Default::default()
        };
        let result = app_get_result(
            &entity,
            vec!["g1".to_string()],
            Some("OIDC".to_string()),
            Some("icon"),
        );
        assert_eq!(result.protocol_name.as_deref(), Some("OIDC"));
        assert_eq!(result.group_ids, Some(vec!["g1".to_string()]));
        assert_eq!(result.open_api_scopes.as_ref().unwrap().len(), 1);
        assert_eq!(result.icon.as_deref(), Some("icon"));
    }

    #[test]
    fn updating_app_rejects_unknown_scopes() {
        let existing = AppEntity::default();
        let param = AppUpdateParam {
            open_api_scopes: Some(["user:delete".to_string()].into_iter().collect()),
            ..Default::default()
        };
        let error = merge_app_update(&existing, &param).unwrap_err();
        assert_eq!(error.http_status(), 500);
        assert_eq!(
            error.description(),
            &Messages::get(
                "error.mgt.app.invalid_open_api_scope",
                &["user:delete".to_string()]
            )
        );
    }

    #[test]
    fn association_diff_adds_new_and_removes_missing_groups() {
        let (add, remove) = app_group_association_diff(
            &["g1".to_string(), "g2".to_string()],
            &["g2".to_string(), "g3".to_string(), "g3".to_string()],
        );
        assert_eq!(add, vec!["g3".to_string()]);
        assert_eq!(remove, vec!["g1".to_string()]);
    }

    #[test]
    fn app_group_create_and_update_port_the_converter() {
        let entity = app_group_create_entity(&AppGroupCreateParam {
            name: Some("Default".to_string()),
            code: Some("default".to_string()),
            remark: Some("r".to_string()),
        });
        assert_eq!(entity.name.as_deref(), Some("Default"));
        assert_eq!(entity.base.remark.as_deref(), Some("r"));
        let updated = apply_app_group_update(
            &entity,
            &AppGroupUpdateParam {
                id: Some("g1".to_string()),
                name: Some("New".to_string()),
                ..Default::default()
            },
        );
        assert_eq!(updated.name.as_deref(), Some("New"));
        assert_eq!(updated.code.as_deref(), Some("default"));
    }

    #[test]
    fn app_update_merges_authorization_type_and_remark() {
        let existing = AppEntity {
            name: Some("Old".to_string()),
            authorization_type: Some(AuthorizationType::AllAccess),
            ..Default::default()
        };
        let merged = merge_app_update(
            &existing,
            &AppUpdateParam {
                name: Some("New".to_string()),
                authorization_type: Some(AuthorizationType::Authorization),
                remark: Some("remark".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(merged.name.as_deref(), Some("New"));
        assert_eq!(
            merged.authorization_type,
            Some(AuthorizationType::Authorization)
        );
        assert_eq!(merged.base.remark.as_deref(), Some("remark"));
    }

    #[test]
    fn app_update_merges_require_auth_consent_and_allows_clearing_it() {
        let existing = AppEntity {
            require_auth_consent: Some(true),
            ..Default::default()
        };
        let unchanged = merge_app_update(&existing, &AppUpdateParam::default()).unwrap();
        assert_eq!(unchanged.require_auth_consent, Some(true));
        let merged = merge_app_update(
            &existing,
            &AppUpdateParam {
                require_auth_consent: Some(false),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(merged.require_auth_consent, Some(false));
    }

    #[test]
    fn app_get_result_includes_require_auth_consent() {
        let entity = AppEntity {
            require_auth_consent: Some(false),
            ..Default::default()
        };
        let result = app_get_result(&entity, Vec::new(), None, None);
        assert_eq!(result.require_auth_consent, Some(false));
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["requireAuthConsent"], false);
    }

    #[test]
    fn app_update_param_deserializes_require_auth_consent() {
        let param: AppUpdateParam = serde_json::from_value(serde_json::json!({
            "id": "app-1",
            "requireAuthConsent": false
        }))
        .unwrap();
        assert_eq!(param.require_auth_consent, Some(false));
    }

    fn loopback_policy() -> brainid_support::security::outbound::OutboundPolicy {
        brainid_support::security::outbound::OutboundPolicy {
            allow_loopback: true,
            allow_private: false,
        }
    }

    fn private_policy() -> brainid_support::security::outbound::OutboundPolicy {
        brainid_support::security::outbound::OutboundPolicy {
            allow_loopback: false,
            allow_private: true,
        }
    }

    const PUBLIC_LOGOUT_URL: &str = "https://1.1.1.1/logout";

    #[test]
    fn logout_notification_url_accepts_public_https_and_opted_in_loopback_http() {
        let default_policy = brainid_support::security::outbound::OutboundPolicy::secure();
        let public = format!(" {PUBLIC_LOGOUT_URL} ");
        assert_eq!(
            normalize_logout_notification_url_with_policy(&public, default_policy).unwrap(),
            Some(PUBLIC_LOGOUT_URL.to_string())
        );
        let loopback = loopback_policy();
        assert_eq!(
            normalize_logout_notification_url_with_policy("http://localhost:3000/logout", loopback)
                .unwrap(),
            Some("http://localhost:3000/logout".to_string())
        );
        assert_eq!(
            normalize_logout_notification_url_with_policy("http://127.0.0.1/logout", loopback)
                .unwrap(),
            Some("http://127.0.0.1/logout".to_string())
        );
        assert_eq!(
            normalize_logout_notification_url_with_policy(
                "http://mgt.localhost:8080/logout",
                loopback
            )
            .unwrap(),
            Some("http://mgt.localhost:8080/logout".to_string())
        );
        assert_eq!(
            normalize_logout_notification_url_with_policy("http://uc.localhost/logout", loopback)
                .unwrap(),
            Some("http://uc.localhost/logout".to_string())
        );
        assert_eq!(
            normalize_logout_notification_url_with_policy("  ", default_policy).unwrap(),
            None
        );
    }

    #[test]
    fn logout_notification_url_rejects_internal_and_invalid_values_by_default() {
        let default_policy = brainid_support::security::outbound::OutboundPolicy::secure();
        for value in [
            "http://example.com/logout",
            "http://localhost:3000/logout",
            "http://127.0.0.1/logout",
            "http://mgt.localhost:8080/logout",
            "https://127.0.0.1/logout",
            "https://10.0.0.1/logout",
            "https://172.16.0.1/logout",
            "https://192.168.1.1/logout",
            "https://169.254.169.254/latest/meta-data",
            "https://[::1]/logout",
            "https://[::ffff:10.0.0.1]/logout",
            "https://user:pass@1.1.1.1/logout",
            "http://localhost.example.com/logout",
            "http://.localhost/logout",
            "ftp://example.com/logout",
            "javascript:alert(1)",
            "not a url",
        ] {
            let error =
                normalize_logout_notification_url_with_policy(value, default_policy).unwrap_err();
            assert_eq!(error.http_status(), 400, "{value}");
            assert_eq!(
                error.description(),
                &Messages::get0("validation.mgt.app.logout_notification_url.invalid")
            );
        }
    }

    #[test]
    fn logout_notification_url_loopback_opt_in_does_not_allow_private_or_public_http() {
        let loopback = loopback_policy();
        for value in [
            "http://example.com/logout",
            "http://1.1.1.1/logout",
            "https://10.0.0.1/logout",
            "https://169.254.169.254/latest/meta-data",
        ] {
            assert!(
                normalize_logout_notification_url_with_policy(value, loopback).is_err(),
                "{value}"
            );
        }
    }

    #[test]
    fn logout_notification_url_private_opt_in_allows_private_https_only() {
        let private = private_policy();
        assert_eq!(
            normalize_logout_notification_url_with_policy("https://10.0.0.5/logout", private)
                .unwrap(),
            Some("https://10.0.0.5/logout".to_string())
        );
        assert!(
            normalize_logout_notification_url_with_policy("http://10.0.0.5/logout", private)
                .is_err()
        );
        assert!(
            normalize_logout_notification_url_with_policy("https://127.0.0.1/logout", private)
                .is_err()
        );
    }

    #[test]
    fn logout_notification_url_rejects_values_longer_than_500_characters() {
        let prefix = "https://1.1.1.1/";
        let at_limit = format!("{prefix}{}", "a".repeat(500 - prefix.len()));
        assert_eq!(at_limit.chars().count(), 500);
        let default_policy = brainid_support::security::outbound::OutboundPolicy::secure();
        assert!(normalize_logout_notification_url_with_policy(&at_limit, default_policy).is_ok());
        let over_limit = format!("{at_limit}a");
        let error =
            normalize_logout_notification_url_with_policy(&over_limit, default_policy).unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("validation.mgt.app.logout_notification_url.too_long")
        );
    }

    #[test]
    fn app_update_param_deserializes_logout_notification_url_in_camel_case() {
        let param: AppUpdateParam = serde_json::from_value(serde_json::json!({
            "id": "app-1",
            "logoutNotificationUrl": "https://example.com/logout"
        }))
        .unwrap();
        assert_eq!(
            param.logout_notification_url.as_deref(),
            Some("https://example.com/logout")
        );
    }

    #[test]
    fn app_get_result_serializes_logout_notification_url_in_camel_case() {
        let mut result = app_get_result(&AppEntity::default(), Vec::new(), None, None);
        result.logout_notification_url = Some("https://example.com/logout".to_string());
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["logoutNotificationUrl"], "https://example.com/logout");
    }
}
