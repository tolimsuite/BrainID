use std::fs;
use std::path::{Path, PathBuf};

use brainid_communal::enums::UserStatus;
use brainid_communal::enums::account::OrganizationType;
use brainid_communal::enums::app::{AppDefaultGroup, AppGroupType};
use brainid_core::system_config::load_system_config;
use brainid_support::constant::{DEFAULT_ADMIN_USERNAME, ROOT_NODE, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::crypto::{self, external_master_key, generate_aes_key};
use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;
use serde_json::Value;
use sqlx::PgPool;
use uuid::Uuid;

use crate::password::Argon2PasswordEncoder;
use crate::services::setting::{GeoLocationProviderRef, StoredGeoLocationProviderConfig};

pub const INITIAL_PASSWORD_TYPE_ENV: &str = "BRAINID_INITIAL_PASSWORD_TYPE";
pub const INITIAL_PASSWORD_VALUE_ENV: &str = "BRAINID_INITIAL_PASSWORD_VALUE";

const INITIAL_PASSWORD_TYPE_VALUE: &str = "value";
const AES_SECRET_SETTING: &str = "security.aes_secret";
const GEOIP_SETTING: &str = "geoip.config";
const INITIALIZER_LOCK_KEY: i64 = 0x0042_5241_494e_4944;

/// JSON field names that hold credentials in the settings, identity source, identity provider and
/// webhook documents handled by the online re-encryption maintenance task.
const SECRET_JSON_FIELDS: &[&str] = &[
    "secret",
    "accessKeySecret",
    "secretKey",
    "secretAccessKey",
    "access_key_secret",
    "secret_key",
    "secret_access_key",
    "appSecret",
    "app_secret",
    "aesKey",
    "token",
    "encryptKey",
    "verificationToken",
];

pub async fn initialize(pool: &PgPool) -> Result<(), String> {
    ensure_aes_secret(pool).await?;
    reencrypt_legacy_secrets(pool).await?;
    ensure_root_organization(pool).await?;
    sync_root_organization_name(pool).await?;
    ensure_geoip_provider(pool).await?;
    ensure_default_administrator(pool).await?;
    ensure_default_app_groups(pool).await?;
    Ok(())
}

async fn ensure_aes_secret(pool: &PgPool) -> Result<(), String> {
    // Validate a configured external master key at startup; a malformed key must fail fast instead
    // of silently falling back to the legacy database row.
    match external_master_key() {
        Ok(Some(_)) => {}
        Ok(None) => {}
        Err(_) => {
            return Err("invalid BRAINID_SECURITY_AESMASTERKEY configuration".to_string());
        }
    }
    let mut tx = pool
        .begin()
        .await
        .map_err(|error| format!("initialize {AES_SECRET_SETTING}: {error}"))?;
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_setting WHERE name_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE)",
    )
    .bind(AES_SECRET_SETTING)
    .fetch_one(&mut *tx)
    .await
    .map_err(|error| format!("initialize {AES_SECRET_SETTING}: {error}"))?;
    if !exists {
        sqlx::query(
            "INSERT INTO brainid_setting (id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, $6, FALSE) ON CONFLICT DO NOTHING",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(AES_SECRET_SETTING)
        .bind(generate_aes_key())
        .bind("Project aes secret")
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .bind("This aes secret is automatically created during system initialization.")
        .execute(&mut *tx)
        .await
        .map_err(|error| format!("initialize {AES_SECRET_SETTING}: {error}"))?;
    }
    tx.commit()
        .await
        .map_err(|error| format!("initialize {AES_SECRET_SETTING}: {error}"))
}

fn upgrade_secret_string(
    value: &str,
    db_key: Option<&str>,
    encrypt_plaintext: bool,
) -> Result<Option<String>, crypto::CryptoError> {
    if value.trim().is_empty() || crypto::is_versioned_aes_gcm(value) {
        return Ok(None);
    }
    if crypto::has_aes_gcm_version_prefix(value) {
        return Err(crypto::CryptoError::UnsupportedVersion);
    }
    match crypto::reencrypt_at_rest(value, db_key) {
        Ok(upgraded) => Ok(upgraded),
        // Master key configuration problems surface immediately.
        Err(
            error @ (crypto::CryptoError::UnsupportedVersion
            | crypto::CryptoError::MasterKeyInvalid
            | crypto::CryptoError::MasterKeyMissing
            | crypto::CryptoError::KeyLength(_)),
        ) => Err(error),
        // Any other decrypt/parse failure on an unprefixed value means it is legacy plaintext.
        Err(_) if encrypt_plaintext => crypto::encrypt_at_rest(value, db_key).map(Some),
        Err(_) => Ok(None),
    }
}

fn upgrade_json_secret_fields(
    value: &mut Value,
    db_key: Option<&str>,
    encrypt_plaintext: bool,
) -> Result<bool, String> {
    fn walk(
        value: &mut Value,
        db_key: Option<&str>,
        encrypt_plaintext: bool,
        changed: &mut bool,
    ) -> Result<(), String> {
        match value {
            Value::Object(map) => {
                for field in SECRET_JSON_FIELDS {
                    if let Some(Value::String(secret)) = map.get_mut(*field) {
                        match upgrade_secret_string(secret, db_key, encrypt_plaintext) {
                            Ok(Some(upgraded)) => {
                                *secret = upgraded;
                                *changed = true;
                            }
                            Ok(None) => {}
                            Err(crypto::CryptoError::UnsupportedVersion) => {
                                return Err("unsupported ciphertext version".to_string());
                            }
                            Err(_) if !encrypt_plaintext => {}
                            Err(error) => return Err(error.to_string()),
                        }
                    }
                }
                for child in map.values_mut() {
                    walk(child, db_key, encrypt_plaintext, changed)?;
                }
            }
            Value::Array(items) => {
                for item in items {
                    walk(item, db_key, encrypt_plaintext, changed)?;
                }
            }
            _ => {}
        }
        Ok(())
    }
    let mut changed = false;
    walk(value, db_key, encrypt_plaintext, &mut changed)?;
    Ok(changed)
}

/// Online maintenance task run at startup: re-encrypts legacy unprefixed ciphertexts (and legacy
/// plaintext identity source / identity provider secrets) into the versioned envelope and encrypts
/// legacy plaintext certificate private keys. Failures on individual malformed JSON documents are
/// skipped without logging secret material.
async fn reencrypt_legacy_secrets(pool: &PgPool) -> Result<(), String> {
    let db_key: Option<String> = sqlx::query_scalar(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(AES_SECRET_SETTING)
    .fetch_optional(pool)
    .await
    .map_err(|error| format!("load {AES_SECRET_SETTING}: {error}"))?;
    let db_key = db_key.as_deref().filter(|value| !value.trim().is_empty());
    if crypto::resolve_aes_key(db_key).is_err() {
        return Ok(());
    }
    reencrypt_json_setting_rows(pool, db_key).await?;
    reencrypt_identity_source_rows(pool, db_key).await?;
    reencrypt_identity_provider_rows(pool, db_key).await?;
    reencrypt_app_account_rows(pool, db_key).await?;
    reencrypt_webhook_secret_rows(pool, db_key).await?;
    reencrypt_app_cert_rows(pool, db_key).await?;
    upgrade_client_secret_rows(pool, db_key).await?;
    Ok(())
}

/// Upgrades legacy plaintext application client secrets to the Argon2id hash + AES-GCM encrypted
/// copy envelope so existing deployments stop storing client secrets in plaintext.
async fn upgrade_client_secret_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, client_secret FROM brainid_app WHERE client_secret IS NOT NULL AND client_secret <> '' AND client_secret NOT LIKE 'bcs1|%'",
    )
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan application client secrets: {error}"))?;
    for (id, plain) in rows {
        if brainid_support::crypto::is_client_secret_envelope(&plain) {
            continue;
        }
        let Ok(hash) = crate::password::Argon2PasswordEncoder.encode(&plain) else {
            continue;
        };
        let Ok(encrypted) = crypto::encrypt_at_rest(&plain, db_key) else {
            continue;
        };
        let envelope = crypto::encode_client_secret_envelope(&hash, &encrypted);
        let updated = sqlx::query(
            "UPDATE brainid_app SET client_secret = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND client_secret = $3",
        )
        .bind(&id)
        .bind(&envelope)
        .bind(&plain)
        .execute(pool)
        .await;
        if let Err(error) = updated {
            tracing::warn!(
                %error,
                "{}",
                Messages::get0("log.mgt.initializer.client_secret_migration_failed")
            );
        }
    }
    Ok(())
}

async fn reencrypt_json_setting_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let names = vec![
        crate::services::setting::MESSAGE_PROVIDER_EMAIL.to_string(),
        crate::services::setting::MESSAGE_SMS_PROVIDER.to_string(),
        brainid_core::setting::storage_provider_setting_constants::STORAGE_PROVIDER_KEY.to_string(),
    ];
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND value_ IS NOT NULL AND value_ <> '' AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .bind(&names)
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan provider settings: {error}"))?;
    for (id, raw) in rows {
        let Ok(mut value) = serde_json::from_str::<Value>(&raw) else {
            continue;
        };
        let Ok(true) = upgrade_json_secret_fields(&mut value, db_key, true) else {
            continue;
        };
        let Ok(updated) = serde_json::to_string(&value) else {
            continue;
        };
        sqlx::query("UPDATE brainid_setting SET value_ = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
            .bind(&id)
            .bind(&updated)
            .execute(pool)
            .await
            .map_err(|error| format!("update provider setting: {error}"))?;
    }
    Ok(())
}

const IDENTITY_SOURCE_REENCRYPT_SCAN_SQL: &str =
    "SELECT id_, basic_config::text FROM brainid_identity_source WHERE basic_config IS NOT NULL";
const IDENTITY_SOURCE_REENCRYPT_UPDATE_SQL: &str = "UPDATE brainid_identity_source SET basic_config = $2::json, update_time = CURRENT_TIMESTAMP WHERE id_ = $1";

async fn reencrypt_identity_source_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(IDENTITY_SOURCE_REENCRYPT_SCAN_SQL)
        .fetch_all(pool)
        .await
        .map_err(|error| format!("scan identity sources: {error}"))?;
    for (id, raw) in rows {
        let Ok(mut value) = serde_json::from_str::<Value>(&raw) else {
            continue;
        };
        let Ok(true) = upgrade_json_secret_fields(&mut value, db_key, true) else {
            continue;
        };
        let Ok(updated) = serde_json::to_string(&value) else {
            continue;
        };
        sqlx::query(IDENTITY_SOURCE_REENCRYPT_UPDATE_SQL)
            .bind(&id)
            .bind(&updated)
            .execute(pool)
            .await
            .map_err(|error| format!("update identity source: {error}"))?;
    }
    Ok(())
}

async fn reencrypt_identity_provider_rows(
    pool: &PgPool,
    db_key: Option<&str>,
) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, config_::text FROM brainid_identity_provider WHERE config_ IS NOT NULL",
    )
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan identity providers: {error}"))?;
    for (id, raw) in rows {
        let Ok(mut value) = serde_json::from_str::<Value>(&raw) else {
            continue;
        };
        let Ok(true) = upgrade_json_secret_fields(&mut value, db_key, true) else {
            continue;
        };
        let Ok(updated) = serde_json::to_string(&value) else {
            continue;
        };
        sqlx::query("UPDATE brainid_identity_provider SET config_ = $2::json, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
            .bind(&id)
            .bind(&updated)
            .execute(pool)
            .await
            .map_err(|error| format!("update identity provider: {error}"))?;
    }
    Ok(())
}

async fn reencrypt_app_account_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, password_ FROM brainid_app_account WHERE password_ IS NOT NULL AND password_ <> '' AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan app accounts: {error}"))?;
    for (id, raw) in rows {
        let Ok(Some(updated)) = upgrade_secret_string(&raw, db_key, true) else {
            continue;
        };
        sqlx::query("UPDATE brainid_app_account SET password_ = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
            .bind(&id)
            .bind(&updated)
            .execute(pool)
            .await
            .map_err(|error| format!("update app account: {error}"))?;
    }
    Ok(())
}

async fn reencrypt_webhook_secret_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, secret_ FROM brainid_open_api_webhook_subscription WHERE secret_ IS NOT NULL AND secret_ <> '' AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan webhook subscriptions: {error}"))?;
    for (id, raw) in rows {
        let Ok(Some(updated)) = upgrade_secret_string(&raw, db_key, true) else {
            continue;
        };
        sqlx::query("UPDATE brainid_open_api_webhook_subscription SET secret_ = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1")
            .bind(&id)
            .bind(&updated)
            .execute(pool)
            .await
            .map_err(|error| format!("update webhook subscription: {error}"))?;
    }
    Ok(())
}

async fn reencrypt_app_cert_rows(pool: &PgPool, db_key: Option<&str>) -> Result<(), String> {
    let rows: Vec<(String, String)> = sqlx::query_as(
        "SELECT id_, private_key FROM brainid_app_cert WHERE private_key IS NOT NULL AND private_key <> '' AND COALESCE(is_deleted, FALSE) = FALSE",
    )
    .fetch_all(pool)
    .await
    .map_err(|error| format!("scan application certificates: {error}"))?;
    for (id, raw) in rows {
        if !crypto::private_key_needs_upgrade(&raw) {
            continue;
        }
        let Ok(updated) = crypto::encrypt_at_rest(&raw, db_key) else {
            continue;
        };
        sqlx::query("UPDATE brainid_app_cert SET private_key = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND private_key = $3")
            .bind(&id)
            .bind(&updated)
            .bind(&raw)
            .execute(pool)
            .await
            .map_err(|error| format!("update application certificate: {error}"))?;
    }
    Ok(())
}

async fn ensure_root_organization(pool: &PgPool) -> Result<(), String> {
    let mut tx = pool
        .begin()
        .await
        .map_err(|error| format!("initialize root organization: {error}"))?;
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_organization WHERE id_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE)",
    )
    .bind(ROOT_NODE)
    .fetch_one(&mut *tx)
    .await
    .map_err(|error| format!("initialize root organization: {error}"))?;
    if exists {
        tx.commit()
            .await
            .map_err(|error| format!("initialize root organization: {error}"))?;
        return Ok(());
    }
    tracing::info!(
        "{}",
        Messages::get0("log.mgt.initializer.root_organization")
    );
    sqlx::query(
        "INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, is_leaf, is_enabled, order_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, NULL, $5, $6, NULL, $7, NULL, FALSE, TRUE, 0, $8, CURRENT_TIMESTAMP, $8, CURRENT_TIMESTAMP, $9, FALSE) ON CONFLICT DO NOTHING",
    )
    .bind(ROOT_NODE)
    .bind("BrainID")
    .bind(ROOT_NODE)
    .bind(OrganizationType::Group.code_str())
    .bind("/root")
    .bind("/BrainID")
    .bind("input")
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .bind("Root organization")
    .execute(&mut *tx)
    .await
    .map_err(|error| format!("initialize root organization: {error}"))?;
    tx.commit()
        .await
        .map_err(|error| format!("initialize root organization: {error}"))
}

async fn sync_root_organization_name(pool: &PgPool) -> Result<(), String> {
    let config = load_system_config(pool)
        .await
        .map_err(|error| format!("load system config for root organization: {error}"))?;
    crate::handlers::db::sync_root_organization_name(pool, &config.name, SYSTEM_DEFAULT_USER_NAME)
        .await
        .map_err(|error| format!("sync root organization name: {error}"))
}

async fn ensure_geoip_provider(pool: &PgPool) -> Result<(), String> {
    let mut tx = pool
        .begin()
        .await
        .map_err(|error| format!("initialize {GEOIP_SETTING}: {error}"))?;
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_setting WHERE name_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE)",
    )
    .bind(GEOIP_SETTING)
    .fetch_one(&mut *tx)
    .await
    .map_err(|error| format!("initialize {GEOIP_SETTING}: {error}"))?;
    if !exists {
        tracing::info!("{}", Messages::get0("log.mgt.initializer.geo_ip_provider"));
        sqlx::query(
            "INSERT INTO brainid_setting (id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, $6, FALSE) ON CONFLICT DO NOTHING",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(GEOIP_SETTING)
        .bind(default_geoip_provider_config())
        .bind("ip2region")
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .bind("The system initializes the default configuration.")
        .execute(&mut *tx)
        .await
        .map_err(|error| format!("initialize {GEOIP_SETTING}: {error}"))?;
    }
    tx.commit()
        .await
        .map_err(|error| format!("initialize {GEOIP_SETTING}: {error}"))
}

async fn ensure_default_administrator(pool: &PgPool) -> Result<(), String> {
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_user WHERE username_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE)",
    )
    .bind(DEFAULT_ADMIN_USERNAME)
    .fetch_one(pool)
    .await
    .map_err(|error| format!("initialize default administrator: {error}"))?;
    if exists {
        return Ok(());
    }

    let password = initial_admin_password()?;
    let password_path = initial_admin_password_path()?;
    let hash = Argon2PasswordEncoder.encode(&password).map_err(|error| {
        format!(
            "hash initial administrator password: {}",
            error.description()
        )
    })?;
    let admin_id = Uuid::new_v4().to_string();
    let remark = "This administrator is automatically created during system initialization.";

    let mut tx = pool
        .begin()
        .await
        .map_err(|error| format!("initialize default administrator: {error}"))?;
    let inserted = sqlx::query(
        "INSERT INTO brainid_user (id_, username_, user_type, password_, full_name, data_origin, need_change_password, status_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, TRUE, $7, $8, CURRENT_TIMESTAMP, $8, CURRENT_TIMESTAMP, $9, FALSE) ON CONFLICT DO NOTHING",
    )
    .bind(&admin_id)
    .bind(DEFAULT_ADMIN_USERNAME)
    .bind("admin")
    .bind(&hash)
    .bind("Administrator")
    .bind("input")
    .bind(UserStatus::Enabled.code_str())
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .bind(remark)
    .execute(&mut *tx)
    .await
    .map_err(|error| format!("initialize default administrator: {error}"))?
    .rows_affected();
    if !admin_insert_won(inserted) {
        tx.commit()
            .await
            .map_err(|error| format!("initialize default administrator: {error}"))?;
        return Ok(());
    }
    sqlx::query(
        "INSERT INTO brainid_admin_user_roles (id_, user_id, role_id, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (user_id, role_id) DO NOTHING",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(&admin_id)
    .bind(brainid_core::security::admin_rbac::SUPER_ADMIN_ROLE_ID)
    .execute(&mut *tx)
    .await
    .map_err(|error| format!("initialize default administrator: {error}"))?;
    sqlx::query(
        "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, CURRENT_TIMESTAMP, $4, CURRENT_TIMESTAMP, NULL, FALSE) ON CONFLICT DO NOTHING",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(ROOT_NODE)
    .bind(&admin_id)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *tx)
    .await
    .map_err(|error| format!("initialize default administrator: {error}"))?;
    tx.commit()
        .await
        .map_err(|error| format!("initialize default administrator: {error}"))?;

    write_initial_admin_password(&password_path, &password)
        .map_err(|error| format!("write initial administrator password: {error}"))?;
    let path = password_path.to_string_lossy();
    tracing::info!(
        "{}",
        Messages::get(
            "log.mgt.initializer.default_administrator_created",
            &[path.to_string()]
        )
    );
    Ok(())
}

fn admin_insert_won(inserted_rows: u64) -> bool {
    inserted_rows == 1
}

async fn ensure_default_app_groups(pool: &PgPool) -> Result<(), String> {
    let mut tx = pool
        .begin()
        .await
        .map_err(|error| format!("initialize default app groups: {error}"))?;
    sqlx::query("SELECT pg_advisory_xact_lock($1)")
        .bind(INITIALIZER_LOCK_KEY)
        .execute(&mut *tx)
        .await
        .map_err(|error| format!("initialize default app groups: {error}"))?;
    for group in [
        AppDefaultGroup::Development,
        AppDefaultGroup::Ops,
        AppDefaultGroup::Office,
    ] {
        let code = group.code_str();
        let exists: bool = sqlx::query_scalar(
            "SELECT EXISTS (SELECT 1 FROM brainid_app_group WHERE code_ = $1 AND COALESCE(is_deleted, FALSE) = FALSE)",
        )
        .bind(code)
        .fetch_one(&mut *tx)
        .await
        .map_err(|error| format!("initialize default app groups: {error}"))?;
        if exists {
            continue;
        }
        sqlx::query(
            "INSERT INTO brainid_app_group (id_, name_, code_, type_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, $6, FALSE)",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(group.desc())
        .bind(code)
        .bind(AppGroupType::Default.code_str())
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .bind("This app group is automatically created during system initialization.")
        .execute(&mut *tx)
        .await
        .map_err(|error| format!("initialize default app groups: {error}"))?;
    }
    tx.commit()
        .await
        .map_err(|error| format!("initialize default app groups: {error}"))
}

fn initial_admin_password() -> Result<String, String> {
    resolve_initial_admin_password(
        brainid_support::config::var(INITIAL_PASSWORD_TYPE_ENV)
            .ok()
            .as_deref(),
        brainid_support::config::var(INITIAL_PASSWORD_VALUE_ENV)
            .ok()
            .as_deref(),
    )
}

fn default_geoip_provider_config() -> String {
    serde_json::to_string(&StoredGeoLocationProviderConfig {
        provider: Some(GeoLocationProviderRef {
            provider: Some("default".to_string()),
            name: Some("ip2region".to_string()),
        }),
        config: None,
    })
    .expect("default geoip configuration serializes")
}

fn resolve_initial_admin_password(
    password_type: Option<&str>,
    password_value: Option<&str>,
) -> Result<String, String> {
    if password_type == Some(INITIAL_PASSWORD_TYPE_VALUE) {
        return password_value
            .filter(|value| !value.trim().is_empty())
            .map(str::to_string)
            .ok_or_else(|| Messages::get0("error.mgt.initializer.initial_password_missing"));
    }
    Ok(Uuid::new_v4().simple().to_string())
}

fn initial_admin_password_path() -> Result<PathBuf, String> {
    let home = std::env::var_os("HOME")
        .filter(|value| !value.is_empty())
        .ok_or_else(|| {
            "HOME is not set; cannot locate initial administrator password file".to_string()
        })?;
    Ok(PathBuf::from(home)
        .join(".brainid")
        .join("secrets")
        .join("initialAdminPassword"))
}

fn write_initial_admin_password(path: &Path, password: &str) -> std::io::Result<()> {
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent)?;
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            fs::set_permissions(parent, fs::Permissions::from_mode(0o700))?;
        }
    }
    fs::write(path, password)?;
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::set_permissions(path, fs::Permissions::from_mode(0o600))?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generated_initial_password_is_32_lowercase_hex_chars() {
        let password = resolve_initial_admin_password(None, None).unwrap();
        assert_eq!(password.len(), 32);
        assert!(
            password
                .chars()
                .all(|value| value.is_ascii_hexdigit() && !value.is_ascii_uppercase())
        );
    }

    #[test]
    fn configured_initial_password_requires_a_non_empty_value() {
        assert_eq!(
            resolve_initial_admin_password(Some("value"), Some("brainid.cn")).unwrap(),
            "brainid.cn"
        );
        assert_eq!(
            resolve_initial_admin_password(Some("value"), Some("  brainid.cn ")).unwrap(),
            "  brainid.cn "
        );
        let error = resolve_initial_admin_password(Some("value"), Some("   ")).unwrap_err();
        assert_eq!(
            error,
            Messages::get0("error.mgt.initializer.initial_password_missing")
        );
        assert_eq!(
            resolve_initial_admin_password(Some("value"), None).unwrap_err(),
            Messages::get0("error.mgt.initializer.initial_password_missing")
        );
    }

    #[test]
    fn non_value_password_type_generates_a_random_password() {
        let first = resolve_initial_admin_password(Some("random"), Some("fixed")).unwrap();
        let second = resolve_initial_admin_password(None, Some("fixed")).unwrap();
        assert_eq!(first.len(), 32);
        assert_eq!(second.len(), 32);
        assert_ne!(first, "fixed");
        assert_ne!(first, second);
    }

    #[cfg(unix)]
    #[test]
    fn writes_initial_admin_password_with_owner_only_permissions() {
        use std::os::unix::fs::PermissionsExt;

        let root = std::env::temp_dir().join(format!("brainid-initializer-{}", Uuid::new_v4()));
        let path = root.join(".brainid/secrets/initialAdminPassword");
        write_initial_admin_password(&path, "secret-value").unwrap();
        assert_eq!(fs::read_to_string(&path).unwrap(), "secret-value");
        assert_eq!(
            fs::metadata(path.parent().unwrap())
                .unwrap()
                .permissions()
                .mode()
                & 0o777,
            0o700
        );
        assert_eq!(
            fs::metadata(&path).unwrap().permissions().mode() & 0o777,
            0o600
        );
        fs::remove_dir_all(&root).unwrap();
    }

    #[cfg(unix)]
    #[test]
    fn tightens_permissions_of_existing_password_file() {
        use std::os::unix::fs::PermissionsExt;

        let root = std::env::temp_dir().join(format!("brainid-initializer-{}", Uuid::new_v4()));
        let path = root.join(".brainid/secrets/initialAdminPassword");
        fs::create_dir_all(path.parent().unwrap()).unwrap();
        fs::write(&path, "old").unwrap();
        fs::set_permissions(&path, fs::Permissions::from_mode(0o644)).unwrap();
        write_initial_admin_password(&path, "new").unwrap();
        assert_eq!(fs::read_to_string(&path).unwrap(), "new");
        assert_eq!(
            fs::metadata(&path).unwrap().permissions().mode() & 0o777,
            0o600
        );
        fs::remove_dir_all(&root).unwrap();
    }

    #[test]
    fn default_geoip_setting_selects_the_bundled_provider() {
        let value = default_geoip_provider_config();
        let parsed: serde_json::Value = serde_json::from_str(&value).unwrap();
        assert_eq!(
            parsed,
            serde_json::json!({
                "provider": {"provider": "default", "name": "ip2region"},
                "config": null
            })
        );
        assert_eq!(
            brainid_communal::geo::provider_choice(Some(&value)),
            brainid_communal::geo::GeoProviderChoice::Ip2Region
        );
    }

    #[test]
    fn only_the_instance_that_inserted_the_initial_administrator_writes_the_password() {
        assert!(admin_insert_won(1));
        assert!(!admin_insert_won(0));
    }

    #[test]
    fn reencrypts_legacy_and_plaintext_json_secrets_and_skips_versioned_values() {
        let key = crypto::generate_aes_key();
        let versioned = crypto::aes_gcm_encrypt("legacy-secret", &key).unwrap();
        let legacy_cipher = versioned
            .strip_prefix(crypto::AES_GCM_VERSION_PREFIX)
            .unwrap()
            .to_string();
        let mut document = serde_json::json!({
            "secret": legacy_cipher,
            "config": {"secretKey": "plain-secret", "bucket": "b"},
        });
        assert!(upgrade_json_secret_fields(&mut document, Some(&key), true).unwrap());
        let upgraded = document["secret"].as_str().unwrap();
        assert!(crypto::is_versioned_aes_gcm(upgraded));
        assert_eq!(
            crypto::aes_gcm_decrypt(upgraded, &key).unwrap(),
            "legacy-secret"
        );
        let nested = document["config"]["secretKey"].as_str().unwrap();
        assert!(crypto::is_versioned_aes_gcm(nested));
        assert_eq!(
            crypto::aes_gcm_decrypt(nested, &key).unwrap(),
            "plain-secret"
        );
        assert_eq!(document["config"]["bucket"], "b");
        // Already versioned documents are left untouched.
        assert!(!upgrade_json_secret_fields(&mut document, Some(&key), true).unwrap());
        // Non-encrypting mode tolerates legacy plaintext.
        let mut plaintext = serde_json::json!({"secret": "plain"});
        assert!(!upgrade_json_secret_fields(&mut plaintext, Some(&key), false).unwrap());
        assert_eq!(plaintext["secret"], "plain");
    }

    #[test]
    fn identity_source_reencryption_uses_json_column_casts() {
        assert!(IDENTITY_SOURCE_REENCRYPT_SCAN_SQL.contains("basic_config::text"));
        assert!(!IDENTITY_SOURCE_REENCRYPT_SCAN_SQL.contains("basic_config <> ''"));
        assert!(IDENTITY_SOURCE_REENCRYPT_UPDATE_SQL.contains("basic_config = $2::json"));
    }

    #[test]
    fn reencryption_rejects_unknown_ciphertext_versions() {
        let key = crypto::generate_aes_key();
        let mut document = serde_json::json!({"secret": "v9:abc"});
        assert!(upgrade_json_secret_fields(&mut document, Some(&key), true).is_err());
    }
}
