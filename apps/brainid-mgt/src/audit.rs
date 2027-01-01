use std::collections::HashMap;
use std::net::SocketAddr;

use axum::body::Body;
use axum::extract::{ConnectInfo, MatchedPath, Request, State};
use axum::http::header;
use axum::middleware::Next;
use axum::response::Response;
use brainid_audit::entity::Target;
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::authentication::{Authentication, AuthenticationDetails};
use brainid_audit::event::publish::AuditPublishContext;
use brainid_audit::event::types::EventType;
use brainid_audit::request::{geo_location_for_ip, parse_user_agent, resolve_client_ip};
use brainid_core::user_group::GROUP_TYPE_DYNAMIC;
use brainid_core::web::API_PREFIX;
use brainid_support::constant::DEFAULT_ADMIN_USERNAME;
use brainid_support::exception::{BrainIdException, CONSTRAINT_VIOLATION_EXCEPTION};
use brainid_support::i18n::Messages;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;
use serde_json::{Map, Value};
use sqlx::PgPool;

use crate::admin_guard::AdminIdentity;
use crate::state::AppState;

const MAX_AUDIT_BODY_BYTES: usize = 4 * 1024 * 1024;

type DeleteUserIdpBindRow = (
    Option<String>,
    Option<String>,
    Option<String>,
    Option<String>,
);

#[derive(Debug, Clone, Copy)]
pub struct AuditSpec {
    pub method: &'static str,
    pub path: &'static str,
    pub event_type: EventType,
    pub body_param: Option<&'static str>,
    pub query_params: &'static [&'static str],
    pub array_query_params: &'static [&'static str],
}

const fn body_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: Some("param"),
        query_params: &[],
        array_query_params: &[],
    }
}

const fn path_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: None,
        query_params: &[],
        array_query_params: &[],
    }
}

const fn spec(
    method: &'static str,
    path: &'static str,
    event_type: EventType,
    body_param: Option<&'static str>,
    query_params: &'static [&'static str],
    array_query_params: &'static [&'static str],
) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param,
        query_params,
        array_query_params,
    }
}

pub static SPECS: &[AuditSpec] = &[
    body_spec(
        "POST",
        "/authn/authentication_policy/create",
        EventType::CreateAuthenticationPolicy,
    ),
    spec(
        "PUT",
        "/authn/authentication_policy/update/{id}",
        EventType::UpdateAuthenticationPolicy,
        Some("param"),
        &[],
        &[],
    ),
    path_spec(
        "DELETE",
        "/authn/authentication_policy/delete/{id}",
        EventType::DeleteAuthenticationPolicy,
    ),
    path_spec(
        "PUT",
        "/authn/authentication_policy/enable/{id}",
        EventType::EnableAuthenticationPolicy,
    ),
    path_spec(
        "PUT",
        "/authn/authentication_policy/disable/{id}",
        EventType::DisableAuthenticationPolicy,
    ),
    body_spec("PUT", "/authn/mfa/config", EventType::SaveMfaConfiguration),
    body_spec("POST", "/authn/idp/create", EventType::AddIdp),
    body_spec("PUT", "/authn/idp/update", EventType::UpdateIdp),
    path_spec("PUT", "/authn/idp/enable/{id}", EventType::EnableIdp),
    path_spec("PUT", "/authn/idp/disable/{id}", EventType::DisableIdp),
    path_spec("DELETE", "/authn/idp/delete/{id}", EventType::DeleteIdp),
    body_spec("POST", "/organization/create", EventType::CreateOrg),
    body_spec("PUT", "/organization/update", EventType::UpdateOrg),
    path_spec("DELETE", "/organization/delete/{id}", EventType::DeleteOrg),
    spec(
        "PUT",
        "/organization/move",
        EventType::MoveOrganization,
        None,
        &["id", "parentId"],
        &[],
    ),
    body_spec("POST", "/user/create", EventType::CreateUser),
    body_spec("PUT", "/user/update", EventType::UpdateUser),
    path_spec("DELETE", "/user/delete/{id}", EventType::DeleteUser),
    spec(
        "DELETE",
        "/user/batch_delete",
        EventType::DeleteUser,
        None,
        &["ids"],
        &["ids"],
    ),
    body_spec("POST", "/user/merge", EventType::MergeUser),
    path_spec("PUT", "/user/enable/{id}", EventType::EnableUser),
    path_spec("PUT", "/user/disable/{id}", EventType::DisableUser),
    body_spec("PUT", "/user/reset_password", EventType::ModifyUserPassword),
    path_spec("PUT", "/user/unlock/{id}", EventType::UnlockUser),
    spec(
        "DELETE",
        "/user/unbind_idp",
        EventType::DeleteUserIdpBind,
        None,
        &["id"],
        &[],
    ),
    body_spec("POST", "/user_group/create", EventType::CreateUserGroup),
    body_spec("PUT", "/user_group/update", EventType::UpdateUserGroup),
    path_spec(
        "DELETE",
        "/user_group/delete/{id}",
        EventType::DeleteUserGroup,
    ),
    spec(
        "POST",
        "/user_group/add_member/{id}",
        EventType::AddUserGroupMember,
        None,
        &["userIds"],
        &["userIds"],
    ),
    spec(
        "DELETE",
        "/user_group/remove_member/{id}",
        EventType::RemoveUserGroupMember,
        None,
        &["userIds"],
        &["userIds"],
    ),
    body_spec(
        "PUT",
        "/user_group/update_rule",
        EventType::UpdateUserDynamicGroupFilterRule,
    ),
    path_spec(
        "POST",
        "/user_group/refresh/{id}",
        EventType::UpdateUserDynamicGroup,
    ),
    path_spec(
        "PUT",
        "/user_group/enable/{id}",
        EventType::UpdateUserDynamicGroup,
    ),
    path_spec(
        "PUT",
        "/user_group/disable/{id}",
        EventType::UpdateUserDynamicGroup,
    ),
    body_spec(
        "POST",
        "/user_group/exception/add/{id}",
        EventType::UpdateUserDynamicGroup,
    ),
    spec(
        "DELETE",
        "/user_group/exception/remove/{id}",
        EventType::UpdateUserDynamicGroup,
        None,
        &["exceptionType", "userIds"],
        &["userIds"],
    ),
    body_spec("POST", "/position/create", EventType::CreatePosition),
    body_spec("PUT", "/position/update", EventType::UpdatePosition),
    path_spec("DELETE", "/position/delete/{id}", EventType::DeletePosition),
    path_spec("PUT", "/position/enable/{id}", EventType::EnablePosition),
    path_spec("PUT", "/position/disable/{id}", EventType::DisablePosition),
    spec(
        "POST",
        "/position/add_member/{id}",
        EventType::AddPositionMember,
        None,
        &["userIds"],
        &["userIds"],
    ),
    spec(
        "DELETE",
        "/position/remove_member/{id}",
        EventType::RemovePositionMember,
        None,
        &["userIds"],
        &["userIds"],
    ),
    body_spec("POST", "/custom_field/create", EventType::CreateCustomField),
    body_spec("PUT", "/custom_field/update", EventType::UpdateCustomField),
    path_spec(
        "DELETE",
        "/custom_field/delete/{id}",
        EventType::DeleteCustomField,
    ),
    path_spec(
        "PUT",
        "/custom_field/enable/{id}",
        EventType::EnableCustomField,
    ),
    path_spec(
        "PUT",
        "/custom_field/disable/{id}",
        EventType::DisableCustomField,
    ),
    body_spec("POST", "/app/create", EventType::AddApp),
    body_spec("PUT", "/app/update", EventType::UpdateApp),
    body_spec("PUT", "/app/save/config", EventType::UpdateApp),
    path_spec("DELETE", "/app/delete/{id}", EventType::DeleteApp),
    path_spec("PUT", "/app/enable/{id}", EventType::EnableApp),
    path_spec("PUT", "/app/disable/{id}", EventType::DisableApp),
    body_spec(
        "POST",
        "/app/access_policy/create",
        EventType::AppAuthorization,
    ),
    path_spec(
        "DELETE",
        "/app/access_policy/delete/{id}",
        EventType::AppCancelAccessPolicy,
    ),
    path_spec(
        "PUT",
        "/app/access_policy/enable/{id}",
        EventType::EnableAppAccessPolicy,
    ),
    path_spec(
        "PUT",
        "/app/access_policy/disable/{id}",
        EventType::DisableAppAccessPolicy,
    ),
    body_spec(
        "PUT",
        "/app/access_request/approve",
        EventType::ApproveAppAccessRequest,
    ),
    body_spec(
        "PUT",
        "/app/access_request/reject",
        EventType::RejectAppAccessRequest,
    ),
    body_spec("POST", "/app/account/create", EventType::AddAppAccount),
    path_spec(
        "DELETE",
        "/app/account/delete/{id}",
        EventType::DeleteAppAccount,
    ),
    path_spec(
        "PUT",
        "/app/account/activate_default/{id}",
        EventType::UpdateDefaultAppAccount,
    ),
    path_spec(
        "PUT",
        "/app/account/deactivate_default/{id}",
        EventType::UpdateDefaultAppAccount,
    ),
    body_spec("POST", "/app/group/create", EventType::AddAppGroup),
    body_spec("PUT", "/app/group/update", EventType::UpdateAppGroup),
    path_spec(
        "DELETE",
        "/app/group/delete/{id}",
        EventType::DeleteAppGroup,
    ),
    spec(
        "DELETE",
        "/app/group/remove_association/{id}",
        EventType::RemoveAppGroupAssociation,
        None,
        &["appIds"],
        &["appIds"],
    ),
    body_spec(
        "PUT",
        "/user/profile/change_info",
        EventType::ModifyAccountInfoUc,
    ),
    body_spec(
        "PUT",
        "/user/profile/change_password",
        EventType::ModifyUserPasswordUc,
    ),
    body_spec(
        "POST",
        "/user/profile/prepare_change_phone",
        EventType::PrepareModifyPhone,
    ),
    body_spec(
        "PUT",
        "/user/profile/change_phone",
        EventType::ModifyUserPhoneUc,
    ),
    body_spec(
        "POST",
        "/user/profile/prepare_change_email",
        EventType::PrepareModifyEmail,
    ),
    body_spec(
        "PUT",
        "/user/profile/change_email",
        EventType::ModifyUserEmailUc,
    ),
    body_spec(
        "POST",
        "/identity_source/create",
        EventType::CreateIdentityResource,
    ),
    body_spec(
        "PUT",
        "/identity_source/update",
        EventType::UpdateIdentityResource,
    ),
    path_spec(
        "PUT",
        "/identity_source/enable/{id}",
        EventType::EnableIdentityResource,
    ),
    path_spec(
        "PUT",
        "/identity_source/disable/{id}",
        EventType::DisableIdentityResource,
    ),
    path_spec(
        "DELETE",
        "/identity_source/delete/{id}",
        EventType::DeleteIdentityResource,
    ),
    path_spec(
        "POST",
        "/identity_source/sync/execute/{id}",
        EventType::IdentityResourceSync,
    ),
    body_spec(
        "POST",
        "/setting/security/basic/save",
        EventType::SaveLoginSecurityBasicSettings,
    ),
    body_spec(
        "POST",
        "/setting/message/mail_provider/save",
        EventType::SaveMailService,
    ),
    path_spec(
        "PUT",
        "/setting/message/mail_provider/disable",
        EventType::OffMailService,
    ),
    path_spec(
        "PUT",
        "/setting/storage/disable",
        EventType::OffStorageService,
    ),
    body_spec(
        "POST",
        "/setting/storage/save",
        EventType::SaveStorageService,
    ),
    spec(
        "POST",
        "/setting/system/save",
        EventType::UpdateSystemName,
        Some("param"),
        &[],
        &[],
    ),
    path_spec(
        "POST",
        "/setting/system/restore",
        EventType::RestoreSystemDefaults,
    ),
    body_spec(
        "POST",
        "/setting/system/ui",
        EventType::UpdateSystemUiConfig,
    ),
    path_spec(
        "POST",
        "/setting/system/ui/restore",
        EventType::RestoreSystemUiConfig,
    ),
    body_spec(
        "POST",
        "/setting/geo_ip/save",
        EventType::SaveGeoLocationService,
    ),
    path_spec(
        "PUT",
        "/setting/geo_ip/disable",
        EventType::OffGeoLocationService,
    ),
    body_spec(
        "POST",
        "/setting/security/password_policy/save",
        EventType::SavePasswordPolicy,
    ),
    body_spec(
        "POST",
        "/setting/security/password_policy/create",
        EventType::SavePasswordPolicy,
    ),
    spec(
        "POST",
        "/setting/security/password_policy/update/{id}",
        EventType::UpdatePasswordPolicy,
        Some("param"),
        &[],
        &[],
    ),
    path_spec(
        "DELETE",
        "/setting/security/password_policy/delete/{id}",
        EventType::DeletePasswordPolicy,
    ),
    path_spec(
        "POST",
        "/setting/security/password_policy/enable/{id}",
        EventType::EnablePasswordPolicy,
    ),
    path_spec(
        "POST",
        "/setting/security/password_policy/disable/{id}",
        EventType::DisablePasswordPolicy,
    ),
    body_spec(
        "POST",
        "/setting/security/password_policy/sort",
        EventType::SortPasswordPolicy,
    ),
    body_spec(
        "POST",
        "/setting/administrator/create",
        EventType::AddAdministrator,
    ),
    body_spec(
        "PUT",
        "/setting/administrator/update",
        EventType::UpdateAdministrator,
    ),
    path_spec(
        "DELETE",
        "/setting/administrator/delete/{id}",
        EventType::DeleteAdministrator,
    ),
    path_spec(
        "PUT",
        "/setting/administrator/enable/{id}",
        EventType::EnableAdministrator,
    ),
    path_spec(
        "PUT",
        "/setting/administrator/disable/{id}",
        EventType::DisableAdministrator,
    ),
    body_spec(
        "PUT",
        "/setting/administrator/reset_password",
        EventType::ResetAdministratorPassword,
    ),
    body_spec(
        "POST",
        "/setting/administrator/role/create",
        EventType::AddAdministratorRole,
    ),
    spec(
        "POST",
        "/setting/administrator/role/update/{id}",
        EventType::UpdateAdministratorRole,
        Some("param"),
        &[],
        &[],
    ),
    path_spec(
        "DELETE",
        "/setting/administrator/role/delete/{id}",
        EventType::DeleteAdministratorRole,
    ),
    path_spec(
        "POST",
        "/setting/administrator/role/enable/{id}",
        EventType::EnableAdministratorRole,
    ),
    path_spec(
        "POST",
        "/setting/administrator/role/disable/{id}",
        EventType::DisableAdministratorRole,
    ),
    body_spec(
        "POST",
        "/setting/administrator/assign_roles",
        EventType::AssignAdministratorRoles,
    ),
    path_spec(
        "PUT",
        "/setting/message/sms_provider/disable",
        EventType::OffSmsService,
    ),
    body_spec(
        "POST",
        "/setting/message/sms_provider/save",
        EventType::SaveSmsService,
    ),
    spec(
        "PUT",
        "/setting/mail_template/save_custom/{type}",
        EventType::SaveMailTemplate,
        Some("param"),
        &[],
        &[],
    ),
    body_spec(
        "POST",
        "/setting/security/defense_policy/save",
        EventType::SaveSecurityPolicySettings,
    ),
    path_spec("DELETE", "/session/remove", EventType::DownLineSession),
    spec(
        "DELETE",
        "/session/remove_by_device",
        EventType::DownLineSession,
        None,
        &["userId", "deviceId", "deviceIds", "username"],
        &[],
    ),
    spec(
        "DELETE",
        "/session/remove_all",
        EventType::DownLineSession,
        None,
        &["userId", "username"],
        &[],
    ),
];

const BODY_FIELDS: &[(&str, &[&str])] = &[
    (
        "/authn/authentication_policy/create",
        &[
            "description",
            "effect",
            "endTime",
            "excludedUserIds",
            "mfaMethods",
            "name",
            "priority",
            "regionCodes",
            "regionScope",
            "requireMfa",
            "startTime",
            "subjects",
            "timeScope",
            "userScope",
        ],
    ),
    (
        "/authn/authentication_policy/update/{id}",
        &[
            "description",
            "effect",
            "endTime",
            "excludedUserIds",
            "mfaMethods",
            "name",
            "priority",
            "regionCodes",
            "regionScope",
            "requireMfa",
            "startTime",
            "subjects",
            "timeScope",
            "userScope",
        ],
    ),
    ("/authn/mfa/config", &["enabledMethods"]),
    (
        "/authn/idp/create",
        &["category", "config", "displayed", "name", "remark", "type"],
    ),
    (
        "/authn/idp/update",
        &["config", "displayed", "id", "name", "remark", "type"],
    ),
    (
        "/organization/create",
        &[
            "area",
            "code",
            "customFields",
            "desc",
            "enabled",
            "externalId",
            "name",
            "order",
            "parentId",
            "type",
        ],
    ),
    (
        "/organization/update",
        &[
            "customFields",
            "desc",
            "enabled",
            "id",
            "name",
            "order",
            "type",
        ],
    ),
    (
        "/user/create",
        &[
            "customFields",
            "email",
            "expireDate",
            "fullName",
            "nickName",
            "organizationId",
            "password",
            "passwordInitializeConfig",
            "phone",
            "remark",
            "username",
        ],
    ),
    (
        "/user/update",
        &[
            "address",
            "avatar",
            "customFields",
            "email",
            "expireDate",
            "fullName",
            "id",
            "idCard",
            "nickName",
            "phone",
            "remark",
            "status",
        ],
    ),
    ("/user/merge", &["sourceUserId", "targetUserId"]),
    (
        "/user/reset_password",
        &["id", "password", "passwordResetConfig"],
    ),
    (
        "/user_group/create",
        &["code", "filterRule", "groupType", "name", "remark"],
    ),
    ("/user_group/update", &["code", "id", "name", "remark"]),
    ("/user_group/update_rule", &["filterRule", "id"]),
    (
        "/user_group/exception/add/{id}",
        &["exceptionType", "userIds"],
    ),
    (
        "/position/create",
        &["code", "enabled", "name", "remark", "sort"],
    ),
    (
        "/position/update",
        &["code", "enabled", "id", "name", "remark", "sort"],
    ),
    (
        "/custom_field/create",
        &[
            "enabled",
            "fieldType",
            "key",
            "label",
            "options",
            "remark",
            "required",
            "scope",
            "sort",
        ],
    ),
    (
        "/custom_field/update",
        &[
            "enabled",
            "fieldType",
            "id",
            "label",
            "options",
            "remark",
            "required",
            "sort",
        ],
    ),
    (
        "/app/create",
        &["groupIds", "icon", "name", "remark", "template"],
    ),
    (
        "/app/update",
        &[
            "authorizationType",
            "groupIds",
            "icon",
            "id",
            "logoutNotificationUrl",
            "name",
            "openApiOrganizationIds",
            "openApiScopes",
            "remark",
            "requireAuthConsent",
        ],
    ),
    ("/app/save/config", &["config", "id", "template"]),
    (
        "/app/access_policy/create",
        &["appId", "subjectIds", "subjectType"],
    ),
    ("/app/access_request/approve", &["id", "remark"]),
    ("/app/access_request/reject", &["id", "remark"]),
    (
        "/app/account/create",
        &["account", "appId", "defaulted", "password", "userId"],
    ),
    ("/app/group/create", &["code", "name", "remark"]),
    ("/app/group/update", &["code", "id", "name", "remark"]),
    (
        "/user/profile/change_info",
        &["avatar", "fullName", "nickName"],
    ),
    (
        "/user/profile/change_password",
        &["newPassword", "oldPassword"],
    ),
    (
        "/user/profile/prepare_change_phone",
        &["password", "phone", "phoneRegion"],
    ),
    ("/user/profile/change_phone", &["otp", "phone"]),
    ("/user/profile/prepare_change_email", &["email", "password"]),
    ("/user/profile/change_email", &["email", "otp"]),
    ("/identity_source/create", &["name", "provider", "remark"]),
    ("/identity_source/update", &["id", "name", "remark"]),
    (
        "/setting/security/basic/save",
        &[
            "rememberMeValidTime",
            "sessionMaximum",
            "sessionValidTime",
            "verifyCodeValidTime",
        ],
    ),
    (
        "/setting/message/mail_provider/save",
        &[
            "language",
            "port",
            "provider",
            "safetyType",
            "secret",
            "smtpUrl",
            "username",
        ],
    ),
    ("/setting/storage/save", &["config", "provider"]),
    ("/setting/geo_ip/save", &["config", "provider"]),
    (
        "/setting/security/password_policy/save",
        &[
            "customWeakPassword",
            "historyPasswordCheck",
            "historyPasswordCheckCount",
            "illegalSequenceCheck",
            "includeAccountCheck",
            "notSameChars",
            "passwordBiggestLength",
            "passwordComplexity",
            "passwordLeastLength",
            "passwordValidDays",
            "passwordValidWarnBeforeDays",
            "weakPasswordCheck",
        ],
    ),
    (
        "/setting/security/password_policy/create",
        &[
            "customWeakPassword",
            "description",
            "excludedUserIds",
            "historyPasswordCheck",
            "historyPasswordCheckCount",
            "illegalSequenceCheck",
            "includeAccountCheck",
            "name",
            "notSameChars",
            "passwordBiggestLength",
            "passwordComplexity",
            "passwordLeastLength",
            "passwordValidDays",
            "passwordValidWarnBeforeDays",
            "priority",
            "subjects",
            "userScope",
            "weakPasswordCheck",
        ],
    ),
    (
        "/setting/security/password_policy/update/{id}",
        &[
            "customWeakPassword",
            "description",
            "excludedUserIds",
            "historyPasswordCheck",
            "historyPasswordCheckCount",
            "illegalSequenceCheck",
            "includeAccountCheck",
            "name",
            "notSameChars",
            "passwordBiggestLength",
            "passwordComplexity",
            "passwordLeastLength",
            "passwordValidDays",
            "passwordValidWarnBeforeDays",
            "priority",
            "subjects",
            "userScope",
            "weakPasswordCheck",
        ],
    ),
    ("/setting/security/password_policy/sort", &["ids"]),
    ("/setting/administrator/create", &["roleIds", "userId"]),
    (
        "/setting/administrator/update",
        &["avatar", "email", "fullName", "id", "phone", "remark"],
    ),
    ("/setting/administrator/reset_password", &["id", "password"]),
    (
        "/setting/administrator/role/create",
        &["code", "description", "name", "permissionCodes"],
    ),
    (
        "/setting/administrator/role/update/{id}",
        &["description", "name", "permissionCodes"],
    ),
    (
        "/setting/administrator/assign_roles",
        &["roleIds", "userId"],
    ),
    (
        "/setting/message/sms_provider/save",
        &["config", "language", "provider", "templates"],
    ),
    (
        "/setting/mail_template/save_custom/{type}",
        &["content", "sender", "subject"],
    ),
    (
        "/setting/security/defense_policy/save",
        &[
            "autoUnlockTime",
            "contentSecurityPolicy",
            "loginFailureCount",
            "loginFailureDuration",
        ],
    ),
];

fn body_fields(path: &str) -> &'static [&'static str] {
    BODY_FIELDS
        .iter()
        .find(|(route, _)| *route == path)
        .map(|(_, fields)| *fields)
        .unwrap_or(&[])
}

pub fn find_spec(method: &str, matched_path: &str) -> Option<&'static AuditSpec> {
    let suffix = matched_path
        .strip_prefix(API_PREFIX)
        .unwrap_or(matched_path);
    SPECS
        .iter()
        .find(|spec| spec.method == method && spec.path == suffix)
}

fn template_param_names(template: &str) -> Vec<String> {
    template
        .split('/')
        .filter_map(|segment| {
            segment
                .strip_prefix('{')
                .and_then(|rest| rest.strip_suffix('}'))
                .map(str::to_string)
        })
        .collect()
}

fn extract_path_params(template: &str, actual_path: &str) -> HashMap<String, String> {
    let actual_path = actual_path.strip_prefix(API_PREFIX).unwrap_or(actual_path);
    let mut params = HashMap::new();
    for (template_segment, actual_segment) in template.split('/').zip(actual_path.split('/')) {
        if let Some(name) = template_segment
            .strip_prefix('{')
            .and_then(|rest| rest.strip_suffix('}'))
        {
            params.insert(name.to_string(), actual_segment.to_string());
        }
    }
    params
}

fn parse_query(raw_query: Option<&str>) -> HashMap<String, String> {
    let mut values = HashMap::new();
    if let Some(raw) = raw_query {
        for (key, value) in url::form_urlencoded::parse(raw.as_bytes()) {
            values.insert(key.into_owned(), value.into_owned());
        }
    }
    values
}

pub fn build_parameters(
    spec: &AuditSpec,
    path_params: &HashMap<String, String>,
    query: &HashMap<String, String>,
    body: Option<&Value>,
) -> Map<String, Value> {
    let mut parameters = Map::new();
    if let (Some(body_param), Some(body)) = (spec.body_param, body) {
        let mut body_value = body.clone();
        if let Some(object) = body_value.as_object_mut() {
            for field in body_fields(spec.path) {
                if !object.contains_key(*field) {
                    object.insert((*field).to_string(), Value::Null);
                }
            }
            fill_nested_body_fields(spec.path, object);
        }
        parameters.insert(body_param.to_string(), body_value);
    }
    for name in template_param_names(spec.path) {
        if let Some(value) = path_params.get(&name).filter(|value| !value.is_empty()) {
            parameters.insert(name, Value::String(value.clone()));
        }
    }
    for name in spec.query_params {
        if let Some(value) = query.get(*name).filter(|value| !value.is_empty()) {
            if spec.array_query_params.contains(name) {
                let items: Vec<Value> = value
                    .split(',')
                    .map(str::trim)
                    .filter(|item| !item.is_empty())
                    .map(|item| Value::String(item.to_string()))
                    .collect();
                parameters.insert((*name).to_string(), Value::Array(items));
            } else {
                parameters.insert((*name).to_string(), Value::String(value.clone()));
            }
        }
    }
    parameters
}

const NESTED_BODY_FIELDS: &[(&str, &str, &[&str])] = &[
    (
        "/user/create",
        "passwordInitializeConfig",
        &["enableNotice", "noticeChannels"],
    ),
    (
        "/user/reset_password",
        "passwordResetConfig",
        &["enableNotice", "noticeChannels"],
    ),
];

fn fill_nested_body_fields(path: &str, object: &mut Map<String, Value>) {
    for (route, field, fields) in NESTED_BODY_FIELDS {
        if *route != path {
            continue;
        }
        if let Some(Value::Object(nested)) = object.get_mut(*field) {
            for name in *fields {
                nested.entry((*name).to_string()).or_insert(Value::Null);
            }
        }
    }
}

async fn dynamic_group_event_type(
    pool: &PgPool,
    spec: &AuditSpec,
    path: &HashMap<String, String>,
    body: Option<&Value>,
) -> Option<EventType> {
    match spec.event_type {
        EventType::CreateUserGroup => (value_string(body, "groupType").as_deref().map(str::trim)
            == Some(GROUP_TYPE_DYNAMIC))
        .then_some(EventType::CreateUserDynamicGroup),
        EventType::UpdateUserGroup => {
            let id = value_string(body, "id")?;
            user_group_is_dynamic(pool, &id)
                .await
                .then_some(EventType::UpdateUserDynamicGroup)
        }
        EventType::DeleteUserGroup => {
            let id = path.get("id")?;
            user_group_is_dynamic(pool, id)
                .await
                .then_some(EventType::DeleteUserDynamicGroup)
        }
        _ => None,
    }
}

async fn user_group_is_dynamic(pool: &PgPool, id: &str) -> bool {
    sqlx::query_scalar::<_, String>(
        "SELECT group_type FROM brainid_user_group WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_optional(pool)
    .await
    .ok()
    .flatten()
    .is_some_and(|group_type| group_type == GROUP_TYPE_DYNAMIC)
}

pub async fn audit_middleware(
    State(state): State<AppState>,
    request: Request,
    next: Next,
) -> Response {
    let matched = request
        .extensions()
        .get::<MatchedPath>()
        .map(|path| path.as_str().to_string());
    let method = request.method().as_str().to_string();
    let Some(spec) = matched.as_deref().and_then(|path| find_spec(&method, path)) else {
        return next.run(request).await;
    };
    let mut spec = *spec;
    let system_config_before = if matches!(
        spec.path,
        "/setting/system/save"
            | "/setting/system/restore"
            | "/setting/system/ui"
            | "/setting/system/ui/restore"
    ) {
        brainid_core::system_config::load_system_config(&state.pool)
            .await
            .ok()
    } else {
        None
    };

    let remote_address = request
        .extensions()
        .get::<ConnectInfo<SocketAddr>>()
        .map(|connect| connect.0.ip().to_string());
    let (parts, body) = request.into_parts();
    let (request_body, body_json): (Body, Option<Value>) =
        match brainid_core::request_guard::collect_body_limited(body, MAX_AUDIT_BODY_BYTES).await {
            brainid_core::request_guard::BufferedBody::Within(bytes) => {
                let json = serde_json::from_slice(&bytes).ok();
                (Body::from(bytes), json)
            }
            brainid_core::request_guard::BufferedBody::Overflow(body) => (body, None),
        };
    let path_params = extract_path_params(spec.path, parts.uri.path());
    let query = parse_query(parts.uri.query());
    if let Some(event_type) =
        dynamic_group_event_type(&state.pool, &spec, &path_params, body_json.as_ref()).await
    {
        spec.event_type = event_type;
    }
    let identity = parts.extensions.get::<AdminIdentity>().cloned();
    let user_agent = parts
        .headers
        .get(header::USER_AGENT)
        .and_then(|value| value.to_str().ok());
    let forwarded: Vec<String> = parts
        .headers
        .get_all("x-forwarded-for")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_string)
        .collect();
    let forwarded_refs: Vec<&str> = forwarded.iter().map(String::as_str).collect();
    let ip = resolve_client_ip(&forwarded_refs, remote_address.as_deref());
    let geo_location = geo_location_for_ip(&ip);
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: identity
            .as_ref()
            .map(|identity| identity.session_id.clone()),
        authentication: identity.as_ref().map(|identity| {
            Authentication::user_details(
                identity.user_id.clone().unwrap_or_default(),
                identity.username.clone().unwrap_or_default(),
                UserType::get_user_type(&identity.user_type),
                Some(AuthenticationDetails {
                    authentication_provider_type: identity.auth_type.clone(),
                    user_agent: None,
                    geo_location: geo_location.clone(),
                }),
            )
        }),
        user_agent: Some(parse_user_agent(user_agent)),
        geo_location,
    };
    let current_session_id = identity
        .as_ref()
        .map(|identity| identity.session_id.clone());
    let pre_targets = resolve_targets(
        &state.pool,
        &spec,
        &path_params,
        &query,
        body_json.as_ref(),
        None,
        current_session_id.as_deref(),
    )
    .await;

    let request = Request::from_parts(parts, request_body);
    let response = next.run(request).await;
    let (response_parts, response_body) = response.into_parts();
    let exception = response_parts.extensions.get::<BrainIdException>().cloned();
    let (response_bytes, response_body, response_json): (
        Option<axum::body::Bytes>,
        Body,
        Option<Value>,
    ) = match brainid_core::request_guard::collect_body_limited(response_body, MAX_AUDIT_BODY_BYTES)
        .await
    {
        brainid_core::request_guard::BufferedBody::Within(bytes) => {
            let json = serde_json::from_slice(&bytes).ok();
            (Some(bytes.clone()), Body::from(bytes), json)
        }
        brainid_core::request_guard::BufferedBody::Overflow(body) => (None, body, None),
    };
    let response_success = response_json
        .as_ref()
        .and_then(|value| value.get("success"))
        .and_then(Value::as_bool)
        .unwrap_or_else(|| response_parts.status.is_success());
    let success = response_parts.status.is_success() && response_success;
    let post_targets = resolve_targets(
        &state.pool,
        &spec,
        &path_params,
        &query,
        body_json.as_ref(),
        response_json.as_ref(),
        current_session_id.as_deref(),
    )
    .await;
    let targets = if spec.event_type == EventType::SaveMailTemplate && !pre_targets.is_empty() {
        Vec::new()
    } else if post_targets.is_empty() {
        pre_targets
    } else {
        post_targets
    };
    let targets = if targets.is_empty() || !success {
        None
    } else {
        Some(targets)
    };
    let content_suffix = if success {
        content_suffix(&spec, &targets)
    } else {
        failure_content_suffix(
            &state.pool,
            &spec,
            exception.as_ref(),
            &path_params,
            body_json.as_ref(),
        )
        .await
    };
    let content = match content_suffix {
        Some(suffix) => Some(format!("{}:{suffix}", spec.event_type.name())),
        None => Some(spec.event_type.name().to_string()),
    };
    let result = if success {
        response_bytes
            .as_deref()
            .and_then(|bytes| String::from_utf8(bytes.to_vec()).ok())
    } else {
        match exception.as_ref() {
            Some(error) if error.error_code() == CONSTRAINT_VIOLATION_EXCEPTION => {
                Some(error.description().to_string())
            }
            Some(error) => Some(brainid_audit::failure::brain_id_exception(
                error.error_code(),
                error.description(),
                error.http_status(),
                error.additional_information(),
            )),
            None => response_bytes
                .as_deref()
                .and_then(|bytes| String::from_utf8(bytes.to_vec()).ok()),
        }
    };
    if let Some(before) = system_config_before.as_ref()
        && let Ok(after) = brainid_core::system_config::load_system_config(&state.pool).await
    {
        publish_system_config_audit(
            &state,
            spec.path,
            before,
            &after,
            success,
            result.as_deref(),
            &context,
        );
        return Response::from_parts(response_parts, response_body);
    }
    let parameters = build_parameters(&spec, &path_params, &query, body_json.as_ref());
    state.audit.publish_parameters(
        spec.event_type,
        Some(&parameters),
        content.as_deref(),
        targets,
        result.as_deref(),
        if success {
            EventStatus::Success
        } else {
            EventStatus::Fail
        },
        None,
        &context,
    );
    Response::from_parts(response_parts, response_body)
}

fn system_config_parameters(
    before: &brainid_core::system_config::SystemConfigResult,
    after: &brainid_core::system_config::SystemConfigResult,
) -> Map<String, Value> {
    let mut parameters = Map::new();
    parameters.insert("beforeName".to_string(), Value::String(before.name.clone()));
    parameters.insert("afterName".to_string(), Value::String(after.name.clone()));
    parameters.insert(
        "beforeIconUrl".to_string(),
        Value::String(before.icon_url.clone()),
    );
    parameters.insert(
        "afterIconUrl".to_string(),
        Value::String(after.icon_url.clone()),
    );
    parameters.insert(
        "usingDefaultIcon".to_string(),
        Value::Bool(after.using_default_icon),
    );
    parameters
}

fn system_ui_config_parameters(
    before: &brainid_core::system_config::SystemConfigResult,
    after: &brainid_core::system_config::SystemConfigResult,
) -> Map<String, Value> {
    let mut parameters = Map::new();
    parameters.insert(
        "beforeLoginSubtitle".to_string(),
        Value::String(before.login_subtitle.clone()),
    );
    parameters.insert(
        "afterLoginSubtitle".to_string(),
        Value::String(after.login_subtitle.clone()),
    );
    parameters.insert(
        "beforeLoginBackground".to_string(),
        Value::String(before.login_background.clone()),
    );
    parameters.insert(
        "afterLoginBackground".to_string(),
        Value::String(after.login_background.clone()),
    );
    parameters.insert(
        "beforePrimaryColor".to_string(),
        Value::String(before.primary_color.clone()),
    );
    parameters.insert(
        "afterPrimaryColor".to_string(),
        Value::String(after.primary_color.clone()),
    );
    parameters.insert(
        "beforeFooterText".to_string(),
        Value::String(before.footer_text.clone()),
    );
    parameters.insert(
        "afterFooterText".to_string(),
        Value::String(after.footer_text.clone()),
    );
    parameters.insert(
        "beforeCopyright".to_string(),
        Value::String(before.copyright.clone()),
    );
    parameters.insert(
        "afterCopyright".to_string(),
        Value::String(after.copyright.clone()),
    );
    parameters.insert(
        "beforeThemeMode".to_string(),
        Value::String(before.theme_mode.clone()),
    );
    parameters.insert(
        "afterThemeMode".to_string(),
        Value::String(after.theme_mode.clone()),
    );
    parameters.insert(
        "beforeShowFooter".to_string(),
        Value::Bool(before.show_footer),
    );
    parameters.insert(
        "afterShowFooter".to_string(),
        Value::Bool(after.show_footer),
    );
    parameters
}

fn publish_system_config_audit(
    state: &AppState,
    path: &str,
    before: &brainid_core::system_config::SystemConfigResult,
    after: &brainid_core::system_config::SystemConfigResult,
    success: bool,
    result: Option<&str>,
    context: &AuditPublishContext,
) {
    let status = if success {
        EventStatus::Success
    } else {
        EventStatus::Fail
    };
    let targets = Some(vec![Target::new(
        "system",
        "System configuration",
        TargetType::SystemConfig,
    )]);
    let publish = |event_type: EventType, parameters: &Map<String, Value>| {
        state.audit.publish_parameters(
            event_type,
            Some(parameters),
            Some(event_type.name()),
            targets.clone(),
            result,
            status,
            None,
            context,
        );
    };
    let mut parameters = system_config_parameters(before, after);
    let is_ui_path = matches!(path, "/setting/system/ui" | "/setting/system/ui/restore");
    if is_ui_path {
        parameters.extend(system_ui_config_parameters(before, after));
    }
    if path == "/setting/system/restore" {
        publish(EventType::RestoreSystemDefaults, &parameters);
        return;
    }
    if path == "/setting/system/ui/restore" {
        publish(EventType::RestoreSystemUiConfig, &parameters);
        return;
    }
    if path == "/setting/system/ui" {
        if !success || before.ui_config() != after.ui_config() {
            publish(EventType::UpdateSystemUiConfig, &parameters);
        }
        return;
    }
    if !success {
        publish(EventType::UpdateSystemName, &parameters);
        return;
    }
    if before.name != after.name {
        publish(EventType::UpdateSystemName, &parameters);
    }
    if before.icon_url != after.icon_url || before.using_default_icon != after.using_default_icon {
        publish(EventType::UploadSystemIcon, &parameters);
    }
}

fn content_suffix(spec: &AuditSpec, targets: &Option<Vec<Target>>) -> Option<String> {
    if matches!(
        spec.event_type,
        EventType::UpdateAdministrator
            | EventType::EnableAdministrator
            | EventType::DisableAdministrator
    ) {
        return targets
            .as_ref()
            .and_then(|targets| targets.first())
            .and_then(|target| target.name.clone())
            .filter(|name| !name.is_empty());
    }
    None
}

async fn failure_content_suffix(
    pool: &PgPool,
    spec: &AuditSpec,
    exception: Option<&BrainIdException>,
    path: &HashMap<String, String>,
    body: Option<&Value>,
) -> Option<String> {
    let exception = exception?;
    let description = exception.description();
    let message_is = |key: &str| description == Messages::get0(key);
    let common_failed = || Messages::get0("error.mgt.common.operation_failed");
    match spec.event_type {
        EventType::DeleteUserGroup => {
            if message_is("error.mgt.user_group.delete_failed_not_found")
                || message_is("error.mgt.user_group.delete_contains_users")
            {
                return Some(description.to_string());
            }
        }
        EventType::DeleteUserDynamicGroup => {
            if message_is("error.mgt.user_group.delete_failed_not_found")
                || message_is("error.mgt.user_group.delete_contains_users")
            {
                return Some(description.to_string());
            }
        }
        EventType::AddUserGroupMember | EventType::RemoveUserGroupMember => {
            if message_is("error.mgt.user_group.operation_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::ModifyUserPassword => {
            if message_is("error.mgt.user.operation_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::EnableUser | EventType::DisableUser => {
            if message_is("error.mgt.user.operation_failed_not_found") {
                return Some(description.to_string());
            }
            if description == common_failed() {
                return Some(Messages::get0(
                    "error.mgt.user.operation_failed_administrator",
                ));
            }
        }
        EventType::DeleteUser => {
            if message_is("error.mgt.user.delete_failed_not_found") {
                return Some(description.to_string());
            }
            if description == common_failed() {
                return Some(Messages::get0("error.mgt.user.delete_failed_administrator"));
            }
        }
        EventType::AppCancelAccessPolicy => {
            if message_is("error.mgt.app_access_policy.delete_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::EnableAppAccessPolicy => {
            if message_is("error.mgt.app_access_policy.enable_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DisableAppAccessPolicy => {
            if message_is("error.mgt.app_access_policy.disable_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DeleteAppAccount => {
            if message_is("error.mgt.app_account.delete_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::ApproveAppAccessRequest | EventType::RejectAppAccessRequest => {
            if message_is("error.mgt.app_access_request.not_found")
                || message_is("error.mgt.app_access_request.not_pending")
            {
                return Some(description.to_string());
            }
        }
        EventType::UpdateAppGroup
        | EventType::DeleteAppGroup
        | EventType::RemoveAppGroupAssociation => {
            if message_is("error.mgt.app_group.operation_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::UpdateApp
        | EventType::DeleteApp
        | EventType::EnableApp
        | EventType::DisableApp => {
            if spec.path == "/app/save/config" {
                if exception.error_code() == "app_not_exist" {
                    let app_id = value_string(body, "id")?;
                    return Some(Messages::get(
                        "log.application.config.save_failed",
                        &[app_id],
                    ));
                }
            } else if message_is("error.mgt.app.operation_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DeleteUserIdpBind => {
            if message_is("error.mgt.user_idp_bind.unbind_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DeletePosition => {
            if message_is("error.mgt.position.not_found")
                || message_is("error.mgt.position.delete_contains_users")
            {
                return Some(description.to_string());
            }
        }
        EventType::AddPositionMember | EventType::RemovePositionMember => {
            if message_is("error.mgt.position.not_found")
                || message_is("error.mgt.position.member_not_found")
            {
                return Some(description.to_string());
            }
        }
        EventType::CreateCustomField => {
            if message_is("error.mgt.custom_field.key_exists") {
                return Some(description.to_string());
            }
        }
        EventType::UpdateCustomField
        | EventType::DeleteCustomField
        | EventType::EnableCustomField
        | EventType::DisableCustomField => {
            if message_is("error.mgt.custom_field.not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DeleteIdp | EventType::EnableIdp | EventType::DisableIdp => {
            if message_is("error.mgt.identity_provider.delete_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::EnableIdentityResource
        | EventType::DisableIdentityResource
        | EventType::DeleteIdentityResource => {
            if message_is("error.mgt.identity_source.operation_failed_not_found") {
                return Some(description.to_string());
            }
        }
        EventType::DeleteAdministrator if description == common_failed() => {
            let id = path.get("id")?;
            return match administrator_username(pool, id).await {
                None => Some(Messages::get0(
                    "error.mgt.administrator.delete_failed_not_found",
                )),
                Some(username) if username.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME) => Some(
                    Messages::get0("error.mgt.administrator.default_delete_forbidden"),
                ),
                Some(_) => None,
            };
        }
        EventType::EnableAdministrator | EventType::DisableAdministrator
            if description == common_failed() =>
        {
            let id = path.get("id")?;
            if administrator_username(pool, id).await.is_some() {
                return None;
            }
            let status = if matches!(spec.event_type, EventType::EnableAdministrator) {
                Messages::get0("display.user_status.enabled")
            } else {
                Messages::get0("display.user_status.disabled")
            };
            return Some(Messages::get(
                "error.mgt.administrator.status_update_failed_not_found",
                &[status],
            ));
        }
        _ => {}
    }
    None
}

async fn administrator_username(pool: &PgPool, id: &str) -> Option<String> {
    sqlx::query_scalar::<_, Option<String>>(
        "SELECT username_ FROM brainid_user WHERE id_ = $1 AND user_type = 'admin' AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(id)
    .fetch_optional(pool)
    .await
    .ok()
    .flatten()
    .flatten()
}

fn value_string(value: Option<&Value>, key: &str) -> Option<String> {
    value
        .and_then(|value| value.get(key))
        .and_then(Value::as_str)
        .map(str::to_string)
}

fn response_result_id(response: Option<&Value>) -> Option<String> {
    let result = response?.get("result")?;
    if let Some(value) = result.as_str() {
        return Some(value.to_string());
    }
    result.get("id").and_then(Value::as_str).map(str::to_string)
}

async fn query_name(pool: &PgPool, sql: &str, id: &str) -> Option<String> {
    sqlx::query_scalar::<_, Option<String>>(sql)
        .bind(id)
        .fetch_optional(pool)
        .await
        .ok()
        .flatten()
        .flatten()
}

fn target(id: impl Into<String>, name: impl Into<String>, kind: TargetType) -> Target {
    Target::new(id, name, kind)
}

#[allow(clippy::too_many_arguments)]
async fn resolve_targets(
    pool: &PgPool,
    spec: &AuditSpec,
    path: &HashMap<String, String>,
    query: &HashMap<String, String>,
    body: Option<&Value>,
    response: Option<&Value>,
    current_session_id: Option<&str>,
) -> Vec<Target> {
    let path_id = || path.get("id").cloned();
    match spec.event_type {
        EventType::SavePasswordPolicy
            if spec.path == "/setting/security/password_policy/create" =>
        {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_password_policies WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::PasswordPolicy)]
        }
        EventType::UpdatePasswordPolicy => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_password_policies WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::PasswordPolicy)]
        }
        EventType::DeletePasswordPolicy
        | EventType::EnablePasswordPolicy
        | EventType::DisablePasswordPolicy => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_password_policies WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::PasswordPolicy)]
        }
        EventType::SortPasswordPolicy => {
            let ids: Vec<String> = body
                .and_then(|body| body.get("ids"))
                .and_then(Value::as_array)
                .map(|values| {
                    values
                        .iter()
                        .filter_map(Value::as_str)
                        .map(str::to_string)
                        .collect()
                })
                .unwrap_or_default();
            let mut targets = Vec::new();
            for id in ids {
                let name = query_name(
                    pool,
                    "SELECT name_ FROM brainid_password_policies WHERE id_ = $1",
                    &id,
                )
                .await
                .unwrap_or_default();
                targets.push(target(id, name, TargetType::PasswordPolicy));
            }
            targets
        }
        EventType::CreateAuthenticationPolicy => {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_authentication_policies WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::AuthenticationPolicy)]
        }
        EventType::UpdateAuthenticationPolicy => {
            let Some(id) = value_string(body, "id").or_else(path_id) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_authentication_policies WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::AuthenticationPolicy)]
        }
        EventType::DeleteAuthenticationPolicy
        | EventType::EnableAuthenticationPolicy
        | EventType::DisableAuthenticationPolicy => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_authentication_policies WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::AuthenticationPolicy)]
        }
        EventType::AddIdp => {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_identity_provider WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::IdentityProvider)]
        }
        EventType::UpdateIdp => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_identity_provider WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::IdentityProvider)]
        }
        EventType::EnableIdp | EventType::DisableIdp | EventType::DeleteIdp => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_identity_provider WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::IdentityProvider)]
        }
        EventType::CreateOrg => {
            let Some(name) = value_string(body, "name") else {
                return Vec::new();
            };
            let Some(parent_id) = value_string(body, "parentId") else {
                return Vec::new();
            };
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_organization WHERE name_ = $1 AND parent_id = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&name)
            .bind(&parent_id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            match id {
                Some(id) => vec![target(id, name, TargetType::Organization)],
                None => Vec::new(),
            }
        }
        EventType::UpdateOrg => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_organization WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::Organization)]
        }
        EventType::DeleteOrg => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_organization WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Organization)]
        }
        EventType::MoveOrganization => {
            let Some(id) = query.get("id").cloned() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_organization WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Organization)]
        }
        EventType::CreateUser => {
            let Some(username) = value_string(body, "username") else {
                return Vec::new();
            };
            let Some((id, actual_username)): Option<(String, String)> = sqlx::query_as(
                "SELECT id_, username_ FROM brainid_user WHERE username_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&username)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten()
            else {
                return Vec::new();
            };
            let detail_id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_user_detail WHERE user_id = $1 ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let mut targets = vec![target(
                id.clone(),
                actual_username.clone(),
                TargetType::User,
            )];
            if let Some(detail_id) = detail_id {
                targets.push(target(detail_id, actual_username, TargetType::UserDetail));
            }
            targets
        }
        EventType::UpdateUser => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            user_with_detail_targets(pool, &id).await
        }
        EventType::EnableUser | EventType::DisableUser => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::User)]
        }
        EventType::ModifyUserPassword => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::User)]
        }
        EventType::MergeUser => {
            let mut targets = Vec::new();
            for key in ["targetUserId", "sourceUserId"] {
                if let Some(id) = value_string(body, key)
                    && let Some(name) = query_name(
                        pool,
                        "SELECT username_ FROM brainid_user WHERE id_ = $1",
                        &id,
                    )
                    .await
                {
                    targets.push(target(id, name, TargetType::User));
                }
            }
            targets
        }
        EventType::AddUserGroupMember | EventType::RemoveUserGroupMember => {
            let Some(group_id) = path_id() else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(raw) = query.get("userIds") {
                for user_id in raw
                    .split(',')
                    .map(str::trim)
                    .filter(|value| !value.is_empty())
                {
                    if let Some(full_name) = query_name(
                        pool,
                        "SELECT COALESCE(full_name, username_) FROM brainid_user WHERE id_ = $1",
                        user_id,
                    )
                    .await
                    {
                        targets.push(target(user_id.to_string(), full_name, TargetType::User));
                    }
                }
            }
            let group_name = query_name(
                pool,
                "SELECT name_ FROM brainid_user_group WHERE id_ = $1",
                &group_id,
            )
            .await
            .unwrap_or_default();
            targets.push(target(group_id, group_name, TargetType::UserGroup));
            targets
        }
        EventType::CreateUserGroup | EventType::CreateUserDynamicGroup => {
            let Some(name) = value_string(body, "name") else {
                return Vec::new();
            };
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_user_group WHERE name_ = $1 ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&name)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            id.map(|id| vec![target(id, name, TargetType::UserGroup)])
                .unwrap_or_default()
        }
        EventType::CreatePosition => {
            let Some(code) = value_string(body, "code") else {
                return Vec::new();
            };
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_position WHERE code_ = $1 ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&code)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let name = value_string(body, "name").unwrap_or_default();
            id.map(|id| vec![target(id, name, TargetType::Position)])
                .unwrap_or_default()
        }
        EventType::UpdatePosition => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_position WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::Position)]
        }
        EventType::DeletePosition | EventType::EnablePosition | EventType::DisablePosition => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_position WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Position)]
        }
        EventType::AddPositionMember | EventType::RemovePositionMember => {
            let Some(position_id) = path_id() else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(raw) = query.get("userIds") {
                for user_id in raw
                    .split(',')
                    .map(str::trim)
                    .filter(|value| !value.is_empty())
                {
                    if let Some(full_name) = query_name(
                        pool,
                        "SELECT COALESCE(full_name, username_) FROM brainid_user WHERE id_ = $1",
                        user_id,
                    )
                    .await
                    {
                        targets.push(target(user_id.to_string(), full_name, TargetType::User));
                    }
                }
            }
            let position_name = query_name(
                pool,
                "SELECT name_ FROM brainid_position WHERE id_ = $1",
                &position_id,
            )
            .await
            .unwrap_or_default();
            targets.push(target(position_id, position_name, TargetType::Position));
            targets
        }
        EventType::CreateCustomField => {
            let Some(key) = value_string(body, "key") else {
                return Vec::new();
            };
            let scope = value_string(body, "scope").unwrap_or_default();
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_custom_field WHERE scope = $1 AND field_key = $2 ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&scope)
            .bind(&key)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let label = value_string(body, "label").unwrap_or_default();
            id.map(|id| vec![target(id, label, TargetType::CustomField)])
                .unwrap_or_default()
        }
        EventType::UpdateCustomField => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let label = value_string(body, "label")
                .or(query_name(
                    pool,
                    "SELECT label_ FROM brainid_custom_field WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, label, TargetType::CustomField)]
        }
        EventType::DeleteCustomField
        | EventType::EnableCustomField
        | EventType::DisableCustomField => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let label = query_name(
                pool,
                "SELECT label_ FROM brainid_custom_field WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, label, TargetType::CustomField)]
        }
        EventType::UpdateUserGroup
        | EventType::UpdateUserDynamicGroup
        | EventType::UpdateUserDynamicGroupFilterRule => {
            let Some(id) = value_string(body, "id").or_else(path_id) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_user_group WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::UserGroup)]
        }
        EventType::DeleteUserGroup | EventType::DeleteUserDynamicGroup => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_user_group WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::UserGroup)]
        }
        EventType::AddApp => {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(pool, "SELECT name_ FROM brainid_app WHERE id_ = $1", &id).await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::Application)]
        }
        EventType::UpdateApp => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = if spec.path == "/app/save/config" {
                String::new()
            } else {
                value_string(body, "name")
                    .or(query_name(pool, "SELECT name_ FROM brainid_app WHERE id_ = $1", &id).await)
                    .unwrap_or_default()
            };
            vec![target(id, name, TargetType::Application)]
        }
        EventType::SaveAppConfig => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            vec![target(id, String::new(), TargetType::Application)]
        }
        EventType::DeleteApp | EventType::EnableApp | EventType::DisableApp => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(pool, "SELECT name_ FROM brainid_app WHERE id_ = $1", &id)
                .await
                .unwrap_or_default();
            vec![target(id, name, TargetType::Application)]
        }
        EventType::AppAuthorization => {
            let Some(app_id) = value_string(body, "appId") else {
                return Vec::new();
            };
            let app_name = query_name(
                pool,
                "SELECT name_ FROM brainid_app WHERE id_ = $1",
                &app_id,
            )
            .await
            .unwrap_or_default();
            let subject_type = value_string(body, "subjectType").unwrap_or_default();
            let subject_ids: Vec<String> = body
                .and_then(|body| body.get("subjectIds"))
                .and_then(Value::as_array)
                .map(|values| {
                    values
                        .iter()
                        .filter_map(Value::as_str)
                        .map(str::to_string)
                        .collect()
                })
                .unwrap_or_default();
            let mut targets = Vec::new();
            for subject_id in subject_ids {
                targets.push(target(
                    app_id.clone(),
                    app_name.clone(),
                    TargetType::Application,
                ));
                if let Some(subject) = subject_target(pool, &subject_type, &subject_id).await {
                    targets.push(subject);
                }
            }
            targets
        }
        EventType::AppCancelAccessPolicy
        | EventType::EnableAppAccessPolicy
        | EventType::DisableAppAccessPolicy => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            app_access_policy_targets(pool, &id).await
        }
        EventType::ApproveAppAccessRequest | EventType::RejectAppAccessRequest => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let row: Option<(Option<String>, Option<String>)> = sqlx::query_as(
                "SELECT app_id, user_id FROM brainid_app_access_request WHERE id_ = $1",
            )
            .bind(&id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let Some((Some(app_id), Some(user_id))) = row else {
                return Vec::new();
            };
            app_and_user_targets(pool, &app_id, &user_id).await
        }
        EventType::AddAppAccount => {
            let Some(app_id) = value_string(body, "appId") else {
                return Vec::new();
            };
            let Some(user_id) = value_string(body, "userId") else {
                return Vec::new();
            };
            app_and_user_targets(pool, &app_id, &user_id).await
        }
        EventType::DeleteAppAccount | EventType::UpdateDefaultAppAccount => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let row: Option<(Option<String>, Option<String>)> =
                sqlx::query_as("SELECT app_id, user_id FROM brainid_app_account WHERE id_ = $1")
                    .bind(&id)
                    .fetch_optional(pool)
                    .await
                    .ok()
                    .flatten();
            let Some((Some(app_id), Some(user_id))) = row else {
                return Vec::new();
            };
            app_and_user_targets(pool, &app_id, &user_id).await
        }
        EventType::AddAppGroup => {
            let Some(name) = value_string(body, "name") else {
                return Vec::new();
            };
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_app_group WHERE name_ = $1 ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&name)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            id.map(|id| vec![target(id, name, TargetType::AppGroup)])
                .unwrap_or_default()
        }
        EventType::UpdateAppGroup => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_app_group WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::AppGroup)]
        }
        EventType::DeleteAppGroup => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_app_group WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::AppGroup)]
        }
        EventType::RemoveAppGroupAssociation => {
            let Some(group_id) = path_id() else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(raw) = query.get("appIds") {
                for app_id in raw
                    .split(',')
                    .map(str::trim)
                    .filter(|value| !value.is_empty())
                {
                    targets.push(target(
                        app_id.to_string(),
                        String::new(),
                        TargetType::Application,
                    ));
                }
            }
            targets.push(target(group_id, String::new(), TargetType::AppGroup));
            targets
        }
        EventType::DeleteUserIdpBind => {
            let Some(id) = query.get("id").cloned() else {
                return Vec::new();
            };
            let row: Option<DeleteUserIdpBindRow> = sqlx::query_as(
                "SELECT b.user_id, u.username_, b.idp_id, i.name_ FROM brainid_user_idp_bind b LEFT JOIN brainid_user u ON u.id_ = b.user_id LEFT JOIN brainid_identity_provider i ON i.id_ = b.idp_id WHERE b.id_ = $1",
            )
            .bind(&id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let Some((user_id, username, idp_id, idp_name)) = row else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(user_id) = user_id {
                targets.push(target(
                    user_id,
                    username.unwrap_or_default(),
                    TargetType::User,
                ));
            }
            if let Some(idp_id) = idp_id {
                targets.push(target(
                    idp_id,
                    idp_name.unwrap_or_default(),
                    TargetType::IdentityProvider,
                ));
            }
            targets
        }
        EventType::CreateIdentityResource => {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_identity_source WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::IdentitySource)]
        }
        EventType::UpdateIdentityResource => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_identity_source WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::IdentitySource)]
        }
        EventType::EnableIdentityResource
        | EventType::DisableIdentityResource
        | EventType::DeleteIdentityResource
        | EventType::IdentityResourceSync => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_identity_source WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::IdentitySource)]
        }
        EventType::UpdateAdministratorRole
        | EventType::EnableAdministratorRole
        | EventType::DisableAdministratorRole => {
            let Some(id) = path_id().or_else(|| value_string(body, "id")) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_admin_roles WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::Role)]
        }
        EventType::AddAdministratorRole => {
            let Some(id) = response_result_id(response) else {
                return Vec::new();
            };
            let name = value_string(body, "name")
                .or(query_name(
                    pool,
                    "SELECT name_ FROM brainid_admin_roles WHERE id_ = $1",
                    &id,
                )
                .await)
                .unwrap_or_default();
            vec![target(id, name, TargetType::Role)]
        }
        EventType::DeleteAdministratorRole => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let Some(name) = query_name(
                pool,
                "SELECT name_ FROM brainid_admin_roles WHERE id_ = $1",
                &id,
            )
            .await
            else {
                return Vec::new();
            };
            vec![target(id, name, TargetType::Role)]
        }
        EventType::AssignAdministratorRoles => {
            let Some(id) = value_string(body, "userId") else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT COALESCE(full_name, username_) FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Administrator)]
        }
        EventType::AddAdministrator => {
            let Some(id) = value_string(body, "userId") else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Administrator)]
        }
        EventType::UpdateAdministrator => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Administrator)]
        }
        EventType::DeleteAdministrator
        | EventType::EnableAdministrator
        | EventType::DisableAdministrator => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Administrator)]
        }
        EventType::ResetAdministratorPassword => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![target(id, name, TargetType::Administrator)]
        }
        EventType::SaveMailTemplate => {
            let Some(mail_type) = path.get("type").cloned() else {
                return Vec::new();
            };
            let row: Option<(String, Option<String>)> = sqlx::query_as(
                "SELECT id_, template_name FROM brainid_mail_template WHERE type_ = $1 LIMIT 1",
            )
            .bind(&mail_type)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let name = brainid_communal::enums::MailType::from_code(&mail_type)
                .map(|value| value.name())
                .unwrap_or_default();
            row.map(|(id, _)| vec![target(id, name, TargetType::MailTemplate)])
                .unwrap_or_default()
        }
        EventType::DownLineSession => {
            let mut targets = Vec::new();
            if let Some(raw) = query.get("sessionIds") {
                targets.extend(
                    raw.split(',')
                        .map(str::trim)
                        .filter(|id| !id.is_empty() && Some(*id) != current_session_id)
                        .map(|id| target(id.to_string(), String::new(), TargetType::Session)),
                );
            }
            if let Some(raw) = query.get("deviceId").or_else(|| query.get("deviceIds")) {
                let name = query.get("username").cloned().unwrap_or_default();
                targets.extend(
                    raw.split(',')
                        .map(str::trim)
                        .filter(|id| !id.is_empty())
                        .map(|id| target(id.to_string(), name.clone(), TargetType::Session)),
                );
            }
            if targets.is_empty()
                && let Some(user_id) = query.get("userId").filter(|value| !value.trim().is_empty())
            {
                let name = query_name(
                    pool,
                    "SELECT username_ FROM brainid_user WHERE id_ = $1",
                    user_id,
                )
                .await
                .unwrap_or_default();
                targets.push(target(user_id.clone(), name, TargetType::Session));
            }
            if targets.is_empty()
                && let Some(username) = query
                    .get("username")
                    .map(|value| value.trim())
                    .filter(|value| !value.is_empty())
            {
                let user_id = sqlx::query_scalar::<_, String>(
                    "SELECT id_ FROM brainid_user WHERE username_ = $1 ORDER BY CASE WHEN COALESCE(is_deleted, false) = false THEN 0 ELSE 1 END, create_time DESC LIMIT 1",
                )
                .bind(username)
                .fetch_optional(pool)
                .await
                .ok()
                .flatten()
                .unwrap_or_else(|| username.to_string());
                targets.push(target(user_id, username, TargetType::Session));
            }
            targets
        }
        _ => Vec::new(),
    }
}

async fn user_with_detail_targets(pool: &PgPool, id: &str) -> Vec<Target> {
    let Some(username) = query_name(
        pool,
        "SELECT username_ FROM brainid_user WHERE id_ = $1",
        id,
    )
    .await
    else {
        return Vec::new();
    };
    let detail_id = sqlx::query_scalar::<_, String>(
        "SELECT id_ FROM brainid_user_detail WHERE user_id = $1 ORDER BY create_time DESC LIMIT 1",
    )
    .bind(id)
    .fetch_optional(pool)
    .await
    .ok()
    .flatten();
    let mut targets = vec![target(id.to_string(), username.clone(), TargetType::User)];
    if let Some(detail_id) = detail_id {
        targets.push(target(detail_id, username, TargetType::UserDetail));
    }
    targets
}

async fn subject_target(pool: &PgPool, subject_type: &str, subject_id: &str) -> Option<Target> {
    match subject_type {
        "USER" => {
            let name = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                subject_id,
            )
            .await?;
            Some(target(subject_id.to_string(), name, TargetType::User))
        }
        "USER_GROUP" => {
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_user_group WHERE id_ = $1",
                subject_id,
            )
            .await?;
            Some(target(subject_id.to_string(), name, TargetType::UserGroup))
        }
        "ORGANIZATION" => {
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_organization WHERE id_ = $1",
                subject_id,
            )
            .await?;
            Some(target(
                subject_id.to_string(),
                name,
                TargetType::Organization,
            ))
        }
        "POSITION" => {
            let name = query_name(
                pool,
                "SELECT name_ FROM brainid_position WHERE id_ = $1",
                subject_id,
            )
            .await?;
            Some(target(subject_id.to_string(), name, TargetType::Position))
        }
        _ => None,
    }
}

async fn app_access_policy_targets(pool: &PgPool, policy_id: &str) -> Vec<Target> {
    let row: Option<(Option<String>, Option<String>, Option<String>)> = sqlx::query_as(
        "SELECT app_id, subject_type, subject_id FROM brainid_app_access_policy WHERE id_ = $1",
    )
    .bind(policy_id)
    .fetch_optional(pool)
    .await
    .ok()
    .flatten();
    let Some((Some(app_id), subject_type, subject_id)) = row else {
        return Vec::new();
    };
    let app_name = query_name(
        pool,
        "SELECT name_ FROM brainid_app WHERE id_ = $1",
        &app_id,
    )
    .await
    .unwrap_or_default();
    let mut targets = vec![target(app_id, app_name, TargetType::Application)];
    if let (Some(subject_type), Some(subject_id)) = (subject_type, subject_id)
        && let Some(subject) = subject_target(pool, &subject_type, &subject_id).await
    {
        targets.push(subject);
    }
    targets
}

async fn app_and_user_targets(pool: &PgPool, app_id: &str, user_id: &str) -> Vec<Target> {
    let mut targets = Vec::new();
    if let Some(name) =
        query_name(pool, "SELECT name_ FROM brainid_app WHERE id_ = $1", app_id).await
    {
        targets.push(target(app_id.to_string(), name, TargetType::Application));
    }
    if let Some(username) = query_name(
        pool,
        "SELECT username_ FROM brainid_user WHERE id_ = $1",
        user_id,
    )
    .await
    {
        targets.push(target(user_id.to_string(), username, TargetType::User));
    }
    targets
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn system_config_audit_parameters_include_before_and_after() {
        let before = brainid_core::system_config::build_system_config(Some("BrainID"), None);
        let after = brainid_core::system_config::build_system_config(
            Some("Acme"),
            Some(r#"{"contentType":"image/png","size":8,"version":"v2"}"#),
        );
        let parameters = system_config_parameters(&before, &after);
        assert_eq!(parameters["beforeName"], "BrainID");
        assert_eq!(parameters["afterName"], "Acme");
        assert_eq!(parameters["beforeIconUrl"], "/ui-assets/BrainID.svg");
        assert_eq!(
            parameters["afterIconUrl"],
            "/apis/brainid.tolim.cn/v1/system/icon?v=v2"
        );
        assert_eq!(parameters["usingDefaultIcon"], false);
    }

    #[test]
    fn system_ui_config_audit_parameters_include_ui_before_and_after() {
        let before = brainid_core::system_config::build_system_config(Some("BrainID"), None);
        let mut ui = before.ui_config();
        ui.login_subtitle = "Acme Portal".to_string();
        ui.login_background = "ocean".to_string();
        ui.primary_color = "#1677ff".to_string();
        ui.show_footer = false;
        let after =
            brainid_core::system_config::build_system_config_with_ui(Some("BrainID"), None, ui);
        let parameters = system_ui_config_parameters(&before, &after);
        assert_eq!(
            parameters["beforeLoginSubtitle"],
            "一个身份，连接每一次访问"
        );
        assert_eq!(parameters["afterLoginSubtitle"], "Acme Portal");
        assert_eq!(parameters["beforeLoginBackground"], "default");
        assert_eq!(parameters["afterLoginBackground"], "ocean");
        assert_eq!(parameters["beforePrimaryColor"], "#ff7f16");
        assert_eq!(parameters["afterPrimaryColor"], "#1677ff");
        assert_eq!(parameters["beforeShowFooter"], true);
        assert_eq!(parameters["afterShowFooter"], false);
    }

    #[test]
    fn every_legacy_audit_route_has_a_spec() {
        assert_eq!(SPECS.len(), 117);
        assert_eq!(
            find_spec("POST", "/apis/brainid.tolim.cn/v1/setting/system/save")
                .map(|spec| spec.event_type),
            Some(EventType::UpdateSystemName)
        );
        assert_eq!(
            find_spec("POST", "/apis/brainid.tolim.cn/v1/setting/system/restore")
                .map(|spec| spec.event_type),
            Some(EventType::RestoreSystemDefaults)
        );
        assert_eq!(
            find_spec("POST", "/apis/brainid.tolim.cn/v1/setting/system/ui")
                .map(|spec| spec.event_type),
            Some(EventType::UpdateSystemUiConfig)
        );
        assert_eq!(
            find_spec(
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/system/ui/restore"
            )
            .map(|spec| spec.event_type),
            Some(EventType::RestoreSystemUiConfig)
        );
        assert_eq!(
            find_spec("POST", "/apis/brainid.tolim.cn/v1/user/create").map(|spec| spec.event_type),
            Some(EventType::CreateUser)
        );
        assert!(find_spec("GET", "/apis/brainid.tolim.cn/v1/user/create").is_none());
        assert!(find_spec("POST", "/apis/brainid.tolim.cn/v1/user/list").is_none());
        assert_eq!(
            find_spec(
                "POST",
                "/apis/brainid.tolim.cn/v1/user_group/exception/add/{id}"
            )
            .map(|spec| spec.event_type),
            Some(EventType::UpdateUserDynamicGroup)
        );
        assert_eq!(
            find_spec(
                "DELETE",
                "/apis/brainid.tolim.cn/v1/user_group/exception/remove/{id}"
            )
            .map(|spec| spec.event_type),
            Some(EventType::UpdateUserDynamicGroup)
        );
    }

    #[test]
    fn position_and_custom_field_routes_have_audit_specs() {
        let cases = [
            ("POST", "/position/create", EventType::CreatePosition),
            ("PUT", "/position/update", EventType::UpdatePosition),
            ("DELETE", "/position/delete/{id}", EventType::DeletePosition),
            ("PUT", "/position/enable/{id}", EventType::EnablePosition),
            ("PUT", "/position/disable/{id}", EventType::DisablePosition),
            (
                "POST",
                "/position/add_member/{id}",
                EventType::AddPositionMember,
            ),
            (
                "DELETE",
                "/position/remove_member/{id}",
                EventType::RemovePositionMember,
            ),
            ("POST", "/custom_field/create", EventType::CreateCustomField),
            ("PUT", "/custom_field/update", EventType::UpdateCustomField),
            (
                "DELETE",
                "/custom_field/delete/{id}",
                EventType::DeleteCustomField,
            ),
            (
                "PUT",
                "/custom_field/enable/{id}",
                EventType::EnableCustomField,
            ),
            (
                "PUT",
                "/custom_field/disable/{id}",
                EventType::DisableCustomField,
            ),
        ];
        for (method, suffix, expected) in cases {
            let path = format!("{API_PREFIX}{suffix}");
            assert_eq!(
                find_spec(method, &path).map(|spec| spec.event_type),
                Some(expected),
                "{method} {path}"
            );
        }
        let spec = find_spec("POST", &format!("{API_PREFIX}/position/add_member/{{id}}")).unwrap();
        let path = extract_path_params(spec.path, &format!("{API_PREFIX}/position/add_member/p-1"));
        let query = parse_query(Some("userIds=u1,u2"));
        let params = build_parameters(spec, &path, &query, None);
        assert_eq!(params["userIds"], serde_json::json!(["u1", "u2"]));
    }

    #[test]
    fn session_device_removal_uses_the_existing_session_termination_event() {
        let spec = find_spec(
            "DELETE",
            "/apis/brainid.tolim.cn/v1/session/remove_by_device",
        )
        .expect("session device removal spec");
        assert_eq!(spec.event_type, EventType::DownLineSession);
        assert_eq!(
            spec.query_params,
            &["userId", "deviceId", "deviceIds", "username"]
        );
    }

    #[test]
    fn session_remove_all_uses_the_session_termination_event() {
        let spec = find_spec("DELETE", "/apis/brainid.tolim.cn/v1/session/remove_all")
            .expect("session remove all spec");
        assert_eq!(spec.event_type, EventType::DownLineSession);
        assert_eq!(spec.query_params, &["userId", "username"]);
        let query = parse_query(Some("userId=u1&username=alice"));
        let params = build_parameters(spec, &HashMap::new(), &query, None);
        assert_eq!(params["userId"], "u1");
        assert_eq!(params["username"], "alice");
    }

    #[test]
    fn password_policy_routes_have_audit_specs() {
        let cases = [
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/create",
                EventType::SavePasswordPolicy,
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/update/{id}",
                EventType::UpdatePasswordPolicy,
            ),
            (
                "DELETE",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/delete/{id}",
                EventType::DeletePasswordPolicy,
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/enable/{id}",
                EventType::EnablePasswordPolicy,
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/disable/{id}",
                EventType::DisablePasswordPolicy,
            ),
            (
                "POST",
                "/apis/brainid.tolim.cn/v1/setting/security/password_policy/sort",
                EventType::SortPasswordPolicy,
            ),
        ];
        for (method, path, event_type) in cases {
            assert_eq!(
                find_spec(method, path).map(|spec| spec.event_type),
                Some(event_type),
                "{method} {path}"
            );
        }
    }

    #[test]
    fn extracts_path_params_and_builds_parameter_map() {
        let spec = find_spec(
            "PUT",
            "/apis/brainid.tolim.cn/v1/authn/authentication_policy/update/{id}",
        )
        .unwrap();
        assert_eq!(spec.path, "/authn/authentication_policy/update/{id}");
        let path = extract_path_params(
            spec.path,
            "/apis/brainid.tolim.cn/v1/authn/authentication_policy/update/abc",
        );
        assert_eq!(path.get("id").map(String::as_str), Some("abc"));
        let query = parse_query(Some("eventType=a&eventType=b"));
        let body = serde_json::json!({"name": "policy", "id": "abc"});
        let params = build_parameters(spec, &path, &query, Some(&body));
        assert_eq!(params["id"], "abc");
        assert_eq!(params["param"]["name"], "policy");
    }

    #[test]
    fn splits_array_query_parameters_like_legacy() {
        let spec = find_spec(
            "POST",
            "/apis/brainid.tolim.cn/v1/user_group/add_member/{id}",
        )
        .unwrap();
        let path = extract_path_params(
            spec.path,
            "/apis/brainid.tolim.cn/v1/user_group/add_member/group-1",
        );
        let query = parse_query(Some("userIds=u1,u2"));
        let params = build_parameters(spec, &path, &query, None);
        assert_eq!(params["id"], "group-1");
        assert_eq!(params["userIds"], serde_json::json!(["u1", "u2"]));
    }

    #[test]
    fn fills_nested_dto_fields_with_jackson_nulls() {
        let spec = find_spec("POST", "/apis/brainid.tolim.cn/v1/user/create").unwrap();
        let body = serde_json::json!({
            "username": "alice",
            "passwordInitializeConfig": {"noticeChannels": ["MAIL"]}
        });
        let params = build_parameters(spec, &HashMap::new(), &HashMap::new(), Some(&body));
        assert_eq!(
            params["param"]["passwordInitializeConfig"],
            serde_json::json!({"enableNotice": null, "noticeChannels": ["MAIL"]})
        );
        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/user/reset_password").unwrap();
        let body = serde_json::json!({"id": "u1", "password": "x", "passwordResetConfig": {}});
        let params = build_parameters(spec, &HashMap::new(), &HashMap::new(), Some(&body));
        assert_eq!(
            params["param"]["passwordResetConfig"],
            serde_json::json!({"enableNotice": null, "noticeChannels": null})
        );
    }

    #[test]
    fn save_app_config_uses_the_update_app_event_type() {
        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/app/save/config").unwrap();
        assert_eq!(spec.event_type, EventType::UpdateApp);
    }

    #[test]
    fn access_request_review_routes_have_audit_specs_and_fields() {
        for (suffix, expected) in [
            (
                "/app/access_request/approve",
                EventType::ApproveAppAccessRequest,
            ),
            (
                "/app/access_request/reject",
                EventType::RejectAppAccessRequest,
            ),
        ] {
            let path = format!("{API_PREFIX}{suffix}");
            assert_eq!(
                find_spec("PUT", &path).map(|spec| spec.event_type),
                Some(expected)
            );
        }
        let spec = find_spec("PUT", &format!("{API_PREFIX}/app/access_request/approve")).unwrap();
        let params = build_parameters(
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&serde_json::json!({"id": "req-1"})),
        );
        assert_eq!(params["param"]["id"], "req-1");
        assert!(params["param"].get("remark").is_some());
        let spec = find_spec("PUT", &format!("{API_PREFIX}/app/update")).unwrap();
        let params = build_parameters(
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&serde_json::json!({"id": "app-1", "requireAuthConsent": false})),
        );
        assert_eq!(params["param"]["requireAuthConsent"], false);
    }

    #[test]
    fn role_management_routes_have_audit_specs() {
        for (method, suffix, expected) in [
            (
                "POST",
                "/setting/administrator/role/create",
                EventType::AddAdministratorRole,
            ),
            (
                "POST",
                "/setting/administrator/role/update/{id}",
                EventType::UpdateAdministratorRole,
            ),
            (
                "DELETE",
                "/setting/administrator/role/delete/{id}",
                EventType::DeleteAdministratorRole,
            ),
            (
                "POST",
                "/setting/administrator/role/enable/{id}",
                EventType::EnableAdministratorRole,
            ),
            (
                "POST",
                "/setting/administrator/role/disable/{id}",
                EventType::DisableAdministratorRole,
            ),
            (
                "POST",
                "/setting/administrator/assign_roles",
                EventType::AssignAdministratorRoles,
            ),
        ] {
            let path = format!("{API_PREFIX}{suffix}");
            assert_eq!(
                find_spec(method, &path).map(|spec| spec.event_type),
                Some(expected),
                "{method} {path}"
            );
        }
        let spec = find_spec(
            "POST",
            &format!("{API_PREFIX}/setting/administrator/role/create"),
        )
        .unwrap();
        let parameters = build_parameters(
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&serde_json::json!({
                "name": "Auditor",
                "code": "auditor",
                "permissionCodes": ["audit:view"]
            })),
        );
        assert_eq!(parameters["param"]["code"], "auditor");
        assert_eq!(
            parameters["param"]["permissionCodes"],
            serde_json::json!(["audit:view"])
        );
        let spec = find_spec(
            "POST",
            &format!("{API_PREFIX}/setting/administrator/assign_roles"),
        )
        .unwrap();
        let parameters = build_parameters(
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&serde_json::json!({"userId": "u1", "roleIds": ["r1"]})),
        );
        assert_eq!(parameters["param"]["userId"], "u1");
        assert_eq!(parameters["param"]["roleIds"], serde_json::json!(["r1"]));
    }

    #[test]
    fn admin_update_content_includes_the_target_username() {
        let spec = find_spec(
            "PUT",
            "/apis/brainid.tolim.cn/v1/setting/administrator/update",
        )
        .unwrap();
        let targets = Some(vec![target("u1", "parsonbyte", TargetType::Administrator)]);
        assert_eq!(
            content_suffix(spec, &targets).as_deref(),
            Some("parsonbyte")
        );
    }

    #[tokio::test]
    async fn administrator_reset_password_audit_reads_body_and_redacts_password() {
        let spec = find_spec(
            "PUT",
            "/apis/brainid.tolim.cn/v1/setting/administrator/reset_password",
        )
        .unwrap();
        assert_eq!(spec.body_param, Some("param"));
        assert!(spec.query_params.is_empty());
        let body = serde_json::json!({"id": "admin-1", "password": "new-secret"});
        let parameters = build_parameters(spec, &HashMap::new(), &HashMap::new(), Some(&body));
        assert_eq!(parameters["param"]["id"], "admin-1");
        assert_eq!(parameters["param"]["password"], "new-secret");
        let sanitized =
            brainid_audit::event::sanitizer::AuditDataSanitizer::sanitize_parameters(&parameters);
        let sanitized = Value::Object(sanitized).to_string();
        assert!(sanitized.contains("admin-1"));
        assert!(!sanitized.contains("new-secret"));
        let pool = sqlx::postgres::PgPoolOptions::new()
            .acquire_timeout(std::time::Duration::from_millis(50))
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .unwrap();
        let targets = resolve_targets(
            &pool,
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&body),
            None,
            None,
        )
        .await;
        assert_eq!(targets.len(), 1);
        assert_eq!(targets[0].id, "admin-1");
        assert_eq!(targets[0].r#type, TargetType::Administrator);
    }

    #[tokio::test]
    async fn failure_content_suffix_mirrors_the_legacy_set_content_paths() {
        let pool = sqlx::postgres::PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .expect("lazy pool");
        let path = HashMap::new();

        let spec = find_spec("DELETE", "/apis/brainid.tolim.cn/v1/user_group/delete/{id}").unwrap();
        let exception = BrainIdException::new(Messages::get0(
            "error.mgt.user_group.delete_failed_not_found",
        ));
        assert_eq!(
            failure_content_suffix(&pool, spec, Some(&exception), &path, None).await,
            Some(Messages::get0(
                "error.mgt.user_group.delete_failed_not_found"
            ))
        );

        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/user/disable/{id}").unwrap();
        let exception = BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"));
        assert_eq!(
            failure_content_suffix(&pool, spec, Some(&exception), &path, None).await,
            Some(Messages::get0(
                "error.mgt.user.operation_failed_administrator"
            ))
        );

        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/app/save/config").unwrap();
        let body = serde_json::json!({"id": "app-1"});
        let exception = BrainIdException::detailed(
            "app_not_exist",
            Messages::get0("error.application.app.not_found"),
            500,
        );
        assert_eq!(
            failure_content_suffix(&pool, spec, Some(&exception), &path, Some(&body)).await,
            Some(Messages::get(
                "log.application.config.save_failed",
                &["app-1".to_string()]
            ))
        );

        let spec = find_spec(
            "PUT",
            "/apis/brainid.tolim.cn/v1/app/access_request/approve",
        )
        .unwrap();
        for key in [
            "error.mgt.app_access_request.not_found",
            "error.mgt.app_access_request.not_pending",
        ] {
            let exception = BrainIdException::new(Messages::get0(key));
            assert_eq!(
                failure_content_suffix(&pool, spec, Some(&exception), &path, None).await,
                Some(Messages::get0(key))
            );
        }

        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/app/update").unwrap();
        let exception =
            BrainIdException::new(Messages::get0("error.mgt.app.operation_failed_not_found"));
        assert_eq!(
            failure_content_suffix(&pool, spec, Some(&exception), &path, None).await,
            Some(Messages::get0("error.mgt.app.operation_failed_not_found"))
        );

        let spec = find_spec(
            "POST",
            "/apis/brainid.tolim.cn/v1/user_group/add_member/{id}",
        )
        .unwrap();
        let exception = BrainIdException::new(Messages::get0(
            "error.mgt.user_group.operation_failed_not_found",
        ));
        assert_eq!(
            failure_content_suffix(&pool, spec, Some(&exception), &path, None).await,
            Some(Messages::get0(
                "error.mgt.user_group.operation_failed_not_found"
            ))
        );

        assert_eq!(
            failure_content_suffix(&pool, spec, None, &path, None).await,
            None
        );
    }
}
