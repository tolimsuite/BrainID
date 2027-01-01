use std::collections::HashMap;

use axum::extract::{Extension, Path, Query, State};
use axum::response::Response;
use axum::routing::{get, post, put};
use axum::{Json, Router};
use brainid_communal::entity::setting::MailTemplateEntity;
use brainid_communal::enums::{Language, MailType};
use brainid_core::setting::password_policy_setting_constants::PASSWORD_POLICY_KEYS;
use brainid_core::setting::security_setting_constants::{
    SECURITY_BASIC_KEY, SECURITY_DEFENSE_POLICY_KEY,
};
use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use brainid_core::web::API_PREFIX;
use brainid_support::i18n::{Locale, Messages, current_locale};
use sqlx::Row;
use sqlx::postgres::PgRow;

use crate::admin_guard::AdminIdentity;
use crate::handlers::db;
use crate::handlers::{ApiError, ApiResult};
use crate::models::setting::{
    EmailCustomTemplateSaveParam, GeoIpProviderSaveParam, MailProviderSaveParam,
    PasswordPolicySaveParam, SecurityBasicSaveParam, SecurityDefensePolicyParam,
    SmsProviderSaveParam, StorageConfigSaveParam,
};
use crate::services::setting as svc;
use crate::services::wire::{empty_ok_response, ok_response};
use crate::state::AppState;

fn language_from_locale() -> Language {
    match current_locale() {
        Locale::ZhCn => Language::Zh,
        Locale::EnUs => Language::En,
    }
}

fn actor(identity: &AdminIdentity) -> String {
    identity
        .username
        .clone()
        .or_else(|| identity.user_id.clone())
        .unwrap_or_else(|| "SYSTEM".to_string())
}

async fn mail_provider_test(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let mail_type = query
        .get("mailType")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let receiver = query
        .get("receiver")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let parsed_type = mail_type.as_deref().and_then(MailType::from_code);
    let mut messages = Vec::new();
    if parsed_type.is_none() {
        messages.push(Messages::get0("validation.mgt.verification_value.required"));
    }
    if receiver.is_none() {
        messages.push(Messages::get0("validation.mgt.email.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let mail_type = parsed_type.expect("validated mail type");
    let receiver = receiver.expect("validated receiver");
    let entity = db::load_setting(&state.pool, svc::MESSAGE_PROVIDER_EMAIL).await?;
    let Some(entity) = entity else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            Messages::get0("error.core.mail.not_configured"),
        )));
    };
    let config: crate::models::setting::MailProviderConfig =
        serde_json::from_str(entity.value.as_deref().unwrap_or("")).map_err(|_| {
            ApiError(brainid_support::exception::BrainIdException::new(
                Messages::get0("error.mgt.mail.parse_failed"),
            ))
        })?;
    let uc_public_base_url = brainid_core::context::ServerProperties::from_env().uc_public_base_url;
    let event = svc::build_mail_provider_test_event(
        mail_type,
        &receiver,
        config.language_or_default(),
        &uc_public_base_url,
    );
    if let Some(factory) = state.rabbitmq.as_ref() {
        brainid_core::message::rabbitmq::publish_mail_event(factory, &event)
            .map_err(ApiError::from)?;
    } else {
        let properties = brainid_core::message::mail::MailSendProperties::from_env();
        let store = brainid_core::message::mail::DatabaseMailStore::new(state.pool.clone());
        brainid_core::message::mail::deliver_mail_event(&event, &store, &properties)
            .await
            .map_err(ApiError::from)?;
    }
    Ok(empty_ok_response())
}

async fn sms_provider_test(
    State(state): State<AppState>,
    Query(query): Query<HashMap<String, String>>,
) -> ApiResult<Response> {
    let sms_type = query
        .get("smsType")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let receiver = query
        .get("receiver")
        .filter(|value| !value.trim().is_empty())
        .cloned();
    let mut messages = Vec::new();
    let parsed_type = sms_type
        .as_deref()
        .and_then(brainid_communal::enums::SmsType::from_code);
    if parsed_type.is_none() {
        messages.push(Messages::get0("validation.mgt.verification_value.required"));
    }
    if receiver.is_none() {
        messages.push(Messages::get0("validation.mgt.phone.required"));
    }
    if !messages.is_empty() {
        return Err(ApiError(crate::services::setting::constraint_violation(
            &messages,
        )));
    }
    let sms_type = parsed_type.expect("validated sms type");
    let receiver = receiver.expect("validated receiver");
    let entity = db::load_setting(&state.pool, svc::MESSAGE_SMS_PROVIDER).await?;
    let config: brainid_communal::entity::setting::config::SmsConfig = match entity
        .as_ref()
        .and_then(|entity| entity.value.as_deref())
    {
        Some(value) if !value.trim().is_empty() => serde_json::from_str(value).map_err(|_| {
            ApiError(brainid_support::exception::BrainIdException::new(
                Messages::get0("error.mgt.common.operation_failed"),
            ))
        })?,
        _ => Default::default(),
    };
    let valid_time_settings = db::load_settings_map(
        &state.pool,
        &[brainid_core::setting::security_setting_constants::VERIFY_CODE_VALID_TIME],
    )
    .await?;
    let settings = crate::otp::SnapshotSettings::new(valid_time_settings.into_iter().collect());
    let minutes = brainid_core::context::code_valid_time(&settings).map_err(ApiError::from)?;
    let event = svc::build_sms_provider_test_event(&config, sms_type, &receiver, minutes)?
        .ok_or_else(|| {
            ApiError(brainid_support::exception::BrainIdException::new(
                Messages::get0("validation.mgt.phone.required"),
            ))
        })?;
    if let Some(factory) = state.rabbitmq.as_ref() {
        brainid_core::message::rabbitmq::publish_sms_event(factory, &event)
            .map_err(ApiError::from)?;
    } else {
        let store = brainid_core::message::sms::DatabaseSmsStore::new(state.pool.clone());
        brainid_core::message::sms::deliver_sms_event(&event, &store)
            .await
            .map_err(ApiError::from)?;
    }
    Ok(empty_ok_response())
}
async fn stored_mail_secret(
    state: &AppState,
    provider: Option<brainid_communal::message::enums::MailProvider>,
) -> ApiResult<Option<String>> {
    let Some(provider) = provider else {
        return Ok(None);
    };
    let entity = db::load_setting(&state.pool, svc::MESSAGE_PROVIDER_EMAIL).await?;
    Ok(entity
        .as_ref()
        .and_then(|entity| {
            serde_json::from_str::<crate::models::setting::MailProviderConfig>(
                entity.value.as_deref().unwrap_or("{}"),
            )
            .ok()
        })
        .filter(|config| config.provider == Some(provider))
        .and_then(|config| config.secret))
}

async fn stored_sms_secret(
    state: &AppState,
    provider: brainid_communal::message::enums::SmsProvider,
) -> ApiResult<Option<String>> {
    let entity = db::load_setting(&state.pool, svc::MESSAGE_SMS_PROVIDER).await?;
    Ok(entity
        .as_ref()
        .and_then(|entity| {
            serde_json::from_str::<svc::StoredSmsConfig>(entity.value.as_deref().unwrap_or("{}"))
                .ok()
        })
        .filter(|stored| stored.provider == Some(provider))
        .and_then(|stored| stored.config)
        .and_then(|detail| match provider {
            brainid_communal::message::enums::SmsProvider::Aliyun => detail.access_key_secret,
            _ => detail.secret_key,
        }))
}

async fn stored_storage_secret(
    state: &AppState,
    provider: crate::models::setting::StorageProvider,
) -> ApiResult<Option<String>> {
    let entity = db::load_setting(&state.pool, STORAGE_PROVIDER_KEY).await?;
    Ok(entity
        .as_ref()
        .and_then(|entity| {
            serde_json::from_str::<svc::StoredStorageConfig>(
                entity.value.as_deref().unwrap_or("{}"),
            )
            .ok()
        })
        .filter(|stored| stored.provider == Some(provider))
        .and_then(|stored| stored.config)
        .and_then(|detail| match provider {
            crate::models::setting::StorageProvider::AliyunOss => detail.access_key_secret,
            crate::models::setting::StorageProvider::TencentCos => detail.secret_key,
            crate::models::setting::StorageProvider::QiniuKodo => detail.secret_key,
            crate::models::setting::StorageProvider::Minio => detail.secret_key,
            crate::models::setting::StorageProvider::S3 => detail.secret_access_key,
        }))
}

async fn stored_geoip_secret(state: &AppState) -> ApiResult<Option<String>> {
    let entity = db::load_setting(&state.pool, svc::IPADDRESS_SETTING_NAME).await?;
    Ok(entity
        .as_ref()
        .and_then(|entity| {
            serde_json::from_str::<svc::StoredGeoLocationProviderConfig>(
                entity.value.as_deref().unwrap_or("{}"),
            )
            .ok()
        })
        .and_then(|stored| stored.config)
        .and_then(|config| config.session_key))
}

async fn geoip_get_location(Query(query): Query<HashMap<String, String>>) -> ApiResult<Response> {
    let ip = query.get("ip").cloned().unwrap_or_default();
    Ok(ok_response(brainid_communal::geo::get_geo_location(&ip)))
}
pub fn router() -> Router<AppState> {
    Router::new()
        .route(
            &format!("{API_PREFIX}/setting/security/basic/config"),
            get(security_basic_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/basic/save"),
            post(security_basic_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/defense_policy/config"),
            get(defense_policy_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/defense_policy/save"),
            post(defense_policy_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/config"),
            get(password_policy_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/save"),
            post(password_policy_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/security/password_policy/weak_password_lib"),
            get(weak_password_lib),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/mail_provider/config"),
            get(mail_provider_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/mail_provider/save"),
            post(mail_provider_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/mail_provider/disable"),
            put(mail_provider_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/mail_provider/test"),
            get(mail_provider_test),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/sms_provider/config"),
            get(sms_provider_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/sms_provider/save"),
            post(sms_provider_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/sms_provider/disable"),
            put(sms_provider_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/message/sms_provider/test"),
            get(sms_provider_test),
        )
        .route(
            &format!("{API_PREFIX}/setting/storage/config"),
            get(storage_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/storage/save"),
            post(storage_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/storage/disable"),
            put(storage_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/geo_ip/config"),
            get(geoip_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/geo_ip/save"),
            post(geoip_save),
        )
        .route(
            &format!("{API_PREFIX}/setting/geo_ip/disable"),
            put(geoip_disable),
        )
        .route(
            &format!("{API_PREFIX}/setting/geo_ip/get_location"),
            get(geoip_get_location),
        )
        .route(
            &format!("{API_PREFIX}/setting/mail_template/list"),
            get(mail_template_list),
        )
        .route(
            &format!("{API_PREFIX}/setting/mail_template/{{type}}"),
            get(mail_template_get),
        )
        .route(
            &format!("{API_PREFIX}/setting/mail_template/save_custom/{{type}}"),
            put(mail_template_save_custom),
        )
        .route(
            &format!("{API_PREFIX}/setting/mail_template/disable_custom/{{type}}"),
            put(mail_template_disable_custom),
        )
        .route(
            &format!("{API_PREFIX}/setting/sms_template/list"),
            get(sms_template_list),
        )
}

async fn security_basic_get(State(state): State<AppState>) -> ApiResult<Response> {
    let values = db::load_settings_map(&state.pool, SECURITY_BASIC_KEY).await?;
    let result = svc::security_basic_config(&svc::MapSettings { values })?;
    Ok(ok_response(result))
}

async fn security_basic_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<SecurityBasicSaveParam>,
) -> ApiResult<Response> {
    svc::validate_security_basic_save(&param)?;
    let items = svc::security_basic_settings(&param);
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    for (name, value) in &items {
        db::upsert_scalar_setting(&mut tx, name, value, &actor).await?;
    }
    tx.commit().await?;
    crate::session_termination::terminate_all_mgt_sessions_except(&state, &identity.session_id)
        .await?;
    Ok(ok_response(true))
}

async fn defense_policy_get(State(state): State<AppState>) -> ApiResult<Response> {
    let values = db::load_settings_map(&state.pool, SECURITY_DEFENSE_POLICY_KEY).await?;
    let result = svc::security_defense_policy_config(&svc::MapSettings { values })?;
    Ok(ok_response(result))
}

async fn defense_policy_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<SecurityDefensePolicyParam>,
) -> ApiResult<Response> {
    let items = svc::security_defense_policy_settings(&param)?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    for (name, value) in &items {
        db::upsert_scalar_setting(&mut tx, name, value, &actor).await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn password_policy_get(State(state): State<AppState>) -> ApiResult<Response> {
    let values = db::load_settings_map(&state.pool, PASSWORD_POLICY_KEYS).await?;
    let result = svc::password_policy_config(&svc::MapSettings { values })?;
    Ok(ok_response(result))
}

async fn password_policy_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<PasswordPolicySaveParam>,
) -> ApiResult<Response> {
    let values = db::load_settings_map(&state.pool, PASSWORD_POLICY_KEYS).await?;
    svc::validate_password_policy_save(&param, &svc::MapSettings { values })?;
    let items = svc::password_policy_settings(&param);
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    for (name, value) in &items {
        db::upsert_scalar_setting(&mut tx, name, value, &actor).await?;
    }
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn weak_password_lib() -> Response {
    ok_response(svc::weak_password_lib_list())
}

async fn mail_provider_get(State(state): State<AppState>) -> ApiResult<Response> {
    let entity = db::load_setting(&state.pool, svc::MESSAGE_PROVIDER_EMAIL).await?;
    let result = svc::mail_provider_config_result(entity.as_ref())?;
    Ok(ok_response(result))
}

async fn mail_provider_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<MailProviderSaveParam>,
) -> ApiResult<Response> {
    let incoming = param.secret.as_deref();
    let encrypted_secret = if crate::services::secret_mask::is_unchanged_secret(incoming) {
        stored_mail_secret(&state, param.provider).await?
    } else {
        db::encrypt_secret(&state.pool, incoming.unwrap_or_default().trim()).await?
    };
    let config = svc::build_mail_provider_config(&param, encrypted_secret)?;
    let entity = svc::mail_provider_config_to_setting(&config)?;
    let actor = actor(&identity);
    let (name, value, desc) = svc::setting_upsert(&entity);
    let mut tx = state.pool.begin().await?;
    db::upsert_setting_with_desc(&mut tx, &name, &value, &desc, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn mail_provider_disable(State(state): State<AppState>) -> ApiResult<Response> {
    db::delete_setting(&state.pool, svc::MESSAGE_PROVIDER_EMAIL).await?;
    Ok(ok_response(true))
}

async fn sms_provider_get(State(state): State<AppState>) -> ApiResult<Response> {
    let entity = db::load_setting(&state.pool, svc::MESSAGE_SMS_PROVIDER).await?;
    let result = svc::sms_provider_config_result(entity.as_ref())?;
    Ok(ok_response(result))
}

fn sms_secret_field(provider: brainid_communal::message::enums::SmsProvider) -> &'static str {
    match provider {
        brainid_communal::message::enums::SmsProvider::Qiniu => "secretKey",
        brainid_communal::message::enums::SmsProvider::Aliyun => "accessKeySecret",
        brainid_communal::message::enums::SmsProvider::Tencent => "secretKey",
    }
}

async fn sms_provider_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<SmsProviderSaveParam>,
) -> ApiResult<Response> {
    let Some(provider) = param.provider else {
        return Err(ApiError(svc::constraint_violation(&[
            brainid_support::i18n::Messages::get0("validation.mgt.sms_provider.required"),
        ])));
    };
    let incoming = param
        .config
        .as_ref()
        .and_then(|map| map.get(sms_secret_field(provider)))
        .and_then(serde_json::Value::as_str);
    let encrypted_secret = if crate::services::secret_mask::is_unchanged_secret(incoming) {
        stored_sms_secret(&state, provider).await?
    } else {
        db::encrypt_secret(&state.pool, incoming.unwrap_or_default().trim()).await?
    };
    let config = svc::build_sms_provider_config(&param, encrypted_secret)?;
    let entity = svc::sms_provider_config_to_setting(&config)?;
    let actor = actor(&identity);
    let (name, value, desc) = svc::setting_upsert(&entity);
    let mut tx = state.pool.begin().await?;
    db::upsert_setting_with_desc(&mut tx, &name, &value, &desc, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn sms_provider_disable(State(state): State<AppState>) -> ApiResult<Response> {
    db::delete_setting(&state.pool, svc::MESSAGE_SMS_PROVIDER).await?;
    Ok(ok_response(true))
}

async fn storage_get(State(state): State<AppState>) -> ApiResult<Response> {
    let entity = db::load_setting(&state.pool, STORAGE_PROVIDER_KEY).await?;
    let result = svc::storage_config_result(entity.as_ref())?;
    Ok(ok_response(result))
}

async fn storage_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(param): Json<StorageConfigSaveParam>,
) -> ApiResult<Response> {
    let Some(provider) = param.provider else {
        return Err(ApiError(svc::constraint_violation(&[
            brainid_support::i18n::Messages::get0("validation.mgt.storage_provider.required"),
        ])));
    };
    let secret_field = match provider {
        crate::models::setting::StorageProvider::AliyunOss => "accessKeySecret",
        crate::models::setting::StorageProvider::TencentCos => "secretKey",
        crate::models::setting::StorageProvider::QiniuKodo => "secretKey",
        crate::models::setting::StorageProvider::Minio => "secretKey",
        crate::models::setting::StorageProvider::S3 => "secretAccessKey",
    };
    let incoming = param
        .config
        .as_ref()
        .and_then(|map| map.get(secret_field))
        .and_then(serde_json::Value::as_str);
    let encrypted_secret = if crate::services::secret_mask::is_unchanged_secret(incoming) {
        stored_storage_secret(&state, provider).await?
    } else {
        db::encrypt_secret(&state.pool, incoming.unwrap_or_default().trim()).await?
    };
    let config = svc::build_storage_config(&param, encrypted_secret)?;
    let entity = svc::storage_config_to_setting(&config)?;
    let actor = actor(&identity);
    let (name, value, desc) = svc::setting_upsert(&entity);
    let mut tx = state.pool.begin().await?;
    db::upsert_setting_with_desc(&mut tx, &name, &value, &desc, &actor).await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn storage_disable(State(state): State<AppState>) -> ApiResult<Response> {
    db::delete_setting(&state.pool, STORAGE_PROVIDER_KEY).await?;
    Ok(ok_response(true))
}

async fn geoip_get(State(state): State<AppState>) -> ApiResult<Response> {
    let entity = db::load_setting(&state.pool, svc::IPADDRESS_SETTING_NAME).await?;
    let result = svc::geo_location_config_result(entity.as_ref())?;
    Ok(ok_response(result))
}

async fn geoip_save(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Json(mut param): Json<GeoIpProviderSaveParam>,
) -> ApiResult<Response> {
    let incoming = param
        .config
        .as_ref()
        .and_then(|map| map.get("sessionKey"))
        .and_then(serde_json::Value::as_str);
    let encrypted = if crate::services::secret_mask::is_unchanged_secret(incoming) {
        stored_geoip_secret(&state).await?
    } else {
        db::encrypt_secret(&state.pool, incoming.unwrap_or_default().trim()).await?
    };
    if let Some(map) = param.config.as_mut() {
        match &encrypted {
            Some(encrypted) => {
                map.insert(
                    "sessionKey".to_string(),
                    serde_json::Value::String(encrypted.clone()),
                );
            }
            None => {
                // Empty or masked values without a stored secret must never be persisted as-is.
                map.remove("sessionKey");
            }
        }
    }
    let config = svc::build_geo_location_config(&param)?;
    let desc = config
        .provider
        .as_ref()
        .and_then(|value| value.name.clone())
        .unwrap_or_else(|| "MAXMIND".to_string());
    let value = serde_json::to_string(&config).map_err(|_| {
        ApiError(brainid_support::exception::BrainIdException::new(
            brainid_support::i18n::Messages::get0("error.mgt.geolocation.serialize_failed"),
        ))
    })?;
    let actor = actor(&identity);
    let mut tx = state.pool.begin().await?;
    db::upsert_setting_with_desc(&mut tx, svc::IPADDRESS_SETTING_NAME, &value, &desc, &actor)
        .await?;
    tx.commit().await?;
    Ok(ok_response(true))
}

async fn geoip_disable(State(state): State<AppState>) -> ApiResult<Response> {
    db::delete_setting(&state.pool, svc::IPADDRESS_SETTING_NAME).await?;
    Ok(ok_response(true))
}

fn mail_template_from_row(row: &PgRow) -> Result<MailTemplateEntity, sqlx::Error> {
    let type_code: Option<String> = row.try_get("type_")?;
    Ok(MailTemplateEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        r#type: type_code.as_deref().and_then(MailType::from_code),
        sender: row.try_get("sender_")?,
        subject: row.try_get("subject_")?,
        content: row.try_get("content_")?,
    })
}

async fn load_mail_template(
    state: &AppState,
    mail_type: MailType,
) -> Result<Option<MailTemplateEntity>, sqlx::Error> {
    let row = sqlx::query(
        "SELECT id_, type_, sender_, subject_, content_, create_by, create_time, update_by, update_time, remark_ FROM brainid_mail_template WHERE type_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
    )
    .bind(mail_type.code_str())
    .fetch_optional(&state.pool)
    .await?;
    row.as_ref().map(mail_template_from_row).transpose()
}

async fn mail_template_list(State(state): State<AppState>) -> ApiResult<Response> {
    let rows = sqlx::query(
        "SELECT id_, type_, sender_, subject_, content_, create_by, create_time, update_by, update_time, remark_ FROM brainid_mail_template WHERE (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .fetch_all(&state.pool)
    .await?;
    let mut templates = Vec::new();
    for row in &rows {
        templates.push(mail_template_from_row(row)?);
    }
    Ok(ok_response(svc::email_template_list(
        &templates,
        language_from_locale(),
    )))
}

async fn mail_template_get(
    State(state): State<AppState>,
    Path(mail_type): Path<String>,
) -> ApiResult<Response> {
    let Some(mail_type) = MailType::from_code(&mail_type) else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            brainid_support::i18n::Messages::get0("error.communal.enum.type_not_found"),
        )));
    };
    let template = load_mail_template(&state, mail_type).await?;
    let result = match template {
        Some(template) => svc::email_template_by_type(&template),
        None => svc::default_email_template(mail_type, language_from_locale()),
    };
    Ok(ok_response(result))
}

fn validate_email_template(param: &EmailCustomTemplateSaveParam) -> ApiResult<()> {
    let mut messages = Vec::new();
    if param
        .sender
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(brainid_support::i18n::Messages::get0(
            "validation.mgt.sender.required",
        ));
    }
    if param
        .subject
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(brainid_support::i18n::Messages::get0(
            "validation.mgt.email_subject.required",
        ));
    }
    if param
        .content
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        messages.push(brainid_support::i18n::Messages::get0(
            "validation.mgt.email_content.required",
        ));
    }
    if !messages.is_empty() {
        return Err(ApiError(svc::constraint_violation(&messages)));
    }
    Ok(())
}

async fn mail_template_save_custom(
    State(state): State<AppState>,
    Extension(identity): Extension<AdminIdentity>,
    Path(mail_type): Path<String>,
    Json(param): Json<EmailCustomTemplateSaveParam>,
) -> ApiResult<Response> {
    let Some(mail_type) = MailType::from_code(&mail_type) else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            brainid_support::i18n::Messages::get0("error.communal.enum.type_not_found"),
        )));
    };
    validate_email_template(&param)?;
    let actor = actor(&identity);
    let existing = load_mail_template(&state, mail_type).await?;
    let entity = match existing {
        Some(template) => svc::apply_email_template_update(&template, &param),
        None => svc::email_template_entity_from_param(&param, mail_type),
    };
    let id = entity
        .base
        .id
        .clone()
        .unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
    sqlx::query(
        "INSERT INTO brainid_mail_template (id_, type_, sender_, subject_, content_, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $6, $6, '', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (type_, is_deleted) DO UPDATE SET sender_ = EXCLUDED.sender_, subject_ = EXCLUDED.subject_, content_ = EXCLUDED.content_, update_by = EXCLUDED.update_by, update_time = CURRENT_TIMESTAMP",
    )
    .bind(&id)
    .bind(mail_type.code_str())
    .bind(entity.sender.as_deref())
    .bind(entity.subject.as_deref())
    .bind(entity.content.as_deref())
    .bind(&actor)
    .execute(&state.pool)
    .await?;
    Ok(ok_response(true))
}

async fn mail_template_disable_custom(
    State(state): State<AppState>,
    Path(mail_type): Path<String>,
) -> ApiResult<Response> {
    let Some(mail_type) = MailType::from_code(&mail_type) else {
        return Err(ApiError(brainid_support::exception::BrainIdException::new(
            brainid_support::i18n::Messages::get0("error.communal.enum.type_not_found"),
        )));
    };
    sqlx::query("DELETE FROM brainid_mail_template WHERE type_ = $1")
        .bind(mail_type.code_str())
        .execute(&state.pool)
        .await?;
    Ok(empty_ok_response())
}

async fn sms_template_list(
    Query(query): Query<std::collections::HashMap<String, String>>,
) -> Response {
    let language = query
        .get("language")
        .and_then(|value| Language::from_code(value))
        .unwrap_or(Language::Zh);
    ok_response(svc::sms_template_list(language))
}
