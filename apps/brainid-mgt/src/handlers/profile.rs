use std::collections::HashMap;

use axum::extract::{Extension, Query, State};
use axum::http::{HeaderMap, header};
use axum::response::Response;
use axum::routing::{get, post, put};
use axum::{Json, Router};
use brainid_communal::enums::UserStatus;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_core::web::{self, API_PREFIX};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::util::email::is_email_validate;
use brainid_support::util::phone::{get_phone_area_code, get_phone_number, is_phone_validate};

use crate::admin_guard::AdminIdentity;
use crate::handlers::{ApiError, ApiResult};
use crate::models::profile::{
    ChangeEmailRequest, ChangePasswordRequest, ChangePhoneRequest, ForgetPasswordRequest,
    PrepareChangeEmailRequest, PrepareChangePhoneRequest, PrepareForgetPasswordRequest,
    UpdateUserInfoRequest,
};
use crate::services::wire::ok_factory_response;
use crate::services::wire::ok_response;
use crate::state::AppState;

const FORGET_TOKEN_PREFIX: &str = "brainid:mgt:profile:forget_token:";

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn session_id(headers: &HeaderMap) -> Option<String> {
    let cookie = headers
        .get(header::COOKIE)
        .and_then(|value| value.to_str().ok())?;
    let encoded = brainid_core::web::cookie_value(cookie, brainid_core::web::SESSION_COOKIE_NAME)?;
    brainid_core::web::parse_session_cookie(&encoded)
}

fn resolve_or_create_session(headers: &HeaderMap) -> (String, bool) {
    match session_id(headers) {
        Some(session_id) => (session_id, false),
        None => (uuid::Uuid::new_v4().to_string(), true),
    }
}

fn with_created_session_cookie(
    mut response: Response,
    session_id: &str,
    created: bool,
) -> Response {
    if created {
        response
            .extensions_mut()
            .insert(web::SessionCookie(session_id.to_string()));
    }
    response
}

async fn current_user(
    state: &AppState,
    identity: &AdminIdentity,
) -> ApiResult<brainid_communal::entity::account::UserEntity> {
    let Some(user_id) = identity.user_id.as_deref() else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.not_found",
        ))));
    };
    let sql = format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        crate::handlers::db::USER_COLUMNS
    );
    let row = sqlx::query(&sql)
        .bind(user_id)
        .fetch_optional(&state.pool)
        .await?;
    match row {
        Some(row) => crate::handlers::db::user_from_row(&row).map_err(ApiError::from),
        None => Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.not_found",
        )))),
    }
}

fn required(messages: &mut Vec<String>, value: Option<&str>, key: &str) {
    if value.is_none_or(|text| text.trim().is_empty()) {
        messages.push(Messages::get0(key));
    }
}

async fn check_password(
    user: &brainid_communal::entity::account::UserEntity,
    raw: &str,
) -> ApiResult<()> {
    let stored = user.password.clone().unwrap_or_default();
    let raw = raw.to_string();
    if !crate::services::account::matches_password_blocking(raw, stored).await {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.current_password_incorrect",
        ))));
    }
    Ok(())
}

async fn change_info(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<UpdateUserInfoRequest>,
) -> ApiResult<Response> {
    let user = current_user(&state, &identity).await?;
    let full_name = param.full_name.clone().or(user.full_name);
    let nick_name = param.nick_name.clone().or(user.nick_name);
    let avatar = param.avatar.clone().or(user.avatar);
    sqlx::query("UPDATE brainid_user SET full_name = $2, nick_name = $3, avatar_ = $4, update_by = $5, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(user.base.id.as_deref())
        .bind(full_name.as_deref())
        .bind(nick_name.as_deref())
        .bind(avatar.as_deref())
        .bind(actor(&identity))
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn change_password(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<ChangePasswordRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.new_password.as_deref(),
        "validation.mgt.new_password.required",
    );
    required(
        &mut messages,
        param.old_password.as_deref(),
        "validation.mgt.current_password.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let user = current_user(&state, &identity).await?;
    let old = param.old_password.clone().unwrap_or_default();
    let new = param.new_password.clone().unwrap_or_default();
    check_password(&user, &old).await?;
    let stored = user.password.clone().unwrap_or_default();
    if crate::services::account::matches_password_blocking(new.clone(), stored).await {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.new_password_must_differ",
        ))));
    }
    crate::password::validate_password_policy(&state.pool, &user, &new).await?;
    let encoded = crate::services::account::encode_password_blocking(new.clone()).await?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    sqlx::query("UPDATE brainid_user SET password_ = $2, last_update_password_time = CURRENT_TIMESTAMP, need_change_password = FALSE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(user.base.id.as_deref())
        .bind(&encoded)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    sqlx::query("INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(user.base.id.as_deref())
        .bind(&encoded)
        .bind(&actor)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        user.username.as_deref().unwrap_or_default(),
    )
    .await?;
    Ok(ok_response(true))
}

async fn prepare_change_phone(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PrepareChangePhoneRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.phone.as_deref(),
        "validation.mgt.phone.required",
    );
    required(
        &mut messages,
        param.phone_region.as_deref(),
        "validation.mgt.phone_area_code.required",
    );
    required(
        &mut messages,
        param.password.as_deref(),
        "validation.mgt.password.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let user = current_user(&state, &identity).await?;
    check_password(&user, param.password.as_deref().unwrap_or_default()).await?;
    let phone = param.phone.clone().unwrap_or_default();
    let otp_type = if user
        .phone
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        SmsType::UpdatePhone.code_str()
    } else {
        SmsType::BindPhone.code_str()
    };
    crate::otp::send_otp_via_redis(
        &state.pool,
        state.rabbitmq.as_ref(),
        &phone,
        otp_type,
        MessageNoticeChannel::Sms,
    )
    .await
    .map_err(ApiError)?;
    Ok(ok_response(true))
}

async fn change_phone(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<ChangePhoneRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.otp.as_deref(),
        "validation.mgt.otp.required",
    );
    required(
        &mut messages,
        param.phone.as_deref(),
        "validation.mgt.phone.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let user = current_user(&state, &identity).await?;
    let phone = param.phone.clone().unwrap_or_default();
    let otp = param.otp.clone().unwrap_or_default();
    let otp_type = if user
        .phone
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        SmsType::UpdatePhone.code_str()
    } else {
        SmsType::BindPhone.code_str()
    };
    let valid = crate::otp::check_otp_via_redis(
        &state.pool,
        otp_type,
        MessageNoticeChannel::Sms,
        &phone,
        &otp,
    )
    .await
    .map_err(ApiError)?;
    if !valid {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.status.ex000102",
        ))));
    }
    let area = get_phone_area_code(&phone).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.account.invalid_phone_format",
        )))
    })?;
    let national = get_phone_number(&phone).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.account.invalid_phone_format",
        )))
    })?;
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_user WHERE phone_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&national)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_some() && existing.as_deref() != user.base.id.as_deref() {
        return Err(ApiError(BrainIdException::new(Messages::get(
            "error.mgt.user.phone_already_bound",
            std::slice::from_ref(&phone),
        ))));
    }
    sqlx::query("UPDATE brainid_user SET phone_ = $2, phone_area_code = $3, phone_verified = TRUE, update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(user.base.id.as_deref())
        .bind(&national)
        .bind(&area)
        .bind(actor(&identity))
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn prepare_change_email(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PrepareChangeEmailRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.email.as_deref(),
        "validation.mgt.email.required",
    );
    required(
        &mut messages,
        param.password.as_deref(),
        "validation.mgt.password.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let user = current_user(&state, &identity).await?;
    check_password(&user, param.password.as_deref().unwrap_or_default()).await?;
    let email = param.email.clone().unwrap_or_default();
    let otp_type = if user
        .email
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        MailType::UpdateBindMail.code_str()
    } else {
        MailType::BindEmail.code_str()
    };
    crate::otp::send_otp_via_redis(
        &state.pool,
        state.rabbitmq.as_ref(),
        &email,
        otp_type,
        MessageNoticeChannel::Mail,
    )
    .await
    .map_err(ApiError)?;
    Ok(ok_response(true))
}

async fn change_email(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<ChangeEmailRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.otp.as_deref(),
        "validation.mgt.otp.required",
    );
    required(
        &mut messages,
        param.email.as_deref(),
        "validation.mgt.email.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let user = current_user(&state, &identity).await?;
    let email = param.email.clone().unwrap_or_default();
    let otp = param.otp.clone().unwrap_or_default();
    let otp_type = if user
        .email
        .as_deref()
        .is_some_and(|value| !value.trim().is_empty())
    {
        MailType::UpdateBindMail.code_str()
    } else {
        MailType::BindEmail.code_str()
    };
    let valid = crate::otp::check_otp_via_redis(
        &state.pool,
        otp_type,
        MessageNoticeChannel::Mail,
        &email,
        &otp,
    )
    .await
    .map_err(ApiError)?;
    if !valid {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.status.ex000102",
        ))));
    }
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_user WHERE email_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(&email)
    .fetch_optional(&state.pool)
    .await?;
    if existing.is_some() && existing.as_deref() != user.base.id.as_deref() {
        return Err(ApiError(BrainIdException::new(Messages::get(
            "error.mgt.user.email_already_bound",
            std::slice::from_ref(&email),
        ))));
    }
    sqlx::query("UPDATE brainid_user SET email_ = $2, email_verified = TRUE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(user.base.id.as_deref())
        .bind(&email)
        .bind(actor(&identity))
        .execute(&state.pool)
        .await?;
    Ok(ok_response(true))
}

async fn find_admin_by_email(
    state: &AppState,
    email: &str,
) -> ApiResult<Option<brainid_communal::entity::account::UserEntity>> {
    find_admin(state, "email_ = $1", email).await
}

async fn find_admin_by_phone(
    state: &AppState,
    phone: &str,
) -> ApiResult<Option<brainid_communal::entity::account::UserEntity>> {
    let national = get_phone_number(phone).map_err(|_| {
        ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.account.invalid_phone_format",
        )))
    })?;
    find_admin(state, "phone_ = $1", &national).await
}

async fn find_admin(
    state: &AppState,
    condition: &str,
    value: &str,
) -> ApiResult<Option<brainid_communal::entity::account::UserEntity>> {
    let sql = format!(
        "SELECT {} FROM brainid_user WHERE {condition} AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        crate::handlers::db::USER_COLUMNS
    );
    let row = sqlx::query(&sql)
        .bind(value)
        .fetch_optional(&state.pool)
        .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let user = crate::handlers::db::user_from_row(&row)?;
    if user
        .user_type
        .as_ref()
        .is_some_and(|value| value.is_admin())
    {
        Ok(Some(user))
    } else {
        Ok(None)
    }
}

async fn send_forget_password_otp_ignoring_throttle(
    state: &AppState,
    recipient: &str,
    otp_type: &str,
    channel: MessageNoticeChannel,
) -> ApiResult<()> {
    match crate::otp::send_otp_via_redis(
        &state.pool,
        state.rabbitmq.as_ref(),
        recipient,
        otp_type,
        channel,
    )
    .await
    {
        Ok(()) => Ok(()),
        Err(error)
            if error.error_code() == "otp_send_too_frequently"
                || error.description() == Messages::get0("error.core.otp.send_too_frequently") =>
        {
            tracing::debug!("{}", Messages::get0("error.core.otp.send_too_frequently"));
            Ok(())
        }
        Err(error) => Err(ApiError(error)),
    }
}

async fn forget_password_code(
    State(state): State<AppState>,
    client_ip: Option<Extension<crate::rate_limit::ResolvedClientIp>>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let ip = client_ip
        .map(|Extension(client_ip)| client_ip.0)
        .unwrap_or_default();
    match crate::rate_limit::check_otp_send_rate_limit(&state.redis, &ip).await {
        crate::rate_limit::OtpSendRateLimitOutcome::Limited { .. } => {
            tracing::info!("{}", Messages::get0("log.mgt.rate_limit.otp_send_exceeded"));
            return Err(ApiError(BrainIdException::with_status(
                Messages::get0("error.mgt.rate_limit.otp_send_exceeded"),
                429,
            )));
        }
        crate::rate_limit::OtpSendRateLimitOutcome::Allowed
        | crate::rate_limit::OtpSendRateLimitOutcome::Unavailable => {}
    }
    let recipient = query
        .get("recipient")
        .map(String::as_str)
        .unwrap_or_default()
        .trim()
        .to_string();
    let (admin_exists, otp_type, channel) = if is_email_validate(&recipient) {
        (
            find_admin_by_email(&state, &recipient).await?.is_some(),
            MailType::ForgetPassword.code_str(),
            MessageNoticeChannel::Mail,
        )
    } else if is_phone_validate(&recipient) {
        (
            find_admin_by_phone(&state, &recipient).await?.is_some(),
            SmsType::ForgetPassword.code_str(),
            MessageNoticeChannel::Sms,
        )
    } else {
        return Err(ApiError(BrainIdException::with_status(
            Messages::get0("error.mgt.user.valid_phone_or_email_required"),
            400,
        )));
    };
    if admin_exists {
        // Send asynchronously so the response timing does not reveal whether the recipient is
        // a registered administrator.
        let state_for_send = state.clone();
        let recipient_for_send = recipient.clone();
        tokio::spawn(async move {
            if let Err(error) = send_forget_password_otp_ignoring_throttle(
                &state_for_send,
                &recipient_for_send,
                otp_type,
                channel,
            )
            .await
            {
                tracing::error!(
                    error = %error.0.description(),
                    "{}",
                    Messages::get(
                        "log.mgt.profile.forget_password_send_failed",
                        &[error.0.description().to_string()]
                    )
                );
            }
        });
    }
    Ok(ok_response(true))
}

async fn prepare_forget_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(param): Json<PrepareForgetPasswordRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.recipient.as_deref(),
        "validation.mgt.email_or_phone.required",
    );
    required(
        &mut messages,
        param.code.as_deref(),
        "validation.mgt.verification_code.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let recipient = param.recipient.clone().unwrap_or_default();
    let code = param.code.clone().unwrap_or_default();
    let mut user = None;
    let mut valid = false;
    if is_email_validate(&recipient) {
        user = find_admin_by_email(&state, &recipient).await?;
        if user.is_some() {
            valid = crate::otp::check_otp_via_redis(
                &state.pool,
                MailType::ForgetPassword.code_str(),
                MessageNoticeChannel::Mail,
                &recipient,
                &code,
            )
            .await
            .map_err(ApiError)?;
        }
    } else if is_phone_validate(&recipient) {
        user = find_admin_by_phone(&state, &recipient).await?;
        if user.is_some() {
            valid = crate::otp::check_otp_via_redis(
                &state.pool,
                SmsType::ForgetPassword.code_str(),
                MessageNoticeChannel::Sms,
                &recipient,
                &code,
            )
            .await
            .map_err(ApiError)?;
        }
    }
    if !valid {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.status.ex000102",
        ))));
    }
    let Some(user) = user else {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.status.ex000102",
        ))));
    };
    let (session, created) = resolve_or_create_session(&headers);
    let token = uuid::Uuid::new_v4().to_string();
    let mut redis = state.redis.clone();
    let _: () = redis::cmd("SET")
        .arg(format!("{session}{token}"))
        .arg(user.base.id.as_deref().unwrap_or_default())
        .arg("EX")
        .arg(600)
        .query_async(&mut redis)
        .await
        .map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
    let _: () = redis::cmd("SET")
        .arg(format!("{FORGET_TOKEN_PREFIX}{session}"))
        .arg(&token)
        .arg("EX")
        .arg(600)
        .query_async(&mut redis)
        .await
        .map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
    Ok(with_created_session_cookie(
        ok_response(true),
        &session,
        created,
    ))
}

async fn forget_password(
    State(state): State<AppState>,
    headers: HeaderMap,
    Json(param): Json<ForgetPasswordRequest>,
) -> ApiResult<Response> {
    let mut messages = Vec::new();
    required(
        &mut messages,
        param.new_password.as_deref(),
        "validation.mgt.new_password.required",
    );
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let Some(session) = session_id(&headers) else {
        return Ok(ok_factory_response(false));
    };
    let mut redis = state.redis.clone();
    let token: Option<String> = redis::cmd("GET")
        .arg(format!("{FORGET_TOKEN_PREFIX}{session}"))
        .query_async(&mut redis)
        .await
        .unwrap_or(None);
    let Some(token) = token else {
        return Ok(ok_factory_response(false));
    };
    let user_id: Option<String> = redis::cmd("GET")
        .arg(format!("{session}{token}"))
        .query_async(&mut redis)
        .await
        .unwrap_or(None);
    let Some(user_id) = user_id else {
        let _: i64 = redis::cmd("DEL")
            .arg(format!("{FORGET_TOKEN_PREFIX}{session}"))
            .query_async(&mut redis)
            .await
            .unwrap_or(0);
        return Ok(ok_factory_response(false));
    };
    let sql = format!(
        "SELECT {} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        crate::handlers::db::USER_COLUMNS
    );
    let row = sqlx::query(&sql)
        .bind(&user_id)
        .fetch_optional(&state.pool)
        .await?;
    let Some(row) = row else {
        return Ok(ok_factory_response(false));
    };
    let user = crate::handlers::db::user_from_row(&row)?;
    let new_password = param.new_password.clone().unwrap_or_default();
    let stored = user.password.clone().unwrap_or_default();
    if crate::services::account::matches_password_blocking(new_password.clone(), stored).await {
        return Err(ApiError(BrainIdException::new(Messages::get0(
            "error.mgt.user.new_password_must_differ",
        ))));
    }
    crate::password::validate_password_policy(&state.pool, &user, &new_password).await?;
    let encoded = crate::services::account::encode_password_blocking(new_password.clone()).await?;
    let mut tx = state.pool.begin().await?;
    sqlx::query("UPDATE brainid_user SET password_ = $2, last_update_password_time = CURRENT_TIMESTAMP, need_change_password = FALSE, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
        .bind(&user_id)
        .bind(&encoded)
        .execute(&mut *tx)
        .await?;
    sqlx::query("INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, 'SYSTEM', 'SYSTEM', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(&user_id)
        .bind(&encoded)
        .execute(&mut *tx)
        .await?;
    tx.commit().await?;
    crate::session_termination::terminate_auth_and_mgt_sessions(
        &state,
        user.username.as_deref().unwrap_or_default(),
    )
    .await?;
    let _: i64 = redis::cmd("DEL")
        .arg(format!("{FORGET_TOKEN_PREFIX}{session}"))
        .arg(format!("{session}{token}"))
        .query_async(&mut redis)
        .await
        .unwrap_or(0);
    let _ = UserStatus::Enabled;
    Ok(ok_response(true))
}

pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/user/profile/change_info"),
            put(change_info),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/change_password"),
            put(change_password),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/prepare_change_phone"),
            post(prepare_change_phone),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/change_phone"),
            put(change_phone),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/prepare_change_email"),
            post(prepare_change_email),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/change_email"),
            put(change_email),
        )
}

pub fn public_router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/user/profile/forget_password_code"),
            get(forget_password_code),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/prepare_forget_password"),
            post(prepare_forget_password),
        )
        .route(
            &format!("{API_PREFIX}/user/profile/forget_password"),
            put(forget_password),
        )
        .layer(axum::middleware::from_fn(
            crate::rate_limit::resolve_client_ip_middleware,
        ))
}

#[cfg(test)]
mod tests {
    use super::*;
    use axum::http::HeaderValue;

    #[test]
    fn password_reset_session_reuses_cookie_or_creates_session() {
        let empty = HeaderMap::new();
        let (created_id, created) = resolve_or_create_session(&empty);
        assert!(created);
        assert!(uuid::Uuid::parse_str(&created_id).is_ok());

        let session_id = uuid::Uuid::new_v4().to_string();
        let mut headers = HeaderMap::new();
        headers.insert(
            header::COOKIE,
            HeaderValue::from_str(&format!(
                "{}={}",
                web::SESSION_COOKIE_NAME,
                web::session_cookie_value(&session_id)
            ))
            .unwrap(),
        );
        assert_eq!(resolve_or_create_session(&headers), (session_id, false));
    }

    #[tokio::test]
    async fn profile_and_password_reset_routers_build_without_overlaps() {
        let pool = sqlx::postgres::PgPoolOptions::new()
            .connect_lazy("postgres://brainid:brainid@127.0.0.1:1/brainid")
            .unwrap();
        let redis = redis::Client::open("redis://127.0.0.1:1")
            .unwrap()
            .get_connection_manager_lazy(redis::aio::ConnectionManagerConfig::new())
            .unwrap();
        let state = AppState {
            pool: pool.clone(),
            redis: redis.clone(),
            rabbitmq: None,
            audit: brainid_audit::runtime::AuditRuntime::from_env(pool.clone()),
            identity_sources: std::sync::Arc::new(std::sync::OnceLock::new()),
            oidc_client: crate::oidc_client::OidcClientState::production(pool, redis),
        };
        let _: Router<()> = router().with_state(state.clone());
        let _: Router<()> = public_router().with_state(state.clone());
        let _: Router<()> = router().merge(public_router()).with_state(state);
    }

    #[test]
    fn required_collects_localized_messages() {
        let mut messages = Vec::new();
        required(&mut messages, None, "validation.mgt.phone.required");
        required(&mut messages, Some("  "), "validation.mgt.otp.required");
        assert_eq!(messages.len(), 2);
        assert_eq!(messages[0], Messages::get0("validation.mgt.phone.required"));
    }
}
