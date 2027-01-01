use async_trait::async_trait;
use brainid_communal::entity::account::query::UserListQuery;
use brainid_communal::entity::account::row::UserRow as UserRecord;
use brainid_communal::entity::account::{UserDetailEntity, UserEntity};
use brainid_communal::enums::UserStatus;
use brainid_communal::enums::account::{CustomFieldScope, UserIdType};
use brainid_core::custom_field::{CustomFieldDefinition, load_custom_field_definitions};
use brainid_support::repository::base::BaseEntity;
use brainid_support::security::userdetails::UserType;
use chrono::{NaiveDate, NaiveDateTime};
use sqlx::{FromRow, PgPool};
use uuid::Uuid;

use crate::repository::{AUDIT_USER, now};
use crate::service::Paged;
use crate::service::user::UserStore;

#[derive(Clone)]
pub struct SqlxUserStore {
    pool: PgPool,
}

impl SqlxUserStore {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

const USER_COLUMNS: &str = "id_, username_::text AS username_, user_type, password_, email_::text AS email_, phone_, phone_area_code, full_name::text AS full_name, nick_name, avatar_, status_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, lock_expired_time, need_change_password, auth_total, last_auth_ip, last_auth_time, expand_, last_update_password_time, create_by, create_time, update_by, update_time, remark_";

#[derive(FromRow)]
struct UserRow {
    id_: String,
    username_: Option<String>,
    user_type: Option<String>,
    password_: Option<String>,
    email_: Option<String>,
    phone_: Option<String>,
    phone_area_code: Option<String>,
    full_name: Option<String>,
    nick_name: Option<String>,
    avatar_: Option<String>,
    status_: Option<String>,
    data_origin: Option<String>,
    identity_source_id: Option<String>,
    email_verified: Option<bool>,
    phone_verified: Option<bool>,
    external_id: Option<String>,
    expire_date: Option<NaiveDate>,
    lock_expired_time: Option<NaiveDateTime>,
    need_change_password: Option<bool>,
    auth_total: Option<i64>,
    last_auth_ip: Option<String>,
    last_auth_time: Option<NaiveDateTime>,
    expand_: Option<String>,
    last_update_password_time: Option<NaiveDateTime>,
    create_by: Option<String>,
    create_time: Option<NaiveDateTime>,
    update_by: Option<String>,
    update_time: Option<NaiveDateTime>,
    remark_: Option<String>,
}

fn row_to_user(row: UserRow) -> UserEntity {
    UserEntity {
        base: BaseEntity {
            id: Some(row.id_),
            create_by: row.create_by,
            create_time: row.create_time,
            update_by: row.update_by,
            update_time: row.update_time,
            remark: row.remark_,
        },
        username: row.username_,
        user_type: row.user_type.as_deref().map(UserType::get_user_type),
        password: row.password_,
        email: row.email_,
        phone: row.phone_,
        phone_area_code: row.phone_area_code,
        full_name: row.full_name,
        nick_name: row.nick_name,
        avatar: row.avatar_,
        status: row.status_.as_deref().and_then(UserStatus::from_code),
        data_origin: row.data_origin,
        identity_source_id: row.identity_source_id,
        email_verified: row.email_verified,
        phone_verified: row.phone_verified,
        auth_total: row.auth_total,
        last_auth_ip: row.last_auth_ip,
        last_auth_time: row.last_auth_time,
        lock_expired_time: row.lock_expired_time,
        need_change_password: row.need_change_password,
        expand: row.expand_,
        external_id: row.external_id,
        expire_date: row.expire_date,
        last_update_password_time: row.last_update_password_time,
        password_plain_text: None,
    }
}

#[derive(FromRow)]
struct UserDetailRow {
    id_: String,
    user_id: Option<String>,
    id_type: Option<String>,
    id_card: Option<String>,
    website_: Option<String>,
    address_: Option<String>,
    create_by: Option<String>,
    create_time: Option<NaiveDateTime>,
    update_by: Option<String>,
    update_time: Option<NaiveDateTime>,
    remark_: Option<String>,
}

fn row_to_detail(row: UserDetailRow) -> UserDetailEntity {
    UserDetailEntity {
        base: BaseEntity {
            id: Some(row.id_),
            create_by: row.create_by,
            create_time: row.create_time,
            update_by: row.update_by,
            update_time: row.update_time,
            remark: row.remark_,
        },
        user_id: row.user_id,
        id_type: row.id_type.as_deref().and_then(UserIdType::from_code),
        id_card: row.id_card,
        website: row.website_,
        address: row.address_,
    }
}

#[derive(FromRow)]
struct UserListRow {
    id_: String,
    username_: Option<String>,
    full_name: Option<String>,
    email_: Option<String>,
    phone_: Option<String>,
    phone_area_code: Option<String>,
    avatar_: Option<String>,
    status_: Option<String>,
    email_verified: Option<bool>,
    phone_verified: Option<bool>,
    auth_total: Option<i64>,
    data_origin: Option<String>,
    last_auth_time: Option<NaiveDateTime>,
    last_update_password_time: Option<NaiveDateTime>,
    user_type: Option<String>,
    create_time: Option<NaiveDateTime>,
    update_time: Option<NaiveDateTime>,
    expire_date: Option<NaiveDate>,
    remark_: Option<String>,
    external_id: Option<String>,
    nick_name: Option<String>,
    last_auth_ip: Option<String>,
    org_display_path: Option<String>,
}

fn row_to_user_record(row: UserListRow) -> UserRecord {
    UserRecord {
        entity: UserEntity {
            base: BaseEntity {
                id: Some(row.id_),
                create_time: row.create_time,
                update_time: row.update_time,
                remark: row.remark_,
                ..BaseEntity::default()
            },
            username: row.username_,
            user_type: row.user_type.as_deref().map(UserType::get_user_type),
            email: row.email_,
            phone: row.phone_,
            phone_area_code: row.phone_area_code,
            full_name: row.full_name,
            nick_name: row.nick_name,
            avatar: row.avatar_,
            status: row.status_.as_deref().and_then(UserStatus::from_code),
            data_origin: row.data_origin,
            email_verified: row.email_verified,
            phone_verified: row.phone_verified,
            auth_total: row.auth_total,
            last_auth_time: row.last_auth_time,
            last_auth_ip: row.last_auth_ip,
            external_id: row.external_id,
            expire_date: row.expire_date,
            last_update_password_time: row.last_update_password_time,
            ..UserEntity::default()
        },
        org_display_path: row.org_display_path,
    }
}

const USER_LIST_FILTER: &str = "FROM brainid_user usr LEFT JOIN brainid_organization_member om ON usr.id_ = om.user_id AND (om.is_deleted IS NULL OR om.is_deleted = FALSE) LEFT JOIN brainid_organization o ON o.id_ = om.org_id AND (o.is_deleted IS NULL OR o.is_deleted = FALSE) WHERE (usr.is_deleted IS NULL OR usr.is_deleted = FALSE) AND ($1::text IS NULL OR ($2::boolean AND POSITION($1::text IN o.path_) > 0) OR (NOT $2::boolean AND o.id_ = $1::text)) AND (CASE WHEN cardinality($3::text[]) = 0 THEN FALSE ELSE o.id_ = ANY($3::text[]) END) AND ($4::text IS NULL OR usr.username_::text ILIKE '%' || $4::text || '%') AND ($5::text IS NULL OR usr.full_name::text ILIKE '%' || $5::text || '%') AND ($6::text IS NULL OR usr.username_::text ILIKE '%' || $6::text || '%' OR usr.full_name::text ILIKE '%' || $6::text || '%' OR usr.phone_::text ILIKE '%' || $6::text || '%' OR usr.email_::text ILIKE '%' || $6::text || '%') AND ($7::text IS NULL OR usr.phone_ = $7::text) AND ($8::text IS NULL OR usr.email_::text ILIKE '%' || $8::text || '%') AND ($9::text IS NULL OR usr.status_ = $9::text) AND ($10::text IS NULL OR usr.data_origin = $10::text) AND ($11::boolean OR usr.user_type <> 'admin')";

fn like_pattern(value: &Option<String>) -> Option<String> {
    value
        .as_deref()
        .filter(|text| !text.trim().is_empty())
        .map(|text| format!("%{text}%"))
}

fn non_blank(value: &Option<String>) -> Option<&str> {
    value.as_deref().filter(|text| !text.trim().is_empty())
}

#[async_trait]
impl UserStore for SqlxUserStore {
    async fn get_user_list(
        &self,
        query: &UserListQuery,
        offset: i64,
        limit: i64,
    ) -> Result<Paged<UserRecord>, sqlx::Error> {
        let organization_id = non_blank(&query.organization_id);
        let incl_sub = query.incl_sub_organization.unwrap_or(false);
        let allowed = query.allowed_organization_ids.as_slice();
        let username = like_pattern(&query.username);
        let full_name = like_pattern(&query.full_name);
        let keyword = like_pattern(&query.keyword);
        let phone = non_blank(&query.phone);
        let email = like_pattern(&query.email);
        let status = query.status.map(|value| value.code_str().to_string());
        let data_origin = query.data_origin.as_deref();
        let include_administrator = query.include_administrator.unwrap_or(false);
        let count_sql = format!("SELECT COUNT(DISTINCT usr.id_) {USER_LIST_FILTER}");
        let total: i64 = sqlx::query_scalar(&count_sql)
            .bind(organization_id)
            .bind(incl_sub)
            .bind(allowed)
            .bind(&username)
            .bind(&full_name)
            .bind(&keyword)
            .bind(phone)
            .bind(&email)
            .bind(status.as_deref())
            .bind(data_origin)
            .bind(include_administrator)
            .fetch_one(&self.pool)
            .await?;
        let list_sql = format!(
            "SELECT usr.id_, usr.username_::text AS username_, usr.full_name::text AS full_name, usr.email_::text AS email_, usr.phone_, usr.phone_area_code, usr.avatar_, usr.status_, usr.email_verified, usr.phone_verified, usr.auth_total, usr.data_origin, usr.last_auth_time, usr.last_update_password_time, usr.user_type, usr.create_time, usr.update_time, usr.expire_date, usr.remark_, usr.external_id, usr.nick_name, usr.last_auth_ip, STRING_AGG(o.display_path, ',') AS org_display_path {USER_LIST_FILTER} GROUP BY usr.id_ LIMIT $12 OFFSET $13"
        );
        let rows: Vec<UserListRow> = sqlx::query_as(&list_sql)
            .bind(organization_id)
            .bind(incl_sub)
            .bind(allowed)
            .bind(&username)
            .bind(&full_name)
            .bind(&keyword)
            .bind(phone)
            .bind(&email)
            .bind(status.as_deref())
            .bind(data_origin)
            .bind(include_administrator)
            .bind(limit)
            .bind(offset)
            .fetch_all(&self.pool)
            .await?;
        Ok(Paged {
            items: rows.into_iter().map(row_to_user_record).collect(),
            total,
        })
    }

    async fn find_by_id(&self, id: &str) -> Result<Option<UserEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<UserRow> = sqlx::query_as(&sql)
            .bind(id)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_user))
    }

    async fn find_by_external_id(
        &self,
        external_id: &str,
    ) -> Result<Option<UserEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE external_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<UserRow> = sqlx::query_as(&sql)
            .bind(external_id)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_user))
    }

    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE phone_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<UserRow> = sqlx::query_as(&sql)
            .bind(phone)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_user))
    }

    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE LOWER(email_::text) = LOWER($1::text) AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<UserRow> = sqlx::query_as(&sql)
            .bind(email)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_user))
    }

    async fn find_by_username(&self, username: &str) -> Result<Option<UserEntity>, sqlx::Error> {
        let sql = format!(
            "SELECT {USER_COLUMNS} FROM brainid_user WHERE LOWER(username_::text) = LOWER($1::text) AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row: Option<UserRow> = sqlx::query_as(&sql)
            .bind(username)
            .fetch_optional(&self.pool)
            .await?;
        Ok(row.map(row_to_user))
    }

    async fn find_detail_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<Option<UserDetailEntity>, sqlx::Error> {
        let row: Option<UserDetailRow> = sqlx::query_as(
            "SELECT id_, user_id, id_type, id_card::text AS id_card, website_, address_, create_by, create_time, update_by, update_time, remark_ FROM brainid_user_detail WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(user_id)
        .fetch_optional(&self.pool)
        .await?;
        Ok(row.map(row_to_detail))
    }

    async fn organization_exists(&self, id: &str) -> Result<bool, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT EXISTS(SELECT 1 FROM brainid_organization WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(id)
        .fetch_one(&self.pool)
        .await
    }

    async fn exists_phone(&self, phone_area_code: &str, phone: &str) -> Result<bool, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT EXISTS(SELECT 1 FROM brainid_user WHERE phone_ = $1 AND phone_area_code = $2 AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(phone)
        .bind(phone_area_code)
        .fetch_one(&self.pool)
        .await
    }

    async fn exists_email(&self, email: &str) -> Result<bool, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT EXISTS(SELECT 1 FROM brainid_user WHERE LOWER(email_::text) = LOWER($1::text) AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(email)
        .fetch_one(&self.pool)
        .await
    }

    async fn exists_username(&self, username: &str) -> Result<bool, sqlx::Error> {
        sqlx::query_scalar(
            "SELECT EXISTS(SELECT 1 FROM brainid_user WHERE LOWER(username_::text) = LOWER($1::text) AND (is_deleted IS NULL OR is_deleted = FALSE))",
        )
        .bind(username)
        .fetch_one(&self.pool)
        .await
    }

    async fn insert_user(&self, user: &UserEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, user_type, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, status_, auth_total, last_update_password_time, create_by, update_by, remark_, expand_, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $25, FALSE)",
        )
        .bind(user.base.id.as_deref())
        .bind(user.username.as_deref())
        .bind(user.user_type.as_ref().map(|value| value.r#type.as_str()))
        .bind(user.password.as_deref())
        .bind(user.email.as_deref())
        .bind(user.phone.as_deref())
        .bind(user.phone_area_code.as_deref())
        .bind(user.full_name.as_deref())
        .bind(user.nick_name.as_deref())
        .bind(user.avatar.as_deref())
        .bind(user.data_origin.as_deref())
        .bind(user.identity_source_id.as_deref())
        .bind(user.email_verified)
        .bind(user.phone_verified)
        .bind(user.external_id.as_deref())
        .bind(user.expire_date)
        .bind(user.status.map(|value| value.code_str().to_string()))
        .bind(user.auth_total)
        .bind(user.last_update_password_time)
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(user.base.remark.as_deref())
        .bind(user.expand.as_deref())
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_user(&self, user: &UserEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_user SET email_ = $2, email_verified = $3, phone_ = $4, phone_area_code = $5, full_name = $6, nick_name = $7, avatar_ = $8, status_ = $9, expire_date = $10, remark_ = $11, expand_ = $12, update_by = $13, update_time = $14 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user.base.id.as_deref())
        .bind(user.email.as_deref())
        .bind(user.email_verified)
        .bind(user.phone.as_deref())
        .bind(user.phone_area_code.as_deref())
        .bind(user.full_name.as_deref())
        .bind(user.nick_name.as_deref())
        .bind(user.avatar.as_deref())
        .bind(user.status.map(|value| value.code_str().to_string()))
        .bind(user.expire_date)
        .bind(user.base.remark.as_deref())
        .bind(user.expand.as_deref())
        .bind(AUDIT_USER)
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_status(&self, id: &str, status: UserStatus) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_user SET status_ = $2 WHERE id_ = $1")
            .bind(id)
            .bind(status.code_str())
            .execute(&self.pool)
            .await?;
        Ok(())
    }

    async fn insert_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "INSERT INTO brainid_user_detail (id_, user_id, id_card, address_, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, FALSE)",
        )
        .bind(detail.base.id.as_deref())
        .bind(detail.user_id.as_deref())
        .bind(detail.id_card.as_deref())
        .bind(detail.address.as_deref())
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_detail(&self, detail: &UserDetailEntity) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_user_detail SET id_card = $2, address_ = $3, update_by = $4, update_time = $5 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(detail.base.id.as_deref())
        .bind(detail.id_card.as_deref())
        .bind(detail.address.as_deref())
        .bind(AUDIT_USER)
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn update_user_with_detail(
        &self,
        user: &UserEntity,
        detail: &UserDetailEntity,
        insert_detail: bool,
    ) -> Result<(), sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        sqlx::query(
            "UPDATE brainid_user SET email_ = $2, email_verified = $3, phone_ = $4, phone_area_code = $5, full_name = $6, nick_name = $7, avatar_ = $8, status_ = $9, expire_date = $10, remark_ = $11, expand_ = $12, update_by = $13, update_time = $14 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user.base.id.as_deref())
        .bind(user.email.as_deref())
        .bind(user.email_verified)
        .bind(user.phone.as_deref())
        .bind(user.phone_area_code.as_deref())
        .bind(user.full_name.as_deref())
        .bind(user.nick_name.as_deref())
        .bind(user.avatar.as_deref())
        .bind(user.status.map(|value| value.code_str().to_string()))
        .bind(user.expire_date)
        .bind(user.base.remark.as_deref())
        .bind(user.expand.as_deref())
        .bind(AUDIT_USER)
        .bind(now())
        .execute(&mut *tx)
        .await?;
        if insert_detail {
            sqlx::query(
                "INSERT INTO brainid_user_detail (id_, user_id, id_card, address_, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, FALSE)",
            )
            .bind(detail.base.id.as_deref())
            .bind(detail.user_id.as_deref())
            .bind(detail.id_card.as_deref())
            .bind(detail.address.as_deref())
            .bind(AUDIT_USER)
            .bind(AUDIT_USER)
            .bind(now())
            .bind(now())
            .execute(&mut *tx)
            .await?;
        } else {
            sqlx::query(
                "UPDATE brainid_user_detail SET id_card = $2, address_ = $3, update_by = $4, update_time = $5 WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
            )
            .bind(detail.base.id.as_deref())
            .bind(detail.id_card.as_deref())
            .bind(detail.address.as_deref())
            .bind(AUDIT_USER)
            .bind(now())
            .execute(&mut *tx)
            .await?;
        }
        tx.commit().await?;
        Ok(())
    }

    async fn add_organization_member(
        &self,
        org_id: &str,
        user_id: &str,
    ) -> Result<(), sqlx::Error> {
        sqlx::query(
            "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, FALSE)",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(org_id)
        .bind(user_id)
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(now())
        .bind(now())
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn create_user_with_detail_and_membership(
        &self,
        user: &UserEntity,
        detail: &UserDetailEntity,
        org_id: &str,
    ) -> Result<(), sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        sqlx::query(
            "INSERT INTO brainid_user (id_, username_, user_type, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date, status_, auth_total, last_update_password_time, create_by, update_by, remark_, expand_, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $25, FALSE)",
        )
        .bind(user.base.id.as_deref())
        .bind(user.username.as_deref())
        .bind(user.user_type.as_ref().map(|value| value.r#type.as_str()))
        .bind(user.password.as_deref())
        .bind(user.email.as_deref())
        .bind(user.phone.as_deref())
        .bind(user.phone_area_code.as_deref())
        .bind(user.full_name.as_deref())
        .bind(user.nick_name.as_deref())
        .bind(user.avatar.as_deref())
        .bind(user.data_origin.as_deref())
        .bind(user.identity_source_id.as_deref())
        .bind(user.email_verified)
        .bind(user.phone_verified)
        .bind(user.external_id.as_deref())
        .bind(user.expire_date)
        .bind(user.status.map(|value| value.code_str().to_string()))
        .bind(user.auth_total)
        .bind(user.last_update_password_time)
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(user.base.remark.as_deref())
        .bind(user.expand.as_deref())
        .bind(now())
        .bind(now())
        .execute(&mut *tx)
        .await?;
        if let Some(password) = user.password.as_deref().filter(|value| !value.is_empty()) {
            sqlx::query(
                "INSERT INTO brainid_user_history_password (id_, user_id, password_, change_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, $4, $4, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(Uuid::new_v4().to_string())
            .bind(user.base.id.as_deref())
            .bind(password)
            .bind(AUDIT_USER)
            .execute(&mut *tx)
            .await?;
        }
        sqlx::query(
            "INSERT INTO brainid_user_detail (id_, user_id, id_card, address_, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, FALSE)",
        )
        .bind(detail.base.id.as_deref())
        .bind(detail.user_id.as_deref())
        .bind(detail.id_card.as_deref())
        .bind(detail.address.as_deref())
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(now())
        .bind(now())
        .execute(&mut *tx)
        .await?;
        sqlx::query(
            "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, update_by, create_time, update_time, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, FALSE)",
        )
        .bind(Uuid::new_v4().to_string())
        .bind(org_id)
        .bind(user.base.id.as_deref())
        .bind(AUDIT_USER)
        .bind(AUDIT_USER)
        .bind(now())
        .bind(now())
        .execute(&mut *tx)
        .await?;
        tx.commit().await?;
        Ok(())
    }

    async fn soft_delete_user(&self, id: &str) -> Result<(), sqlx::Error> {
        sqlx::query("UPDATE brainid_user SET is_deleted = TRUE WHERE id_ = $1")
            .bind(id)
            .execute(&self.pool)
            .await?;
        Ok(())
    }

    async fn soft_delete_details_by_user_id(&self, user_id: &str) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_user_detail SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user_id)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn soft_delete_organization_members_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_organization_member SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user_id)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn soft_delete_group_members_by_user_id(&self, user_id: &str) -> Result<(), sqlx::Error> {
        sqlx::query(
            "UPDATE brainid_user_group_member SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(user_id)
        .execute(&self.pool)
        .await?;
        Ok(())
    }

    async fn soft_delete_user_with_relations(&self, id: &str) -> Result<(), sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        sqlx::query("UPDATE brainid_user SET is_deleted = TRUE WHERE id_ = $1")
            .bind(id)
            .execute(&mut *tx)
            .await?;
        sqlx::query(
            "UPDATE brainid_user_detail SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .execute(&mut *tx)
        .await?;
        sqlx::query(
            "UPDATE brainid_organization_member SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .execute(&mut *tx)
        .await?;
        sqlx::query(
            "UPDATE brainid_user_group_member SET is_deleted = TRUE WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .execute(&mut *tx)
        .await?;
        sqlx::query(
            "UPDATE brainid_user_idp_bind SET is_deleted = TRUE, update_time = CURRENT_TIMESTAMP WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(id)
        .execute(&mut *tx)
        .await?;
        tx.commit().await?;
        Ok(())
    }

    async fn load_custom_field_definitions(
        &self,
        scope: CustomFieldScope,
    ) -> Result<Vec<CustomFieldDefinition>, sqlx::Error> {
        load_custom_field_definitions(&self.pool, scope).await
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    async fn test_pool() -> Option<PgPool> {
        let url = std::env::var("BRAINID_TEST_DATABASE_URL")
            .ok()
            .filter(|value| !value.is_empty())?;
        Some(
            sqlx::postgres::PgPoolOptions::new()
                .max_connections(2)
                .connect(&url)
                .await
                .expect("postgres pool"),
        )
    }

    fn test_user(user_id: &str, username: &str, password: Option<&str>) -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some(user_id.to_string()),
                ..BaseEntity::default()
            },
            username: Some(username.to_string()),
            password: password.map(str::to_string),
            user_type: Some(UserType::user()),
            status: Some(UserStatus::Enabled),
            data_origin: Some("input".to_string()),
            ..UserEntity::default()
        }
    }

    async fn cleanup_test_user(pool: &PgPool, user_id: &str, third_party_id: Option<&str>) {
        for sql in [
            "DELETE FROM brainid_user_history_password WHERE user_id = $1",
            "DELETE FROM brainid_user_idp_bind WHERE user_id = $1",
            "DELETE FROM brainid_organization_member WHERE user_id = $1",
            "DELETE FROM brainid_user_detail WHERE user_id = $1",
            "DELETE FROM brainid_user WHERE id_ = $1",
        ] {
            sqlx::query(sql)
                .bind(user_id)
                .execute(pool)
                .await
                .expect("clean up test user");
        }
        if let Some(third_party_id) = third_party_id {
            sqlx::query("DELETE FROM brainid_third_party_user WHERE id_ = $1")
                .bind(third_party_id)
                .execute(pool)
                .await
                .expect("clean up third party user");
        }
    }

    #[tokio::test]
    async fn create_user_persists_initial_password_history_matching_stored_hash() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let store = SqlxUserStore::new(pool.clone());
        let suffix = Uuid::new_v4().simple().to_string();
        let user_id = format!("oapi-t3-u-{suffix}");
        let detail_id = format!("oapi-t3-d-{suffix}");
        let org_id = format!("oapi-t3-org-{suffix}");
        let username = format!("oapi_t3_{suffix}");
        let hash = "{argon2}$argon2id$v=19$m=16384,t=2,p=1$c2FsdA$aGFzaA";

        let outcome: Result<(Vec<(String, String)>, String), sqlx::Error> = async {
            let user = test_user(&user_id, &username, Some(hash));
            let detail = UserDetailEntity {
                base: BaseEntity {
                    id: Some(detail_id.clone()),
                    ..BaseEntity::default()
                },
                user_id: Some(user_id.clone()),
                ..UserDetailEntity::default()
            };
            store
                .create_user_with_detail_and_membership(&user, &detail, &org_id)
                .await?;
            let history: Vec<(String, String)> = sqlx::query_as(
                "SELECT password_, create_by FROM brainid_user_history_password WHERE user_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE)",
            )
            .bind(&user_id)
            .fetch_all(&pool)
            .await?;
            let stored_hash: String =
                sqlx::query_scalar("SELECT password_ FROM brainid_user WHERE id_ = $1")
                    .bind(&user_id)
                    .fetch_one(&pool)
                    .await?;
            Ok((history, stored_hash))
        }
        .await;

        cleanup_test_user(&pool, &user_id, None).await;

        let (history, stored_hash) = outcome.expect("create user fixture");
        assert_eq!(history.len(), 1);
        assert_eq!(history[0].0, hash);
        assert_eq!(history[0].0, stored_hash);
        assert_eq!(history[0].1, AUDIT_USER);
    }

    #[tokio::test]
    async fn soft_delete_user_marks_idp_bindings_deleted() {
        let Some(pool) = test_pool().await else {
            return;
        };
        let store = SqlxUserStore::new(pool.clone());
        let suffix = Uuid::new_v4().simple().to_string();
        let user_id = format!("oapi-t2-u-{suffix}");
        let detail_id = format!("oapi-t2-d-{suffix}");
        let org_id = format!("oapi-t2-org-{suffix}");
        let username = format!("oapi_t2_{suffix}");
        let third_party_id = format!("oapi-t2-tp-{suffix}");
        let bind_id = format!("oapi-t2-b-{suffix}");
        let idp_id = format!("oapi-t2-idp-{suffix}");
        let open_id = format!("oapi-t2-open-{suffix}");

        let outcome: Result<(i64, Option<bool>, i64), sqlx::Error> = async {
            let user = test_user(&user_id, &username, Some("{argon2}hash"));
            let detail = UserDetailEntity {
                base: BaseEntity {
                    id: Some(detail_id.clone()),
                    ..BaseEntity::default()
                },
                user_id: Some(user_id.clone()),
                ..UserDetailEntity::default()
            };
            store
                .create_user_with_detail_and_membership(&user, &detail, &org_id)
                .await?;
            sqlx::query(
                "INSERT INTO brainid_third_party_user (id_, open_id, idp_id, idp_type, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, 'dingtalk', 'oapi-test', 'oapi-test', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(&third_party_id)
            .bind(&open_id)
            .bind(&idp_id)
            .execute(&pool)
            .await?;
            sqlx::query(
                "INSERT INTO brainid_user_idp_bind (id_, user_id, third_party_user_id, bind_time, create_by, update_by, is_deleted, create_time, update_time) VALUES ($1, $2, $3, CURRENT_TIMESTAMP, 'oapi-test', 'oapi-test', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
            )
            .bind(&bind_id)
            .bind(&user_id)
            .bind(&third_party_id)
            .execute(&pool)
            .await?;

            let lookup_sql = "SELECT COUNT(*) FROM brainid_user_idp_bind b JOIN brainid_third_party_user t ON t.id_ = b.third_party_user_id WHERE t.idp_id = $1 AND t.open_id = $2 AND COALESCE(b.is_deleted, false) = false AND COALESCE(t.is_deleted, false) = false";
            let before: i64 = sqlx::query_scalar(lookup_sql)
                .bind(&idp_id)
                .bind(&open_id)
                .fetch_one(&pool)
                .await?;

            store.soft_delete_user_with_relations(&user_id).await?;

            let is_deleted: Option<bool> =
                sqlx::query_scalar("SELECT is_deleted FROM brainid_user_idp_bind WHERE id_ = $1")
                    .bind(&bind_id)
                    .fetch_one(&pool)
                    .await?;
            let after: i64 = sqlx::query_scalar(lookup_sql)
                .bind(&idp_id)
                .bind(&open_id)
                .fetch_one(&pool)
                .await?;
            Ok((before, is_deleted, after))
        }
        .await;

        cleanup_test_user(&pool, &user_id, Some(&third_party_id)).await;

        let (before, is_deleted, after) = outcome.expect("soft delete fixture");
        assert_eq!(before, 1);
        assert_eq!(is_deleted, Some(true));
        assert_eq!(after, 0);
    }
}
