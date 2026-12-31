use brainid_core::context::ServerProperties;
use brainid_core::system_config::DEFAULT_SYSTEM_ICON_URL;
use brainid_support::constant::{FIRST_PARTY_APP_ID_PREFIX, SYSTEM_DEFAULT_USER_NAME};
use brainid_support::crypto::generate_rsa_key_pair;
use brainid_support::util::cert::{encode_pem_private_key, encode_pem_public_key};
use sqlx::PgPool;
use uuid::Uuid;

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
    for app in apps {
        ensure_app(pool, &app).await?;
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

async fn ensure_app(pool: &PgPool, app: &FirstPartyApp) -> Result<(), String> {
    if app.base_url.is_empty() {
        return Err(format!("{} public base URL is missing", app.code));
    }
    if app.secret.is_empty() {
        return Err(format!("{} client secret is missing", app.code));
    }
    let exists: bool = sqlx::query_scalar(
        "SELECT EXISTS (SELECT 1 FROM brainid_app WHERE (client_id = $1 OR code_ = $1) AND (is_deleted IS NULL OR is_deleted = FALSE))",
    )
    .bind(app.code)
    .fetch_one(pool)
    .await
    .map_err(|error| format!("{} app lookup failed: {error}", app.code))?;
    if exists {
        sqlx::query(
            "UPDATE brainid_app SET require_auth_consent = FALSE, icon_ = CASE WHEN icon_ IS NULL OR btrim(icon_) = '' THEN $2 ELSE icon_ END, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE (client_id = $1 OR code_ = $1) AND (is_deleted IS NULL OR is_deleted = FALSE) AND (require_auth_consent IS DISTINCT FROM FALSE OR icon_ IS NULL OR btrim(icon_) = '')",
        )
        .bind(app.code)
        .bind(DEFAULT_SYSTEM_ICON_URL)
        .bind(SYSTEM_DEFAULT_USER_NAME)
        .execute(pool)
        .await
        .map_err(|error| format!("{} app first-party settings update failed: {error}", app.code))?;
        return Ok(());
    }
    let app_id = format!("{FIRST_PARTY_APP_ID_PREFIX}{}", app.code);
    let oidc_config_id = Uuid::new_v4().to_string();
    let cert_id = Uuid::new_v4().to_string();
    let redirect_uri = format!("{}/login/oauth2/code/{}", app.base_url, app.code);
    let post_logout_redirect_uris = serde_json::json!([
        format!("{}/", app.base_url),
        format!("{}/403", app.base_url),
    ])
    .to_string();
    let logout_notification_url =
        format!("{}/logout/connect/back-channel/{}", app.base_url, app.code);
    let (private_key, public_key) = generate_rsa_key_pair(2048)
        .map_err(|error| format!("{} key generation failed: {error}", app.code))?;
    let private_pem = encode_pem_private_key(&private_key)
        .map_err(|error| format!("{} private key encoding failed: {error}", app.code))?;
    let public_pem = encode_pem_public_key(&public_key)
        .map_err(|error| format!("{} public key encoding failed: {error}", app.code))?;
    let mut transaction = pool
        .begin()
        .await
        .map_err(|error| format!("{} transaction failed: {error}", app.code))?;
    sqlx::query(
        "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, is_configured, is_enabled, authorization_type, require_auth_consent, logout_notification_url, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, 'OIDC', 'standard', 'oidc', $6, TRUE, TRUE, 'all_access', FALSE, $7, $8, CURRENT_TIMESTAMP, $8, CURRENT_TIMESTAMP, FALSE) ON CONFLICT DO NOTHING",
    )
    .bind(&app_id)
    .bind(app.name)
    .bind(app.code)
    .bind(app.code)
    .bind(&app.secret)
    .bind(DEFAULT_SYSTEM_ICON_URL)
    .bind(&logout_notification_url)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *transaction)
    .await
    .map_err(|error| format!("{} app insert failed: {error}", app.code))?;
    let inserted: bool =
        sqlx::query_scalar("SELECT EXISTS (SELECT 1 FROM brainid_app WHERE id_ = $1)")
            .bind(&app_id)
            .fetch_one(&mut *transaction)
            .await
            .map_err(|error| format!("{} app verification failed: {error}", app.code))?;
    if !inserted {
        transaction
            .commit()
            .await
            .map_err(|error| format!("{} transaction commit failed: {error}", app.code))?;
        return Ok(());
    }
    let redirect_uris = serde_json::json!([redirect_uri]).to_string();
    let client_auth_methods =
        serde_json::json!(["client_secret_basic", "client_secret_post"]).to_string();
    let auth_grant_types = serde_json::json!(["authorization_code", "refresh_token"]).to_string();
    let response_types = serde_json::json!(["code"]).to_string();
    let grant_scopes = serde_json::json!(["openid", "profile", "email", "phone"]).to_string();
    sqlx::query(
        "INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, reuse_refresh_token, authorization_code_time_to_live, device_code_time_to_live, refresh_token_time_to_live, id_token_time_to_live, access_token_time_to_live, id_token_signature_algorithm, access_token_format, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3::json, $4::json, $5::json, $6, $7, $8::json, FALSE, TRUE, FALSE, $9, $10, $11, $12, $13, 'RS256', 'self-contained', $14, CURRENT_TIMESTAMP, $14, CURRENT_TIMESTAMP, FALSE)",
    )
    .bind(&oidc_config_id)
    .bind(&app_id)
    .bind(&client_auth_methods)
    .bind(&auth_grant_types)
    .bind(&response_types)
    .bind(&redirect_uris)
    .bind(&post_logout_redirect_uris)
    .bind(&grant_scopes)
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
    .bind(&cert_id)
    .bind(&app_id)
    .bind(&private_pem)
    .bind(&public_pem)
    .bind(SYSTEM_DEFAULT_USER_NAME)
    .execute(&mut *transaction)
    .await
    .map_err(|error| format!("{} cert insert failed: {error}", app.code))?;
    transaction
        .commit()
        .await
        .map_err(|error| format!("{} transaction commit failed: {error}", app.code))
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
}
