use std::fs;
use std::path::{Path, PathBuf};

use brainid_communal::enums::UserStatus;
use brainid_communal::enums::account::OrganizationType;
use brainid_communal::enums::app::{AppDefaultGroup, AppGroupType};
use brainid_core::system_config::load_system_config;
use brainid_support::constant::{DEFAULT_ADMIN_USERNAME, ROOT_NODE, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::crypto::generate_aes_key;
use brainid_support::enums::BaseEnum;
use brainid_support::i18n::Messages;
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

pub async fn initialize(pool: &PgPool) -> Result<(), String> {
    ensure_aes_secret(pool).await?;
    ensure_root_organization(pool).await?;
    sync_root_organization_name(pool).await?;
    ensure_geoip_provider(pool).await?;
    ensure_default_administrator(pool).await?;
    ensure_default_app_groups(pool).await?;
    Ok(())
}

async fn ensure_aes_secret(pool: &PgPool) -> Result<(), String> {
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
}
