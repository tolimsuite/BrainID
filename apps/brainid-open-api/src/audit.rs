use std::collections::HashMap;
use std::net::SocketAddr;

use axum::body::Body;
use axum::extract::{ConnectInfo, MatchedPath, Request, State};
use axum::http::header;
use axum::middleware::Next;
use axum::response::Response;
use brainid_audit::entity::{Actor, Target};
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::publish::AuditPublishContext;
use brainid_audit::event::types::EventType;
use brainid_audit::request::{geo_location_for_ip, parse_user_agent, resolve_client_ip};
use brainid_core::web::API_PREFIX;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;
use serde_json::{Map, Value};
use sqlx::PgPool;

use crate::AppState;
use crate::access_context::AuthenticatedApp;

const MAX_AUDIT_BODY_BYTES: usize = 4 * 1024 * 1024;

#[derive(Debug, Clone, Copy)]
pub struct AuditSpec {
    pub method: &'static str,
    pub path: &'static str,
    pub event_type: EventType,
    pub body_param: Option<&'static str>,
}

const fn body_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: Some("param"),
    }
}

const fn path_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: None,
    }
}

pub static SPECS: &[AuditSpec] = &[
    body_spec(
        "POST",
        "/account/app/account/create",
        EventType::AddAppAccount,
    ),
    path_spec(
        "DELETE",
        "/account/app/account/delete/{id}",
        EventType::DeleteAppAccount,
    ),
    body_spec("POST", "/account/organization/create", EventType::CreateOrg),
    body_spec("PUT", "/account/organization/update", EventType::UpdateOrg),
    path_spec(
        "DELETE",
        "/account/organization/delete/{id}",
        EventType::DeleteOrg,
    ),
    body_spec("POST", "/account/user/create", EventType::CreateUser),
    body_spec("PUT", "/account/user/update", EventType::UpdateUser),
    path_spec("DELETE", "/account/user/delete/{id}", EventType::DeleteUser),
    path_spec("PUT", "/account/user/enable/{id}", EventType::EnableUser),
    path_spec("PUT", "/account/user/disable/{id}", EventType::DisableUser),
];

const BODY_FIELDS: &[(&str, &[&str])] = &[
    (
        "/account/app/account/create",
        &["account", "appId", "defaulted", "userId"],
    ),
    (
        "/account/organization/create",
        &[
            "area",
            "code",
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
        "/account/organization/update",
        &["desc", "enabled", "id", "name", "order", "type"],
    ),
    (
        "/account/user/create",
        &[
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
        "/account/user/update",
        &[
            "address",
            "avatar",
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

pub fn build_parameters(
    spec: &AuditSpec,
    path_params: &HashMap<String, String>,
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
    for (name, value) in path_params {
        if !value.is_empty() {
            parameters.insert(name.clone(), Value::String(value.clone()));
        }
    }
    parameters
}

fn fill_nested_body_fields(path: &str, object: &mut Map<String, Value>) {
    if path != "/account/user/create" {
        return;
    }
    if let Some(Value::Object(nested)) = object.get_mut("passwordInitializeConfig") {
        nested
            .entry("enableNotice".to_string())
            .or_insert(Value::Bool(false));
        nested
            .entry("noticeChannels".to_string())
            .or_insert(Value::Null);
    }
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
    let spec = *spec;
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
    let app = parts.extensions.get::<AuthenticatedApp>().cloned();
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
    let context = AuditPublishContext {
        request_id: trace::current(),
        session_id: None,
        authentication: None,
        user_agent: Some(parse_user_agent(user_agent)),
        geo_location: geo_location_for_ip(&ip),
    };
    let actor = app.as_ref().map(|AuthenticatedApp(app)| {
        Actor::new(
            app.client_id.clone().unwrap_or_default(),
            UserType::user(),
            None,
        )
    });
    let pre_targets =
        resolve_targets(&state.pool, &spec, &path_params, body_json.as_ref(), None).await;
    let request = Request::from_parts(parts, request_body);
    let response = next.run(request).await;
    let (response_parts, response_body) = response.into_parts();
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
    let code = response_json
        .as_ref()
        .and_then(|value| value.get("code"))
        .and_then(Value::as_str);
    let success = response_parts.status.is_success() && code == Some("0");
    let post_targets = resolve_targets(
        &state.pool,
        &spec,
        &path_params,
        body_json.as_ref(),
        response_json.as_ref(),
    )
    .await;
    let targets = if post_targets.is_empty() {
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
        None
    } else {
        open_api_failure_content_suffix(&spec, code)
    };
    let content = match content_suffix {
        Some(suffix) => Some(format!("{}:{suffix}", spec.event_type.name())),
        None => Some(spec.event_type.name().to_string()),
    };
    let parameters = build_parameters(&spec, &path_params, body_json.as_ref());
    let result = if success {
        response_bytes
            .as_deref()
            .and_then(|bytes| String::from_utf8(bytes.to_vec()).ok())
    } else {
        let message = response_json
            .as_ref()
            .and_then(|value| value.get("msg"))
            .and_then(Value::as_str)
            .unwrap_or_default();
        Some(brainid_audit::failure::open_api_exception(
            code.unwrap_or_default(),
            message,
        ))
    };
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
        actor.as_ref(),
        &context,
    );
    Response::from_parts(response_parts, response_body)
}

fn open_api_failure_content_suffix(spec: &AuditSpec, code: Option<&str>) -> Option<String> {
    let user_not_exist = crate::status::OpenApiStatus::UserNotExist.code();
    if code != Some(user_not_exist) {
        return None;
    }
    match spec.event_type {
        EventType::EnableUser | EventType::DisableUser => {
            Some("Operation failed: user does not exist".to_string())
        }
        EventType::DeleteUser => Some("Delete failed: user does not exist".to_string()),
        _ => None,
    }
}

fn value_string(value: Option<&Value>, key: &str) -> Option<String> {
    value
        .and_then(|value| value.get(key))
        .and_then(Value::as_str)
        .map(str::to_string)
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

async fn resolve_targets(
    pool: &PgPool,
    spec: &AuditSpec,
    path: &HashMap<String, String>,
    body: Option<&Value>,
    _response: Option<&Value>,
) -> Vec<Target> {
    let path_id = || path.get("id").cloned();
    match spec.event_type {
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
            let mut targets = vec![Target::new(id, actual_username.clone(), TargetType::User)];
            if let Some(detail_id) = detail_id {
                targets.push(Target::new(
                    detail_id,
                    actual_username,
                    TargetType::UserDetail,
                ));
            }
            targets
        }
        EventType::UpdateUser => {
            let Some(id) = value_string(body, "id") else {
                return Vec::new();
            };
            let Some(username) = query_name(
                pool,
                "SELECT username_ FROM brainid_user WHERE id_ = $1",
                &id,
            )
            .await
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
            let mut targets = vec![Target::new(id, username, TargetType::User)];
            if let Some(detail_id) = detail_id {
                targets.push(Target::without_name(detail_id, TargetType::UserDetail));
            }
            targets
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
            vec![Target::new(id, name, TargetType::User)]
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
            id.map(|id| vec![Target::new(id, name, TargetType::Organization)])
                .unwrap_or_default()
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
            vec![Target::new(id, name, TargetType::Organization)]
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
            vec![Target::new(id, name, TargetType::Organization)]
        }
        EventType::AddAppAccount => {
            let Some(app_id) = value_string(body, "appId") else {
                return Vec::new();
            };
            let Some(user_id) = value_string(body, "userId") else {
                return Vec::new();
            };
            let Some(account) = value_string(body, "account") else {
                return Vec::new();
            };
            let id = sqlx::query_scalar::<_, String>(
                "SELECT id_ FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND account_ = $3 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time DESC LIMIT 1",
            )
            .bind(&app_id)
            .bind(&user_id)
            .bind(&account)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            id.map(|id| {
                vec![Target::new(
                    id,
                    String::new(),
                    TargetType::ApplicationAccount,
                )]
            })
            .unwrap_or_default()
        }
        EventType::DeleteAppAccount => {
            let Some(id) = path_id() else {
                return Vec::new();
            };
            let account = query_name(
                pool,
                "SELECT account_ FROM brainid_app_account WHERE id_ = $1",
                &id,
            )
            .await
            .unwrap_or_default();
            vec![Target::new(id, account, TargetType::ApplicationAccount)]
        }
        _ => Vec::new(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_legacy_audit_route_has_an_open_api_spec() {
        assert_eq!(SPECS.len(), 10);
        assert_eq!(
            find_spec("PUT", "/apis/brainid.tolim.cn/v1/account/user/update")
                .map(|spec| spec.event_type),
            Some(EventType::UpdateUser)
        );
        assert!(find_spec("GET", "/apis/brainid.tolim.cn/v1/account/user/list").is_none());
    }

    #[test]
    fn builds_parameter_map_with_body_and_path() {
        let spec = find_spec(
            "DELETE",
            "/apis/brainid.tolim.cn/v1/account/user/delete/{id}",
        )
        .unwrap();
        let path = extract_path_params(
            spec.path,
            "/apis/brainid.tolim.cn/v1/account/user/delete/u1",
        );
        let params = build_parameters(spec, &path, None);
        assert_eq!(params["id"], "u1");
        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/account/user/update").unwrap();
        let body = serde_json::json!({"id": "u1", "fullName": "Alice"});
        let params = build_parameters(spec, &HashMap::new(), Some(&body));
        assert_eq!(params["param"]["id"], "u1");
    }

    #[test]
    fn fills_the_open_api_password_initialize_default_and_nulls() {
        let spec = find_spec("POST", "/apis/brainid.tolim.cn/v1/account/user/create").unwrap();
        let body = serde_json::json!({
            "username": "alice",
            "passwordInitializeConfig": {"noticeChannels": ["MAIL"]}
        });
        let params = build_parameters(spec, &HashMap::new(), Some(&body));
        assert_eq!(
            params["param"]["passwordInitializeConfig"],
            serde_json::json!({"enableNotice": false, "noticeChannels": ["MAIL"]})
        );
        let body = serde_json::json!({
            "username": "alice",
            "passwordInitializeConfig": {"enableNotice": true, "noticeChannels": null}
        });
        let params = build_parameters(spec, &HashMap::new(), Some(&body));
        assert_eq!(
            params["param"]["passwordInitializeConfig"],
            serde_json::json!({"enableNotice": true, "noticeChannels": null})
        );
        let body = serde_json::json!({"username": "alice"});
        let params = build_parameters(spec, &HashMap::new(), Some(&body));
        assert_eq!(params["param"]["passwordInitializeConfig"], Value::Null);
    }

    #[test]
    fn user_not_exist_failures_carry_legacy_content_suffix() {
        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/account/user/disable/{id}").unwrap();
        assert_eq!(
            open_api_failure_content_suffix(spec, Some("20001")).as_deref(),
            Some("Operation failed: user does not exist")
        );
        let spec = find_spec(
            "DELETE",
            "/apis/brainid.tolim.cn/v1/account/user/delete/{id}",
        )
        .unwrap();
        assert_eq!(
            open_api_failure_content_suffix(spec, Some("20001")).as_deref(),
            Some("Delete failed: user does not exist")
        );
        assert_eq!(
            open_api_failure_content_suffix(spec, Some("0")).as_deref(),
            None
        );
    }
}
