use std::collections::BTreeMap;

use brainid_communal::entity::setting::SettingEntity;
use brainid_core::system_config::DEFAULT_SYSTEM_NAME;
use brainid_support::constant::ROOT_NODE;
use brainid_support::i18n::Messages;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Postgres, Row, Transaction};

use crate::handlers::{ApiError, ApiResult};

pub fn setting_from_row(row: &PgRow) -> Result<SettingEntity, sqlx::Error> {
    Ok(SettingEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        value: row.try_get("value_")?,
        desc: row.try_get("desc_")?,
    })
}

pub async fn sync_root_organization_name_tx(
    tx: &mut Transaction<'_, Postgres>,
    name: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    let row: Option<(Option<String>, Option<String>)> = sqlx::query_as(
        "SELECT name_, display_path FROM brainid_organization WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(ROOT_NODE)
    .fetch_optional(&mut **tx)
    .await?;
    let Some((current_name, current_display_path)) = row else {
        return Ok(());
    };
    let old_prefix = current_display_path
        .filter(|value| !value.is_empty())
        .unwrap_or_else(|| format!("/{DEFAULT_SYSTEM_NAME}"));
    let new_prefix = format!("/{name}");
    if current_name.as_deref() == Some(name) && old_prefix == new_prefix {
        return Ok(());
    }
    sqlx::query(
        "UPDATE brainid_organization SET name_ = $1, display_path = $2, update_by = $3, update_time = CURRENT_TIMESTAMP WHERE id_ = $4",
    )
    .bind(name)
    .bind(&new_prefix)
    .bind(actor)
    .bind(ROOT_NODE)
    .execute(&mut **tx)
    .await?;
    if old_prefix != new_prefix {
        sqlx::query(
            "UPDATE brainid_organization SET display_path = $1::text || substr(display_path, char_length($2::text) + 1), update_by = $3, update_time = CURRENT_TIMESTAMP WHERE display_path IS NOT NULL AND left(display_path, char_length($2::text) + 1) = $2::text || '/'",
        )
        .bind(&new_prefix)
        .bind(&old_prefix)
        .bind(actor)
        .execute(&mut **tx)
        .await?;
    }
    Ok(())
}

pub async fn sync_root_organization_name(
    pool: &PgPool,
    name: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    let mut tx = pool.begin().await?;
    sync_root_organization_name_tx(&mut tx, name, actor).await?;
    tx.commit().await?;
    Ok(())
}

pub async fn load_setting(pool: &PgPool, name: &str) -> Result<Option<SettingEntity>, sqlx::Error> {
    let row = sqlx::query(
        "SELECT id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_ FROM brainid_setting WHERE name_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY update_time DESC NULLS LAST LIMIT 1",
    )
    .bind(name)
    .fetch_optional(pool)
    .await?;
    row.as_ref().map(setting_from_row).transpose()
}

pub async fn load_settings_map(
    pool: &PgPool,
    names: &[&str],
) -> Result<BTreeMap<String, String>, sqlx::Error> {
    let values: Vec<String> = names.iter().map(|name| (*name).to_string()).collect();
    let rows = sqlx::query(
        "SELECT name_, value_ FROM brainid_setting WHERE name_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
    )
    .bind(values)
    .fetch_all(pool)
    .await?;
    let mut result = BTreeMap::new();
    for row in rows {
        let name: Option<String> = row.try_get("name_")?;
        let value: Option<String> = row.try_get("value_")?;
        if let Some(name) = name {
            result.insert(name, value.unwrap_or_default());
        }
    }
    Ok(result)
}

pub async fn upsert_scalar_setting(
    tx: &mut Transaction<'_, Postgres>,
    name: &str,
    value: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "INSERT INTO brainid_setting (id_, name_, value_, desc_, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, '', $4, $4, '', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (name_, is_deleted) DO UPDATE SET value_ = EXCLUDED.value_, update_by = EXCLUDED.update_by, update_time = CURRENT_TIMESTAMP",
    )
    .bind(uuid::Uuid::new_v4().to_string())
    .bind(name)
    .bind(value)
    .bind(actor)
    .execute(&mut **tx)
    .await?;
    Ok(())
}

pub async fn upsert_setting_with_desc(
    tx: &mut Transaction<'_, Postgres>,
    name: &str,
    value: &str,
    desc: &str,
    actor: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "INSERT INTO brainid_setting (id_, name_, value_, desc_, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $5, $5, '', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) ON CONFLICT (name_, is_deleted) DO UPDATE SET value_ = EXCLUDED.value_, desc_ = EXCLUDED.desc_, update_by = EXCLUDED.update_by, update_time = CURRENT_TIMESTAMP",
    )
    .bind(uuid::Uuid::new_v4().to_string())
    .bind(name)
    .bind(value)
    .bind(desc)
    .bind(actor)
    .execute(&mut **tx)
    .await?;
    Ok(())
}

pub async fn delete_setting(pool: &PgPool, name: &str) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_setting WHERE name_ = $1")
        .bind(name)
        .execute(pool)
        .await?;
    Ok(())
}

pub async fn delete_setting_tx(
    tx: &mut Transaction<'_, Postgres>,
    name: &str,
) -> Result<(), sqlx::Error> {
    sqlx::query("DELETE FROM brainid_setting WHERE name_ = $1")
        .bind(name)
        .execute(&mut **tx)
        .await?;
    Ok(())
}

/// Returns the effective master AES key: the external `BRAINID_SECURITY_AESMASTERKEY` (or secret
/// file) wins when configured; otherwise the legacy `security.aes_secret` database row is used.
/// An invalid external key fails closed instead of silently falling back to the database row.
pub async fn aes_secret(pool: &PgPool) -> Result<Option<String>, sqlx::Error> {
    let setting = load_setting(pool, "security.aes_secret").await?;
    let db_key = setting.and_then(|entity| entity.value);
    match brainid_support::crypto::external_master_key() {
        Ok(Some(key)) => Ok(Some(key)),
        Ok(None) => Ok(db_key.filter(|value| !value.trim().is_empty())),
        Err(_) => Err(sqlx::Error::Protocol(
            "BRAINID_SECURITY_AESMASTERKEY is invalid".to_string(),
        )),
    }
}

pub async fn encrypt_secret(pool: &PgPool, plain: &str) -> ApiResult<Option<String>> {
    let secret = aes_secret(pool).await?.ok_or_else(|| {
        ApiError(brainid_support::exception::BrainIdException::new(
            Messages::get0("error.mgt.common.operation_failed"),
        ))
    })?;
    brainid_support::util::aes::encrypt(plain, &secret).map_err(|error| {
        ApiError(brainid_support::exception::BrainIdException::new(
            error.to_string(),
        ))
    })
}

pub async fn decrypt_secret(pool: &PgPool, cipher: &str) -> ApiResult<Option<String>> {
    let Some(secret) = aes_secret(pool).await? else {
        return Ok(None);
    };
    brainid_support::util::aes::decrypt(cipher, &secret).map_err(|error| {
        ApiError(brainid_support::exception::BrainIdException::new(
            error.to_string(),
        ))
    })
}

pub async fn decrypt_optional(pool: &PgPool, value: Option<String>) -> ApiResult<Option<String>> {
    match value {
        Some(cipher) => decrypt_secret(pool, &cipher).await,
        None => Ok(None),
    }
}

pub fn unix_time_to_naive(value: Option<i64>) -> Option<chrono::NaiveDateTime> {
    value
        .and_then(|millis| chrono::DateTime::from_timestamp_millis(millis).map(|dt| dt.naive_utc()))
}
pub fn user_from_row(
    row: &PgRow,
) -> Result<brainid_communal::entity::account::UserEntity, sqlx::Error> {
    use brainid_communal::entity::account::UserEntity;
    use brainid_communal::enums::UserStatus;
    use brainid_support::security::userdetails::UserType;
    let status: Option<String> = row.try_get("status_")?;
    let user_type: Option<String> = row.try_get("user_type")?;
    Ok(UserEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        username: row.try_get("username_")?,
        user_type: user_type.map(|value| UserType::get_user_type(&value)),
        password: row.try_get("password_")?,
        email: row.try_get("email_")?,
        phone: row.try_get("phone_")?,
        phone_area_code: row.try_get("phone_area_code")?,
        full_name: row.try_get("full_name")?,
        nick_name: row.try_get("nick_name")?,
        avatar: row.try_get("avatar_")?,
        status: status.as_deref().and_then(UserStatus::from_code),
        data_origin: row.try_get("data_origin")?,
        identity_source_id: row.try_get("identity_source_id")?,
        email_verified: row.try_get("email_verified")?,
        phone_verified: row.try_get("phone_verified")?,
        auth_total: row.try_get("auth_total")?,
        last_auth_ip: row.try_get("last_auth_ip")?,
        last_auth_time: row.try_get("last_auth_time")?,
        lock_expired_time: row.try_get("lock_expired_time")?,
        need_change_password: row.try_get("need_change_password")?,
        expand: row.try_get("expand_")?,
        external_id: row.try_get("external_id")?,
        expire_date: row.try_get("expire_date")?,
        last_update_password_time: row.try_get("last_update_password_time")?,
        password_plain_text: None,
    })
}

pub fn user_detail_from_row(
    row: &PgRow,
) -> Result<brainid_communal::entity::account::UserDetailEntity, sqlx::Error> {
    use brainid_communal::entity::account::UserDetailEntity;
    use brainid_communal::enums::account::UserIdType;
    let id_type: Option<String> = row.try_get("id_type")?;
    Ok(UserDetailEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        user_id: row.try_get("user_id")?,
        id_type: id_type.as_deref().and_then(UserIdType::from_code),
        id_card: row.try_get("id_card")?,
        website: row.try_get("website_")?,
        address: row.try_get("address_")?,
    })
}

pub fn organization_from_row(
    row: &PgRow,
) -> Result<brainid_communal::entity::account::OrganizationEntity, sqlx::Error> {
    use brainid_communal::entity::account::OrganizationEntity;
    use brainid_communal::enums::account::OrganizationType;
    let kind: Option<String> = row.try_get("type_")?;
    let raw_custom_fields: Option<String> = row.try_get("custom_fields")?;
    let custom_fields = match raw_custom_fields {
        Some(raw) if !raw.trim().is_empty() && !raw.trim().eq_ignore_ascii_case("null") => {
            let map: serde_json::Map<String, serde_json::Value> =
                serde_json::from_str(&raw).map_err(|error| sqlx::Error::Decode(Box::new(error)))?;
            if map.is_empty() { None } else { Some(map) }
        }
        _ => None,
    };
    Ok(OrganizationEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        r#type: kind.as_deref().and_then(OrganizationType::from_code),
        parent_id: row.try_get("parent_id")?,
        path: row.try_get("path_")?,
        display_path: row.try_get("display_path")?,
        external_id: row.try_get("external_id")?,
        data_origin: row.try_get("data_origin")?,
        identity_source_id: row.try_get("identity_source_id")?,
        order: row.try_get("order_")?,
        leaf: row.try_get("is_leaf")?,
        enabled: row.try_get("is_enabled")?,
        custom_fields,
    })
}

pub fn user_group_from_row(
    row: &PgRow,
) -> Result<brainid_communal::entity::account::UserGroupEntity, sqlx::Error> {
    use brainid_communal::entity::account::UserGroupEntity;
    let filter_rule: Option<String> = row.try_get("filter_rule")?;
    let filter_rule = filter_rule
        .map(|raw| serde_json::from_str(&raw))
        .transpose()
        .map_err(|error| sqlx::Error::Decode(Box::new(error)))?;
    Ok(UserGroupEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        group_type: row.try_get("group_type")?,
        filter_rule,
        enabled: row.try_get("is_enabled")?,
        last_refresh_time: row.try_get("last_refresh_time")?,
        member_count: row.try_get("member_count_")?,
    })
}

pub const USER_GROUP_COLUMNS: &str = "id_, name_, code_, remark_, create_by, create_time, update_by, update_time, group_type, filter_rule, is_enabled, last_refresh_time, refresh_status, refresh_error, (SELECT COUNT(*) FROM brainid_user_group_member m WHERE m.group_id = brainid_user_group.id_ AND (m.is_deleted IS NULL OR m.is_deleted = FALSE)) AS member_count_";

pub const USER_COLUMNS: &str = "id_, username_, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, lock_expired_time, need_change_password, status_, auth_total, last_auth_ip, last_auth_time, expand_, last_update_password_time, create_by, update_by, remark_, user_type, create_time, update_time";

pub const USER_DETAIL_COLUMNS: &str = "id_, user_id, id_type, id_card, website_, address_, create_by, update_by, remark_, create_time, update_time";

pub const ORGANIZATION_COLUMNS: &str = "id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, is_leaf, is_enabled, order_, create_by, update_by, remark_, create_time, update_time, custom_fields";
