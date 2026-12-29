use axum::Router;
use axum::extract::{DefaultBodyLimit, Extension, Multipart, State};
use axum::response::Response;
use axum::routing::{get, post};
use brainid_core::system_config::{
    DEFAULT_SYSTEM_NAME, SYSTEM_CONFIG_BODY_LIMIT, SYSTEM_ICON_DATA_KEY, SYSTEM_ICON_MAX_BYTES,
    SYSTEM_ICON_META_KEY, SYSTEM_NAME_KEY, SystemIconError, SystemNameError, load_system_config,
    notify_system_config_changed, public_config_response, public_icon_response,
};
use brainid_support::constant::V1_API_PATH;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::services::setting as svc;
use crate::services::wire::ok_response;
use crate::state::AppState;

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

fn invalid_request() -> ApiError {
    ApiError(BrainIdException::with_status(
        Messages::get0("error.support.params.invalid"),
        400,
    ))
}

fn name_exception(error: SystemNameError) -> ApiError {
    let key = match error {
        SystemNameError::Required => "validation.mgt.system_name.required",
        SystemNameError::TooLong => "validation.mgt.system_name.too_long",
        SystemNameError::Invalid => "validation.mgt.system_name.invalid",
    };
    ApiError(BrainIdException::with_status(Messages::get0(key), 400))
}

fn icon_exception(error: SystemIconError) -> ApiError {
    let key = match error {
        SystemIconError::Empty => "validation.mgt.system_icon.required",
        SystemIconError::TooLarge => "validation.mgt.system_icon.too_large",
        SystemIconError::Unsupported => "validation.mgt.system_icon.unsupported",
    };
    ApiError(BrainIdException::with_status(Messages::get0(key), 400))
}

pub fn public_router() -> Router<AppState> {
    Router::new()
        .route(&format!("{V1_API_PATH}/system/config"), get(public_config))
        .route(&format!("{V1_API_PATH}/system/icon"), get(public_icon))
}

pub fn admin_router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{V1_API_PATH}/setting/system/config"),
            get(admin_config),
        )
        .route(
            &format!("{V1_API_PATH}/setting/system/save"),
            post(save_system_config),
        )
        .route(
            &format!("{V1_API_PATH}/setting/system/restore"),
            post(restore_system_defaults),
        )
        .route(
            &format!("{V1_API_PATH}/setting/system/refresh_cache"),
            post(refresh_cache),
        )
        .layer(DefaultBodyLimit::max(SYSTEM_CONFIG_BODY_LIMIT))
}

async fn public_config(State(state): State<AppState>) -> Response {
    public_config_response(&state.pool).await
}

async fn public_icon(State(state): State<AppState>) -> Response {
    public_icon_response(&state.pool).await
}

async fn admin_config(State(state): State<AppState>) -> ApiResult<Response> {
    let config = load_system_config(&state.pool).await?;
    Ok(ok_response(config))
}

async fn save_system_config(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    mut multipart: Multipart,
) -> ApiResult<Response> {
    let mut name: Option<String> = None;
    let mut icon: Option<Vec<u8>> = None;
    let mut remove_icon = false;
    loop {
        let field = match multipart.next_field().await {
            Ok(Some(field)) => field,
            Ok(None) => break,
            Err(_) => return Err(invalid_request()),
        };
        let field_name = field.name().unwrap_or_default().to_string();
        match field_name.as_str() {
            "name" => {
                let value = field.text().await.map_err(|_| invalid_request())?;
                name = Some(value);
            }
            "removeIcon" => {
                let value = field.text().await.map_err(|_| invalid_request())?;
                remove_icon = value.eq_ignore_ascii_case("true");
            }
            "icon" => {
                let mut field = field;
                let mut data = Vec::new();
                loop {
                    match field.chunk().await {
                        Ok(Some(chunk)) => {
                            if data.len().saturating_add(chunk.len()) > SYSTEM_ICON_MAX_BYTES {
                                return Err(icon_exception(SystemIconError::TooLarge));
                            }
                            data.extend_from_slice(&chunk);
                        }
                        Ok(None) => break,
                        Err(_) => return Err(invalid_request()),
                    }
                }
                icon = Some(data);
            }
            _ => {
                let mut field = field;
                while let Ok(Some(_)) = field.chunk().await {}
            }
        }
    }
    let Some(raw_name) = name else {
        return Err(name_exception(SystemNameError::Required));
    };
    let name = svc::validate_system_name(&raw_name)?;
    let prepared_icon = match icon {
        Some(data) => Some(svc::prepare_system_icon_upload(&data)?),
        None => None,
    };
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    db::upsert_scalar_setting(&mut tx, SYSTEM_NAME_KEY, &name, &actor).await?;
    db::sync_root_organization_name_tx(&mut tx, &name, &actor).await?;
    if let Some(prepared) = prepared_icon {
        let meta = serde_json::to_string(&prepared.meta).map_err(|_| {
            ApiError(BrainIdException::new(Messages::get0(
                "error.mgt.common.operation_failed",
            )))
        })?;
        db::upsert_scalar_setting(&mut tx, SYSTEM_ICON_META_KEY, &meta, &actor).await?;
        db::upsert_scalar_setting(&mut tx, SYSTEM_ICON_DATA_KEY, &prepared.encoded, &actor).await?;
    } else if remove_icon {
        db::delete_setting_tx(&mut tx, SYSTEM_ICON_META_KEY).await?;
        db::delete_setting_tx(&mut tx, SYSTEM_ICON_DATA_KEY).await?;
    }
    tx.commit().await?;
    notify_system_config_changed(state.rabbitmq.as_ref());
    Ok(ok_response(true))
}

async fn restore_system_defaults(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
) -> ApiResult<Response> {
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    db::delete_setting_tx(&mut tx, SYSTEM_NAME_KEY).await?;
    db::delete_setting_tx(&mut tx, SYSTEM_ICON_META_KEY).await?;
    db::delete_setting_tx(&mut tx, SYSTEM_ICON_DATA_KEY).await?;
    db::sync_root_organization_name_tx(&mut tx, DEFAULT_SYSTEM_NAME, &actor).await?;
    tx.commit().await?;
    notify_system_config_changed(state.rabbitmq.as_ref());
    Ok(ok_response(true))
}

async fn refresh_cache(State(state): State<AppState>) -> ApiResult<Response> {
    notify_system_config_changed(state.rabbitmq.as_ref());
    Ok(ok_response(true))
}
