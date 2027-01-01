use std::collections::BTreeMap;

use brainid_communal::entity::setting::config::TemplateConfig;
use brainid_communal::entity::setting::{MailTemplateEntity, SettingEntity};
use brainid_communal::enums::{Language, MailType};
use brainid_communal::message::enums::{MailProvider, MailSafetyType, SmsProvider};
use brainid_core::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_ACCOUNT_CHECK, PASSWORD_POLICY_BIGGEST_LENGTH, PASSWORD_POLICY_COMPLEXITY,
    PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, PASSWORD_POLICY_DEFAULT_SETTINGS,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
    PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK, PASSWORD_POLICY_LEAST_LENGTH,
    PASSWORD_POLICY_NOT_SAME_CHARS, PASSWORD_POLICY_VALID_DAYS,
    PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS, PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
};
use brainid_core::setting::security_setting_constants::{
    SECURITY_BASIC_DEFAULT_SETTINGS, SECURITY_BASIC_REMEMBER_ME_VALID_TIME,
    SECURITY_BASIC_SESSION_VALID_TIME, SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
    SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY, SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
    SECURITY_DEFENSE_POLICY_FAILURE_COUNT, SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION,
    SECURITY_SESSION_MAXIMUM, VERIFY_CODE_VALID_TIME,
};
use brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY;
use brainid_core::setting::{SettingRepository, parse_i64_setting, value_or_default};
use brainid_support::constant::DEFAULT_ADMIN_USERNAME;
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::exception::CONSTRAINT_VIOLATION_EXCEPTION;
use brainid_support::i18n::Messages;
use brainid_support::security::password::PasswordComplexityRule;
use brainid_support::security::password::weak::{DefaultPasswordWeakLib, PasswordWeakLib};
use brainid_support::util::email::is_email_validate;
use brainid_support::util::html::{escape as html_escape, unescape as html_unescape};
use brainid_support::util::phone::{get_phone_area_code, get_phone_number};
use serde::{Deserialize, Serialize};

use crate::models::setting::{
    AdministratorListResult, AdministratorResult, AdministratorUpdateParam,
    EmailCustomTemplateSaveParam, EmailProviderConfigResult, EmailTemplateListResult,
    EmailTemplateResult, GeoIpProviderResult, GeoIpProviderSaveParam, MailProviderConfig,
    MailProviderSaveParam, MaxmindProviderConfig, PasswordPolicyConfigResult,
    PasswordPolicySaveParam, SecurityBasicConfigResult, SecurityBasicSaveParam,
    SecurityDefensePolicyConfigResult, SecurityDefensePolicyParam, SmsProviderConfigDetail,
    SmsProviderConfigResult, SmsProviderSaveParam, StorageConfigDetail, StorageProvider,
    StorageProviderConfigResult, WeakPasswordLibListResult,
};

pub const MESSAGE_PROVIDER_EMAIL: &str =
    brainid_core::setting::message_setting_constants::MESSAGE_PROVIDER_EMAIL;
pub const MESSAGE_SMS_PROVIDER: &str =
    brainid_core::setting::message_setting_constants::MESSAGE_SMS_PROVIDER;
pub const IPADDRESS_SETTING_NAME: &str =
    brainid_core::setting::geo_ip_provider_constants::IPADDRESS_SETTING_NAME;
pub const MAXMIND_PROVIDER: &str = "maxmind";
pub const DEFAULT_GEOIP_PROVIDER: &str = "default";

pub async fn load_content_security_policy(pool: &sqlx::PgPool) -> Result<String, BrainIdException> {
    let values = crate::handlers::db::load_settings_map(
        pool,
        &[
            SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
            STORAGE_PROVIDER_KEY,
        ],
    )
    .await
    .map_err(|error| BrainIdException::new(error.to_string()))?;
    content_security_policy_from_values(values)
}

pub fn content_security_policy_from_values(
    values: BTreeMap<String, String>,
) -> Result<String, BrainIdException> {
    let settings = MapSettings { values };
    brainid_core::security::configurer::resolve_content_security_policy(&settings)
        .map_err(|error| BrainIdException::new(error.to_string()))
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StoredSmsConfig {
    pub provider: Option<SmsProvider>,
    pub language: Option<Language>,
    pub config: Option<SmsProviderConfigDetail>,
    pub templates: Vec<TemplateConfig>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GeoLocationProviderRef {
    pub provider: Option<String>,
    pub name: Option<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StoredGeoLocationProviderConfig {
    pub provider: Option<GeoLocationProviderRef>,
    pub config: Option<MaxmindProviderConfig>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct StoredStorageConfig {
    pub provider: Option<StorageProvider>,
    pub config: Option<StorageConfigDetail>,
}

fn setting_value(
    repository: &dyn SettingRepository,
    name: &str,
    defaults: &[(&str, &str)],
) -> Result<String, BrainIdException> {
    value_or_default(repository, name, defaults).map_err(|error| error.into_brain_id_exception())
}

fn parse_i32_setting(
    repository: &dyn SettingRepository,
    name: &str,
    defaults: &[(&str, &str)],
) -> Result<i32, BrainIdException> {
    let value = setting_value(repository, name, defaults)?;
    let parsed =
        parse_i64_setting(name, &value).map_err(|error| error.into_brain_id_exception())?;
    i32::try_from(parsed).map_err(|_| {
        BrainIdException::new(Messages::get(
            "error.mgt.common.operation_failed",
            &[name.to_string(), value.clone()],
        ))
    })
}

pub fn security_basic_config(
    repository: &dyn SettingRepository,
) -> Result<SecurityBasicConfigResult, BrainIdException> {
    Ok(SecurityBasicConfigResult {
        session_valid_time: Some(parse_i32_setting(
            repository,
            SECURITY_BASIC_SESSION_VALID_TIME,
            SECURITY_BASIC_DEFAULT_SETTINGS,
        )?),
        verify_code_valid_time: Some(parse_i32_setting(
            repository,
            VERIFY_CODE_VALID_TIME,
            SECURITY_BASIC_DEFAULT_SETTINGS,
        )?),
        remember_me_valid_time: Some(parse_i32_setting(
            repository,
            SECURITY_BASIC_REMEMBER_ME_VALID_TIME,
            SECURITY_BASIC_DEFAULT_SETTINGS,
        )?),
        session_maximum: Some(parse_i32_setting(
            repository,
            SECURITY_SESSION_MAXIMUM,
            SECURITY_BASIC_DEFAULT_SETTINGS,
        )?),
    })
}

pub fn security_basic_settings(param: &SecurityBasicSaveParam) -> Vec<(String, String)> {
    let mut settings = Vec::new();
    if let Some(value) = param.session_valid_time {
        settings.push((
            SECURITY_BASIC_SESSION_VALID_TIME.to_string(),
            value.to_string(),
        ));
    }
    if let Some(value) = param.remember_me_valid_time {
        settings.push((
            SECURITY_BASIC_REMEMBER_ME_VALID_TIME.to_string(),
            value.to_string(),
        ));
    }
    if let Some(value) = param.session_maximum {
        settings.push((SECURITY_SESSION_MAXIMUM.to_string(), value.to_string()));
    }
    if let Some(value) = param.verify_code_valid_time {
        settings.push((VERIFY_CODE_VALID_TIME.to_string(), value.to_string()));
    }
    settings
}

pub fn security_defense_policy_config(
    repository: &dyn SettingRepository,
) -> Result<SecurityDefensePolicyConfigResult, BrainIdException> {
    Ok(SecurityDefensePolicyConfigResult {
        content_security_policy: Some(setting_value(
            repository,
            SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
            SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
        )?),
        auto_unlock_time: Some(parse_i32_setting(
            repository,
            SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME,
            SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
        )?),
        login_failure_duration: Some(parse_i32_setting(
            repository,
            SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION,
            SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
        )?),
        login_failure_count: Some(parse_i32_setting(
            repository,
            SECURITY_DEFENSE_POLICY_FAILURE_COUNT,
            SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS,
        )?),
    })
}

pub fn validate_content_security_policy(policy: &str) -> Result<(), BrainIdException> {
    let invalid = || {
        BrainIdException::new(Messages::get0(
            "error.mgt.security.invalid_content_security_policy",
        ))
    };
    if policy.trim().is_empty() {
        return Err(invalid());
    }
    let mut seen = Vec::new();
    for directive in policy.split(';') {
        let directive = directive.trim();
        if directive.is_empty() {
            continue;
        }
        let mut parts = directive.split_whitespace();
        let name = parts.next().ok_or_else(invalid)?;
        if !name
            .chars()
            .all(|character| character.is_ascii_alphanumeric() || character == '-')
        {
            return Err(invalid());
        }
        let lower = name.to_ascii_lowercase();
        if seen.iter().any(|existing| existing == &lower) {
            return Err(invalid());
        }
        seen.push(lower);
        for source in parts {
            if source.contains('\n') || source.contains('\r') {
                return Err(invalid());
            }
        }
    }
    if seen.is_empty() {
        return Err(invalid());
    }
    Ok(())
}

pub fn security_defense_policy_settings(
    param: &SecurityDefensePolicyParam,
) -> Result<Vec<(String, String)>, BrainIdException> {
    if let Some(policy) = param.content_security_policy.as_deref() {
        validate_content_security_policy(policy)?;
    }
    let mut settings = Vec::new();
    if let Some(value) = param.content_security_policy.as_deref() {
        settings.push((
            SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY.to_string(),
            value.to_string(),
        ));
    }
    if let Some(value) = param.login_failure_duration {
        settings.push((
            SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION.to_string(),
            value.to_string(),
        ));
    }
    if let Some(value) = param.login_failure_count {
        settings.push((
            SECURITY_DEFENSE_POLICY_FAILURE_COUNT.to_string(),
            value.to_string(),
        ));
    }
    if let Some(value) = param.auto_unlock_time {
        settings.push((
            SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME.to_string(),
            value.to_string(),
        ));
    }
    Ok(settings)
}

pub fn password_policy_config(
    repository: &dyn SettingRepository,
) -> Result<PasswordPolicyConfigResult, BrainIdException> {
    let complexity_code = setting_value(
        repository,
        PASSWORD_POLICY_COMPLEXITY,
        PASSWORD_POLICY_DEFAULT_SETTINGS,
    )?;
    let complexity = PasswordComplexityRule::from_code(&complexity_code)?;
    let custom_weak_password = repository
        .find_by_name(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD)
        .map_err(|error| error.into_brain_id_exception())?
        .map(|value| value.split(',').collect::<Vec<_>>().join("\n"))
        .unwrap_or_default();
    let boolean = |name: &str| -> Result<bool, BrainIdException> {
        Ok(
            setting_value(repository, name, PASSWORD_POLICY_DEFAULT_SETTINGS)?
                .eq_ignore_ascii_case("true"),
        )
    };
    Ok(PasswordPolicyConfigResult {
        password_biggest_length: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_BIGGEST_LENGTH,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
        password_least_length: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_LEAST_LENGTH,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
        password_complexity: Some(complexity),
        custom_weak_password: Some(custom_weak_password),
        weak_password_check: Some(boolean(PASSWORD_POLICY_WEAK_PASSWORD_CHECK)?),
        include_account_check: Some(boolean(PASSWORD_POLICY_ACCOUNT_CHECK)?),
        not_same_chars: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_NOT_SAME_CHARS,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
        history_password_check: Some(boolean(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK)?),
        history_password_check_count: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
        illegal_sequence_check: Some(boolean(PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK)?),
        password_valid_days: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_VALID_DAYS,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
        password_valid_warn_before_days: Some(parse_i32_setting(
            repository,
            PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS,
            PASSWORD_POLICY_DEFAULT_SETTINGS,
        )?),
    })
}

pub fn normalize_custom_weak_passwords(custom: &str) -> String {
    let mut values: Vec<String> = Vec::new();
    for line in custom.split('\n') {
        let line = line.trim();
        if !line.is_empty() && !values.iter().any(|existing| existing == line) {
            values.push(line.to_string());
        }
    }
    values.join(",")
}

pub fn password_policy_settings(param: &PasswordPolicySaveParam) -> Vec<(String, String)> {
    let mut settings = Vec::new();
    macro_rules! push_i32 {
        ($field:expr, $key:expr) => {
            if let Some(value) = $field {
                settings.push(($key.to_string(), value.to_string()));
            }
        };
    }
    macro_rules! push_bool {
        ($field:expr, $key:expr) => {
            if let Some(value) = $field {
                settings.push(($key.to_string(), value.to_string()));
            }
        };
    }
    push_i32!(
        param.password_biggest_length,
        PASSWORD_POLICY_BIGGEST_LENGTH
    );
    push_i32!(param.password_least_length, PASSWORD_POLICY_LEAST_LENGTH);
    if let Some(value) = param.password_complexity {
        settings.push((
            PASSWORD_POLICY_COMPLEXITY.to_string(),
            value.code().to_string(),
        ));
    }
    push_bool!(
        param.weak_password_check,
        PASSWORD_POLICY_WEAK_PASSWORD_CHECK
    );
    push_bool!(param.include_account_check, PASSWORD_POLICY_ACCOUNT_CHECK);
    push_i32!(param.not_same_chars, PASSWORD_POLICY_NOT_SAME_CHARS);
    push_bool!(
        param.history_password_check,
        PASSWORD_POLICY_HISTORY_PASSWORD_CHECK
    );
    push_i32!(
        param.history_password_check_count,
        PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT
    );
    push_bool!(
        param.illegal_sequence_check,
        PASSWORD_POLICY_ILLEGAL_SEQUENCE_CHECK
    );
    push_i32!(param.password_valid_days, PASSWORD_POLICY_VALID_DAYS);
    push_i32!(
        param.password_valid_warn_before_days,
        PASSWORD_POLICY_VALID_WARN_BEFORE_DAYS
    );
    if let Some(custom) = param.custom_weak_password.as_deref() {
        settings.push((
            PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD.to_string(),
            normalize_custom_weak_passwords(custom),
        ));
    }
    settings
}

pub fn validate_password_policy_save(
    param: &PasswordPolicySaveParam,
    repository: &dyn SettingRepository,
) -> Result<(), BrainIdException> {
    let current = password_policy_config(repository)?;
    let least = param
        .password_least_length
        .or(current.password_least_length);
    let biggest = param
        .password_biggest_length
        .or(current.password_biggest_length);
    if let (Some(least), Some(biggest)) = (least, biggest)
        && least > biggest
    {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.password_policy.length_range",
        )]));
    }
    Ok(())
}

pub fn weak_password_lib_list() -> Vec<WeakPasswordLibListResult> {
    let library = DefaultPasswordWeakLib::new();
    let words = library.word_list();
    words
        .into_iter()
        .map(|value| WeakPasswordLibListResult { value: Some(value) })
        .collect()
}

pub fn constraint_violation(messages: &[String]) -> BrainIdException {
    BrainIdException::detailed(CONSTRAINT_VIOLATION_EXCEPTION, messages.join(","), 400)
}

pub fn validate_system_name(value: &str) -> Result<String, BrainIdException> {
    use brainid_core::system_config::{SystemNameError, normalize_system_name};

    normalize_system_name(value).map_err(|error| {
        let key = match error {
            SystemNameError::Required => "validation.mgt.system_name.required",
            SystemNameError::TooLong => "validation.mgt.system_name.too_long",
            SystemNameError::Invalid => "validation.mgt.system_name.invalid",
        };
        BrainIdException::with_status(Messages::get0(key), 400)
    })
}

pub fn prepare_system_icon_upload(
    data: &[u8],
) -> Result<brainid_core::system_config::PreparedSystemIcon, BrainIdException> {
    use brainid_core::system_config::{SystemIconError, prepare_system_icon};

    prepare_system_icon(data).map_err(|error| {
        let key = match error {
            SystemIconError::Empty => "validation.mgt.system_icon.required",
            SystemIconError::TooLarge => "validation.mgt.system_icon.too_large",
            SystemIconError::Unsupported => "validation.mgt.system_icon.unsupported",
        };
        BrainIdException::with_status(Messages::get0(key), 400)
    })
}

fn required_string(messages: &mut Vec<String>, value: Option<&str>, key: &str) {
    if value.is_none_or(|text| text.trim().is_empty()) {
        messages.push(Messages::get0(key));
    }
}

pub fn build_mail_provider_config(
    param: &MailProviderSaveParam,
    encrypted_secret: Option<String>,
) -> Result<MailProviderConfig, BrainIdException> {
    let provider = param.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.mail_provider.required")])
    })?;
    if param.language.is_none() {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.language.required",
        )]));
    }
    let mut messages = Vec::new();
    required_string(
        &mut messages,
        param.username.as_deref(),
        "validation.communal.mail_provider.username.required",
    );
    required_string(
        &mut messages,
        encrypted_secret.as_deref(),
        "validation.communal.mail_provider.password.required",
    );
    let (smtp_url, port, safety_type) = match provider {
        MailProvider::Customize => (param.smtp_url.clone(), param.port, param.safety_type),
        other => (
            other.smtp_url().map(str::to_string),
            other.ssl_port().map(i32::from),
            Some(MailSafetyType::Ssl),
        ),
    };
    required_string(
        &mut messages,
        smtp_url.as_deref(),
        "validation.communal.mail_provider.smtp_host.required",
    );
    if port.is_none() {
        messages.push(Messages::get0(
            "validation.communal.mail_provider.port.required",
        ));
    }
    if safety_type.is_none() {
        messages.push(Messages::get0(
            "validation.communal.mail_provider.security_mode.required",
        ));
    }
    if !messages.is_empty() {
        return Err(constraint_violation(&messages));
    }
    Ok(MailProviderConfig {
        provider: Some(provider),
        smtp_url,
        port,
        safety_type,
        username: param.username.clone(),
        secret: encrypted_secret,
        language: param.language,
    })
}

pub fn mail_provider_config_to_setting(
    config: &MailProviderConfig,
) -> Result<SettingEntity, BrainIdException> {
    let provider = config.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0(
            "validation.communal.mail_provider.platform.required",
        )])
    })?;
    let value = serde_json::to_string(config)
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.mail.serialize_failed")))?;
    Ok(SettingEntity {
        base: brainid_support::repository::base::BaseEntity::default(),
        name: Some(MESSAGE_PROVIDER_EMAIL.to_string()),
        desc: Some(format!(
            "{}{}",
            Messages::get0("display.message_channel.mail"),
            provider.desc()
        )),
        value: Some(value),
    })
}

pub fn mail_provider_config_result(
    entity: Option<&SettingEntity>,
) -> Result<EmailProviderConfigResult, BrainIdException> {
    let Some(entity) = entity else {
        return Ok(EmailProviderConfigResult {
            enabled: Some(false),
            ..Default::default()
        });
    };
    let config: MailProviderConfig = serde_json::from_str(entity.value.as_deref().unwrap_or("{}"))
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.mail.parse_failed")))?;
    let (secret, has_secret) =
        crate::services::secret_mask::mask_secret_field(config.secret.as_deref());
    Ok(EmailProviderConfigResult {
        provider: config.provider,
        port: config.port,
        safety_type: config.safety_type,
        username: config.username,
        secret,
        smtp_url: config.smtp_url,
        language: Some(config.language.unwrap_or(Language::Zh)),
        enabled: Some(true),
        has_secret: Some(has_secret),
        ..Default::default()
    })
}

pub fn build_mail_provider_test_event(
    mail_type: MailType,
    receiver: &str,
    language: Language,
    uc_public_base_url: &str,
) -> brainid_core::message::rabbitmq::MailMsgEvent {
    let parameter =
        brainid_core::message::mail::build_test_mail_parameters(mail_type, uc_public_base_url);
    brainid_core::message::mail::build_mail_event(mail_type, receiver, parameter, language)
}

pub fn build_sms_provider_test_event(
    config: &brainid_communal::entity::setting::config::SmsConfig,
    sms_type: brainid_communal::enums::SmsType,
    receiver: &str,
    code_valid_time_minutes: i64,
) -> Result<Option<brainid_core::message::rabbitmq::SmsMsgEvent>, BrainIdException> {
    let parameters =
        brainid_core::message::sms::build_test_sms_parameters(sms_type, code_valid_time_minutes);
    brainid_core::message::sms::build_sms_event(config, sms_type, receiver, parameters)
        .map_err(brainid_core::error::CoreError::into_brain_id_exception)
}

fn config_string(map: &serde_json::Map<String, serde_json::Value>, key: &str) -> Option<String> {
    map.get(key)
        .and_then(serde_json::Value::as_str)
        .map(str::to_string)
}

pub fn build_sms_provider_config(
    param: &SmsProviderSaveParam,
    encrypted_secret: Option<String>,
) -> Result<StoredSmsConfig, BrainIdException> {
    let provider = param.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.sms_provider.required")])
    })?;
    let map = param.config.as_ref().ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.configuration.required")])
    })?;
    if param.language.is_none() {
        return Err(constraint_violation(&[Messages::get0(
            "validation.mgt.language.required",
        )]));
    }
    let mut messages = Vec::new();
    let detail = match provider {
        SmsProvider::Qiniu => {
            required_string(
                &mut messages,
                config_string(map, "accessKey").as_deref(),
                "validation.communal.qiniu_sms.access_key.required",
            );
            required_string(
                &mut messages,
                encrypted_secret.as_deref(),
                "validation.communal.qiniu_sms.secret_key.required",
            );
            SmsProviderConfigDetail {
                provider: Some(provider),
                access_key: config_string(map, "accessKey"),
                secret_key: encrypted_secret,
                ..Default::default()
            }
        }
        SmsProvider::Aliyun => {
            required_string(
                &mut messages,
                config_string(map, "accessKeyId").as_deref(),
                "validation.communal.aliyun_sms.access_key_id.required",
            );
            required_string(
                &mut messages,
                encrypted_secret.as_deref(),
                "validation.communal.aliyun_sms.access_key_secret.required",
            );
            required_string(
                &mut messages,
                config_string(map, "signName").as_deref(),
                "validation.communal.aliyun_sms.sign_name.required",
            );
            SmsProviderConfigDetail {
                provider: Some(provider),
                access_key_id: config_string(map, "accessKeyId"),
                access_key_secret: encrypted_secret,
                sign_name: config_string(map, "signName"),
                ..Default::default()
            }
        }
        SmsProvider::Tencent => {
            required_string(
                &mut messages,
                config_string(map, "secretId").as_deref(),
                "validation.communal.tencent_sms.secret_id.required",
            );
            required_string(
                &mut messages,
                encrypted_secret.as_deref(),
                "validation.communal.tencent_sms.secret_key.required",
            );
            required_string(
                &mut messages,
                config_string(map, "sdkAppId").as_deref(),
                "validation.communal.tencent_sms.app_id.required",
            );
            required_string(
                &mut messages,
                config_string(map, "signName").as_deref(),
                "validation.communal.tencent_sms.sign.required",
            );
            required_string(
                &mut messages,
                config_string(map, "region").as_deref(),
                "validation.communal.tencent_sms.region.required",
            );
            SmsProviderConfigDetail {
                provider: Some(provider),
                secret_id: config_string(map, "secretId"),
                secret_key: encrypted_secret,
                sdk_app_id: config_string(map, "sdkAppId"),
                sign_name: config_string(map, "signName"),
                region: config_string(map, "region"),
                ..Default::default()
            }
        }
    };
    if !messages.is_empty() {
        return Err(constraint_violation(&messages));
    }
    Ok(StoredSmsConfig {
        provider: Some(provider),
        language: param.language,
        config: Some(detail),
        templates: param.templates.clone(),
    })
}

pub fn sms_provider_config_to_setting(
    config: &StoredSmsConfig,
) -> Result<SettingEntity, BrainIdException> {
    let provider = config.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.sms_provider.required")])
    })?;
    let value = serde_json::to_string(config)
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.sms.serialize_failed")))?;
    Ok(SettingEntity {
        base: brainid_support::repository::base::BaseEntity::default(),
        name: Some(MESSAGE_SMS_PROVIDER.to_string()),
        desc: Some(format!(
            "{}{}",
            Messages::get0("display.message_channel.sms"),
            provider.desc()
        )),
        value: Some(value),
    })
}

pub fn sms_provider_config_result(
    entity: Option<&SettingEntity>,
) -> Result<SmsProviderConfigResult, BrainIdException> {
    let Some(entity) = entity else {
        return Ok(SmsProviderConfigResult {
            enabled: Some(false),
            ..Default::default()
        });
    };
    let mut config: StoredSmsConfig = serde_json::from_str(entity.value.as_deref().unwrap_or("{}"))
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.common.operation_failed")))?;
    let mut has_secret = false;
    if let Some(detail) = config.config.as_mut() {
        let stored = match config.provider {
            Some(SmsProvider::Aliyun) => detail.access_key_secret.as_deref(),
            _ => detail.secret_key.as_deref(),
        };
        let (masked, present) = crate::services::secret_mask::mask_secret_field(stored);
        has_secret = present;
        match config.provider {
            Some(SmsProvider::Aliyun) => detail.access_key_secret = masked,
            _ => detail.secret_key = masked,
        }
    }
    Ok(SmsProviderConfigResult {
        provider: config.provider,
        config: config.config,
        templates: Some(config.templates),
        enabled: Some(true),
        language: Some(config.language.unwrap_or(Language::Zh).locale().to_string()),
        desc: None,
        has_secret: Some(has_secret),
    })
}

pub fn normalize_storage_url(url: &str) -> String {
    url.trim_end_matches('/').to_string()
}

pub fn build_storage_config(
    param: &crate::models::setting::StorageConfigSaveParam,
    encrypted_secret: Option<String>,
) -> Result<StoredStorageConfig, BrainIdException> {
    let provider = param.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.storage_provider.required")])
    })?;
    let map = param.config.as_ref().ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.storage_config.required")])
    })?;
    let mut messages = Vec::new();
    let domain = config_string(map, "domain").map(|value| normalize_storage_url(&value));
    required_string(
        &mut messages,
        domain.as_deref(),
        "validation.communal.storage.access_domain.required",
    );
    let endpoint = config_string(map, "endpoint").map(|value| normalize_storage_url(&value));
    let bucket = config_string(map, "bucket");
    let location = config_string(map, "location").unwrap_or_else(|| "BrainID".to_string());
    let mut detail = StorageConfigDetail {
        domain,
        location: Some(location),
        endpoint: endpoint.clone(),
        bucket: bucket.clone(),
        ..Default::default()
    };
    match provider {
        StorageProvider::AliyunOss => {
            detail.access_key_id = config_string(map, "accessKeyId");
            detail.access_key_secret = encrypted_secret;
            required_string(
                &mut messages,
                detail.access_key_id.as_deref(),
                "validation.communal.storage.access_key_id.required",
            );
            required_string(
                &mut messages,
                endpoint.as_deref(),
                "validation.communal.storage.endpoint.required",
            );
            required_string(
                &mut messages,
                bucket.as_deref(),
                "validation.communal.storage.bucket.required",
            );
        }
        StorageProvider::TencentCos => {
            detail.app_id = config_string(map, "appId");
            detail.secret_id = config_string(map, "secretId");
            detail.secret_key = encrypted_secret;
            detail.region = config_string(map, "region");
            required_string(
                &mut messages,
                detail.app_id.as_deref(),
                "validation.communal.storage.app_id.required",
            );
            required_string(
                &mut messages,
                detail.secret_id.as_deref(),
                "validation.communal.storage.secret_id.required",
            );
            required_string(
                &mut messages,
                detail.region.as_deref(),
                "validation.communal.storage.region.required",
            );
            required_string(
                &mut messages,
                bucket.as_deref(),
                "validation.communal.storage.bucket.required",
            );
        }
        StorageProvider::QiniuKodo => {
            detail.access_key = config_string(map, "accessKey");
            detail.secret_key = encrypted_secret;
            required_string(
                &mut messages,
                detail.access_key.as_deref(),
                "validation.communal.storage.access_key.required",
            );
            required_string(
                &mut messages,
                bucket.as_deref(),
                "validation.communal.storage.bucket.required",
            );
        }
        StorageProvider::Minio => {
            detail.access_key = config_string(map, "accessKey");
            detail.secret_key = encrypted_secret;
            required_string(
                &mut messages,
                detail.access_key.as_deref(),
                "validation.communal.storage.access_key.required",
            );
            required_string(
                &mut messages,
                endpoint.as_deref(),
                "validation.communal.storage.endpoint.required",
            );
            required_string(
                &mut messages,
                bucket.as_deref(),
                "validation.communal.storage.bucket.required",
            );
        }
        StorageProvider::S3 => {
            detail.access_key_id = config_string(map, "accessKeyId");
            detail.secret_access_key = encrypted_secret;
            detail.region = config_string(map, "region");
            required_string(
                &mut messages,
                detail.access_key_id.as_deref(),
                "validation.communal.storage.access_key_id.required",
            );
            required_string(
                &mut messages,
                endpoint.as_deref(),
                "validation.communal.storage.endpoint.required",
            );
            required_string(
                &mut messages,
                bucket.as_deref(),
                "validation.communal.storage.bucket.required",
            );
        }
    }
    if !messages.is_empty() {
        return Err(constraint_violation(&messages));
    }
    Ok(StoredStorageConfig {
        provider: Some(provider),
        config: Some(detail),
    })
}

pub fn storage_config_to_setting(
    config: &StoredStorageConfig,
) -> Result<SettingEntity, BrainIdException> {
    let provider = config.provider.ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.storage_provider.required")])
    })?;
    let value = serde_json::to_string(config)
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.storage.save_failed")))?;
    Ok(SettingEntity {
        base: brainid_support::repository::base::BaseEntity::default(),
        name: Some(STORAGE_PROVIDER_KEY.to_string()),
        desc: Some(Messages::get0(&format!(
            "display.storage_provider.{}",
            provider.code()
        ))),
        value: Some(value),
    })
}

pub fn storage_config_result(
    entity: Option<&SettingEntity>,
) -> Result<StorageProviderConfigResult, BrainIdException> {
    let Some(entity) = entity else {
        return Ok(StorageProviderConfigResult {
            enabled: Some(false),
            ..Default::default()
        });
    };
    let mut config: StoredStorageConfig =
        serde_json::from_str(entity.value.as_deref().unwrap_or("{}"))
            .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.storage.parse_failed")))?;
    let mut has_secret = false;
    if let Some(detail) = config.config.as_mut() {
        for field in [
            &mut detail.access_key_secret,
            &mut detail.secret_key,
            &mut detail.secret_access_key,
        ] {
            let (masked, present) =
                crate::services::secret_mask::mask_secret_field(field.as_deref());
            has_secret |= present;
            *field = masked;
        }
    }
    Ok(StorageProviderConfigResult {
        provider: config.provider,
        enabled: Some(true),
        config: config.config,
        has_secret: Some(has_secret),
    })
}

pub fn build_geo_location_config(
    param: &GeoIpProviderSaveParam,
) -> Result<StoredGeoLocationProviderConfig, BrainIdException> {
    let provider = param.provider.as_deref().unwrap_or_default();
    if provider == DEFAULT_GEOIP_PROVIDER {
        return Ok(StoredGeoLocationProviderConfig {
            provider: Some(GeoLocationProviderRef {
                provider: Some(DEFAULT_GEOIP_PROVIDER.to_string()),
                name: Some("ip2region".to_string()),
            }),
            config: None,
        });
    }
    if provider != MAXMIND_PROVIDER {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )));
    }
    let map = param.config.as_ref().ok_or_else(|| {
        constraint_violation(&[Messages::get0("validation.mgt.configuration.required")])
    })?;
    let session_key = config_string(map, "sessionKey");
    let mut messages = Vec::new();
    required_string(
        &mut messages,
        session_key.as_deref(),
        "validation.communal.maxmind.password.required",
    );
    if !messages.is_empty() {
        return Err(constraint_violation(&messages));
    }
    Ok(StoredGeoLocationProviderConfig {
        provider: Some(GeoLocationProviderRef {
            provider: Some(MAXMIND_PROVIDER.to_string()),
            name: Some("MAXMIND".to_string()),
        }),
        config: Some(MaxmindProviderConfig { session_key }),
    })
}

pub fn geo_location_config_result(
    entity: Option<&SettingEntity>,
) -> Result<Option<GeoIpProviderResult>, BrainIdException> {
    let Some(entity) = entity else {
        return Ok(None);
    };
    if entity
        .value
        .as_deref()
        .is_none_or(|value| value.trim().is_empty())
    {
        return Ok(None);
    }
    let config: StoredGeoLocationProviderConfig =
        serde_json::from_str(entity.value.as_deref().unwrap_or("{}")).map_err(|_| {
            BrainIdException::new(Messages::get0("error.mgt.geolocation.parse_failed"))
        })?;
    let provider = config
        .provider
        .as_ref()
        .and_then(|value| value.provider.clone())
        .unwrap_or_default();
    if provider != MAXMIND_PROVIDER && provider != DEFAULT_GEOIP_PROVIDER {
        return Ok(None);
    }
    let mut config = config.config;
    let mut has_secret = false;
    if let Some(session_key) = config.as_mut().and_then(|value| value.session_key.as_mut()) {
        let (masked, present) =
            crate::services::secret_mask::mask_secret_field(Some(session_key.as_str()));
        has_secret = present;
        if let Some(masked) = masked {
            *session_key = masked;
        }
    }
    Ok(Some(GeoIpProviderResult {
        provider: Some(provider),
        config,
        enabled: Some(true),
        has_secret: Some(has_secret),
    }))
}

pub fn email_template_by_type(template: &MailTemplateEntity) -> EmailTemplateResult {
    let mail_type = template.r#type.unwrap_or(MailType::Login);
    EmailTemplateResult {
        name: Some(mail_type.name()),
        sender: None,
        subject: None,
        content: Some(html_unescape(
            template.content.as_deref().unwrap_or_default(),
        )),
        desc: Some(mail_type.desc()),
        custom: Some(true),
    }
}

pub fn email_template_entity_from_param(
    param: &EmailCustomTemplateSaveParam,
    mail_type: MailType,
) -> MailTemplateEntity {
    MailTemplateEntity {
        base: brainid_support::repository::base::BaseEntity::default(),
        r#type: Some(mail_type),
        sender: param.sender.clone(),
        subject: param.subject.clone(),
        content: param.content.as_deref().map(html_escape),
    }
}

pub fn apply_email_template_update(
    template: &MailTemplateEntity,
    param: &EmailCustomTemplateSaveParam,
) -> MailTemplateEntity {
    let mut merged = template.clone();
    if param.sender.is_some() {
        merged.sender = param.sender.clone();
    }
    if param.subject.is_some() {
        merged.subject = param.subject.clone();
    }
    if param.content.is_some() {
        merged.content = param.content.as_deref().map(html_escape);
    }
    merged
}

pub fn read_email_content(mail_type: MailType, language: Language) -> String {
    let path = mail_type.content(Some(language));
    match path.as_str() {
        "mail/content/bind-mail-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/bind-mail-content_zh.html"),
        "mail/content/bind-mail-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/bind-mail-content_en.html"),
        "mail/content/login-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/login-content_zh.html"),
        "mail/content/login-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/login-content_en.html"),
        "mail/content/mfa-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/mfa-content_zh.html"),
        "mail/content/mfa-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/mfa-content_en.html"),
        "mail/content/password-soon-expired-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/password-soon-expired-content_zh.html"),
        "mail/content/password-soon-expired-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/password-soon-expired-content_en.html"),
        "mail/content/reset-password-confirm-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/reset-password-confirm-content_zh.html"),
        "mail/content/reset-password-confirm-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/reset-password-confirm-content_en.html"),
        "mail/content/reset-password-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/reset-password-content_zh.html"),
        "mail/content/reset-password-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/reset-password-content_en.html"),
        "mail/content/update-bind-mail-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/update-bind-mail-content_zh.html"),
        "mail/content/update-bind-mail-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/update-bind-mail-content_en.html"),
        "mail/content/update-password-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/update-password-content_zh.html"),
        "mail/content/update-password-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/update-password-content_en.html"),
        "mail/content/welcome-mail-content_zh.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/welcome-mail-content_zh.html"),
        "mail/content/welcome-mail-content_en.html" => include_str!("../../../../crates/brainid-communal/assets/mail/content/welcome-mail-content_en.html"),
        _ => "",
    }
    .to_string()
}

pub fn default_email_template(mail_type: MailType, language: Language) -> EmailTemplateResult {
    EmailTemplateResult {
        name: None,
        sender: Some(mail_type.sender(Some(language))),
        subject: Some(mail_type.subject(Some(language))),
        content: Some(html_unescape(&read_email_content(mail_type, language))),
        desc: Some(mail_type.desc()),
        custom: Some(false),
    }
}

pub fn email_template_list(
    entities: &[MailTemplateEntity],
    language: Language,
) -> Vec<EmailTemplateListResult> {
    let mut results: Vec<EmailTemplateListResult> = Vec::new();
    for mail_type in [
        MailType::BindEmail,
        MailType::UpdateBindMail,
        MailType::ForgetPassword,
        MailType::UpdatePassword,
        MailType::ResetPassword,
        MailType::ResetPasswordConfirm,
        MailType::Login,
        MailType::Mfa,
        MailType::PasswordSoonExpiredRemind,
        MailType::WelcomeMail,
    ] {
        results.push(EmailTemplateListResult {
            code: Some(mail_type.code_str().to_string()),
            name: Some(mail_type.name()),
            description: Some(mail_type.desc()),
            content: Some(html_unescape(&read_email_content(mail_type, language))),
            custom: None,
        });
    }
    for result in &mut results {
        for entity in entities {
            if entity.r#type.map(|value| value.code_str()) == result.code.as_deref() {
                result.custom = Some(true);
                result.content = Some(html_unescape(entity.content.as_deref().unwrap_or_default()));
            }
        }
    }
    results
}

pub fn administrator_list_result(
    entity: &brainid_communal::entity::account::UserEntity,
) -> AdministratorListResult {
    let mut phone = entity.phone.clone();
    if phone.as_deref().is_some_and(|value| !value.is_empty()) {
        let area = entity
            .phone_area_code
            .as_deref()
            .filter(|value| !value.is_empty())
            .map(|value| format!("+{}", value.trim_start_matches('+')))
            .unwrap_or_default();
        phone = Some(format!("{}{}", area, phone.unwrap_or_default()));
    }
    AdministratorListResult {
        id: entity.base.id.clone(),
        username: entity.username.clone(),
        full_name: entity.full_name.clone(),
        email: entity.email.clone(),
        phone,
        avatar: Some(entity.avatar.clone().unwrap_or_default()),
        status: entity.status.map(|value| value.code_str().to_string()),
        phone_verified: entity.phone_verified,
        email_verified: Some(entity.email_verified == Some(true)),
        auth_total: Some(entity.auth_total.unwrap_or(0)),
        last_auth_ip: entity.last_auth_ip.clone(),
        last_auth_time: entity.last_auth_time,
        update_time: entity.base.update_time,
        remark: entity.base.remark.clone(),
        initialized: Some(
            entity
                .username
                .as_deref()
                .is_some_and(|name| name.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME)),
        ),
        role_ids: Vec::new(),
        roles: Vec::new(),
    }
}

pub fn administrator_result(
    entity: &brainid_communal::entity::account::UserEntity,
) -> AdministratorResult {
    let phone = entity.phone.as_ref().map(|value| {
        format!(
            "+{}{}",
            entity
                .phone_area_code
                .as_deref()
                .unwrap_or_default()
                .trim_start_matches('+'),
            value
        )
    });
    AdministratorResult {
        id: entity.base.id.clone(),
        username: entity.username.clone(),
        full_name: entity.full_name.clone(),
        email: entity.email.clone(),
        phone,
        avatar: entity.avatar.clone(),
        status: entity.status.map(|value| value.code_str().to_string()),
        phone_verified: entity.phone_verified,
        email_verified: entity.email_verified,
        auth_total: entity.auth_total,
        last_auth_ip: entity.last_auth_ip.clone(),
        last_auth_time: entity.last_auth_time,
        initialized: Some(
            entity
                .username
                .as_deref()
                .is_some_and(|name| name.eq_ignore_ascii_case(DEFAULT_ADMIN_USERNAME)),
        ),
        remark: entity.base.remark.clone(),
        role_ids: Vec::new(),
        roles: Vec::new(),
    }
}

pub fn apply_administrator_update(
    target: &brainid_communal::entity::account::UserEntity,
    param: &AdministratorUpdateParam,
) -> Result<brainid_communal::entity::account::UserEntity, BrainIdException> {
    let mut target = target.clone();
    if param.remark.is_some() {
        target.base.remark = param.remark.clone();
    }
    if param.avatar.is_some() {
        target.avatar = param.avatar.clone();
    }
    if let Some(full_name) = param.full_name.as_deref() {
        let full_name = full_name.trim();
        target.full_name = if full_name.is_empty() {
            None
        } else {
            Some(full_name.to_string())
        };
    }
    if let Some(email) = param.email.as_deref() {
        let email = email.trim();
        if email.is_empty() {
            target.email = Some(String::new());
            target.email_verified = Some(false);
        } else {
            if !is_email_validate(email) {
                return Err(constraint_violation(&[Messages::get0(
                    "validation.mgt.email.invalid",
                )]));
            }
            target.email = Some(email.to_string());
            target.email_verified = Some(true);
        }
    }
    if let Some(phone) = param.phone.as_deref() {
        let phone = phone.trim();
        if phone.is_empty() {
            target.phone = None;
            target.phone_verified = Some(false);
            target.phone_area_code = Some(String::new());
        } else {
            target.phone = Some(get_phone_number(phone)?);
            target.phone_area_code = Some(get_phone_area_code(phone)?);
            target.phone_verified = Some(true);
        }
    }
    Ok(target)
}

pub fn setting_upsert(entity: &SettingEntity) -> (String, String, String) {
    (
        entity.name.clone().unwrap_or_default(),
        entity.value.clone().unwrap_or_default(),
        entity.desc.clone().unwrap_or_default(),
    )
}

pub struct MutableSettings {
    pub values: std::sync::Mutex<std::collections::BTreeMap<String, String>>,
    pub saved: std::sync::Mutex<Vec<(String, String)>>,
}

impl MutableSettings {
    pub fn new(values: std::collections::BTreeMap<String, String>) -> Self {
        Self {
            values: std::sync::Mutex::new(values),
            saved: std::sync::Mutex::new(Vec::new()),
        }
    }

    pub fn take_saved(&self) -> Vec<(String, String)> {
        let mut guard = self.saved.lock().expect("saved settings lock");
        std::mem::take(&mut *guard)
    }
}

impl SettingRepository for MutableSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, brainid_core::error::CoreError> {
        Ok(self
            .values
            .lock()
            .expect("settings lock")
            .get(name)
            .cloned())
    }

    fn save(&self, name: &str, value: &str) -> Result<(), brainid_core::error::CoreError> {
        self.values
            .lock()
            .expect("settings lock")
            .insert(name.to_string(), value.to_string());
        self.saved
            .lock()
            .expect("saved settings lock")
            .push((name.to_string(), value.to_string()));
        Ok(())
    }
}

pub struct MapSettings {
    pub values: std::collections::BTreeMap<String, String>,
}

impl SettingRepository for MapSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, brainid_core::error::CoreError> {
        Ok(self.values.get(name).cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), brainid_core::error::CoreError> {
        Err(brainid_core::error::CoreError::Message(
            "MapSettings is read-only".to_string(),
        ))
    }
}

pub fn validate_security_basic_save(
    param: &SecurityBasicSaveParam,
) -> Result<(), BrainIdException> {
    if let Some(value) = param.session_valid_time
        && !(300..=604_800).contains(&i64::from(value))
    {
        return Err(BrainIdException::with_status(
            Messages::get0("validation.mgt.session_valid_time.range"),
            400,
        ));
    }
    Ok(())
}

const SMS_TEMPLATE_ZH: &str = include_str!(
    "../../../../crates/brainid-communal/assets/sms/template/sms-template_zh.properties"
);
const SMS_TEMPLATE_EN: &str = include_str!(
    "../../../../crates/brainid-communal/assets/sms/template/sms-template_en.properties"
);

fn decode_properties_escapes(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    let mut chars = value.chars().peekable();
    while let Some(character) = chars.next() {
        if character == '\\' {
            match chars.peek() {
                Some('u') => {
                    chars.next();
                    let mut hex = String::new();
                    for _ in 0..4 {
                        if let Some(next) = chars.next() {
                            hex.push(next);
                        }
                    }
                    if let Ok(code) = u32::from_str_radix(&hex, 16)
                        && let Some(decoded) = char::from_u32(code)
                    {
                        output.push(decoded);
                        continue;
                    }
                    output.push_str(&hex);
                }
                Some('n') => {
                    chars.next();
                    output.push('\n');
                }
                Some('t') => {
                    chars.next();
                    output.push('\t');
                }
                Some(other) => {
                    output.push(*other);
                    chars.next();
                }
                None => output.push('\\'),
            }
        } else {
            output.push(character);
        }
    }
    output
}

fn parse_sms_templates(source: &str) -> BTreeMap<String, String> {
    let mut templates = BTreeMap::new();
    for line in source.lines() {
        let line = line.trim();
        if line.is_empty() || line.starts_with('#') {
            continue;
        }
        if let Some((key, value)) = line.split_once('=') {
            templates.insert(
                key.trim().to_string(),
                decode_properties_escapes(value.trim()),
            );
        }
    }
    templates
}

pub fn sms_template_list(language: Language) -> Vec<crate::models::setting::SmsTemplateListResult> {
    use brainid_communal::enums::SmsType;
    let templates = parse_sms_templates(match language {
        Language::Zh => SMS_TEMPLATE_ZH,
        Language::En => SMS_TEMPLATE_EN,
    });
    let all = [
        SmsType::BindPhone,
        SmsType::BindPhoneSuccess,
        SmsType::UpdatePhone,
        SmsType::ForgetPassword,
        SmsType::UpdatePassword,
        SmsType::ResetPassword,
        SmsType::ResetPasswordSuccess,
        SmsType::Login,
        SmsType::Mfa,
        SmsType::WelcomeSms,
        SmsType::PasswordSoonExpiredRemind,
    ];
    all.into_iter()
        .map(|kind| crate::models::setting::SmsTemplateListResult {
            name: Some(kind.desc()),
            r#type: Some(kind),
            category: None,
            content: templates.get(kind.code_str()).cloned(),
            language: Some(language),
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_core::setting::security_setting_constants::SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT;

    use brainid_core::error::CoreError;

    use super::*;

    struct MemorySettings {
        values: Mutex<BTreeMap<String, String>>,
    }

    impl MemorySettings {
        fn new() -> Self {
            Self {
                values: Mutex::new(BTreeMap::new()),
            }
        }

        fn with(self, key: &str, value: &str) -> Self {
            self.values
                .lock()
                .unwrap()
                .insert(key.to_string(), value.to_string());
            self
        }
    }

    impl SettingRepository for MemorySettings {
        fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
            Ok(self.values.lock().unwrap().get(name).cloned())
        }
        fn save(&self, name: &str, value: &str) -> Result<(), CoreError> {
            self.values
                .lock()
                .unwrap()
                .insert(name.to_string(), value.to_string());
            Ok(())
        }
    }

    #[test]
    fn security_basic_config_falls_back_to_legacy_defaults() {
        let settings = MemorySettings::new();
        let result = security_basic_config(&settings).unwrap();
        assert_eq!(result.session_valid_time, Some(18000));
        assert_eq!(result.verify_code_valid_time, Some(5));
        assert_eq!(result.remember_me_valid_time, Some(604800));
        assert_eq!(result.session_maximum, Some(-1));
    }

    #[test]
    fn security_basic_config_reads_persisted_values() {
        let settings = MemorySettings::new().with(SECURITY_BASIC_SESSION_VALID_TIME, "3600");
        let result = security_basic_config(&settings).unwrap();
        assert_eq!(result.session_valid_time, Some(3600));
        assert_eq!(result.session_maximum, Some(-1));
    }

    #[test]
    fn security_basic_settings_only_include_present_fields() {
        let param = SecurityBasicSaveParam {
            session_valid_time: Some(300),
            ..Default::default()
        };
        assert_eq!(
            security_basic_settings(&param),
            vec![(
                SECURITY_BASIC_SESSION_VALID_TIME.to_string(),
                "300".to_string()
            )]
        );
    }

    #[test]
    fn security_defense_policy_defaults_match_the_legacy_values() {
        let settings = MemorySettings::new();
        let result = security_defense_policy_config(&settings).unwrap();
        assert_eq!(
            result.content_security_policy.as_deref(),
            Some(SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT)
        );
        assert_eq!(result.login_failure_duration, Some(5));
        assert_eq!(result.login_failure_count, Some(3));
        assert_eq!(result.auto_unlock_time, Some(3));
    }

    #[test]
    fn content_security_policy_accepts_the_default_and_rejects_duplicates() {
        assert!(validate_content_security_policy(SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT).is_ok());
        assert!(
            validate_content_security_policy("default-src 'self'; default-src 'none'").is_err()
        );
        assert!(validate_content_security_policy("  ").is_err());
    }

    #[test]
    fn defense_policy_save_rejects_an_invalid_policy() {
        let param = SecurityDefensePolicyParam {
            content_security_policy: Some("default-src ; default-src".to_string()),
            ..Default::default()
        };
        assert!(security_defense_policy_settings(&param).is_err());
    }

    #[test]
    fn password_policy_defaults_match_legacy() {
        let settings = MemorySettings::new();
        let result = password_policy_config(&settings).unwrap();
        assert_eq!(result.password_biggest_length, Some(20));
        assert_eq!(result.password_least_length, Some(6));
        assert_eq!(
            result.password_complexity,
            Some(PasswordComplexityRule::None)
        );
        assert_eq!(result.history_password_check, Some(true));
        assert_eq!(result.password_valid_days, Some(120));
        assert_eq!(result.custom_weak_password.as_deref(), Some(""));
    }

    #[test]
    fn custom_weak_password_round_trips_and_deduplicates() {
        let settings =
            MemorySettings::new().with(PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD, "admin,test,admin");
        let result = password_policy_config(&settings).unwrap();
        assert_eq!(
            result.custom_weak_password.as_deref(),
            Some("admin\ntest\nadmin")
        );
        let normalized = normalize_custom_weak_passwords(" admin \n\ntest\nadmin\n ");
        assert_eq!(normalized, "admin,test");
    }

    #[test]
    fn password_policy_settings_include_only_provided_values() {
        let param = PasswordPolicySaveParam {
            password_least_length: Some(8),
            password_complexity: Some(PasswordComplexityRule::MustNumbersAndLetters),
            custom_weak_password: Some("one\n two\none".to_string()),
            ..Default::default()
        };
        let settings = password_policy_settings(&param);
        assert!(settings.contains(&(PASSWORD_POLICY_LEAST_LENGTH.to_string(), "8".to_string())));
        assert!(settings.contains(&(PASSWORD_POLICY_COMPLEXITY.to_string(), "1".to_string())));
        assert!(settings.contains(&(
            PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD.to_string(),
            "one,two".to_string()
        )));
    }

    #[test]
    fn password_policy_save_rejects_minimum_longer_than_maximum() {
        let settings = MemorySettings::new();
        let param = PasswordPolicySaveParam {
            password_least_length: Some(21),
            password_biggest_length: Some(20),
            ..Default::default()
        };
        let error = validate_password_policy_save(&param, &settings).unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("validation.mgt.password_policy.length_range")
        );
        let partial = PasswordPolicySaveParam {
            password_least_length: Some(25),
            ..Default::default()
        };
        assert!(validate_password_policy_save(&partial, &settings).is_err());
        let valid = PasswordPolicySaveParam {
            password_least_length: Some(8),
            password_biggest_length: Some(20),
            ..Default::default()
        };
        assert!(validate_password_policy_save(&valid, &settings).is_ok());
    }

    #[test]
    fn mail_provider_config_uses_provider_defaults_and_encrypts_secret_text() {
        let param = MailProviderSaveParam {
            provider: Some(MailProvider::Tencent),
            language: Some(Language::Zh),
            username: Some("user@example.com".to_string()),
            secret: Some("plain".to_string()),
            ..Default::default()
        };
        let config = build_mail_provider_config(&param, Some("cipher".to_string())).unwrap();
        assert_eq!(config.smtp_url.as_deref(), Some("smtp.exmail.qq.com"));
        assert_eq!(config.port, Some(465));
        assert_eq!(config.safety_type, Some(MailSafetyType::Ssl));
        assert_eq!(config.secret.as_deref(), Some("cipher"));
    }

    #[test]
    fn mail_provider_test_event_contains_the_legacy_test_parameters() {
        let event = build_mail_provider_test_event(
            MailType::ResetPassword,
            "alice@example.com",
            Language::En,
            "http://localhost:1989",
        );
        assert_eq!(event.mail_type, MailType::ResetPassword);
        assert_eq!(event.receiver, "alice@example.com");
        assert_eq!(event.language, Language::En);
        assert_eq!(event.parameter["test"], "(TEST)");
        assert_eq!(event.parameter["expire_days"], "3");
        assert_eq!(event.parameter["verify_link"], "http://localhost:1989");
        assert_eq!(event.parameter["user_email"], "alice@example.com");
        assert_eq!(event.parameter["client_name"], "BrainID");
        assert_eq!(event.parameter["verify_code"].as_str().unwrap().len(), 6);

        let login = build_mail_provider_test_event(
            MailType::Login,
            "alice@example.com",
            Language::Zh,
            "http://localhost:1989",
        );
        assert!(login.parameter.get("verify_code").is_none());
        assert_eq!(login.language, Language::Zh);
    }

    #[test]
    fn mail_provider_result_is_disabled_when_unset_and_parses_when_set() {
        let none = mail_provider_config_result(None).unwrap();
        assert_eq!(none.enabled, Some(false));
        let config = MailProviderConfig {
            provider: Some(MailProvider::Customize),
            smtp_url: Some("smtp.example.com".to_string()),
            port: Some(587),
            safety_type: Some(MailSafetyType::None),
            username: Some("u".to_string()),
            secret: Some("s".to_string()),
            language: None,
        };
        let entity = mail_provider_config_to_setting(&config).unwrap();
        let result = mail_provider_config_result(Some(&entity)).unwrap();
        assert_eq!(result.enabled, Some(true));
        assert_eq!(result.language, Some(Language::Zh));
        assert_eq!(result.port, Some(587));
        assert_eq!(
            result.secret.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
        assert_eq!(result.has_secret, Some(true));
    }

    #[test]
    fn mail_provider_config_result_masks_the_stored_secret_and_reports_presence() {
        let cipher = "ciphertext-at-rest".to_string();
        let param = MailProviderSaveParam {
            provider: Some(MailProvider::Customize),
            language: Some(Language::Zh),
            username: Some("user@example.com".to_string()),
            secret: Some("mail-secret".to_string()),
            smtp_url: Some("smtp.example.com".to_string()),
            port: Some(587),
            safety_type: Some(MailSafetyType::None),
        };
        let stored = build_mail_provider_config(&param, Some(cipher.clone())).unwrap();
        assert_eq!(stored.secret.as_deref(), Some(cipher.as_str()));
        let entity = mail_provider_config_to_setting(&stored).unwrap();
        let result = mail_provider_config_result(Some(&entity)).unwrap();
        assert_eq!(
            result.secret.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
        assert_eq!(result.has_secret, Some(true));
        assert_ne!(result.secret.as_deref(), Some("mail-secret"));
    }

    #[test]
    fn sms_provider_config_maps_aliyun_fields_and_encrypts_secret() {
        let mut map = serde_json::Map::new();
        map.insert("accessKeyId".to_string(), serde_json::json!("ak"));
        map.insert("signName".to_string(), serde_json::json!("BrainID"));
        let param = SmsProviderSaveParam {
            provider: Some(SmsProvider::Aliyun),
            config: Some(map),
            language: Some(Language::En),
            templates: vec![TemplateConfig {
                r#type: Some(brainid_communal::enums::SmsType::Login),
                code: Some("SMS_1".to_string()),
            }],
        };
        let config = build_sms_provider_config(&param, Some("cipher".to_string())).unwrap();
        let detail = config.config.as_ref().unwrap();
        assert_eq!(detail.access_key_id.as_deref(), Some("ak"));
        assert_eq!(detail.access_key_secret.as_deref(), Some("cipher"));
        let entity = sms_provider_config_to_setting(&config).unwrap();
        let result = sms_provider_config_result(Some(&entity)).unwrap();
        assert_eq!(result.enabled, Some(true));
        assert_eq!(result.language.as_deref(), Some("en"));
        assert_eq!(result.templates.as_ref().map(Vec::len), Some(1));
        assert_eq!(result.has_secret, Some(true));
        let detail = result.config.unwrap();
        assert_eq!(
            detail.access_key_secret.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
    }

    #[test]
    fn sms_provider_config_result_masks_secret_without_provider_field() {
        let cipher = "cipher-at-rest".to_string();
        let mut map = serde_json::Map::new();
        map.insert("accessKey".to_string(), serde_json::json!("ak"));
        let param = SmsProviderSaveParam {
            provider: Some(SmsProvider::Qiniu),
            config: Some(map),
            language: Some(Language::Zh),
            templates: Vec::new(),
        };
        let config = build_sms_provider_config(&param, Some(cipher)).unwrap();
        let entity = sms_provider_config_to_setting(&config).unwrap();
        let result = sms_provider_config_result(Some(&entity)).unwrap();
        let detail = result.config.unwrap();
        assert_eq!(detail.provider, Some(SmsProvider::Qiniu));
        assert_eq!(
            detail.secret_key.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
        assert_ne!(detail.secret_key.as_deref(), Some("sms-secret"));
        assert_eq!(result.has_secret, Some(true));
        assert_eq!(detail.access_key.as_deref(), Some("ak"));
    }

    #[test]
    fn storage_config_normalizes_urls_and_defaults_location() {
        let mut map = serde_json::Map::new();
        map.insert(
            "domain".to_string(),
            serde_json::json!("https://cdn.example.com///"),
        );
        map.insert(
            "endpoint".to_string(),
            serde_json::json!("https://oss.example.com/"),
        );
        map.insert("accessKeyId".to_string(), serde_json::json!("id"));
        map.insert("bucket".to_string(), serde_json::json!("bucket"));
        let param = crate::models::setting::StorageConfigSaveParam {
            provider: Some(StorageProvider::AliyunOss),
            config: Some(map),
        };
        let config = build_storage_config(&param, Some("cipher".to_string())).unwrap();
        let detail = config.config.as_ref().unwrap();
        assert_eq!(detail.domain.as_deref(), Some("https://cdn.example.com"));
        assert_eq!(detail.endpoint.as_deref(), Some("https://oss.example.com"));
        assert_eq!(detail.location.as_deref(), Some("BrainID"));
        let entity = storage_config_to_setting(&config).unwrap();
        assert_eq!(entity.name.as_deref(), Some(STORAGE_PROVIDER_KEY));
        let result = storage_config_result(Some(&entity)).unwrap();
        assert_eq!(result.enabled, Some(true));
        assert_eq!(result.provider, Some(StorageProvider::AliyunOss));
        assert_eq!(result.has_secret, Some(true));
        assert_eq!(
            result
                .config
                .as_ref()
                .and_then(|config| config.access_key_secret.as_deref()),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
    }

    #[test]
    fn geoip_config_round_trips_maxmind_session_key() {
        let mut map = serde_json::Map::new();
        map.insert("sessionKey".to_string(), serde_json::json!("key"));
        let param = GeoIpProviderSaveParam {
            provider: Some("maxmind".to_string()),
            config: Some(map),
        };
        let config = build_geo_location_config(&param).unwrap();
        let entity = SettingEntity {
            base: brainid_support::repository::base::BaseEntity::default(),
            name: Some(IPADDRESS_SETTING_NAME.to_string()),
            value: Some(serde_json::to_string(&config).unwrap()),
            ..Default::default()
        };
        let result = geo_location_config_result(Some(&entity)).unwrap().unwrap();
        assert_eq!(result.provider.as_deref(), Some("maxmind"));
        assert_eq!(result.has_secret, Some(true));
        assert_eq!(
            result.config.unwrap().session_key.as_deref(),
            Some(crate::services::secret_mask::SECRET_MASK)
        );
    }

    #[test]
    fn geoip_config_accepts_the_default_provider() {
        let param = GeoIpProviderSaveParam {
            provider: Some("default".to_string()),
            config: None,
        };
        let config = build_geo_location_config(&param).unwrap();
        assert_eq!(
            config
                .provider
                .as_ref()
                .and_then(|value| value.provider.as_deref()),
            Some("default")
        );
        let entity = SettingEntity {
            base: brainid_support::repository::base::BaseEntity::default(),
            name: Some(IPADDRESS_SETTING_NAME.to_string()),
            value: Some(serde_json::to_string(&config).unwrap()),
            ..Default::default()
        };
        let result = geo_location_config_result(Some(&entity)).unwrap().unwrap();
        assert_eq!(result.provider.as_deref(), Some("default"));
        assert_eq!(result.enabled, Some(true));
        let invalid = GeoIpProviderSaveParam {
            provider: Some("unknown".to_string()),
            config: None,
        };
        assert!(build_geo_location_config(&invalid).is_err());
    }

    #[test]
    fn geoip_setting_name_is_the_key_read_by_the_initializer_and_geo_module() {
        assert_eq!(IPADDRESS_SETTING_NAME, "geoip.config");
        assert_eq!(
            IPADDRESS_SETTING_NAME,
            brainid_communal::geo::GEOIP_SETTING_NAME
        );
    }

    #[test]
    fn content_security_policy_uses_the_saved_policy_and_storage_domain() {
        let values = BTreeMap::from([
            (
                SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY.to_string(),
                "default-src 'self'; img-src 'self';".to_string(),
            ),
            (
                STORAGE_PROVIDER_KEY.to_string(),
                r#"{"config":{"domain":"https://cdn.example.com"}}"#.to_string(),
            ),
        ]);
        assert_eq!(
            content_security_policy_from_values(values).unwrap(),
            "default-src 'self'; img-src 'self' https://cdn.example.com;"
        );
    }

    #[test]
    fn html_escape_and_unescape_round_trip() {
        let original = "<a href=\"x\">Tom & Jerry's</a>";
        let escaped = html_escape(original);
        assert_eq!(html_unescape(&escaped), original);
        assert_eq!(html_unescape("a &amp; b &#39;c&#x27;"), "a & b 'c'");
    }

    #[test]
    fn email_template_conversion_escapes_custom_content() {
        let param = EmailCustomTemplateSaveParam {
            sender: Some("s".to_string()),
            subject: Some("t".to_string()),
            content: Some("<b>hi</b>".to_string()),
        };
        let entity = email_template_entity_from_param(&param, MailType::Login);
        assert_eq!(entity.content.as_deref(), Some("&lt;b&gt;hi&lt;/b&gt;"));
        let detail = email_template_by_type(&entity);
        assert_eq!(detail.custom, Some(true));
        assert_eq!(detail.content.as_deref(), Some("<b>hi</b>"));
        assert_eq!(
            detail.name.as_deref(),
            Some(MailType::Login.name().as_str())
        );
    }

    #[test]
    fn default_email_template_is_not_custom() {
        let result = default_email_template(MailType::Login, Language::Zh);
        assert_eq!(result.custom, Some(false));
        assert_eq!(result.name, None);
        assert!(
            result
                .content
                .as_deref()
                .is_some_and(|value| !value.is_empty())
        );
    }

    #[test]
    fn administrators_mark_the_default_account_initialized() {
        let entity = brainid_communal::entity::account::UserEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("u1".to_string()),
                ..Default::default()
            },
            username: Some("parsonbyte".to_string()),
            full_name: Some("Administrator".to_string()),
            email: Some("a@b.com".to_string()),
            email_verified: None,
            ..Default::default()
        };
        let result = administrator_list_result(&entity);
        assert_eq!(result.full_name.as_deref(), Some("Administrator"));
        assert_eq!(result.initialized, Some(true));
        assert_eq!(result.email_verified, Some(false));
        assert_eq!(result.avatar.as_deref(), Some(""));
        assert_eq!(result.auth_total, Some(0));
    }

    #[test]
    fn administrator_update_clears_blank_email_and_phone() {
        let target = brainid_communal::entity::account::UserEntity {
            email: Some("old@example.com".to_string()),
            email_verified: Some(true),
            phone: Some("13800138000".to_string()),
            phone_area_code: Some("86".to_string()),
            phone_verified: Some(true),
            ..Default::default()
        };
        let updated = apply_administrator_update(
            &target,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                email: Some(String::new()),
                phone: Some(String::new()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(updated.email.as_deref(), Some(""));
        assert_eq!(updated.email_verified, Some(false));
        assert_eq!(updated.phone, None);
        assert_eq!(updated.phone_verified, Some(false));
    }

    #[test]
    fn administrator_update_preserves_omitted_email_phone_and_verification() {
        let target = brainid_communal::entity::account::UserEntity {
            email: Some("old@example.com".to_string()),
            email_verified: Some(true),
            phone: Some("13800138000".to_string()),
            phone_area_code: Some("86".to_string()),
            phone_verified: Some(true),
            ..Default::default()
        };
        let updated = apply_administrator_update(
            &target,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                remark: Some("changed".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(updated.email.as_deref(), Some("old@example.com"));
        assert_eq!(updated.email_verified, Some(true));
        assert_eq!(updated.phone.as_deref(), Some("13800138000"));
        assert_eq!(updated.phone_area_code.as_deref(), Some("86"));
        assert_eq!(updated.phone_verified, Some(true));
    }

    #[test]
    fn administrator_update_sets_and_preserves_full_name() {
        let target = brainid_communal::entity::account::UserEntity {
            full_name: Some("Old Name".to_string()),
            ..Default::default()
        };
        let updated = apply_administrator_update(
            &target,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                full_name: Some("  New Name  ".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(updated.full_name.as_deref(), Some("New Name"));
        let preserved = apply_administrator_update(
            &updated,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                remark: Some("changed".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(preserved.full_name.as_deref(), Some("New Name"));
        let cleared = apply_administrator_update(
            &updated,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                full_name: Some("   ".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(cleared.full_name, None);
    }

    #[test]
    fn administrator_update_validates_email_and_normalizes_phone() {
        let target = brainid_communal::entity::account::UserEntity::default();
        let error = apply_administrator_update(
            &target,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                email: Some("not-an-email".to_string()),
                ..Default::default()
            },
        )
        .unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("validation.mgt.email.invalid")
        );
        let updated = apply_administrator_update(
            &target,
            &AdministratorUpdateParam {
                id: Some("u1".to_string()),
                email: Some("new@example.com".to_string()),
                phone: Some("+86 13800138000".to_string()),
                ..Default::default()
            },
        )
        .unwrap();
        assert_eq!(updated.email.as_deref(), Some("new@example.com"));
        assert_eq!(updated.email_verified, Some(true));
        assert_eq!(updated.phone.as_deref(), Some("13800138000"));
        assert_eq!(updated.phone_area_code.as_deref(), Some("86"));
        assert_eq!(updated.phone_verified, Some(true));
    }

    #[test]
    fn message_provider_setting_names_match_legacy_constants() {
        assert_eq!(MESSAGE_PROVIDER_EMAIL, "message.setting.email_provider");
        assert_eq!(MESSAGE_SMS_PROVIDER, "message.setting.sms_provider");
    }

    #[test]
    fn sms_provider_test_event_builds_template_parameters_for_codes_and_notices() {
        use brainid_communal::enums::SmsType;
        use brainid_communal::message::sms::{QiNiuSmsProviderConfig, SmsProviderConfig};

        let config = brainid_communal::entity::setting::config::SmsConfig {
            provider: Some(SmsProvider::Qiniu),
            language: Some(Language::Zh),
            config: Some(SmsProviderConfig::Qiniu(QiNiuSmsProviderConfig {
                access_key: Some("ak".to_string()),
                secret_key: Some("sk".to_string()),
            })),
            templates: vec![
                TemplateConfig {
                    r#type: Some(SmsType::Login),
                    code: Some("SMS_LOGIN".to_string()),
                },
                TemplateConfig {
                    r#type: Some(SmsType::ResetPassword),
                    code: Some("SMS_RESET".to_string()),
                },
            ],
        };
        let login = build_sms_provider_test_event(&config, SmsType::Login, "13800138000", 5)
            .unwrap()
            .expect("login test event is built");
        assert_eq!(
            login.parameter.get("template_code").map(String::as_str),
            Some("SMS_LOGIN")
        );
        assert_eq!(
            login.parameter.get("verify_code").map(String::as_str),
            Some("123456")
        );
        assert_eq!(
            login.parameter.get("expire_time").map(String::as_str),
            Some("5")
        );
        assert_eq!(
            login.parameter.get("phone").map(String::as_str),
            Some("13800138000")
        );
        assert_eq!(
            login.parameter.get("content").map(String::as_str),
            Some(
                "{\"verify_code\":\"123456\",\"expire_time\":\"5\",\"phone\":\"13800138000\",\"template_code\":\"SMS_LOGIN\"}"
            )
        );
        let reset =
            build_sms_provider_test_event(&config, SmsType::ResetPassword, "13800138000", 5)
                .unwrap()
                .expect("reset test event is built");
        assert_eq!(
            reset.parameter.get("username").map(String::as_str),
            Some("test")
        );
        assert_eq!(reset.parameter.get("password").unwrap().chars().count(), 10);
        let error =
            build_sms_provider_test_event(&config, SmsType::Mfa, "13800138000", 5).unwrap_err();
        assert!(error.to_string().contains(&SmsType::Mfa.desc()));
    }

    #[test]
    fn stored_sms_provider_setting_deserializes_into_shared_delivery_config() {
        use brainid_communal::enums::SmsType;
        use brainid_communal::message::sms::SmsProviderConfig;

        let mut map = serde_json::Map::new();
        map.insert("accessKey".to_string(), serde_json::json!("ak"));
        let param = SmsProviderSaveParam {
            provider: Some(SmsProvider::Qiniu),
            config: Some(map),
            language: Some(Language::Zh),
            templates: vec![TemplateConfig {
                r#type: Some(SmsType::Login),
                code: Some("SMS_1".to_string()),
            }],
        };
        let stored = build_sms_provider_config(&param, Some("cipher".to_string())).unwrap();
        let entity = sms_provider_config_to_setting(&stored).unwrap();
        let config: brainid_communal::entity::setting::config::SmsConfig =
            serde_json::from_str(entity.value.as_deref().unwrap()).unwrap();
        assert_eq!(config.templates[0].code.as_deref(), Some("SMS_1"));
        match config.config.expect("provider config present") {
            SmsProviderConfig::Qiniu(detail) => {
                assert_eq!(detail.access_key.as_deref(), Some("ak"));
                assert_eq!(detail.secret_key.as_deref(), Some("cipher"));
            }
            _ => panic!("expected qiniu config"),
        }
    }
}

#[cfg(test)]
mod system_config_tests {
    use super::{prepare_system_icon_upload, validate_system_name};

    #[test]
    fn validates_system_name_and_icon_uploads() {
        assert_eq!(validate_system_name("  Acme ID  ").unwrap(), "Acme ID");
        assert!(validate_system_name("   ").is_err());
        assert!(validate_system_name("<b>Acme</b>").is_err());
        assert!(validate_system_name(&"a".repeat(51)).is_err());
        assert!(
            prepare_system_icon_upload(&[0x89, b'P', b'N', b'G', 0x0d, 0x0a, 0x1a, 0x0a]).is_ok()
        );
        assert!(prepare_system_icon_upload(b"not-an-icon").is_err());
        assert!(prepare_system_icon_upload(&vec![0x89; 2 * 1024 * 1024 + 1]).is_err());
    }
}
