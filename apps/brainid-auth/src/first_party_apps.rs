use brainid_core::context::ServerProperties;
use brainid_core::system_config::DEFAULT_SYSTEM_ICON_URL;
use brainid_support::constant::{FIRST_PARTY_APP_ID_PREFIX, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::crypto::generate_rsa_key_pair;
use brainid_support::util::cert::{encode_pem_private_key, encode_pem_public_key};
use sqlx::PgPool;
use uuid::Uuid;

use crate::ports::PasswordEncoder;

const NANOS_PER_SECOND: i64 = 1_000_000_000;
const AUTHORIZATION_CODE_TTL_SECONDS: i64 = 300;
const DEVICE_CODE_TTL_SECONDS: i64 = 300;
const ACCESS_TOKEN_TTL_SECONDS: i64 = 600;
const ID_TOKEN_TTL_SECONDS: i64 = 1_800;
const REFRESH_TOKEN_TTL_SECONDS: i64 = 28_800;

struct FirstPartyApp {
    code: &'static str,
    name: &'static str,
    base_url: String,
    secret: String,
}

pub async fn ensure_first_party_apps(pool: &PgPool) -> Result<(), String> {
    let server = ServerProperties::from_env();
    let apps = [
        FirstPartyApp {
            code: "uc",
            name: "BrainID User Center",
            base_url: server
                .uc_public_base_url
                .trim()
                .trim_end_matches('/')
                .to_string(),
            secret: secret("BRAINID_AUTH_CLIENTS_UC_SECRET"),
        },
        FirstPartyApp {
            code: "mgt",
            name: "BrainID Admin Console",
            base_url: server
                .mgt_public_base_url
                .trim()
                .trim_end_matches('/')
                .to_string(),
            secret: secret("BRAINID_AUTH_CLIENTS_MGT_SECRET"),
        },
    ];
    ensure_first_party_apps_for(pool, &apps).await
}

async fn ensure_first_party_apps_for(pool: &PgPool, apps: &[FirstPartyApp]) -> Result<(), String> {
    for app in apps {
        ensure_app(pool, app).await?;
    }
    Ok(())
}

fn secret(name: &str) -> String {
    brainid_support::config::var(name)
        .ok()
        .map(|value| value.trim().to_string())
        .filter(|value| !value.is_empty())
        .unwrap_or_default()
}

struct FirstPartyConfig {
    redirect_uris: String,
    post_logout_redirect_uris: String,
    logout_notification_url: String,
    client_auth_methods: String,
    auth_grant_types: String,
    response_types: String,
    grant_scopes: String,
}

impl FirstPartyConfig {
    fn for_app(app: &FirstPartyApp) -> Self {
        Self {
            redirect_uris: serde_json::json!([format!(
                "{}/login/oauth2/code/{}",
                app.base_url, app.code
            )])
            .to_string(),
            post_logout_redirect_uris: serde_json::json!([
                format!("{}/", app.base_url),
                format!("{}/403", app.base_url),
            ])
            .to_string(),
            logout_notification_url: format!(
                "{}/logout/connect/back-channel/{}",
                app.base_url, app.code
            ),
            client_auth_methods: serde_json::json!(["client_secret_basic", "client_secret_post"])
                .to_string(),
            auth_grant_types: serde_json::json!(["authorization_code", "refresh_token"])
                .to_string(),
            response_types: serde_json::json!(["code"]).to_string(),
            grant_scopes: serde_json::json!(["openid", "profile", "email", "phone"]).to_string(),
        }
    }
}

async fn ensure_effective_master_key(pool: &PgPool) -> Result<String, String> {
    if let Some(key) = crate::infra::effective_aes_key(pool)
        .await
        .map_err(|error| error.description().to_string())?
    {
        return Ok(key);
    }
    // Legacy deployments without an external master key store one in `brainid_setting`. Auth can
    // start before the Admin Console initializer, so create the row here when it is missing.
    let candidate = brainid_support::crypto::generate_aes_key();
    sqlx::query(
        "INSERT INTO brainid_setting (id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, $6, FALSE) ON CONFLICT DO NOTHING",
    )
    .bind(Uuid::new_v4().to_string())
    .bind("security.aes_secret")
    .bind(&candidate)
    .bind("Project aes secret")
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .bind("This aes secret is automatically created during system initialization.")
    .execute(pool)
    .await
    .map_err(|error| format!("initialize security.aes_secret: {error}"))?;
    crate::infra::effective_aes_key(pool)
        .await
        .map_err(|error| error.description().to_string())?
        .ok_or_else(|| "security.aes_secret is not configured".to_string())
}

async fn protect_client_secret(pool: &PgPool, plain: &str) -> Result<String, String> {
    if plain.trim().is_empty() || brainid_support::crypto::is_client_secret_envelope(plain) {
        return Ok(plain.to_string());
    }
    let hash = crate::password::Argon2PasswordEncoder
        .encode(plain)
        .map_err(|error| error.description().to_string())?;
    let key = ensure_effective_master_key(pool).await?;
    let encrypted = brainid_support::crypto::encrypt_at_rest(plain, Some(&key))
        .map_err(|error| format!("client secret encryption failed: {error}"))?;
    Ok(brainid_support::crypto::encode_client_secret_envelope(
        &hash, &encrypted,
    ))
}

async fn encrypt_cert_private_key(pool: &PgPool, pem: &str) -> Result<String, String> {
    if brainid_support::crypto::is_versioned_aes_gcm(pem) {
        return Ok(pem.to_string());
    }
    let key = ensure_effective_master_key(pool).await?;
    brainid_support::crypto::encrypt_at_rest(pem, Some(&key))
        .map_err(|error| format!("certificate private key encryption failed: {error}"))
}

fn generate_key_pems(app: &FirstPartyApp) -> Result<(String, String), String> {
    let (private_key, public_key) = generate_rsa_key_pair(2048)
        .map_err(|error| format!("{} key generation failed: {error}", app.code))?;
    let private_pem = encode_pem_private_key(&private_key)
        .map_err(|error| format!("{} private key encoding failed: {error}", app.code))?;
    let public_pem = encode_pem_public_key(&public_key)
        .map_err(|error| format!("{} public key encoding failed: {error}", app.code))?;
    Ok((private_pem, public_pem))
}

async fn ensure_app(pool: &PgPool, app: &FirstPartyApp) -> Result<(), String> {
    if app.base_url.is_empty() {
        return Err(format!("{} public base URL is missing", app.code));
    }
    if app.secret.is_empty() {
        return Err(format!("{} client secret is missing", app.code));
    }
    let config = FirstPartyConfig::for_app(app);
    let expected_id = format!("{FIRST_PARTY_APP_ID_PREFIX}{}", app.code);
    let existing_id: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_app WHERE id_ = $1 OR code_ = $2 OR client_id = $2 ORDER BY (id_ = $1) DESC, (is_deleted IS NOT TRUE) DESC, update_time DESC NULLS LAST, create_time DESC NULLS LAST LIMIT 1",
    )
    .bind(&expected_id)
    .bind(app.code)
    .fetch_optional(pool)
    .await
    .map_err(|error| format!("{} app lookup failed: {error}", app.code))?;

    let app_id = if let Some(app_id) = existing_id {
        restore_app_row(pool, app, &app_id, &config).await?;
        app_id
    } else {
        insert_app_row(pool, app, &expected_id, &config).await?
    };
    restore_oidc_config(pool, app, &app_id, &config).await?;
    restore_certificate(pool, app, &app_id).await?;
    Ok(())
}

async fn restore_app_row(
    pool: &PgPool,
    app: &FirstPartyApp,
    app_id: &str,
    config: &FirstPartyConfig,
) -> Result<(), String> {
    let client_secret = protect_client_secret(pool, &app.secret).await?;
    sqlx::query(
        "UPDATE brainid_app SET name_ = $2, code_ = $3, client_id = $3, client_secret = $4, protocol_ = 'OIDC', type_ = 'standard', template_ = 'oidc', icon_ = CASE WHEN icon_ IS NULL OR btrim(icon_) = '' THEN $5 ELSE icon_ END, is_configured = TRUE, is_enabled = TRUE, authorization_type = 'all_access', require_auth_consent = FALSE, logout_notification_url = $6, update_by = $7, update_time = CURRENT_TIMESTAMP, is_deleted = FALSE WHERE id_ = $1",
    )
    .bind(app_id)
    .bind(app.name)
    .bind(app.code)
    .bind(&client_secret)
    .bind(DEFAULT_SYSTEM_ICON_URL)
    .bind(&config.logout_notification_url)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(pool)
    .await
    .map_err(|error| format!("{} app restore failed: {error}", app.code))?;
    Ok(())
}

async fn insert_app_row(
    pool: &PgPool,
    app: &FirstPartyApp,
    app_id: &str,
    config: &FirstPartyConfig,
) -> Result<String, String> {
    let client_secret = protect_client_secret(pool, &app.secret).await?;
    let (private_pem, public_pem) = generate_key_pems(app)?;
    let private_pem = encrypt_cert_private_key(pool, &private_pem).await?;
    let mut transaction = pool
        .begin()
        .await
        .map_err(|error| format!("{} transaction failed: {error}", app.code))?;
    sqlx::query(
        "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, is_configured, is_enabled, authorization_type, require_auth_consent, logout_notification_url, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, 'OIDC', 'standard', 'oidc', $6, TRUE, TRUE, 'all_access', FALSE, $7, $8, CURRENT_TIMESTAMP, $8, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(app_id)
    .bind(app.name)
    .bind(app.code)
    .bind(app.code)
    .bind(&client_secret)
    .bind(DEFAULT_SYSTEM_ICON_URL)
    .bind(&config.logout_notification_url)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *transaction)
    .await
    .map_err(|error| format!("{} app insert failed: {error}", app.code))?;
    sqlx::query(
        "INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, reuse_refresh_token, authorization_code_time_to_live, device_code_time_to_live, refresh_token_time_to_live, id_token_time_to_live, access_token_time_to_live, id_token_signature_algorithm, access_token_format, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3::json, $4::json, $5::json, $6, $7, $8::json, FALSE, TRUE, FALSE, $9, $10, $11, $12, $13, 'RS256', 'self-contained', $14, CURRENT_TIMESTAMP, $14, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(app_id)
    .bind(&config.client_auth_methods)
    .bind(&config.auth_grant_types)
    .bind(&config.response_types)
    .bind(&config.redirect_uris)
    .bind(&config.post_logout_redirect_uris)
    .bind(&config.grant_scopes)
    .bind(AUTHORIZATION_CODE_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(DEVICE_CODE_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(REFRESH_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(ID_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(ACCESS_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *transaction)
    .await
    .map_err(|error| format!("{} oidc config insert failed: {error}", app.code))?;
    sqlx::query(
        "INSERT INTO brainid_app_cert (id_, app_id, private_key, public_key, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, 'oidc_jwk', $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(app_id)
    .bind(&private_pem)
    .bind(&public_pem)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *transaction)
    .await
    .map_err(|error| format!("{} cert insert failed: {error}", app.code))?;
    transaction
        .commit()
        .await
        .map_err(|error| format!("{} transaction commit failed: {error}", app.code))?;
    Ok(app_id.to_string())
}

async fn restore_oidc_config(
    pool: &PgPool,
    app: &FirstPartyApp,
    app_id: &str,
    config: &FirstPartyConfig,
) -> Result<(), String> {
    let existing: Option<String> = sqlx::query_scalar(
        "SELECT id_ FROM brainid_app_oidc_config WHERE app_id = $1 ORDER BY (is_deleted IS NOT TRUE) DESC, update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(app_id)
    .fetch_optional(pool)
    .await
    .map_err(|error| format!("{} oidc config lookup failed: {error}", app.code))?;
    if existing.is_some() {
        sqlx::query(
            "UPDATE brainid_app_oidc_config SET client_auth_methods = $2::json, auth_grant_types = $3::json, response_types = $4::json, redirect_uris = $5, post_logout_redirect_uris = $6, grant_scopes = $7::json, require_auth_consent = FALSE, require_proof_key = TRUE, reuse_refresh_token = FALSE, update_by = $8, update_time = CURRENT_TIMESTAMP, is_deleted = FALSE WHERE app_id = $1",
        )
        .bind(app_id)
        .bind(&config.client_auth_methods)
        .bind(&config.auth_grant_types)
        .bind(&config.response_types)
        .bind(&config.redirect_uris)
        .bind(&config.post_logout_redirect_uris)
        .bind(&config.grant_scopes)
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .execute(pool)
        .await
        .map_err(|error| format!("{} oidc config restore failed: {error}", app.code))?;
        return Ok(());
    }
    sqlx::query(
        "INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, reuse_refresh_token, authorization_code_time_to_live, device_code_time_to_live, refresh_token_time_to_live, id_token_time_to_live, access_token_time_to_live, id_token_signature_algorithm, access_token_format, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3::json, $4::json, $5::json, $6, $7, $8::json, FALSE, TRUE, FALSE, $9, $10, $11, $12, $13, 'RS256', 'self-contained', $14, CURRENT_TIMESTAMP, $14, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(app_id)
    .bind(&config.client_auth_methods)
    .bind(&config.auth_grant_types)
    .bind(&config.response_types)
    .bind(&config.redirect_uris)
    .bind(&config.post_logout_redirect_uris)
    .bind(&config.grant_scopes)
    .bind(AUTHORIZATION_CODE_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(DEVICE_CODE_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(REFRESH_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(ID_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(ACCESS_TOKEN_TTL_SECONDS * NANOS_PER_SECOND)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(pool)
    .await
    .map_err(|error| format!("{} oidc config insert failed: {error}", app.code))?;
    Ok(())
}

async fn restore_certificate(
    pool: &PgPool,
    app: &FirstPartyApp,
    app_id: &str,
) -> Result<(), String> {
    let existing: Option<(String, Option<String>, Option<String>)> = sqlx::query_as(
        "SELECT id_, private_key, public_key FROM brainid_app_cert WHERE app_id = $1 AND using_type = 'oidc_jwk' ORDER BY (is_deleted IS NOT TRUE) DESC, update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(app_id)
    .fetch_optional(pool)
    .await
    .map_err(|error| format!("{} cert lookup failed: {error}", app.code))?;
    let has_keys =
        |value: &Option<String>| value.as_deref().is_some_and(|text| !text.trim().is_empty());
    if let Some((cert_id, private_key, public_key)) = existing {
        if has_keys(&private_key) && has_keys(&public_key) {
            let stored_private = private_key.unwrap_or_default();
            if brainid_support::crypto::private_key_needs_upgrade(&stored_private) {
                let encrypted = encrypt_cert_private_key(pool, &stored_private).await?;
                sqlx::query(
                    "UPDATE brainid_app_cert SET private_key = $2, is_deleted = FALSE, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
                )
                .bind(&cert_id)
                .bind(&encrypted)
                .bind(SYSTEM_DEFAULT_USER_NAME)
                .execute(pool)
                .await
                .map_err(|error| format!("{} cert migration failed: {error}", app.code))?;
            } else {
                sqlx::query(
                    "UPDATE brainid_app_cert SET is_deleted = FALSE, update_by = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
                )
                .bind(&cert_id)
                .bind(SYSTEM_DEFAULT_USER_NAME)
                .execute(pool)
                .await
                .map_err(|error| format!("{} cert restore failed: {error}", app.code))?;
            }
        } else {
            let (private_pem, public_pem) = generate_key_pems(app)?;
            let private_pem = encrypt_cert_private_key(pool, &private_pem).await?;
            sqlx::query(
                "UPDATE brainid_app_cert SET private_key = $2, public_key = $3, is_deleted = FALSE, update_by = $4, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
            )
            .bind(&cert_id)
            .bind(&private_pem)
            .bind(&public_pem)
            .bind(SYSTEM_DEFAULT_USER_NAME)
            .execute(pool)
            .await
            .map_err(|error| format!("{} cert repair failed: {error}", app.code))?;
        }
        return Ok(());
    }
    let (private_pem, public_pem) = generate_key_pems(app)?;
    let private_pem = encrypt_cert_private_key(pool, &private_pem).await?;
    sqlx::query(
        "INSERT INTO brainid_app_cert (id_, app_id, private_key, public_key, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, 'oidc_jwk', $5, CURRENT_TIMESTAMP, $5, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(Uuid::new_v4().to_string())
    .bind(app_id)
    .bind(&private_pem)
    .bind(&public_pem)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(pool)
    .await
    .map_err(|error| format!("{} cert insert failed: {error}", app.code))?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn first_party_token_policy_matches_the_legacy_internal_clients() {
        assert_eq!(AUTHORIZATION_CODE_TTL_SECONDS, 300);
        assert_eq!(DEVICE_CODE_TTL_SECONDS, 300);
        assert_eq!(ACCESS_TOKEN_TTL_SECONDS, 600);
        assert_eq!(ID_TOKEN_TTL_SECONDS, 1_800);
        assert_eq!(REFRESH_TOKEN_TTL_SECONDS, 8 * 60 * 60);
    }

    #[test]
    fn first_party_config_uses_the_process_public_base_url_and_pkce_defaults() {
        let app = FirstPartyApp {
            code: "uc",
            name: "BrainID User Center",
            base_url: "https://uc.example.com".into(),
            secret: "secret".into(),
        };
        let config = FirstPartyConfig::for_app(&app);
        assert_eq!(
            config.redirect_uris,
            "[\"https://uc.example.com/login/oauth2/code/uc\"]"
        );
        assert_eq!(
            config.logout_notification_url,
            "https://uc.example.com/logout/connect/back-channel/uc"
        );
        assert_eq!(
            config.post_logout_redirect_uris,
            "[\"https://uc.example.com/\",\"https://uc.example.com/403\"]"
        );
    }

    #[tokio::test]
    async fn restores_soft_deleted_first_party_app_and_config_on_startup() {
        let url = match std::env::var("BRAINID_TEST_DATABASE_URL") {
            Ok(value) if !value.is_empty() => value,
            _ => return,
        };
        let options: sqlx::postgres::PgConnectOptions =
            url.parse().expect("valid test database URL");
        let admin = sqlx::postgres::PgPoolOptions::new()
            .max_connections(1)
            .connect_with(options.clone())
            .await
            .expect("connect to test database");
        let schema = format!("brainid_first_party_test_{}", Uuid::new_v4().simple());
        sqlx::query(&format!("CREATE SCHEMA \"{schema}\""))
            .execute(&admin)
            .await
            .expect("create test schema");
        let pool = sqlx::postgres::PgPoolOptions::new()
            .max_connections(2)
            .connect_with(options.options([("search_path", format!("{schema},public"))]))
            .await
            .expect("connect to test schema");
        brainid_core::migrations::migrate(&pool)
            .await
            .expect("apply migrations");
        let app = FirstPartyApp {
            code: "uc",
            name: "BrainID User Center",
            base_url: "https://uc.example.com".into(),
            secret: "uc-secret".into(),
        };
        ensure_first_party_apps_for(&pool, std::slice::from_ref(&app))
            .await
            .expect("seed first-party app");
        sqlx::query("UPDATE brainid_app SET is_deleted = TRUE, is_enabled = FALSE WHERE id_ = 'first-party-uc'")
            .execute(&pool)
            .await
            .expect("soft delete first-party app");
        sqlx::query(
            "UPDATE brainid_app_oidc_config SET is_deleted = TRUE, require_proof_key = FALSE, reuse_refresh_token = TRUE WHERE app_id = 'first-party-uc'",
        )
        .execute(&pool)
        .await
        .expect("soft delete first-party config");
        sqlx::query(
            "UPDATE brainid_app_cert SET is_deleted = TRUE WHERE app_id = 'first-party-uc'",
        )
        .execute(&pool)
        .await
        .expect("soft delete first-party cert");

        ensure_first_party_apps_for(&pool, std::slice::from_ref(&app))
            .await
            .expect("restore first-party app");
        let (deleted, enabled, consent): (bool, bool, bool) = sqlx::query_as(
            "SELECT COALESCE(is_deleted, FALSE), is_enabled, require_auth_consent FROM brainid_app WHERE id_ = 'first-party-uc'",
        )
        .fetch_one(&pool)
        .await
        .expect("read restored app");
        assert!(!deleted);
        assert!(enabled);
        assert!(!consent);
        let (config_deleted, require_proof_key, reuse): (bool, bool, bool) = sqlx::query_as(
            "SELECT COALESCE(is_deleted, FALSE), require_proof_key, reuse_refresh_token FROM brainid_app_oidc_config WHERE app_id = 'first-party-uc'",
        )
        .fetch_one(&pool)
        .await
        .expect("read restored oidc config");
        assert!(!config_deleted);
        assert!(require_proof_key);
        assert!(!reuse);
        let cert_deleted: bool = sqlx::query_scalar(
            "SELECT COALESCE(is_deleted, FALSE) FROM brainid_app_cert WHERE app_id = 'first-party-uc' AND using_type = 'oidc_jwk' ORDER BY create_time DESC LIMIT 1",
        )
        .fetch_one(&pool)
        .await
        .expect("read restored cert");
        assert!(!cert_deleted);

        sqlx::query(&format!("DROP SCHEMA IF EXISTS \"{schema}\" CASCADE"))
            .execute(&admin)
            .await
            .expect("drop test schema");
    }
}
