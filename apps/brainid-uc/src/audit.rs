use std::collections::HashMap;
use std::net::SocketAddr;

use axum::body::Body;
use axum::extract::{ConnectInfo, MatchedPath, Request, State};
use axum::http::{HeaderMap, header};
use axum::middleware::Next;
use axum::response::Response;
use brainid_audit::entity::{Actor, Target};
use brainid_audit::enums::{EventStatus, TargetType};
use brainid_audit::event::authentication::{Authentication, AuthenticationDetails};
use brainid_audit::event::publish::AuditPublishContext;
use brainid_audit::event::types::EventType;
use brainid_audit::request::{geo_location_for_ip, parse_user_agent, resolve_client_ip};
use brainid_core::security::session_termination::hash_session_id;
use brainid_core::web::API_PREFIX;
use brainid_support::security::userdetails::UserType;
use brainid_support::trace;
use serde_json::{Map, Value};
use sqlx::PgPool;

use crate::AppState;
use crate::session::{self, ParsedAuthentication};

const MAX_AUDIT_BODY_BYTES: usize = 4 * 1024 * 1024;
const SECURITY_CONTEXT_ATTRIBUTE: &str = "BRAINID_SECURITY_CONTEXT";

#[derive(Debug, Clone, Copy)]
pub struct AuditSpec {
    pub method: &'static str,
    pub path: &'static str,
    pub event_type: EventType,
    pub body_param: Option<&'static str>,
    pub query_params: &'static [&'static str],
}

const fn body_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: Some("param"),
        query_params: &[],
    }
}

const fn path_spec(method: &'static str, path: &'static str, event_type: EventType) -> AuditSpec {
    AuditSpec {
        method,
        path,
        event_type,
        body_param: None,
        query_params: &[],
    }
}

pub static SPECS: &[AuditSpec] = &[
    body_spec("POST", "/app/account/create", EventType::AddAppAccount),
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
    path_spec(
        "DELETE",
        "/app/account/delete/{id}",
        EventType::DeleteAppAccount,
    ),
    body_spec(
        "POST",
        "/app/access_request/create",
        EventType::ApplyAppAccessRequest,
    ),
    path_spec(
        "DELETE",
        "/app/access_request/cancel/{id}",
        EventType::CancelAppAccessRequest,
    ),
    AuditSpec {
        method: "DELETE",
        path: "/session/remove",
        event_type: EventType::DownLineSession,
        body_param: None,
        query_params: &["sessionIds", "deviceId", "deviceIds"],
    },
    AuditSpec {
        method: "DELETE",
        path: "/session/device/remove",
        event_type: EventType::DownLineSession,
        body_param: None,
        query_params: &["deviceId", "deviceIds"],
    },
    body_spec(
        "PUT",
        "/account/change_info",
        EventType::ModifyAccountInfoUc,
    ),
    body_spec(
        "POST",
        "/account/prepare_change_password",
        EventType::PrepareModifyPassword,
    ),
    body_spec(
        "PUT",
        "/account/change_password",
        EventType::ModifyUserPasswordUc,
    ),
    body_spec(
        "PUT",
        "/account/reset_password",
        EventType::ModifyUserPasswordUc,
    ),
    body_spec(
        "POST",
        "/account/prepare_change_phone",
        EventType::PrepareModifyPhone,
    ),
    body_spec("PUT", "/account/change_phone", EventType::ModifyUserPhoneUc),
    body_spec(
        "POST",
        "/account/prepare_change_email",
        EventType::PrepareModifyEmail,
    ),
    body_spec("PUT", "/account/change_email", EventType::ModifyUserEmailUc),
    path_spec(
        "DELETE",
        "/account/unbind_idp/{id}",
        EventType::UnbindIdpUser,
    ),
];

const BODY_FIELDS: &[(&str, &[&str])] = &[
    (
        "/app/account/create",
        &["account", "appId", "defaulted", "password"],
    ),
    ("/app/access_request/create", &["appId", "reason"]),
    ("/account/change_info", &["avatar", "fullName", "nickName"]),
    ("/account/prepare_change_password", &["channel"]),
    (
        "/account/change_password",
        &["channel", "newPassword", "verifyCode"],
    ),
    ("/account/reset_password", &["newPassword", "oldPassword"]),
    (
        "/account/prepare_change_phone",
        &["password", "phone", "phoneRegion"],
    ),
    ("/account/change_phone", &["otp", "phone"]),
    ("/account/prepare_change_email", &["email", "password"]),
    ("/account/change_email", &["email", "otp"]),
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
            parameters.insert((*name).to_string(), Value::String(value.clone()));
        }
    }
    parameters
}

fn session_user_type(attributes: &std::collections::BTreeMap<String, Value>) -> String {
    let Some(value) = attributes.get(SECURITY_CONTEXT_ATTRIBUTE) else {
        return UserType::USER_TYPE.to_string();
    };
    let value = match value {
        Value::String(text) => match serde_json::from_str::<Value>(text) {
            Ok(parsed) => parsed,
            Err(_) => return UserType::USER_TYPE.to_string(),
        },
        other => other.clone(),
    };
    let principal = value
        .get("authentication")
        .and_then(|authentication| authentication.get("principal"));
    match principal.and_then(|principal| principal.get("userType")) {
        Some(Value::String(value)) => value.clone(),
        Some(Value::Object(_)) => principal
            .and_then(|principal| principal.get("userType"))
            .and_then(|value| value.get("type"))
            .and_then(Value::as_str)
            .unwrap_or(UserType::USER_TYPE)
            .to_string(),
        _ => UserType::USER_TYPE.to_string(),
    }
}

struct SessionActor {
    id: String,
    username: String,
    user_type: String,
    auth_type: Option<String>,
    session_id: String,
}

fn build_audit_context(
    actor_info: &SessionActor,
    ip: &str,
    user_agent: Option<&str>,
) -> AuditPublishContext {
    let user_type = UserType::get_user_type(&actor_info.user_type);
    let geo_location = geo_location_for_ip(ip);
    AuditPublishContext {
        request_id: trace::current(),
        session_id: Some(hash_session_id(&actor_info.session_id)),
        authentication: Some(Authentication::user_details(
            actor_info.id.clone(),
            actor_info.username.clone(),
            user_type,
            Some(AuthenticationDetails {
                authentication_provider_type: actor_info.auth_type.clone(),
                user_agent: None,
                geo_location: geo_location.clone(),
            }),
        )),
        user_agent: Some(parse_user_agent(user_agent)),
        geo_location,
    }
}

async fn session_actor(state: &AppState, headers: &HeaderMap) -> Option<SessionActor> {
    let session_id = session::cookies_session_id(headers)?;
    let mut redis = state.redis.clone();
    let session = session::load_session(&mut redis, &session_id)
        .await
        .ok()
        .flatten()?;
    let user_type = session_user_type(&session.attributes);
    let ParsedAuthentication::User(view) = session::session_view(&session)? else {
        return None;
    };
    Some(SessionActor {
        id: view.id,
        username: view.username,
        user_type,
        auth_type: view.authentication_provider,
        session_id: view.session_id,
    })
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
    let Some(actor_info) = session_actor(&state, request.headers()).await else {
        return next.run(request).await;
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
    let user_type = UserType::get_user_type(&actor_info.user_type);
    let context = build_audit_context(&actor_info, &ip, user_agent);
    let pre_targets = resolve_targets(
        &state.pool,
        &spec,
        &path_params,
        &query,
        body_json.as_ref(),
        &actor_info,
    )
    .await;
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
        &actor_info,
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
    let parameters = build_parameters(&spec, &path_params, &query, body_json.as_ref());
    let result = if success {
        response_bytes
            .as_deref()
            .and_then(|bytes| String::from_utf8(bytes.to_vec()).ok())
    } else {
        match response_json.as_ref() {
            Some(value) => {
                let error_code = value
                    .get("status")
                    .and_then(Value::as_str)
                    .unwrap_or("unknown_exception");
                let message = value
                    .get("message")
                    .and_then(Value::as_str)
                    .unwrap_or_default();
                Some(brainid_audit::failure::brain_id_exception(
                    error_code,
                    message,
                    response_parts.status.as_u16(),
                    &std::collections::BTreeMap::new(),
                ))
            }
            None => response_bytes
                .as_deref()
                .and_then(|bytes| String::from_utf8(bytes.to_vec()).ok()),
        }
    };
    let actor = Actor::new(actor_info.id, user_type, actor_info.auth_type);
    state.audit.publish_parameters(
        spec.event_type,
        Some(&parameters),
        Some(spec.event_type.name()),
        targets,
        result.as_deref(),
        if success {
            EventStatus::Success
        } else {
            EventStatus::Fail
        },
        Some(&actor),
        &context,
    );
    Response::from_parts(response_parts, response_body)
}

async fn resolve_targets(
    pool: &PgPool,
    spec: &AuditSpec,
    path: &HashMap<String, String>,
    query: &HashMap<String, String>,
    body: Option<&Value>,
    actor: &SessionActor,
) -> Vec<Target> {
    match spec.event_type {
        EventType::AddAppAccount => {
            let Some(app_id) = body
                .and_then(|value| value.get("appId"))
                .and_then(Value::as_str)
                .map(str::to_string)
            else {
                return Vec::new();
            };
            let Some(account) = body
                .and_then(|value| value.get("account"))
                .and_then(Value::as_str)
                .map(str::to_string)
            else {
                return Vec::new();
            };
            vec![
                Target::new(actor.id.clone(), String::new(), TargetType::User),
                Target::new(account, String::new(), TargetType::ApplicationAccount),
                Target::new(app_id, String::new(), TargetType::Application),
            ]
        }
        EventType::DeleteAppAccount => {
            let Some(id) = path.get("id").cloned() else {
                return Vec::new();
            };
            let app_id = sqlx::query_scalar::<_, Option<String>>(
                "SELECT app_id FROM brainid_app_account WHERE id_ = $1",
            )
            .bind(&id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten()
            .flatten();
            let Some(app_id) = app_id else {
                return Vec::new();
            };
            vec![
                Target::new(id, String::new(), TargetType::User),
                Target::new(app_id, String::new(), TargetType::Application),
            ]
        }
        EventType::ApplyAppAccessRequest => {
            let mut targets = vec![Target::new(
                actor.id.clone(),
                actor.username.clone(),
                TargetType::User,
            )];
            if let Some(app_id) = body
                .and_then(|value| value.get("appId"))
                .and_then(Value::as_str)
                .map(str::trim)
                .filter(|value| !value.is_empty())
            {
                let app_name = sqlx::query_scalar::<_, Option<String>>(
                    "SELECT name_ FROM brainid_app WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
                )
                .bind(app_id)
                .fetch_optional(pool)
                .await
                .ok()
                .flatten()
                .flatten()
                .unwrap_or_default();
                targets.push(Target::new(
                    app_id.to_string(),
                    app_name,
                    TargetType::Application,
                ));
            }
            targets
        }
        EventType::CancelAppAccessRequest => {
            let Some(id) = path.get("id").cloned() else {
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
            let Some((app_id, user_id)) = row else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(user_id) = user_id {
                let username = sqlx::query_scalar::<_, Option<String>>(
                    "SELECT username_ FROM brainid_user WHERE id_ = $1",
                )
                .bind(&user_id)
                .fetch_optional(pool)
                .await
                .ok()
                .flatten()
                .flatten()
                .unwrap_or_default();
                targets.push(Target::new(user_id, username, TargetType::User));
            }
            if let Some(app_id) = app_id {
                let app_name = sqlx::query_scalar::<_, Option<String>>(
                    "SELECT name_ FROM brainid_app WHERE id_ = $1",
                )
                .bind(&app_id)
                .fetch_optional(pool)
                .await
                .ok()
                .flatten()
                .flatten()
                .unwrap_or_default();
                targets.push(Target::new(app_id, app_name, TargetType::Application));
            }
            targets
        }
        EventType::UpdateDefaultAppAccount => {
            let Some(id) = path.get("id").cloned() else {
                return Vec::new();
            };
            let row: Option<(Option<String>, Option<String>, Option<String>)> = sqlx::query_as(
                "SELECT user_id, account_, app_id FROM brainid_app_account WHERE id_ = $1",
            )
            .bind(&id)
            .fetch_optional(pool)
            .await
            .ok()
            .flatten();
            let Some((user_id, account, app_id)) = row else {
                return Vec::new();
            };
            let mut targets = Vec::new();
            if let Some(user_id) = user_id {
                targets.push(Target::new(user_id, String::new(), TargetType::User));
            }
            if let Some(account) = account {
                targets.push(Target::new(
                    account,
                    String::new(),
                    TargetType::ApplicationAccount,
                ));
            }
            if let Some(app_id) = app_id {
                targets.push(Target::new(app_id, String::new(), TargetType::Application));
            }
            targets
        }
        EventType::UnbindIdpUser => {
            let Some(id) = path.get("id").cloned() else {
                return Vec::new();
            };
            vec![
                Target::new(actor.id.clone(), actor.username.clone(), TargetType::User),
                Target::new(
                    actor.id.clone(),
                    actor.username.clone(),
                    TargetType::UserDetail,
                ),
                Target::new(id, String::new(), TargetType::UserIdp),
            ]
        }
        EventType::DownLineSession => {
            let mut targets = Vec::new();
            if let Some(raw) = query.get("sessionIds") {
                targets.extend(
                    raw.split(',')
                        .map(str::trim)
                        .filter(|id| !id.is_empty() && *id != actor.session_id)
                        .map(|id| Target::new(id.to_string(), String::new(), TargetType::Session)),
                );
            }
            for key in ["deviceIds", "deviceId"] {
                if let Some(raw) = query.get(key) {
                    targets.extend(
                        raw.split(',')
                            .map(str::trim)
                            .filter(|id| !id.is_empty())
                            .map(|id| {
                                Target::new(id.to_string(), String::new(), TargetType::Session)
                            }),
                    );
                }
            }
            targets
        }
        _ => Vec::new(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_legacy_audit_route_has_a_uc_spec() {
        assert_eq!(SPECS.len(), 17);
        assert_eq!(
            find_spec("PUT", "/apis/brainid.tolim.cn/v1/account/change_info")
                .map(|spec| spec.event_type),
            Some(EventType::ModifyAccountInfoUc)
        );
        assert!(find_spec("GET", "/apis/brainid.tolim.cn/v1/account/change_info").is_none());
        assert_eq!(
            find_spec("DELETE", "/apis/brainid.tolim.cn/v1/session/device/remove")
                .map(|spec| spec.event_type),
            Some(EventType::DownLineSession)
        );
    }

    #[test]
    fn access_request_routes_have_uc_audit_specs_and_fields() {
        assert_eq!(
            find_spec(
                "POST",
                "/apis/brainid.tolim.cn/v1/app/access_request/create"
            )
            .map(|spec| spec.event_type),
            Some(EventType::ApplyAppAccessRequest)
        );
        assert_eq!(
            find_spec(
                "DELETE",
                "/apis/brainid.tolim.cn/v1/app/access_request/cancel/{id}"
            )
            .map(|spec| spec.event_type),
            Some(EventType::CancelAppAccessRequest)
        );
        let spec = find_spec(
            "POST",
            "/apis/brainid.tolim.cn/v1/app/access_request/create",
        )
        .unwrap();
        let params = build_parameters(
            spec,
            &HashMap::new(),
            &HashMap::new(),
            Some(&serde_json::json!({"appId": "app-1"})),
        );
        assert_eq!(params["param"]["appId"], "app-1");
        assert!(params["param"].get("reason").is_some());
    }

    #[test]
    fn builds_parameters_with_path_and_body() {
        let spec = find_spec(
            "DELETE",
            "/apis/brainid.tolim.cn/v1/account/unbind_idp/{id}",
        )
        .unwrap();
        let path = extract_path_params(
            spec.path,
            "/apis/brainid.tolim.cn/v1/account/unbind_idp/bind-1",
        );
        let params = build_parameters(spec, &path, &HashMap::new(), None);
        assert_eq!(params["id"], "bind-1");
        let spec = find_spec("PUT", "/apis/brainid.tolim.cn/v1/account/change_info").unwrap();
        let body = serde_json::json!({"fullName": "Alice"});
        let params = build_parameters(spec, &HashMap::new(), &HashMap::new(), Some(&body));
        assert_eq!(params["param"]["fullName"], "Alice");
    }

    #[test]
    fn audit_context_hashes_the_session_id() {
        let actor = SessionActor {
            id: "user-1".to_string(),
            username: "alice".to_string(),
            user_type: UserType::USER_TYPE.to_string(),
            auth_type: Some("oidc".to_string()),
            session_id: "session-secret".to_string(),
        };
        let context = build_audit_context(&actor, "203.0.113.10", Some("node"));
        assert_eq!(
            context.session_id.as_deref(),
            Some(hash_session_id("session-secret").as_str())
        );
        assert_ne!(context.session_id.as_deref(), Some("session-secret"));
    }
}
