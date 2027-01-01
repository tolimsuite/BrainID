use axum::Json;
use axum::extract::rejection::{JsonRejection, PathRejection, QueryRejection};
use axum::extract::{Path, Query, State};
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use brainid_core::web;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{DEFAULT_CURRENT, DEFAULT_PAGE_SIZE, PageModel};
use brainid_support::result::ApiRestResult;
use brainid_uc::account::model::{
    ChangeEmailRequest, ChangePasswordRequest, ChangePhoneRequest, PrepareChangeEmailRequest,
    PrepareChangePasswordRequest, PrepareChangePhoneRequest, ResetPasswordRequest,
    UpdateUserInfoRequest,
};
use brainid_uc::error::{ApiError, FieldViolation};
use brainid_uc::login_record::{
    LoginRecordQueryParams, LoginRecordService, PostgresLoginRecordStore,
};

use crate::AppState;
use crate::principal::OpenApiPrincipal;

fn user_id(principal: &OpenApiPrincipal) -> Result<String, Response> {
    principal.user_id().map(str::to_string).ok_or_else(|| {
        ApiError::unauthorized(Messages::get0("error.uc.access_denied")).into_response()
    })
}

fn json_body<T>(body: Result<Json<T>, JsonRejection>) -> Result<T, Response> {
    match body {
        Ok(Json(value)) => Ok(value),
        Err(rejection) => {
            Err(ApiError::rejection(rejection.status(), rejection.body_text()).into_response())
        }
    }
}

fn path_value(path: Result<Path<String>, PathRejection>) -> Result<String, Response> {
    path.map(|Path(value)| value).map_err(|rejection| {
        ApiError::rejection(StatusCode::BAD_REQUEST, rejection.body_text()).into_response()
    })
}

pub async fn login_records(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    query: Result<Query<LoginRecordQueryParams>, QueryRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let Query(query) = match query {
        Ok(value) => value,
        Err(rejection) => {
            return ApiError::rejection(rejection.status(), rejection.body_text()).into_response();
        }
    };
    let page_model = PageModel {
        current: query.current.unwrap_or(DEFAULT_CURRENT),
        page_size: query.page_size.unwrap_or(DEFAULT_PAGE_SIZE),
        ..PageModel::default()
    };
    if let Err(violations) = page_model.validate() {
        let fields: Vec<FieldViolation> = violations
            .iter()
            .map(|violation| FieldViolation::new(violation.field, violation.message_key))
            .collect();
        return ApiError::Validation(fields).into_response();
    }
    let store = PostgresLoginRecordStore::new(state.pool.clone());
    match LoginRecordService::new(&store)
        .list_login_records(&user_id, &page_model)
        .await
    {
        Ok(page) => web::json_response(&ApiRestResult::ok(page)),
        Err(error) => error.into_response(),
    }
}

pub async fn change_info(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<UpdateUserInfoRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.change_info(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn prepare_change_password(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<PrepareChangePasswordRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.prepare_change_password(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn change_password(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<ChangePasswordRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.change_password(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn reset_password(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<ResetPasswordRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.reset_password(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn prepare_change_phone(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<PrepareChangePhoneRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.prepare_change_phone(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn change_phone(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<ChangePhoneRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.change_phone(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn prepare_change_email(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<PrepareChangeEmailRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.prepare_change_email(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn change_email(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    body: Result<Json<ChangeEmailRequest>, JsonRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let request = match json_body(body) {
        Ok(value) => value,
        Err(response) => return response,
    };
    if let Err(error) = request.validate() {
        return error.into_response();
    }
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.change_email(&user_id, request).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn bound_idp(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.get_bound_idp_list(&user_id).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}

pub async fn unbind_idp(
    State(state): State<AppState>,
    axum::Extension(principal): axum::Extension<OpenApiPrincipal>,
    path: Result<Path<String>, PathRejection>,
) -> Response {
    let user_id = match user_id(&principal) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let id = match path_value(path) {
        Ok(value) => value,
        Err(response) => return response,
    };
    let service = brainid_uc::account::handlers::build_account_service(&state.uc);
    match service.unbind_idp(&user_id, &id).await {
        Ok(result) => web::json_response(&ApiRestResult::ok(result)),
        Err(error) => error.into_response(),
    }
}
