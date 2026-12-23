use std::collections::{HashMap, HashSet};
use std::sync::{Arc, RwLock};

use async_trait::async_trait;
use brainid_communal::entity::account::{
    ThirdPartyUserEntity, UserEntity, UserHistoryPasswordEntity, UserIdpBindEntity,
};
use brainid_communal::entity::authn::{
    AuthenticationPolicyEntity, AuthenticationPolicyRegionEntity,
    AuthenticationPolicySubjectEntity, IdentityProviderEntity, UserMfaCredentialEntity,
};
use brainid_communal::enums::UserStatus;
use brainid_communal::enums::authn::{
    AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicySubjectType,
    AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope, MfaMethod,
};
use brainid_core::error::CoreError;
use brainid_core::security::mfa::MfaConfigurationService;
use brainid_core::security::password::manager::{
    DefaultPasswordPolicyManager, UserHistoryPasswordRepository as PolicyHistoryRepository,
    UserInfo, UserRepository as PolicyUserRepository,
};
use brainid_core::security::session_termination::{
    RedisSessionNamespaceStore, SessionNamespaceStore,
};
use brainid_core::setting::SettingRepository;
use brainid_core::setting::password_policy_setting_constants::{
    PASSWORD_POLICY_ACCOUNT_CHECK, PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD,
    PASSWORD_POLICY_DEFAULT_SETTINGS, PASSWORD_POLICY_HISTORY_PASSWORD_CHECK,
    PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT, PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
};
use brainid_core::setting::security_setting_constants::SECURITY_MFA_CONFIG;
use brainid_support::crypto;
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::password::exception::password_invalid;
use brainid_support::security::password::{
    DefaultPasswordWeakLib, PasswordMatcher, PasswordWeakLib,
};
use chrono::{DateTime, NaiveDateTime, Utc};
use serde_json::{Value, json};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

use crate::identity::SsoUserLookup;
use crate::oidc::{LogoutHttpClient, RedisStringStore, SessionIndexRedis};
use crate::oidc_http::{
    BRAINID_SAVED_REQUEST_ATTRIBUTE, OidcSessions, OidcUserLookup,
    SESSION_AUTHENTICATION_ATTRIBUTE, SessionAuthentication,
};
use crate::password::Argon2PasswordEncoder;
use crate::password_reset::FORGET_PASSWORD_TOKEN_ID;
use crate::policy::PolicySnapshot;
use crate::ports::{
    AttemptCounter, MfaConfiguration, MfaCredentialRepository, MfaUserRepository, OtpPort,
    PasswordEncoder, PasswordPolicy, PasswordResetTokenStore, PasswordResetUserRepository,
    SecretCipher, SessionAttributes,
};

const SESSION_NAMESPACE: &str = "brainid:auth:session";
const SESSION_TTL_SECONDS: u64 = 1800;
const SETTING_AES_SECRET: &str = "security.aes_secret";

fn storage_error(error: impl std::fmt::Display) -> BrainIdException {
    BrainIdException::new(error.to_string())
}

fn core_error(error: CoreError) -> BrainIdException {
    error.into_brain_id_exception()
}
fn is_wrong_type(error: &BrainIdException) -> bool {
    error.description().contains("WRONGTYPE")
}

fn spring_security_context_authentication(context: &Value) -> Option<Value> {
    let authentication = context.get("authentication")?;
    if authentication.get("authenticated").and_then(Value::as_bool) != Some(true) {
        return None;
    }
    let principal = authentication.get("principal")?;
    let user_id = principal.get("id").and_then(Value::as_str)?;
    let username = principal.get("username").and_then(Value::as_str)?;
    let need_change_password = principal
        .get("needChangePassword")
        .and_then(Value::as_bool)
        .unwrap_or(false);
    let authentication_time = authentication
        .get("details")
        .and_then(|details| details.get("authenticationTime"))
        .and_then(Value::as_str)
        .and_then(|text| NaiveDateTime::parse_from_str(text, "%Y-%m-%d %H:%M:%S").ok())
        .map(|naive| naive.and_utc().to_rfc3339());
    let authorities = {
        let authorities = parse_session_authorities(authentication.get("authorities"));
        if authorities.is_empty() {
            parse_session_authorities(principal.get("authorities"))
        } else {
            authorities
        }
    };
    let provider_type = authentication
        .get("details")
        .and_then(|details| details.get("authenticationProvider"))
        .and_then(|provider| provider.get("type"))
        .and_then(Value::as_str)
        .map(str::to_string);
    let remember_me = authentication
        .get("@class")
        .and_then(Value::as_str)
        .is_some_and(|class| class.contains("RememberMeAuthenticationToken"));
    let user_type = principal
        .get("userType")
        .cloned()
        .filter(|value| !value.is_null())
        .unwrap_or_else(|| json!({"type": "user", "name": "User"}));
    Some(json!({
        "authenticated": true,
        "userId": user_id,
        "username": username,
        "userType": user_type,
        "needChangePassword": need_change_password,
        "providerType": provider_type,
        "rememberMe": remember_me,
        "authorities": authorities,
        "authenticationTime": authentication_time,
        "lastAccessTime": authentication_time,
        "applications": parse_session_applications(principal.get("applications")),
    }))
}

fn parse_session_authorities(value: Option<&Value>) -> Vec<String> {
    let Some(value) = value else {
        return Vec::new();
    };
    let entries: &[Value] = match value {
        Value::Array(items) if items.len() == 2 && items[0].is_string() && items[1].is_array() => {
            match &items[1] {
                Value::Array(inner) => inner.as_slice(),
                _ => return Vec::new(),
            }
        }
        Value::Array(items) => items.as_slice(),
        _ => return Vec::new(),
    };
    entries
        .iter()
        .filter_map(|entry| match entry {
            Value::String(text) => Some(text.clone()),
            Value::Object(object) => object
                .get("authority")
                .and_then(Value::as_str)
                .map(str::to_string),
            _ => None,
        })
        .collect()
}

fn parse_session_applications(value: Option<&Value>) -> Vec<String> {
    let Some(value) = value else {
        return Vec::new();
    };
    let entries: &[Value] = match value {
        Value::Array(items) if items.len() == 2 && items[0].is_string() && items[1].is_array() => {
            match &items[1] {
                Value::Array(inner) => inner.as_slice(),
                _ => return Vec::new(),
            }
        }
        Value::Array(items) => items.as_slice(),
        _ => return Vec::new(),
    };
    entries
        .iter()
        .filter_map(|entry| match entry {
            Value::String(code) => Some(code.clone()),
            Value::Object(object) => object
                .get("code")
                .and_then(Value::as_str)
                .map(str::to_string),
            _ => None,
        })
        .collect()
}

pub const USER_COLUMNS: &str = "id_, username_, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, lock_expired_time, need_change_password, status_, auth_total, last_auth_ip, last_auth_time, expand_, last_update_password_time, create_by, update_by, remark_, user_type, create_time, update_time";

pub fn row_to_user(row: &PgRow) -> Result<UserEntity, BrainIdException> {
    let get_text = |column: &str| -> Result<Option<String>, BrainIdException> {
        row.try_get::<Option<String>, _>(column)
            .map_err(storage_error)
    };
    let get_time = |column: &str| -> Result<Option<NaiveDateTime>, BrainIdException> {
        row.try_get::<Option<NaiveDateTime>, _>(column)
            .map_err(storage_error)
    };
    let user_type = get_text("user_type")?;
    Ok(UserEntity {
        base: BaseEntity {
            id: get_text("id_")?,
            create_by: get_text("create_by")?,
            create_time: get_time("create_time")?,
            update_by: get_text("update_by")?,
            update_time: get_time("update_time")?,
            remark: get_text("remark_")?,
        },
        username: get_text("username_")?,
        user_type: user_type
            .as_deref()
            .map(brainid_support::security::userdetails::UserType::get_user_type),
        password: get_text("password_")?,
        email: get_text("email_")?,
        phone: get_text("phone_")?,
        phone_area_code: get_text("phone_area_code")?,
        full_name: get_text("full_name")?,
        nick_name: get_text("nick_name")?,
        avatar: get_text("avatar_")?,
        status: get_text("status_")?
            .as_deref()
            .and_then(UserStatus::from_code),
        data_origin: get_text("data_origin")?,
        identity_source_id: get_text("identity_source_id")?,
        email_verified: row
            .try_get::<Option<bool>, _>("email_verified")
            .map_err(storage_error)?,
        phone_verified: row
            .try_get::<Option<bool>, _>("phone_verified")
            .map_err(storage_error)?,
        auth_total: row
            .try_get::<Option<i64>, _>("auth_total")
            .map_err(storage_error)?,
        last_auth_ip: get_text("last_auth_ip")?,
        last_auth_time: get_time("last_auth_time")?,
        lock_expired_time: get_time("lock_expired_time")?,
        need_change_password: row
            .try_get::<Option<bool>, _>("need_change_password")
            .map_err(storage_error)?,
        expand: get_text("expand_")?,
        external_id: get_text("external_id")?,
        expire_date: row
            .try_get::<Option<chrono::NaiveDate>, _>("expire_date")
            .map_err(storage_error)?,
        last_update_password_time: get_time("last_update_password_time")?,
        password_plain_text: None,
    })
}

#[derive(Clone)]
pub struct PgUserRepository {
    pool: PgPool,
}

impl PgUserRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn find_by_column(
        &self,
        column: &str,
        value: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        // `column` is one of the private literals below, never user input.
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE {column} = $1 AND COALESCE(is_deleted, false) = false LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(value)
            .fetch_optional(&self.pool)
            .await
            .map_err(storage_error)?;
        row.as_ref().map(row_to_user).transpose()
    }

    pub async fn find_by_username(
        &self,
        username: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_by_column("username_", username).await
    }

    pub async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_by_column("email_", email).await
    }

    pub async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_by_column("phone_", phone).await
    }

    pub async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_by_column("id_", user_id).await
    }

    /// Mirrors `SsoUserDetailsService.findByUsernameOrPhoneOrEmail`.
    pub async fn find_for_login(
        &self,
        keyword: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        if let Some(user) = self.find_by_username(keyword).await? {
            return Ok(Some(user));
        }
        if let Some(user) = self.find_by_phone(keyword).await? {
            return Ok(Some(user));
        }
        self.find_by_email(keyword).await
    }

    pub async fn update_auth_succeed_info(
        &self,
        user_id: &str,
        ip: Option<&str>,
        time: Option<NaiveDateTime>,
    ) -> Result<(), BrainIdException> {
        sqlx::query(
            "UPDATE brainid_user SET auth_total = COALESCE(auth_total, 0) + 1, last_auth_ip = COALESCE($2, last_auth_ip), last_auth_time = COALESCE($3, last_auth_time), update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
        )
        .bind(user_id)
        .bind(ip)
        .bind(time)
        .execute(&self.pool)
        .await
        .map_err(storage_error)?;
        Ok(())
    }
}

#[async_trait]
impl PasswordResetUserRepository for PgUserRepository {
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_email(self, email).await
    }
    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_phone(self, phone).await
    }
    async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_id(self, user_id).await
    }

    async fn apply_password_change(
        &self,
        user_id: &str,
        encoded_password: &str,
        change_time: NaiveDateTime,
    ) -> Result<(), BrainIdException> {
        let mut transaction = self.pool.begin().await.map_err(storage_error)?;
        sqlx::query(
            "UPDATE brainid_user SET password_ = $2, last_update_password_time = $3, need_change_password = false, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
        )
        .bind(user_id)
        .bind(encoded_password)
        .bind(change_time)
        .execute(&mut *transaction)
        .await
        .map_err(storage_error)?;
        sqlx::query(
            "INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $2, $2, false)",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(user_id)
        .bind(encoded_password)
        .bind(change_time)
        .execute(&mut *transaction)
        .await
        .map_err(storage_error)?;
        transaction.commit().await.map_err(storage_error)
    }
}

#[async_trait]
impl MfaUserRepository for PgUserRepository {
    async fn find_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_id(self, user_id).await
    }

    async fn find_by_username(
        &self,
        username: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_for_login(self, username).await
    }
}

/// Loads a consistent policy snapshot for one user; evaluator logic stays pure and synchronous.
pub async fn load_policy_snapshot(
    pool: &PgPool,
    user_id: &str,
) -> Result<PolicySnapshot, BrainIdException> {
    let rows = sqlx::query(
        "SELECT id_, name_, priority_, effect_, user_scope, time_scope, start_time, end_time, region_scope, require_mfa, is_enabled FROM brainid_authentication_policies WHERE is_enabled = true AND COALESCE(is_deleted, false) = false ORDER BY priority_ ASC, create_time ASC",
    )
    .fetch_all(pool)
    .await
    .map_err(storage_error)?;
    let mut policies = Vec::with_capacity(rows.len());
    for row in &rows {
        let effect = row
            .try_get::<Option<String>, _>("effect_")
            .map_err(storage_error)?;
        policies.push(AuthenticationPolicyEntity {
            base: BaseEntity {
                id: row.try_get("id_").map_err(storage_error)?,
                ..BaseEntity::default()
            },
            name: row.try_get("name_").map_err(storage_error)?,
            priority: row.try_get("priority_").map_err(storage_error)?,
            effect: effect
                .as_deref()
                .and_then(AuthenticationPolicyEffect::from_code),
            user_scope: row
                .try_get::<Option<String>, _>("user_scope")
                .map_err(storage_error)?
                .as_deref()
                .and_then(AuthenticationPolicyUserScope::from_code),
            time_scope: row
                .try_get::<Option<String>, _>("time_scope")
                .map_err(storage_error)?
                .as_deref()
                .and_then(AuthenticationPolicyTimeScope::from_code),
            start_time: row
                .try_get::<Option<DateTime<Utc>>, _>("start_time")
                .map_err(storage_error)?,
            end_time: row
                .try_get::<Option<DateTime<Utc>>, _>("end_time")
                .map_err(storage_error)?,
            region_scope: row
                .try_get::<Option<String>, _>("region_scope")
                .map_err(storage_error)?
                .as_deref()
                .and_then(AuthenticationPolicyRegionScope::from_code),
            require_mfa: row.try_get("require_mfa").map_err(storage_error)?,
            enabled: row.try_get("is_enabled").map_err(storage_error)?,
        });
    }
    if policies.is_empty() {
        return Ok(PolicySnapshot::default());
    }
    let policy_ids: Vec<String> = policies
        .iter()
        .filter_map(|policy| policy.base.id.clone())
        .collect();
    let subject_rows = sqlx::query(
        "SELECT id_, policy_id, subject_type, subject_id, excluded FROM brainid_authentication_policy_subjects WHERE policy_id = ANY($1::text[]) AND COALESCE(is_deleted, false) = false",
    )
    .bind(&policy_ids)
    .fetch_all(pool)
    .await
    .map_err(storage_error)?;
    let mut subjects = Vec::with_capacity(subject_rows.len());
    for row in &subject_rows {
        let subject_type = row
            .try_get::<Option<String>, _>("subject_type")
            .map_err(storage_error)?;
        subjects.push(AuthenticationPolicySubjectEntity {
            base: BaseEntity {
                id: row.try_get("id_").map_err(storage_error)?,
                ..BaseEntity::default()
            },
            policy_id: row.try_get("policy_id").map_err(storage_error)?,
            subject_type: subject_type
                .as_deref()
                .and_then(AuthenticationPolicySubjectType::from_code),
            subject_id: row.try_get("subject_id").map_err(storage_error)?,
            excluded: row.try_get("excluded").map_err(storage_error)?,
        });
    }
    let region_rows = sqlx::query(
        "SELECT id_, policy_id, region_code FROM brainid_authentication_policy_regions WHERE policy_id = ANY($1::text[]) AND COALESCE(is_deleted, false) = false",
    )
    .bind(&policy_ids)
    .fetch_all(pool)
    .await
    .map_err(storage_error)?;
    let mut regions = Vec::with_capacity(region_rows.len());
    for row in &region_rows {
        regions.push(AuthenticationPolicyRegionEntity {
            base: BaseEntity {
                id: row.try_get("id_").map_err(storage_error)?,
                ..BaseEntity::default()
            },
            policy_id: row.try_get("policy_id").map_err(storage_error)?,
            region_code: row.try_get("region_code").map_err(storage_error)?,
        });
    }
    let group_rows = sqlx::query(
        "SELECT group_id FROM brainid_user_group_member WHERE user_id = $1 AND COALESCE(is_deleted, false) = false",
    )
    .bind(user_id)
    .fetch_all(pool)
    .await
    .map_err(storage_error)?;
    let mut user_groups = HashMap::new();
    let group_ids: Vec<String> = group_rows
        .iter()
        .filter_map(|row| row.try_get::<Option<String>, _>("group_id").ok().flatten())
        .collect();
    if !group_ids.is_empty() {
        user_groups.insert(user_id.to_string(), group_ids);
    }
    let organization_ids: HashSet<String> = subjects
        .iter()
        .filter(|subject| {
            subject.subject_type == Some(AuthenticationPolicySubjectType::Organization)
        })
        .filter_map(|subject| subject.subject_id.clone())
        .collect();
    let mut organization_users = HashMap::new();
    for organization_id in organization_ids {
        let members = sqlx::query(
            "SELECT DISTINCT om.user_id AS user_id FROM brainid_organization_member om JOIN brainid_organization o ON o.id_ = om.org_id JOIN brainid_user u ON u.id_ = om.user_id WHERE (o.id_ = $1 OR POSITION($1 IN COALESCE(o.path_, '')) > 0) AND COALESCE(om.is_deleted, false) = false AND COALESCE(o.is_deleted, false) = false AND COALESCE(u.is_deleted, false) = false",
        )
        .bind(&organization_id)
        .fetch_all(pool)
        .await
        .map_err(storage_error)?;
        let members: Vec<String> = members
            .iter()
            .filter_map(|row| row.try_get::<Option<String>, _>("user_id").ok().flatten())
            .collect();
        organization_users.insert(organization_id, members);
    }
    Ok(PolicySnapshot {
        policies,
        subjects,
        regions,
        user_groups,
        organization_users,
    })
}

#[derive(Clone)]
pub struct RedisSessionStore {
    redis: redis::aio::ConnectionManager,
}

impl RedisSessionStore {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }

    fn session_key(session_id: &str) -> String {
        format!("{SESSION_NAMESPACE}:sessions:{session_id}")
    }

    fn token_key(session_id: &str, token_id: &str) -> String {
        format!("{session_id}{token_id}")
    }

    async fn raw_get(&self, key: &str) -> Result<Option<String>, BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("GET")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn raw_set_ex(
        &self,
        key: &str,
        value: &str,
        ttl_seconds: u64,
    ) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("EX")
            .arg(ttl_seconds)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn raw_delete(&self, key: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn raw_hash_field(
        &self,
        key: &str,
        field: &str,
    ) -> Result<Option<String>, BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("HGET")
            .arg(key)
            .arg(field)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn raw_hash_set(
        &self,
        key: &str,
        field: &str,
        value: &str,
    ) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("HSET")
            .arg(key)
            .arg(field)
            .arg(value)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        let _: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(SESSION_TTL_SECONDS)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn raw_hash_delete(&self, key: &str, field: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("HDEL")
            .arg(key)
            .arg(field)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn hash_attribute(
        &self,
        key: &str,
        name: &str,
    ) -> Result<Option<Value>, BrainIdException> {
        if name == SESSION_AUTHENTICATION_ATTRIBUTE {
            let Some(raw) = self
                .raw_hash_field(key, "sessionAttr:BRAINID_SECURITY_CONTEXT")
                .await?
            else {
                return Ok(None);
            };
            let Ok(context) = serde_json::from_str::<Value>(&raw) else {
                return Ok(None);
            };
            return Ok(spring_security_context_authentication(&context));
        }
        let Some(raw) = self
            .raw_hash_field(key, &format!("sessionAttr:{name}"))
            .await?
        else {
            return Ok(None);
        };
        Ok(serde_json::from_str::<Value>(&raw)
            .ok()
            .or(Some(Value::String(raw))))
    }

    /// Spring Security rotates the session id on successful authentication (`changeSessionId`).
    /// `RENAME` moves the whole record (JSON session document or Spring Session hash) and keeps
    /// its TTL, so the previous session id can no longer authenticate.
    pub async fn rotate_session_id(&self, session_id: &str) -> Result<String, BrainIdException> {
        let old_key = Self::session_key(session_id);
        let new_session_id = uuid::Uuid::new_v4().to_string();
        let new_key = Self::session_key(&new_session_id);
        let mut redis = self.redis.clone();
        let exists: i64 = redis::cmd("EXISTS")
            .arg(&old_key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        if exists != 0 {
            let _: String = redis::cmd("RENAME")
                .arg(&old_key)
                .arg(&new_key)
                .query_async(&mut redis)
                .await
                .map_err(storage_error)?;
        }
        Ok(new_session_id)
    }

    pub async fn delete_session(&self, session_id: &str) -> Result<(), BrainIdException> {
        let key = Self::session_key(session_id);
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }
}

#[async_trait]
impl SessionAttributes for RedisSessionStore {
    async fn get(&self, session_id: &str, name: &str) -> Result<Option<Value>, BrainIdException> {
        let key = Self::session_key(session_id);
        let raw = match self.raw_get(&key).await {
            Ok(raw) => raw,
            Err(error) if is_wrong_type(&error) => return self.hash_attribute(&key, name).await,
            Err(error) => return Err(error),
        };
        let Some(raw) = raw else {
            return Ok(None);
        };
        let Ok(value) = serde_json::from_str::<Value>(&raw) else {
            return Ok(None);
        };
        Ok(value
            .get("attributes")
            .and_then(|attributes| attributes.get(name))
            .cloned())
    }

    async fn set(
        &self,
        session_id: &str,
        name: &str,
        value: Value,
    ) -> Result<(), BrainIdException> {
        let key = Self::session_key(session_id);
        let existing = match self.raw_get(&key).await {
            Ok(value) => value,
            Err(error) if is_wrong_type(&error) => {
                let field = format!("sessionAttr:{name}");
                return self.raw_hash_set(&key, &field, &value.to_string()).await;
            }
            Err(error) => return Err(error),
        };
        let payload = merge_session_attribute(existing.as_deref(), name, &value)?;
        self.raw_set_ex(&key, &payload, SESSION_TTL_SECONDS).await
    }

    async fn remove(&self, session_id: &str, name: &str) -> Result<(), BrainIdException> {
        let key = Self::session_key(session_id);
        let existing = match self.raw_get(&key).await {
            Ok(value) => value,
            Err(error) if is_wrong_type(&error) => {
                let field = format!("sessionAttr:{name}");
                return self.raw_hash_delete(&key, &field).await;
            }
            Err(error) => return Err(error),
        };
        let Some(raw) = existing else {
            return Ok(());
        };
        let Ok(mut document) = serde_json::from_str::<Value>(&raw) else {
            return Ok(());
        };
        if let Some(attributes) = document
            .get_mut("attributes")
            .and_then(Value::as_object_mut)
        {
            attributes.remove(name);
        }
        let payload = serde_json::to_string(&document).map_err(storage_error)?;
        self.raw_set_ex(&key, &payload, SESSION_TTL_SECONDS).await
    }
}

fn merge_session_attribute(
    existing: Option<&str>,
    name: &str,
    value: &Value,
) -> Result<String, BrainIdException> {
    let mut document = match existing {
        Some(raw) => {
            serde_json::from_str::<Value>(raw).unwrap_or_else(|_| json!({ "attributes": {} }))
        }
        None => json!({ "attributes": {} }),
    };
    let Some(object) = document.as_object_mut() else {
        return Err(storage_error("invalid session document"));
    };
    let attributes = object.entry("attributes").or_insert_with(|| json!({}));
    let Some(attributes) = attributes.as_object_mut() else {
        return Err(storage_error("invalid session attributes"));
    };
    attributes.insert(name.to_string(), value.clone());
    serde_json::to_string(&document).map_err(storage_error)
}

#[async_trait]
impl PasswordResetTokenStore for RedisSessionStore {
    async fn save_token(
        &self,
        session_id: &str,
        token_id: &str,
        user_id: &str,
        ttl_seconds: u64,
    ) -> Result<(), BrainIdException> {
        self.raw_set_ex(&Self::token_key(session_id, token_id), user_id, ttl_seconds)
            .await
    }

    async fn token_user_id(
        &self,
        session_id: &str,
        token_id: &str,
    ) -> Result<Option<String>, BrainIdException> {
        self.raw_get(&Self::token_key(session_id, token_id)).await
    }

    async fn delete_token(&self, session_id: &str, token_id: &str) -> Result<(), BrainIdException> {
        self.raw_delete(&Self::token_key(session_id, token_id))
            .await
    }

    async fn session_token_id(&self, session_id: &str) -> Result<Option<String>, BrainIdException> {
        Ok(
            SessionAttributes::get(self, session_id, FORGET_PASSWORD_TOKEN_ID)
                .await?
                .and_then(|value| value.as_str().map(str::to_string)),
        )
    }

    async fn set_session_token_id(
        &self,
        session_id: &str,
        token_id: &str,
    ) -> Result<(), BrainIdException> {
        SessionAttributes::set(
            self,
            session_id,
            FORGET_PASSWORD_TOKEN_ID,
            Value::String(token_id.to_string()),
        )
        .await
    }

    async fn remove_session_token_id(&self, session_id: &str) -> Result<(), BrainIdException> {
        SessionAttributes::remove(self, session_id, FORGET_PASSWORD_TOKEN_ID).await
    }
}

#[derive(Clone)]
pub struct RedisAttemptCounter {
    redis: redis::aio::ConnectionManager,
}

impl RedisAttemptCounter {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl AttemptCounter for RedisAttemptCounter {
    async fn increment(&self, key: &str) -> Result<i64, BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("INCR")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl_seconds)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn set(&self, key: &str, value: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("EX")
            .arg(ttl_seconds)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn delete(&self, key: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }
}

#[derive(Clone)]
pub struct RedisKvStore {
    redis: redis::aio::ConnectionManager,
}

impl RedisKvStore {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl RedisStringStore for RedisKvStore {
    async fn get(&self, key: &str) -> Result<Option<String>, BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("GET")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }

    async fn set(&self, key: &str, value: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        redis::cmd("SET")
            .arg(key)
            .arg(value)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)
    }
}

#[derive(Clone)]
pub struct RedisSessionIndex {
    redis: redis::aio::ConnectionManager,
}

impl RedisSessionIndex {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl SessionIndexRedis for RedisSessionIndex {
    async fn set_add(&self, key: &str, member: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("SADD")
            .arg(key)
            .arg(member)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn expire(&self, key: &str, ttl_seconds: u64) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl_seconds)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn set_remove(&self, key: &str, member: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("SREM")
            .arg(key)
            .arg(member)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }

    async fn set_members(&self, key: &str) -> Result<Vec<String>, BrainIdException> {
        let mut redis = self.redis.clone();
        let members: Vec<String> = redis::cmd("SMEMBERS")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(members)
    }

    async fn delete(&self, key: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }
}

/// Settings snapshot built from a single/full map so the ported core services can be reused.
#[derive(Debug, Clone, Default)]
pub struct SnapshotSettings {
    values: Arc<RwLock<HashMap<String, String>>>,
}

impl SnapshotSettings {
    pub fn new(values: HashMap<String, String>) -> Self {
        Self {
            values: Arc::new(RwLock::new(values)),
        }
    }

    pub fn replace(&self, values: HashMap<String, String>) {
        *self
            .values
            .write()
            .expect("snapshot settings lock poisoned") = values;
    }
}

impl SettingRepository for SnapshotSettings {
    fn find_by_name(&self, name: &str) -> Result<Option<String>, CoreError> {
        Ok(self
            .values
            .read()
            .expect("snapshot settings lock poisoned")
            .get(name)
            .cloned())
    }

    fn save(&self, _name: &str, _value: &str) -> Result<(), CoreError> {
        Ok(())
    }
}

async fn load_setting(pool: &PgPool, name: &str) -> Result<Option<String>, BrainIdException> {
    let row = sqlx::query(
        "SELECT value_ FROM brainid_setting WHERE name_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
    )
    .bind(name)
    .fetch_optional(pool)
    .await
    .map_err(storage_error)?;
    row.map(|row| {
        row.try_get::<Option<String>, _>("value_")
            .map_err(storage_error)
    })
    .transpose()
    .map(Option::flatten)
}

pub async fn load_snapshot_settings(pool: &PgPool) -> Result<SnapshotSettings, BrainIdException> {
    Ok(SnapshotSettings::new(load_all_settings(pool).await?))
}

pub async fn load_all_settings_map(
    pool: &PgPool,
) -> Result<HashMap<String, String>, BrainIdException> {
    load_all_settings(pool).await
}

async fn load_all_settings(pool: &PgPool) -> Result<HashMap<String, String>, BrainIdException> {
    let rows = sqlx::query(
        "SELECT name_, value_ FROM brainid_setting WHERE COALESCE(is_deleted, false) = false",
    )
    .fetch_all(pool)
    .await
    .map_err(storage_error)?;
    let mut values = HashMap::new();
    for row in rows {
        let name: Option<String> = row.try_get("name_").map_err(storage_error)?;
        let value: Option<String> = row.try_get("value_").map_err(storage_error)?;
        if let (Some(name), Some(value)) = (name, value) {
            values.insert(name, value);
        }
    }
    Ok(values)
}

#[derive(Clone)]
pub struct PgMfaConfiguration {
    pool: PgPool,
}

impl PgMfaConfiguration {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl MfaConfiguration for PgMfaConfiguration {
    async fn enabled_methods(&self) -> Result<Vec<MfaMethod>, BrainIdException> {
        let mut values = HashMap::new();
        if let Some(value) = load_setting(&self.pool, SECURITY_MFA_CONFIG).await? {
            values.insert(SECURITY_MFA_CONFIG.to_string(), value);
        }
        let settings: Arc<dyn SettingRepository> = Arc::new(SnapshotSettings::new(values));
        MfaConfigurationService::new(settings)
            .get_enabled_methods()
            .map_err(core_error)
    }
}

#[derive(Clone)]
pub struct PgMfaCredentialRepository {
    pool: PgPool,
}

impl PgMfaCredentialRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

fn row_to_credential(row: &PgRow) -> Result<UserMfaCredentialEntity, BrainIdException> {
    let method: Option<String> = row.try_get("method").map_err(storage_error)?;
    Ok(UserMfaCredentialEntity {
        base: BaseEntity {
            id: row.try_get("id_").map_err(storage_error)?,
            ..BaseEntity::default()
        },
        user_id: row.try_get("user_id").map_err(storage_error)?,
        method: method.as_deref().and_then(MfaMethod::from_code),
        secret: row.try_get("secret_").map_err(storage_error)?,
        last_used_step: row.try_get("last_used_step").map_err(storage_error)?,
        enabled: row.try_get("is_enabled").map_err(storage_error)?,
    })
}

#[async_trait]
impl MfaCredentialRepository for PgMfaCredentialRepository {
    async fn find_by_user_and_method(
        &self,
        user_id: &str,
        method: MfaMethod,
    ) -> Result<Option<UserMfaCredentialEntity>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, user_id, method, secret_, last_used_step, is_enabled FROM brainid_user_mfa_credentials WHERE user_id = $1 AND method = $2 AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(user_id)
        .bind(method.code_str())
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        row.as_ref().map(row_to_credential).transpose()
    }

    async fn save(&self, credential: &UserMfaCredentialEntity) -> Result<(), BrainIdException> {
        let Some(user_id) = credential.user_id.as_deref() else {
            return Err(storage_error("mfa credential requires user_id"));
        };
        let method = credential.method.unwrap_or(MfaMethod::Otp).code_str();
        let enabled = credential.enabled.unwrap_or(true);
        if let Some(id) = credential.base.id.as_deref() {
            sqlx::query(
                "UPDATE brainid_user_mfa_credentials SET user_id = $2, method = $3, secret_ = $4, last_used_step = $5, is_enabled = $6, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
            )
            .bind(id)
            .bind(user_id)
            .bind(method)
            .bind(credential.secret.as_deref())
            .bind(credential.last_used_step)
            .bind(enabled)
            .execute(&self.pool)
            .await
            .map_err(storage_error)?;
            return Ok(());
        }
        sqlx::query(
            "INSERT INTO brainid_user_mfa_credentials (id_, user_id, method, secret_, last_used_step, is_enabled, create_by, update_by, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $2, $2, false) ON CONFLICT (user_id, method) DO UPDATE SET secret_ = EXCLUDED.secret_, last_used_step = EXCLUDED.last_used_step, is_enabled = EXCLUDED.is_enabled, update_time = CURRENT_TIMESTAMP",
        )
        .bind(uuid::Uuid::new_v4().to_string())
        .bind(user_id)
        .bind(method)
        .bind(credential.secret.as_deref())
        .bind(credential.last_used_step)
        .bind(enabled)
        .execute(&self.pool)
        .await
        .map_err(storage_error)?;
        Ok(())
    }

    async fn mark_step_used(
        &self,
        credential_id: &str,
        step: i64,
    ) -> Result<u64, BrainIdException> {
        let result = sqlx::query(
            "UPDATE brainid_user_mfa_credentials SET last_used_step = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1 AND (last_used_step IS NULL OR last_used_step < $2) AND COALESCE(is_deleted, false) = false",
        )
        .bind(credential_id)
        .bind(step)
        .execute(&self.pool)
        .await
        .map_err(storage_error)?;
        Ok(result.rows_affected())
    }
}

#[derive(Clone)]
pub struct PgAesCipher {
    pool: PgPool,
}

impl PgAesCipher {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn secret(&self) -> Result<String, BrainIdException> {
        load_setting(&self.pool, SETTING_AES_SECRET)
            .await?
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(|| storage_error("security.aes_secret is not configured"))
    }
}

#[async_trait]
impl SecretCipher for PgAesCipher {
    async fn encrypt(&self, plain_text: &str) -> Result<String, BrainIdException> {
        let secret = self.secret().await?;
        brainid_support::util::aes::encrypt(plain_text, &secret)
            .map_err(storage_error)?
            .ok_or_else(|| storage_error("cannot encrypt empty secret"))
    }

    async fn decrypt(&self, cipher_text: &str) -> Result<String, BrainIdException> {
        let secret = self.secret().await?;
        brainid_support::util::aes::decrypt(cipher_text, &secret)
            .map_err(storage_error)?
            .ok_or_else(|| storage_error("cannot decrypt empty secret"))
    }
}

struct SnapshotUserRepository {
    user: UserInfo,
}

impl PolicyUserRepository for SnapshotUserRepository {
    fn find_by_id(&self, user_id: &str) -> Result<Option<UserInfo>, CoreError> {
        if self.user.id.as_deref() == Some(user_id) {
            Ok(Some(self.user.clone()))
        } else {
            Ok(None)
        }
    }
}

struct SnapshotHistoryRepository {
    history: Vec<String>,
}

impl PolicyHistoryRepository for SnapshotHistoryRepository {
    fn find_latest_passwords(
        &self,
        _user_id: &str,
        limit: usize,
    ) -> Result<Vec<String>, CoreError> {
        Ok(self.history.iter().take(limit).cloned().collect())
    }
}

struct Argon2Matcher;

impl PasswordMatcher for Argon2Matcher {
    fn matches(&self, raw_password: &str, encoded_password: &str) -> bool {
        Argon2PasswordEncoder.matches(raw_password, encoded_password)
    }
}

#[derive(Clone)]
pub struct PgPasswordPolicy {
    pool: PgPool,
}

impl PgPasswordPolicy {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl PasswordPolicy for PgPasswordPolicy {
    async fn validate(&self, user: &UserEntity, password: &str) -> Result<(), BrainIdException> {
        let settings = load_all_settings(&self.pool).await?;
        let mut defaults = HashMap::new();
        for (key, value) in PASSWORD_POLICY_DEFAULT_SETTINGS {
            defaults.insert((*key).to_string(), (*value).to_string());
        }
        defaults.extend(settings.clone());
        let _ = (
            PASSWORD_POLICY_ACCOUNT_CHECK,
            PASSWORD_POLICY_CUSTOM_WEAK_PASSWORD,
            PASSWORD_POLICY_WEAK_PASSWORD_CHECK,
        );
        let history_count = settings
            .get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK_COUNT)
            .and_then(|value| value.parse::<usize>().ok())
            .unwrap_or(5);
        let history_enabled = settings
            .get(PASSWORD_POLICY_HISTORY_PASSWORD_CHECK)
            .map(|value| value.eq_ignore_ascii_case("true"))
            .unwrap_or(false);
        let history = if history_enabled {
            let rows = sqlx::query(
                "SELECT password_ FROM brainid_user_history_password WHERE user_id = $1 AND COALESCE(is_deleted, false) = false ORDER BY change_time DESC NULLS LAST LIMIT $2",
            )
            .bind(user.base.id.as_deref().unwrap_or_default())
            .bind(history_count.max(1) as i64)
            .fetch_all(&self.pool)
            .await
            .map_err(storage_error)?;
            rows.iter()
                .filter_map(|row| row.try_get::<Option<String>, _>("password_").ok().flatten())
                .collect()
        } else {
            Vec::new()
        };
        let user_info = UserInfo {
            id: user.base.id.clone(),
            username: user.username.clone().unwrap_or_default(),
            full_name: user.full_name.clone().unwrap_or_default(),
            nick_name: user.nick_name.clone().unwrap_or_default(),
            phone: user.phone.clone().unwrap_or_default(),
            email: user.email.clone().unwrap_or_default(),
        };
        let weak_lib: Arc<dyn PasswordWeakLib + Send + Sync> =
            Arc::new(DefaultPasswordWeakLib::new());
        let manager = DefaultPasswordPolicyManager::new(
            Arc::new(SnapshotUserRepository {
                user: user_info.clone(),
            }),
            Arc::new(SnapshotHistoryRepository { history }),
            Arc::new(SnapshotSettings::new(defaults)),
            weak_lib,
            Arc::new(Argon2Matcher),
        )
        .map_err(core_error)?;
        manager
            .validate_for_user(&user_info, password)
            .map_err(|error| {
                let exception = core_error(error);
                password_invalid(exception.description().to_string())
            })
    }
}

pub struct ReqwestLogoutClient {
    client: reqwest::Client,
}

impl Default for ReqwestLogoutClient {
    fn default() -> Self {
        Self {
            client: reqwest::Client::builder()
                .timeout(std::time::Duration::from_secs(2))
                .build()
                .unwrap_or_else(|_| reqwest::Client::new()),
        }
    }
}

#[async_trait]
impl LogoutHttpClient for ReqwestLogoutClient {
    async fn post_logout_token(
        &self,
        logout_uri: &str,
        logout_token: &str,
    ) -> Result<bool, BrainIdException> {
        match self
            .client
            .post(logout_uri)
            .form(&[("logout_token", logout_token)])
            .send()
            .await
        {
            Ok(response) => Ok(response.status().is_success()),
            Err(_) => Ok(false),
        }
    }
}

/// OTP port placeholder that clearly reports the missing messaging integration.
pub struct UnavailableOtpPort;

#[async_trait]
impl OtpPort for UnavailableOtpPort {
    async fn send_otp(
        &self,
        _recipient: &str,
        _otp_type: &str,
        _channel: brainid_communal::enums::MessageNoticeChannel,
    ) -> Result<(), BrainIdException> {
        Err(BrainIdException::new(Messages::get0(
            "error.core.mail.not_configured",
        )))
    }

    async fn check_otp(
        &self,
        _otp_type: &str,
        _channel: brainid_communal::enums::MessageNoticeChannel,
        _recipient: &str,
        _code: &str,
    ) -> Result<bool, BrainIdException> {
        Ok(false)
    }
}

// Keep helper imports used when tests build without the sqlx macros.
#[allow(dead_code)]
fn _digest(bytes: &[u8]) -> [u8; 32] {
    crypto::sha256(bytes)
}

#[allow(dead_code)]
fn _unused_history_entity(entity: &UserHistoryPasswordEntity) -> Option<NaiveDateTime> {
    entity.change_time
}

// ---------------------------------------------------------------------------
// OTP port backed by the already-ported brainid-core OTP helper.
// Only the messaging publishers are intentionally unavailable until the
// shared mail/SMS RabbitMQ transport is wired in brainid-core.
// ---------------------------------------------------------------------------

pub struct BlockingRedisOtpStore {
    client: redis::Client,
}

impl BlockingRedisOtpStore {
    pub fn new(redis_url: &str) -> Result<Self, BrainIdException> {
        let client = redis::Client::open(redis_url).map_err(storage_error)?;
        Ok(Self { client })
    }

    fn connection(&self) -> Result<redis::Connection, CoreError> {
        self.client
            .get_connection()
            .map_err(|error| CoreError::Message(error.to_string()))
    }
}

impl brainid_core::security::otp::OtpStore for BlockingRedisOtpStore {
    fn set_if_absent(
        &self,
        key: &str,
        value: &str,
        ttl: std::time::Duration,
    ) -> Result<bool, CoreError> {
        let mut connection = self.connection()?;
        let result: Option<String> = redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("NX")
            .arg("EX")
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(result.is_some())
    }

    fn delete(&self, key: &str) -> Result<(), CoreError> {
        let mut connection = self.connection()?;
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(())
    }

    fn delete_many(&self, keys: &[String]) -> Result<(), CoreError> {
        if keys.is_empty() {
            return Ok(());
        }
        let mut connection = self.connection()?;
        let mut command = redis::cmd("DEL");
        for key in keys {
            command.arg(key);
        }
        let _: i64 = command
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(())
    }

    fn zset_add(&self, key: &str, member: &str, score: f64) -> Result<bool, CoreError> {
        let mut connection = self.connection()?;
        let added: i64 = redis::cmd("ZADD")
            .arg(key)
            .arg(score)
            .arg(member)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(added > 0)
    }

    fn expire(&self, key: &str, ttl: std::time::Duration) -> Result<bool, CoreError> {
        let mut connection = self.connection()?;
        let changed: i64 = redis::cmd("EXPIRE")
            .arg(key)
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(changed > 0)
    }

    fn set(&self, key: &str, value: &str, ttl: std::time::Duration) -> Result<(), CoreError> {
        let mut connection = self.connection()?;
        let _: String = redis::cmd("SET")
            .arg(key)
            .arg(value)
            .arg("EX")
            .arg(ttl.as_secs().max(1))
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(())
    }

    fn has_key(&self, key: &str) -> Result<bool, CoreError> {
        let mut connection = self.connection()?;
        let count: i64 = redis::cmd("EXISTS")
            .arg(key)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(count > 0)
    }

    fn increment(&self, key: &str) -> Result<Option<i64>, CoreError> {
        let mut connection = self.connection()?;
        let count: i64 = redis::cmd("INCR")
            .arg(key)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(Some(count))
    }

    fn remove_range_by_score(&self, key: &str, min: f64, max: f64) -> Result<u64, CoreError> {
        let mut connection = self.connection()?;
        let removed: i64 = redis::cmd("ZREMRANGEBYSCORE")
            .arg(key)
            .arg(min)
            .arg(max)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(removed.max(0) as u64)
    }

    fn zset_score(&self, key: &str, member: &str) -> Result<Option<f64>, CoreError> {
        let mut connection = self.connection()?;
        let score: Option<String> = redis::cmd("ZSCORE")
            .arg(key)
            .arg(member)
            .query(&mut connection)
            .map_err(|error| CoreError::Message(error.to_string()))?;
        Ok(score.and_then(|value| value.parse::<f64>().ok()))
    }
}

pub(crate) struct UnavailableMailPublisher;

impl brainid_core::message::mail::MailPublisher for UnavailableMailPublisher {
    fn publish(
        &self,
        _mail_type: brainid_communal::enums::MailType,
        _receiver: &str,
        _parameters: brainid_core::message::MessageParameters,
    ) -> Result<(), CoreError> {
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.core.mail.not_configured",
        ))))
    }

    fn publish_verify_code(
        &self,
        _receiver: &str,
        _mail_type: brainid_communal::enums::MailType,
        _verify_code: &str,
    ) -> Result<(), CoreError> {
        Err(CoreError::BrainId(BrainIdException::new(Messages::get0(
            "error.core.mail.not_configured",
        ))))
    }
}

pub(crate) struct UnavailableSmsPublisher;

impl brainid_core::message::sms::SmsPublisher for UnavailableSmsPublisher {
    fn publish(
        &self,
        sms_type: brainid_communal::enums::SmsType,
        _receiver: &str,
        _parameters: brainid_core::message::MessageParameters,
    ) -> Result<(), CoreError> {
        Err(CoreError::BrainId(BrainIdException::new(Messages::get(
            "error.core.sms.template_not_configured",
            &[sms_type.desc()],
        ))))
    }

    fn publish_verify_code(
        &self,
        receiver: &str,
        sms_type: brainid_communal::enums::SmsType,
        verify_code: &str,
    ) -> Result<(), CoreError> {
        let _ = (receiver, verify_code);
        self.publish(
            sms_type,
            receiver,
            brainid_core::message::MessageParameters::default(),
        )
    }
}

pub struct CoreOtpPort {
    store: Arc<BlockingRedisOtpStore>,
    settings: Arc<SnapshotSettings>,
    mail_publisher: Arc<dyn brainid_core::message::mail::MailPublisher>,
    sms_publisher: Arc<dyn brainid_core::message::sms::SmsPublisher>,
}

impl CoreOtpPort {
    pub fn new(
        redis_url: &str,
        settings: HashMap<String, String>,
    ) -> Result<Self, BrainIdException> {
        Self::new_with_rabbitmq(redis_url, settings, None)
    }

    pub fn new_with_rabbitmq(
        redis_url: &str,
        settings: HashMap<String, String>,
        rabbitmq: Option<brainid_core::message::rabbitmq::RabbitMqPublisherFactory>,
    ) -> Result<Self, BrainIdException> {
        let settings = Arc::new(SnapshotSettings::new(settings));
        let (mail_publisher, sms_publisher): (
            Arc<dyn brainid_core::message::mail::MailPublisher>,
            Arc<dyn brainid_core::message::sms::SmsPublisher>,
        ) = match rabbitmq {
            Some(factory) => {
                let minutes = brainid_core::context::code_valid_time(settings.as_ref()).ok();
                let setting_repository: Arc<dyn brainid_core::setting::SettingRepository> =
                    settings.clone();
                (
                    factory.mail_publisher_with_settings(minutes, setting_repository.clone()),
                    factory.sms_publisher_with_settings(minutes, setting_repository),
                )
            }
            None => (
                Arc::new(UnavailableMailPublisher),
                Arc::new(UnavailableSmsPublisher),
            ),
        };
        Ok(Self {
            store: Arc::new(BlockingRedisOtpStore::new(redis_url)?),
            settings,
            mail_publisher,
            sms_publisher,
        })
    }

    pub fn settings_store(&self) -> Arc<SnapshotSettings> {
        self.settings.clone()
    }

    fn context(&self) -> brainid_core::security::otp::OtpContextHelp {
        brainid_core::security::otp::OtpContextHelp::new(
            self.store.clone(),
            self.mail_publisher.clone(),
            self.sms_publisher.clone(),
            "brainid",
            self.settings.clone(),
        )
    }
}

/// Keeps the Java `OtpSendException` shape: the inner cause message becomes the description.
fn normalize_otp_send_error(error: BrainIdException) -> BrainIdException {
    if error.error_code() == "otp_send_error" {
        let summary = error.description();
        let description = summary
            .split("error_description=\"")
            .nth(1)
            .and_then(|rest| rest.split('"').next())
            .filter(|value| !value.is_empty())
            .unwrap_or(summary);
        return BrainIdException::detailed("otp_send_error", description, 500);
    }
    if error.description() == Messages::get0("error.core.otp.send_too_frequently") {
        return BrainIdException::detailed("otp_send_too_frequently", error.description(), 500);
    }
    error
}

#[async_trait]
impl OtpPort for CoreOtpPort {
    async fn send_otp(
        &self,
        recipient: &str,
        otp_type: &str,
        channel: brainid_communal::enums::MessageNoticeChannel,
    ) -> Result<(), BrainIdException> {
        let context = self.context();
        let recipient = recipient.to_string();
        let otp_type = otp_type.to_string();
        let result =
            tokio::task::spawn_blocking(move || context.send_otp(&recipient, &otp_type, channel))
                .await
                .map_err(|error| BrainIdException::new(error.to_string()))?;
        result.map_err(normalize_otp_send_error)
    }

    async fn check_otp(
        &self,
        otp_type: &str,
        channel: brainid_communal::enums::MessageNoticeChannel,
        recipient: &str,
        code: &str,
    ) -> Result<bool, BrainIdException> {
        let context = self.context();
        let otp_type = otp_type.to_string();
        let recipient = recipient.to_string();
        let code = code.to_string();
        tokio::task::spawn_blocking(move || {
            context.check_otp(&otp_type, channel, &recipient, &code)
        })
        .await
        .map_err(|error| BrainIdException::new(error.to_string()))?
    }
}
#[async_trait]
impl SsoUserLookup for PgUserRepository {
    async fn find_user(&self, keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_for_login(keyword).await
    }
}

#[derive(Clone)]
pub struct RedisOidcSessions {
    redis: redis::aio::ConnectionManager,
}

impl RedisOidcSessions {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }
}

#[async_trait]
impl OidcSessions for RedisOidcSessions {
    async fn authentication(
        &self,
        session_id: &str,
    ) -> Result<Option<SessionAuthentication>, BrainIdException> {
        let store = RedisSessionStore::new(self.redis.clone());
        let Some(value) =
            SessionAttributes::get(&store, session_id, SESSION_AUTHENTICATION_ATTRIBUTE).await?
        else {
            return Ok(None);
        };
        if value.get("authenticated").and_then(Value::as_bool) != Some(true) {
            return Ok(None);
        }
        let Some(user_id) = value.get("userId").and_then(Value::as_str) else {
            return Ok(None);
        };
        let Some(username) = value.get("username").and_then(Value::as_str) else {
            return Ok(None);
        };
        let authenticated_at = ["authenticationTime", "lastAccessTime"]
            .iter()
            .find_map(|key| value.get(*key).and_then(Value::as_str))
            .and_then(|text| DateTime::parse_from_rfc3339(text).ok())
            .map(|parsed| parsed.with_timezone(&Utc));
        Ok(Some(SessionAuthentication {
            user_id: user_id.to_string(),
            username: username.to_string(),
            need_change_password: value
                .get("needChangePassword")
                .and_then(Value::as_bool)
                .unwrap_or(false),
            authenticated_at,
            applications: parse_session_applications(value.get("applications")),
            authorities: parse_session_authorities(value.get("authorities")),
        }))
    }

    async fn save_saved_request(
        &self,
        session_id: &str,
        saved: &brainid_support::security::savedredirect::SavedRedirect,
    ) -> Result<(), BrainIdException> {
        let store = RedisSessionStore::new(self.redis.clone());
        let value = serde_json::to_value(saved).map_err(storage_error)?;
        SessionAttributes::set(&store, session_id, BRAINID_SAVED_REQUEST_ATTRIBUTE, value).await
    }

    async fn remove_saved_request(&self, session_id: &str) -> Result<(), BrainIdException> {
        let store = RedisSessionStore::new(self.redis.clone());
        SessionAttributes::remove(&store, session_id, BRAINID_SAVED_REQUEST_ATTRIBUTE).await
    }

    async fn remove_session(&self, session_id: &str) -> Result<(), BrainIdException> {
        let mut redis = self.redis.clone();
        let key = format!("{SESSION_NAMESPACE}:sessions:{session_id}");
        let _: i64 = redis::cmd("DEL")
            .arg(key)
            .query_async(&mut redis)
            .await
            .map_err(storage_error)?;
        Ok(())
    }
}

#[derive(Clone)]
pub struct PgOidcUserLookup {
    pool: PgPool,
}

impl PgOidcUserLookup {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl OidcUserLookup for PgOidcUserLookup {
    async fn find_user_principal(
        &self,
        user_id: &str,
    ) -> Result<Option<brainid_protocol_oidc::principal::UserPrincipal>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, username_, email_, phone_, email_verified, phone_verified, nick_name, avatar_, user_type, update_time FROM brainid_user WHERE id_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(user_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let text = |column: &str| -> Result<Option<String>, BrainIdException> {
            row.try_get::<Option<String>, _>(column)
                .map_err(storage_error)
        };
        let flag = |column: &str| -> Result<Option<bool>, BrainIdException> {
            row.try_get::<Option<bool>, _>(column)
                .map_err(storage_error)
        };
        let update_time = row
            .try_get::<Option<NaiveDateTime>, _>("update_time")
            .map_err(storage_error)?
            .map(|value| value.and_utc());
        Ok(Some(brainid_protocol_oidc::principal::UserPrincipal {
            id: text("id_")?.unwrap_or_else(|| user_id.to_string()),
            username: text("username_")?.unwrap_or_default(),
            email: text("email_")?,
            email_verified: flag("email_verified")?,
            phone: text("phone_")?,
            phone_verified: flag("phone_verified")?,
            nick_name: text("nick_name")?,
            avatar: text("avatar_")?,
            update_time,
            user_type: text("user_type")?,
        }))
    }
}

// ---------------------------------------------------------------------------
// Login chain persistence: OTP recipient lookups, login failure lockout,
// identity provider bindings and OAuth provider configuration.
// ---------------------------------------------------------------------------

#[async_trait]
impl crate::otp_login::OtpRecipientLookup for PgUserRepository {
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_email(self, email).await
    }

    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::find_by_phone(self, phone).await
    }
}

#[async_trait]
impl crate::login_failure::LoginFailureUserStore for PgUserRepository {
    async fn find_for_login(&self, keyword: &str) -> Result<Option<UserEntity>, BrainIdException> {
        self.find_for_login(keyword).await
    }

    async fn lock_user(
        &self,
        user_id: &str,
        locked_at: NaiveDateTime,
    ) -> Result<(), BrainIdException> {
        sqlx::query(
            "UPDATE brainid_user SET status_ = 'locked', lock_expired_time = $2, update_time = CURRENT_TIMESTAMP WHERE id_ = $1",
        )
        .bind(user_id)
        .bind(locked_at)
        .execute(&self.pool)
        .await
        .map_err(storage_error)?;
        Ok(())
    }
}

#[derive(Clone)]
pub struct PgIdentityProviderStore {
    pool: PgPool,
}

impl PgIdentityProviderStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

fn row_to_provider(row: &PgRow) -> Result<IdentityProviderEntity, BrainIdException> {
    let text = |column: &str| -> Result<Option<String>, BrainIdException> {
        row.try_get::<Option<String>, _>(column)
            .map_err(storage_error)
    };
    Ok(IdentityProviderEntity {
        base: BaseEntity {
            id: text("id_")?,
            ..BaseEntity::default()
        },
        name: text("name_")?,
        code: text("code_")?,
        r#type: text("type_")?,
        category: text("category_")?,
        config: text("config_")?,
        enabled: row
            .try_get::<Option<bool>, _>("is_enabled")
            .map_err(storage_error)?,
        displayed: row
            .try_get::<Option<bool>, _>("is_displayed")
            .map_err(storage_error)?,
    })
}

fn row_to_third_party_user(row: &PgRow) -> Result<ThirdPartyUserEntity, BrainIdException> {
    let text = |column: &str| -> Result<Option<String>, BrainIdException> {
        row.try_get::<Option<String>, _>(column)
            .map_err(storage_error)
    };
    Ok(ThirdPartyUserEntity {
        base: BaseEntity {
            id: text("id_")?,
            create_by: text("create_by")?,
            create_time: row
                .try_get::<Option<NaiveDateTime>, _>("create_time")
                .map_err(storage_error)?,
            update_by: text("update_by")?,
            update_time: row
                .try_get::<Option<NaiveDateTime>, _>("update_time")
                .map_err(storage_error)?,
            remark: text("remark_")?,
        },
        open_id: text("open_id")?,
        union_id: text("union_id")?,
        idp_id: text("idp_id")?,
        idp_type: text("idp_type")?,
        email: text("email_")?,
        state_code: text("state_code")?,
        mobile: text("mobile_")?,
        nick_name: text("nick_name")?,
        avatar_url: text("avatar_url")?,
        addition_info: text("addition_info")?,
    })
}

#[async_trait]
impl crate::identity::IdentityProviderStore for PgIdentityProviderStore {
    async fn find_provider(
        &self,
        provider_id: &str,
    ) -> Result<Option<IdentityProviderEntity>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, name_, code_, type_, category_, config_, is_enabled, is_displayed FROM brainid_identity_provider WHERE id_ = $1 AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(provider_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        row.as_ref().map(row_to_provider).transpose()
    }

    async fn find_idp_bind(
        &self,
        provider_id: &str,
        open_id: &str,
    ) -> Result<Option<brainid_communal::entity::account::row::UserIdpBindRow>, BrainIdException>
    {
        let row = sqlx::query(
            "SELECT b.id_, b.user_id, t.open_id, t.union_id, t.idp_id, t.idp_type, t.nick_name, t.email_, t.mobile_, t.state_code FROM brainid_user_idp_bind b JOIN brainid_third_party_user t ON t.id_ = b.third_party_user_id WHERE t.idp_id = $1 AND t.open_id = $2 AND COALESCE(b.is_deleted, false) = false AND COALESCE(t.is_deleted, false) = false LIMIT 1",
        )
        .bind(provider_id)
        .bind(open_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        let Some(row) = row else {
            return Ok(None);
        };
        let text = |column: &str| -> Result<Option<String>, BrainIdException> {
            row.try_get::<Option<String>, _>(column)
                .map_err(storage_error)
        };
        Ok(Some(
            brainid_communal::entity::account::row::UserIdpBindRow {
                id: text("id_")?,
                user_id: text("user_id")?,
                email: text("email_")?,
                state_code: text("state_code")?,
                mobile: text("mobile_")?,
                open_id: text("open_id")?,
                union_id: text("union_id")?,
                idp_id: text("idp_id")?,
                idp_type: text("idp_type")?,
                nick_name: text("nick_name")?,
                ..Default::default()
            },
        ))
    }

    async fn find_third_party_user(
        &self,
        open_id: &str,
        provider_id: &str,
    ) -> Result<Option<ThirdPartyUserEntity>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, open_id, union_id, idp_id, idp_type, email_, state_code, mobile_, nick_name, avatar_url, addition_info, create_by, create_time, update_by, update_time, remark_ FROM brainid_third_party_user WHERE open_id = $1 AND idp_id = $2 AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(open_id)
        .bind(provider_id)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        row.as_ref().map(row_to_third_party_user).transpose()
    }

    async fn count_binds_for_third_party_user(
        &self,
        third_party_user_id: &str,
    ) -> Result<i64, BrainIdException> {
        let row = sqlx::query(
            "SELECT COUNT(*) AS count FROM brainid_user_idp_bind WHERE third_party_user_id = $1 AND COALESCE(is_deleted, false) = false",
        )
        .bind(third_party_user_id)
        .fetch_one(&self.pool)
        .await
        .map_err(storage_error)?;
        row.try_get::<i64, _>("count").map_err(storage_error)
    }

    async fn save_third_party_user(
        &self,
        user: &ThirdPartyUserEntity,
    ) -> Result<ThirdPartyUserEntity, BrainIdException> {
        let now = chrono::Local::now().naive_local();
        let mut saved = user.clone();
        let create_by = user.base.create_by.clone().unwrap_or_default();
        let update_by = user.base.update_by.clone().unwrap_or_default();
        let create_time = user.base.create_time.unwrap_or(now);
        let update_time = user.base.update_time.unwrap_or(now);
        match user.base.id.clone().filter(|id| !id.is_empty()) {
            Some(id) => {
                sqlx::query(
                    "UPDATE brainid_third_party_user SET open_id = $2, union_id = $3, idp_id = $4, idp_type = $5, email_ = $6, state_code = $7, mobile_ = $8, nick_name = $9, avatar_url = $10, addition_info = $11, update_by = $12, update_time = $13 WHERE id_ = $1",
                )
                .bind(&id)
                .bind(&user.open_id)
                .bind(&user.union_id)
                .bind(&user.idp_id)
                .bind(&user.idp_type)
                .bind(&user.email)
                .bind(&user.state_code)
                .bind(&user.mobile)
                .bind(&user.nick_name)
                .bind(&user.avatar_url)
                .bind(&user.addition_info)
                .bind(&update_by)
                .bind(update_time)
                .execute(&self.pool)
                .await
                .map_err(storage_error)?;
            }
            None => {
                let id = uuid::Uuid::new_v4().to_string();
                sqlx::query(
                    "INSERT INTO brainid_third_party_user (id_, open_id, union_id, idp_id, idp_type, email_, state_code, mobile_, nick_name, avatar_url, addition_info, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, false)",
                )
                .bind(&id)
                .bind(&user.open_id)
                .bind(&user.union_id)
                .bind(&user.idp_id)
                .bind(&user.idp_type)
                .bind(&user.email)
                .bind(&user.state_code)
                .bind(&user.mobile)
                .bind(&user.nick_name)
                .bind(&user.avatar_url)
                .bind(&user.addition_info)
                .bind(&create_by)
                .bind(create_time)
                .bind(&update_by)
                .bind(update_time)
                .execute(&self.pool)
                .await
                .map_err(storage_error)?;
                saved.base.id = Some(id);
            }
        }
        Ok(saved)
    }

    async fn save_idp_bind(&self, bind: &UserIdpBindEntity) -> Result<(), BrainIdException> {
        let third_party_user_id = bind
            .third_party_user
            .as_ref()
            .and_then(|user| user.base.id.clone())
            .ok_or_else(|| storage_error("idp bind requires a saved third-party user"))?;
        let id = bind
            .base
            .id
            .clone()
            .filter(|id| !id.is_empty())
            .unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
        let create_by = bind.base.create_by.clone().unwrap_or_default();
        let update_by = bind.base.update_by.clone().unwrap_or_default();
        let bind_time = bind
            .bind_time
            .unwrap_or_else(|| chrono::Local::now().naive_local());
        sqlx::query(
            "INSERT INTO brainid_user_idp_bind (id_, user_id, third_party_user_id, bind_time, create_by, create_time, update_by, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP, $6, CURRENT_TIMESTAMP, false)",
        )
        .bind(&id)
        .bind(&bind.user_id)
        .bind(&third_party_user_id)
        .bind(bind_time)
        .bind(&create_by)
        .bind(&update_by)
        .execute(&self.pool)
        .await
        .map_err(storage_error)?;
        Ok(())
    }

    async fn find_user_by_id(&self, user_id: &str) -> Result<Option<UserEntity>, BrainIdException> {
        PgUserRepository::new(self.pool.clone())
            .find_by_id(user_id)
            .await
    }

    async fn find_user_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<UserEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE external_id = $1 AND COALESCE(is_deleted, false) = false LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(external_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(storage_error)?;
        row.as_ref().map(row_to_user).transpose()
    }
}

#[derive(Clone)]
pub struct PgIdentityProviderConfigSource {
    pool: PgPool,
}

impl PgIdentityProviderConfigSource {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl crate::idp_login::IdentityProviderConfigSource for PgIdentityProviderConfigSource {
    async fn find_enabled(
        &self,
        code: &str,
    ) -> Result<Option<IdentityProviderEntity>, BrainIdException> {
        let row = sqlx::query(
            "SELECT id_, name_, code_, type_, category_, config_, is_enabled, is_displayed FROM brainid_identity_provider WHERE code_ = $1 AND is_enabled = true AND COALESCE(is_deleted, false) = false LIMIT 1",
        )
        .bind(code)
        .fetch_optional(&self.pool)
        .await
        .map_err(storage_error)?;
        row.as_ref().map(row_to_provider).transpose()
    }
}

#[derive(Clone)]
pub struct RedisConcurrentSessions {
    redis: redis::aio::ConnectionManager,
}

impl RedisConcurrentSessions {
    pub fn new(redis: redis::aio::ConnectionManager) -> Self {
        Self { redis }
    }

    fn namespace_store(&self) -> RedisSessionNamespaceStore {
        RedisSessionNamespaceStore::new(self.redis.clone())
    }
}

#[async_trait]
impl crate::session_limit::ConcurrentSessionStore for RedisConcurrentSessions {
    async fn session_ids(&self) -> Result<Vec<String>, BrainIdException> {
        self.namespace_store()
            .session_ids(crate::session_limit::SESSION_NAMESPACE)
            .await
            .map_err(|error| error.into_brain_id_exception())
    }

    async fn session_info(
        &self,
        session_id: &str,
    ) -> Result<Option<crate::session_limit::ConcurrentSessionInfo>, BrainIdException> {
        let store = self.namespace_store();
        let key = format!(
            "{}:sessions:{}",
            crate::session_limit::SESSION_NAMESPACE,
            session_id
        );
        let kind = store
            .key_type(&key)
            .await
            .map_err(|error| error.into_brain_id_exception())?;
        match kind.as_deref() {
            Some("hash") => {
                let entries = store
                    .hash_get_all(&key)
                    .await
                    .map_err(|error| error.into_brain_id_exception())?;
                Ok(crate::session_limit::parse_hash_session(
                    session_id, &entries,
                ))
            }
            Some("string") => {
                let raw = store
                    .string_get(&key)
                    .await
                    .map_err(|error| error.into_brain_id_exception())?;
                Ok(raw
                    .and_then(|raw| crate::session_limit::parse_document_session(session_id, &raw)))
            }
            _ => Ok(None),
        }
    }

    async fn mark_expired(&self, session_id: &str) -> Result<(), BrainIdException> {
        let store = RedisSessionStore::new(self.redis.clone());
        SessionAttributes::set(
            &store,
            session_id,
            crate::session_limit::EXPIRED_SESSION_ATTRIBUTE,
            Value::Bool(true),
        )
        .await
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn snapshot_settings_replace_updates_existing_handles() {
        let settings = SnapshotSettings::new(HashMap::from([(
            "security.basic.session_valid_time".to_string(),
            "600".to_string(),
        )]));
        let clone = settings.clone();
        assert_eq!(
            SettingRepository::find_by_name(&clone, "security.basic.session_valid_time")
                .unwrap()
                .as_deref(),
            Some("600")
        );
        settings.replace(HashMap::from([(
            "security.basic.session_valid_time".to_string(),
            "1200".to_string(),
        )]));
        assert_eq!(
            SettingRepository::find_by_name(&clone, "security.basic.session_valid_time")
                .unwrap()
                .as_deref(),
            Some("1200")
        );
    }

    #[test]
    fn session_attribute_write_keeps_other_session_attributes() {
        let existing = json!({
            "attributes": {
                "BRAINID_SECURITY_SAVED_REQUEST": {"action": "/oauth2/authorize"}
            },
            "creationTime": 1
        })
        .to_string();
        let payload =
            merge_session_attribute(Some(&existing), "BRAINID_LOGIN_SECRET", &json!("value"))
                .unwrap();
        let document: Value = serde_json::from_str(&payload).unwrap();
        assert_eq!(
            document["attributes"]["BRAINID_SECURITY_SAVED_REQUEST"]["action"],
            "/oauth2/authorize"
        );
        assert_eq!(document["attributes"]["BRAINID_LOGIN_SECRET"], "value");
        assert_eq!(document["creationTime"], 1);
    }

    #[test]
    fn maps_spring_security_context_into_oidc_authentication_attributes() {
        let context = json!({
            "authentication": {
                "@class": "brainid.security.authentication.RememberMeAuthenticationToken",
                "authenticated": true,
                "authorities": ["java.util.ArrayList", [
                    {"@class": "brainid.security.core.authority.FactorGrantedAuthority", "authority": "FACTOR_remember_me"}
                ]],
                "details": {
                    "authenticationTime": "2026-12-22 15:47:56",
                    "authenticationProvider": {"type": "username_password"}
                },
                "principal": {
                    "id": "user-1",
                    "username": "alice",
                    "userType": {"type": "user", "name": "User"},
                    "needChangePassword": true,
                    "applications": ["java.util.ArrayList", [
                        {"@class": "cn.tolim.brainid.support.security.userdetails.Application", "code": "app-one"},
                        {"code": "app-two"}
                    ]]
                }
            }
        });
        let mapped = spring_security_context_authentication(&context).unwrap();
        assert_eq!(mapped["authenticated"], true);
        assert_eq!(mapped["userId"], "user-1");
        assert_eq!(mapped["username"], "alice");
        assert_eq!(mapped["needChangePassword"], true);
        assert_eq!(mapped["providerType"], "username_password");
        assert_eq!(mapped["rememberMe"], true);
        assert_eq!(mapped["authorities"], json!(["FACTOR_remember_me"]));
        assert_eq!(mapped["userType"]["type"], "user");
        assert_eq!(mapped["applications"], json!(["app-one", "app-two"]));
        assert!(
            mapped["authenticationTime"]
                .as_str()
                .unwrap()
                .starts_with("2026-12-22T15:47:56")
        );
        assert!(
            spring_security_context_authentication(
                &json!({"authentication": {"authenticated": false}})
            )
            .is_none()
        );
    }

    #[test]
    fn user_login_query_selects_the_full_java_user_details_fields() {
        let columns: Vec<&str> = USER_COLUMNS.split(',').map(str::trim).collect();
        for column in [
            "update_time",
            "email_verified",
            "phone_verified",
            "nick_name",
            "avatar_",
            "user_type",
            "full_name",
            "phone_area_code",
            "last_update_password_time",
        ] {
            assert!(
                columns.contains(&column),
                "missing {column} in USER_COLUMNS"
            );
        }
    }
}
