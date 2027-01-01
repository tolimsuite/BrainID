use std::sync::Arc;

use async_trait::async_trait;
use brainid_application_all::brainid_application_cas::CasStandardApplicationService;
use brainid_application_all::brainid_application_core::ApplicationService;
use brainid_application_all::brainid_application_core::ApplicationServiceLoader;
use brainid_application_all::brainid_application_core::repository::{
    AppAccessPolicyRepository, AppAccountRepository, AppCasConfigRepository, AppCertRepository,
    AppFormConfigRepository, AppGroupAssociationRepository, AppJwtConfigRepository,
    AppOidcConfigRepository, AppRepository, AppSamlConfigRepository,
};
use brainid_application_all::brainid_application_form::FormStandardApplicationService;
use brainid_application_all::brainid_application_jwt::JwtStandardApplicationService;
use brainid_application_all::brainid_application_oidc::OidcStandardApplicationService;
use brainid_application_all::brainid_application_saml::SamlStandardApplicationService;
use brainid_communal::entity::app::row::{
    AppCasConfigRow, AppFormConfigRow, AppJwtConfigRow, AppOidcConfigRow, AppSamlConfigRow,
};
use brainid_communal::entity::app::{
    AppAccountEntity, AppCasConfigEntity, AppCertEntity, AppEntity, AppFormConfigEntity,
    AppGroupAssociationEntity, AppJwtConfigEntity, AppOidcConfigEntity, AppSamlConfigEntity,
    OtherField,
};
use brainid_communal::enums::app::{
    AppCertUsingType, AppProtocol, AppType, AuthorizationType, FormEncryptType, FormSubmitType,
    JwtBindingType, JwtIdTokenSubjectType, SamlNameIdFormat, SamlNameIdValueType,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::base::BaseEntity;
use chrono::Duration;
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};
use uuid::Uuid;

const SYSTEM: &str = "SYSTEM";

fn duration_from_db(value: Option<i64>) -> Option<Duration> {
    value.map(Duration::nanoseconds)
}

fn duration_to_db(value: Option<Duration>) -> Option<i64> {
    value.and_then(|duration| duration.num_nanoseconds())
}

fn db_error(error: sqlx::Error) -> BrainIdException {
    tracing::error!(%error, "{}", brainid_support::i18n::Messages::get0("log.mgt.application.repository_failed"));
    BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
}

fn parse_vec(raw: Option<String>) -> Vec<String> {
    raw.filter(|text| !text.trim().is_empty() && text.trim() != "null")
        .and_then(|text| serde_json::from_str(&text).ok())
        .unwrap_or_default()
}

fn encode_vec(values: &[String]) -> String {
    serde_json::to_string(values).unwrap_or_else(|_| "[]".to_string())
}

fn parse_auth_type(raw: Option<&str>) -> Option<AuthorizationType> {
    match raw? {
        "AUTHORIZATION" | "authorization" => Some(AuthorizationType::Authorization),
        "ALL_ACCESS" | "all_access" => Some(AuthorizationType::AllAccess),
        "APPROVAL" | "approval" => Some(AuthorizationType::Approval),
        _ => None,
    }
}

fn parse_name_id_format(raw: Option<&str>) -> Option<SamlNameIdFormat> {
    let value = raw?.trim();
    if let Some(parsed) = SamlNameIdFormat::from_code(&value.to_ascii_lowercase()) {
        return Some(parsed);
    }
    match value.to_ascii_uppercase().as_str() {
        "UNSPECIFIED" | "0" => Some(SamlNameIdFormat::Unspecified),
        "EMAIL" | "1" => Some(SamlNameIdFormat::Email),
        "PERSISTENT" | "2" => Some(SamlNameIdFormat::Persistent),
        _ => None,
    }
}

fn parse_name_id_value_type(raw: Option<&str>) -> Option<SamlNameIdValueType> {
    let value = raw?.trim();
    if let Some(parsed) = SamlNameIdValueType::from_code(&value.to_ascii_lowercase()) {
        return Some(parsed);
    }
    match value.to_ascii_uppercase().as_str() {
        "USERNAME" | "0" => Some(SamlNameIdValueType::Username),
        "EMAIL" | "1" => Some(SamlNameIdValueType::Email),
        "USER_ID" | "2" => Some(SamlNameIdValueType::UserId),
        _ => None,
    }
}

fn base_from_row(row: &PgRow) -> Result<BaseEntity, sqlx::Error> {
    Ok(BaseEntity {
        id: row.try_get("id_")?,
        create_by: row.try_get("create_by")?,
        create_time: row.try_get("create_time")?,
        update_by: row.try_get("update_by")?,
        update_time: row.try_get("update_time")?,
        remark: row.try_get("remark_")?,
    })
}

const APP_COLUMNS: &str = "id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_url, authorization_type, require_auth_consent, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, open_api_scopes::text AS open_api_scopes, open_api_organization_ids::text AS open_api_organization_ids";

pub fn app_entity_from_row(row: &PgRow) -> Result<AppEntity, sqlx::Error> {
    let protocol: Option<String> = row.try_get("protocol_")?;
    let kind: Option<String> = row.try_get("type_")?;
    let authorization: Option<String> = row.try_get("authorization_type")?;
    Ok(AppEntity {
        base: base_from_row(row)?,
        name: row.try_get("name_")?,
        code: row.try_get("code_")?,
        client_id: row.try_get("client_id")?,
        client_secret: row.try_get("client_secret")?,
        template: row.try_get("template_")?,
        protocol: protocol.as_deref().and_then(AppProtocol::from_code),
        r#type: kind
            .as_deref()
            .and_then(|value| AppType::from_code(value).or_else(|| AppType::from_name(value))),
        icon: row.try_get("icon_")?,
        init_login_url: row.try_get("init_login_url")?,
        authorization_type: parse_auth_type(authorization.as_deref()),
        require_auth_consent: row.try_get("require_auth_consent")?,
        enabled: row.try_get("is_enabled")?,
        configured: row.try_get("is_configured")?,
        open_api_scopes: parse_vec(row.try_get("open_api_scopes")?),
        open_api_organization_ids: parse_vec(row.try_get("open_api_organization_ids")?),
        groups: Vec::new(),
    })
}

#[derive(Clone)]
pub struct SqlxApplicationRepository {
    pool: PgPool,
}

impl SqlxApplicationRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    pub fn pool(&self) -> &PgPool {
        &self.pool
    }

    async fn encrypt_cert_private_key(
        &self,
        value: Option<String>,
    ) -> Result<Option<String>, BrainIdException> {
        let Some(value) = value else {
            return Ok(None);
        };
        if value.trim().is_empty() || brainid_support::crypto::is_versioned_aes_gcm(&value) {
            return Ok(Some(value));
        }
        let db_key = crate::handlers::db::aes_secret(&self.pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        brainid_support::crypto::encrypt_private_key_at_rest(&value, db_key.as_deref())
            .map(Some)
            .map_err(|_| {
                BrainIdException::new(Messages::get0("error.mgt.app.private_key_decrypt_failed"))
            })
    }

    async fn decrypt_cert_private_key(
        &self,
        value: Option<String>,
    ) -> Result<Option<String>, BrainIdException> {
        let Some(value) = value else {
            return Ok(None);
        };
        if value.trim().is_empty() {
            return Ok(Some(value));
        }
        let db_key = crate::handlers::db::aes_secret(&self.pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        brainid_support::crypto::decrypt_private_key_at_rest(&value, db_key.as_deref())
            .map(Some)
            .map_err(|_| {
                BrainIdException::new(Messages::get0("error.mgt.app.private_key_decrypt_failed"))
            })
    }

    async fn protect_client_secret(
        &self,
        value: Option<String>,
    ) -> Result<Option<String>, BrainIdException> {
        let Some(value) = value else {
            return Ok(None);
        };
        if value.trim().is_empty() || brainid_support::crypto::is_client_secret_envelope(&value) {
            return Ok(Some(value));
        }
        let hash = crate::password::Argon2PasswordEncoder.encode(&value)?;
        let db_key = crate::handlers::db::aes_secret(&self.pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        let encrypted = brainid_support::crypto::encrypt_at_rest(&value, db_key.as_deref())
            .map_err(|_| {
                BrainIdException::new(Messages::get0("error.mgt.common.operation_failed"))
            })?;
        Ok(Some(
            brainid_support::crypto::encode_client_secret_envelope(&hash, &encrypted),
        ))
    }

    async fn reveal_client_secret(
        &self,
        value: Option<String>,
    ) -> Result<Option<String>, BrainIdException> {
        let Some(value) = value else {
            return Ok(None);
        };
        if value.trim().is_empty() || !brainid_support::crypto::is_client_secret_envelope(&value) {
            return Ok(Some(value));
        }
        let decrypt_error =
            || BrainIdException::new(Messages::get0("error.mgt.app.client_secret_decrypt_failed"));
        let (_, encrypted) = brainid_support::crypto::parse_client_secret_envelope(&value)
            .ok_or_else(decrypt_error)?;
        let db_key = crate::handlers::db::aes_secret(&self.pool)
            .await
            .map_err(|error| BrainIdException::new(error.to_string()))?;
        brainid_support::crypto::decrypt_at_rest(encrypted, db_key.as_deref())
            .map(Some)
            .map_err(|_| decrypt_error())
    }

    async fn load_app(&self, app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {APP_COLUMNS} FROM brainid_app WHERE id_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let entity = row
            .as_ref()
            .map(app_entity_from_row)
            .transpose()
            .map_err(db_error)?;
        match entity {
            Some(mut entity) => {
                entity.client_secret = self
                    .reveal_client_secret(entity.client_secret.take())
                    .await?;
                Ok(Some(entity))
            }
            None => Ok(None),
        }
    }

    async fn save_app_row(&self, mut entity: AppEntity) -> Result<AppEntity, BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        entity.client_secret = self
            .protect_client_secret(entity.client_secret.take())
            .await?;
        let exists: Option<i32> = sqlx::query_scalar("SELECT 1 FROM brainid_app WHERE id_ = $1")
            .bind(&id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;

        let scopes =
            (!entity.open_api_scopes.is_empty()).then(|| encode_vec(&entity.open_api_scopes));
        let orgs = (!entity.open_api_organization_ids.is_empty())
            .then(|| encode_vec(&entity.open_api_organization_ids));
        if exists.is_some() {
            sqlx::query(
                "UPDATE brainid_app SET name_ = $2, code_ = $3, client_id = $4, client_secret = $5, protocol_ = $6, type_ = $7, template_ = $8, icon_ = $9, init_login_url = $10, authorization_type = $11, is_configured = $12, is_enabled = $13, update_by = COALESCE($14, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $15, open_api_scopes = $16, open_api_organization_ids = $17, require_auth_consent = COALESCE($18, require_auth_consent) WHERE id_ = $1",
            )
            .bind(&id)
            .bind(entity.name.as_deref())
            .bind(entity.code.as_deref())
            .bind(entity.client_id.as_deref())
            .bind(entity.client_secret.as_deref())
            .bind(entity.protocol.map(|value| value.code_str()))
            .bind(entity.r#type.map(|value| value.code_str()))
            .bind(entity.template.as_deref())
            .bind(entity.icon.as_deref())
            .bind(entity.init_login_url.as_deref())
            .bind(entity.authorization_type.map(|value| value.code_str()))
            .bind(entity.configured)
            .bind(entity.enabled)
            .bind(entity.base.update_by.as_deref())
            .bind(entity.base.remark.as_deref())
            .bind(scopes.as_deref())
            .bind(orgs.as_deref())
            .bind(entity.require_auth_consent)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        } else {
            sqlx::query(
                "INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_url, authorization_type, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted, open_api_scopes, open_api_organization_ids, require_auth_consent) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, CURRENT_TIMESTAMP, $14, CURRENT_TIMESTAMP, $15, FALSE, $16, $17, COALESCE($18, TRUE))",
            )
            .bind(&id)
            .bind(entity.name.as_deref())
            .bind(entity.code.as_deref())
            .bind(entity.client_id.as_deref())
            .bind(entity.client_secret.as_deref())
            .bind(entity.protocol.map(|value| value.code_str()))
            .bind(entity.r#type.map(|value| value.code_str()))
            .bind(entity.template.as_deref())
            .bind(entity.icon.as_deref())
            .bind(entity.init_login_url.as_deref())
            .bind(entity.authorization_type.map(|value| value.code_str()))
            .bind(entity.configured)
            .bind(entity.enabled)
            .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
            .bind(entity.base.remark.as_deref())
            .bind(scopes.as_deref())
            .bind(orgs.as_deref())
            .bind(entity.require_auth_consent)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        }
        Ok(entity)
    }

    fn app_account_entity_from_row(row: &PgRow) -> Result<AppAccountEntity, sqlx::Error> {
        Ok(AppAccountEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            user_id: row.try_get("user_id")?,
            account: row.try_get("account_")?,
            password: row.try_get("password_")?,
            defaulted: row.try_get("default_")?,
        })
    }

    fn oidc_entity_from_row(row: &PgRow) -> Result<AppOidcConfigEntity, sqlx::Error> {
        let seconds = |column: &str| -> Result<Option<Duration>, sqlx::Error> {
            Ok(duration_from_db(row.try_get::<Option<i64>, _>(column)?))
        };
        Ok(AppOidcConfigEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            client_auth_methods: parse_vec(row.try_get("client_auth_methods")?),
            auth_grant_types: parse_vec(row.try_get("auth_grant_types")?),
            response_types: parse_vec(row.try_get("response_types")?),
            redirect_uris: parse_vec(row.try_get("redirect_uris")?),
            post_logout_redirect_uris: parse_vec(row.try_get("post_logout_redirect_uris")?),
            grant_scopes: parse_vec(row.try_get("grant_scopes")?),
            require_auth_consent: row.try_get("require_auth_consent")?,
            require_proof_key: row.try_get("require_proof_key")?,
            token_endpoint_auth_signing_algorithm: row
                .try_get("token_endpoint_auth_signing_algorithm")?,
            refresh_token_time_to_live: seconds("refresh_token_time_to_live")?,
            authorization_code_time_to_live: seconds("authorization_code_time_to_live")?,
            device_code_time_to_live: seconds("device_code_time_to_live")?,
            id_token_time_to_live: seconds("id_token_time_to_live")?,
            access_token_time_to_live: seconds("access_token_time_to_live")?,
            id_token_signature_algorithm: row.try_get("id_token_signature_algorithm")?,
            access_token_format: row.try_get("access_token_format")?,
            reuse_refresh_token: row.try_get("reuse_refresh_token")?,
        })
    }

    fn oidc_po_from_row(&self, row: &PgRow) -> Result<AppOidcConfigRow, sqlx::Error> {
        Ok(AppOidcConfigRow {
            entity: Self::oidc_entity_from_row(row)?,
            app_code: row.try_get("app_code")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: parse_auth_type(
                row.try_get::<Option<String>, _>("authorization_type")?
                    .as_deref(),
            ),
            enabled: row.try_get("enabled")?,
            configured: row.try_get("configured")?,
        })
    }

    fn jwt_entity_from_row(row: &PgRow) -> Result<AppJwtConfigEntity, sqlx::Error> {
        let seconds: Option<i64> = row.try_get("id_token_time_to_live")?;
        let binding: Option<String> = row.try_get("binding_type")?;
        let subject: Option<String> = row.try_get("id_token_subject_type")?;
        Ok(AppJwtConfigEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            redirect_url: row.try_get("redirect_url")?,
            target_link_url: row.try_get("target_link_url")?,
            binding_type: binding.as_deref().and_then(JwtBindingType::from_code),
            id_token_subject_type: subject
                .as_deref()
                .and_then(JwtIdTokenSubjectType::from_code),
            id_token_time_to_live: duration_from_db(seconds),
            post_logout_redirect_uri: row.try_get("post_logout_redirect_uri")?,
        })
    }

    fn cas_entity_from_row(row: &PgRow) -> Result<AppCasConfigEntity, sqlx::Error> {
        let ticket: Option<i64> = row.try_get("ticket_time_to_live")?;
        let pgt: Option<i64> = row.try_get("pgt_time_to_live")?;
        Ok(AppCasConfigEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            service_urls: parse_vec(row.try_get("service_urls")?),
            ticket_time_to_live: duration_from_db(ticket),
            pgt_time_to_live: duration_from_db(pgt),
        })
    }

    fn form_entity_from_row(row: &PgRow) -> Result<AppFormConfigEntity, sqlx::Error> {
        let encrypt = |column: &str| -> Result<Option<FormEncryptType>, sqlx::Error> {
            let raw: Option<String> = row.try_get(column)?;
            Ok(raw.as_deref().and_then(FormEncryptType::from_code))
        };
        let submit: Option<String> = row.try_get("submit_type")?;
        let other: Option<String> = row.try_get("other_field")?;
        Ok(AppFormConfigEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            login_url: row.try_get("login_url")?,
            username_field: row.try_get("username_field")?,
            password_field: row.try_get("password_field")?,
            password_encrypt_type: encrypt("password_encrypt_type")?,
            password_encrypt_key: row.try_get("password_encrypt_key")?,
            username_encrypt_type: encrypt("username_encrypt_type")?,
            username_encrypt_key: row.try_get("username_encrypt_key")?,
            submit_type: submit.as_deref().and_then(FormSubmitType::from_code),
            other_field: other
                .filter(|text| !text.trim().is_empty() && text.trim() != "null")
                .and_then(|text| serde_json::from_str::<Vec<OtherField>>(&text).ok())
                .unwrap_or_default(),
        })
    }

    fn saml_entity_from_row(row: &PgRow) -> Result<AppSamlConfigEntity, sqlx::Error> {
        let seconds: Option<i64> = row.try_get("assertion_time_to_live")?;
        let format: Option<String> = row.try_get("name_id_format")?;
        let value_type: Option<String> = row.try_get("name_id_value_type")?;
        Ok(AppSamlConfigEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            sp_entity_id: row.try_get("sp_entity_id")?,
            acs_url: row.try_get("acs_url")?,
            name_id_format: parse_name_id_format(format.as_deref()),
            name_id_value_type: parse_name_id_value_type(value_type.as_deref()),
            assertion_time_to_live: duration_from_db(seconds),
            sign_assertion: row.try_get("sign_assertion")?,
            slo_url: row.try_get("slo_url")?,
            sp_signing_certificate: row.try_get("sp_signing_certificate")?,
            require_signed_requests: row.try_get("require_signed_requests")?,
            encrypt_assertion: row.try_get("encrypt_assertion")?,
            sp_encryption_certificate: row.try_get("sp_encryption_certificate")?,
        })
    }

    fn cert_entity_from_row(row: &PgRow) -> Result<AppCertEntity, sqlx::Error> {
        let serial: Option<String> = row.try_get("serial_")?;
        let using: Option<String> = row.try_get("using_type")?;
        let serial = serial.and_then(|text| text.parse().ok());
        Ok(AppCertEntity {
            base: base_from_row(row)?,
            app_id: row.try_get("app_id")?,
            serial,
            subject: row.try_get("subject_")?,
            issuer: row.try_get("issuer_")?,
            begin_date: row.try_get("begin_date")?,
            end_date: row.try_get("end_date")?,
            validity: row.try_get("validity_")?,
            sign_algo: row.try_get("sign_algo")?,
            key_long: row.try_get("key_long")?,
            private_key: row.try_get("private_key")?,
            public_key: row.try_get("public_key")?,
            cert: row.try_get("cert_")?,
            using_type: using.as_deref().and_then(AppCertUsingType::from_code),
        })
    }

    async fn save_oidc_config(
        &self,
        mut entity: AppOidcConfigEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_oidc_config WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let arrays = (
            encode_vec(&entity.client_auth_methods),
            encode_vec(&entity.auth_grant_types),
            encode_vec(&entity.response_types),
            encode_vec(&entity.redirect_uris),
            encode_vec(&entity.post_logout_redirect_uris),
            encode_vec(&entity.grant_scopes),
        );
        let ttl = duration_to_db;
        if exists.is_some() {
            sqlx::query(
                "UPDATE brainid_app_oidc_config SET app_id = $2, client_auth_methods = $3::json, auth_grant_types = $4::json, response_types = $5::json, redirect_uris = $6, post_logout_redirect_uris = $7, grant_scopes = $8::json, require_auth_consent = $9, require_proof_key = $10, token_endpoint_auth_signing_algorithm = $11, refresh_token_time_to_live = $12, authorization_code_time_to_live = $13, device_code_time_to_live = $14, access_token_time_to_live = $15, id_token_time_to_live = $16, id_token_signature_algorithm = $17, access_token_format = $18, reuse_refresh_token = $19, update_by = COALESCE($20, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $21 WHERE id_ = $1",
            )
            .bind(&id)
            .bind(entity.app_id.as_deref())
            .bind(&arrays.0)
            .bind(&arrays.1)
            .bind(&arrays.2)
            .bind(&arrays.3)
            .bind(&arrays.4)
            .bind(&arrays.5)
            .bind(entity.require_auth_consent)
            .bind(entity.require_proof_key)
            .bind(entity.token_endpoint_auth_signing_algorithm.as_deref())
            .bind(ttl(entity.refresh_token_time_to_live))
            .bind(ttl(entity.authorization_code_time_to_live))
            .bind(ttl(entity.device_code_time_to_live))
            .bind(ttl(entity.access_token_time_to_live))
            .bind(ttl(entity.id_token_time_to_live))
            .bind(entity.id_token_signature_algorithm.as_deref())
            .bind(entity.access_token_format.as_deref())
            .bind(entity.reuse_refresh_token)
            .bind(entity.base.update_by.as_deref())
            .bind(entity.base.remark.as_deref())
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        } else {
            sqlx::query(
                "INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, token_endpoint_auth_signing_algorithm, refresh_token_time_to_live, authorization_code_time_to_live, device_code_time_to_live, access_token_time_to_live, id_token_time_to_live, id_token_signature_algorithm, access_token_format, reuse_refresh_token, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3::json, $4::json, $5::json, $6, $7, $8::json, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, CURRENT_TIMESTAMP, $20, CURRENT_TIMESTAMP, $21, FALSE)",
            )
            .bind(&id)
            .bind(entity.app_id.as_deref())
            .bind(&arrays.0)
            .bind(&arrays.1)
            .bind(&arrays.2)
            .bind(&arrays.3)
            .bind(&arrays.4)
            .bind(&arrays.5)
            .bind(entity.require_auth_consent)
            .bind(entity.require_proof_key)
            .bind(entity.token_endpoint_auth_signing_algorithm.as_deref())
            .bind(ttl(entity.refresh_token_time_to_live))
            .bind(ttl(entity.authorization_code_time_to_live))
            .bind(ttl(entity.device_code_time_to_live))
            .bind(ttl(entity.access_token_time_to_live))
            .bind(ttl(entity.id_token_time_to_live))
            .bind(entity.id_token_signature_algorithm.as_deref())
            .bind(entity.access_token_format.as_deref())
            .bind(entity.reuse_refresh_token)
            .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
            .bind(entity.base.remark.as_deref())
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        }
        Ok(())
    }

    async fn save_jwt_config(
        &self,
        mut entity: AppJwtConfigEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_jwt_config WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let ttl = duration_to_db(entity.id_token_time_to_live);
        if exists.is_some() {
            sqlx::query("UPDATE brainid_app_jwt_config SET app_id = $2, redirect_url = $3, target_link_url = $4, binding_type = $5, id_token_subject_type = $6, id_token_time_to_live = $7, post_logout_redirect_uri = $8, update_by = COALESCE($9, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $10 WHERE id_ = $1")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.redirect_url.as_deref())
                .bind(entity.target_link_url.as_deref())
                .bind(entity.binding_type.map(|value| value.code_str()))
                .bind(entity.id_token_subject_type.map(|value| value.code_str()))
                .bind(ttl)
                .bind(entity.post_logout_redirect_uri.as_deref())
                .bind(entity.base.update_by.as_deref())
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        } else {
            sqlx::query("INSERT INTO brainid_app_jwt_config (id_, app_id, redirect_url, target_link_url, binding_type, id_token_subject_type, id_token_time_to_live, post_logout_redirect_uri, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, CURRENT_TIMESTAMP, $9, CURRENT_TIMESTAMP, $10, FALSE)")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.redirect_url.as_deref())
                .bind(entity.target_link_url.as_deref())
                .bind(entity.binding_type.map(|value| value.code_str()))
                .bind(entity.id_token_subject_type.map(|value| value.code_str()))
                .bind(ttl)
                .bind(entity.post_logout_redirect_uri.as_deref())
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }

    async fn save_cas_config(
        &self,
        mut entity: AppCasConfigEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_cas_config WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let urls = encode_vec(&entity.service_urls);
        let ticket = duration_to_db(entity.ticket_time_to_live);
        let pgt = duration_to_db(entity.pgt_time_to_live);
        if exists.is_some() {
            sqlx::query("UPDATE brainid_app_cas_config SET app_id = $2, service_urls = $3::json, ticket_time_to_live = $4, pgt_time_to_live = $5, update_by = COALESCE($6, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $7 WHERE id_ = $1")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(&urls)
                .bind(ticket)
                .bind(pgt)
                .bind(entity.base.update_by.as_deref())
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        } else {
            sqlx::query("INSERT INTO brainid_app_cas_config (id_, app_id, service_urls, ticket_time_to_live, pgt_time_to_live, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3::json, $4, $5, $6, CURRENT_TIMESTAMP, $6, CURRENT_TIMESTAMP, $7, FALSE)")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(&urls)
                .bind(ticket)
                .bind(pgt)
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }

    async fn save_form_config(
        &self,
        mut entity: AppFormConfigEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_form_config WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let other = serde_json::to_string(&entity.other_field).unwrap_or_else(|_| "[]".to_string());
        if exists.is_some() {
            sqlx::query("UPDATE brainid_app_form_config SET app_id = $2, login_url = $3, username_field = $4, password_field = $5, password_encrypt_type = $6, password_encrypt_key = $7, username_encrypt_type = $8, username_encrypt_key = $9, submit_type = $10, other_field = $11::json, update_by = COALESCE($12, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $13 WHERE id_ = $1")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.login_url.as_deref())
                .bind(entity.username_field.as_deref())
                .bind(entity.password_field.as_deref())
                .bind(entity.password_encrypt_type.map(|value| value.code_str()))
                .bind(entity.password_encrypt_key.as_deref())
                .bind(entity.username_encrypt_type.map(|value| value.code_str()))
                .bind(entity.username_encrypt_key.as_deref())
                .bind(entity.submit_type.map(|value| value.code_str()))
                .bind(&other)
                .bind(entity.base.update_by.as_deref())
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        } else {
            sqlx::query("INSERT INTO brainid_app_form_config (id_, app_id, login_url, username_field, password_field, password_encrypt_type, password_encrypt_key, username_encrypt_type, username_encrypt_key, submit_type, other_field, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11::json, $12, CURRENT_TIMESTAMP, $12, CURRENT_TIMESTAMP, $13, FALSE)")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.login_url.as_deref())
                .bind(entity.username_field.as_deref())
                .bind(entity.password_field.as_deref())
                .bind(entity.password_encrypt_type.map(|value| value.code_str()))
                .bind(entity.password_encrypt_key.as_deref())
                .bind(entity.username_encrypt_type.map(|value| value.code_str()))
                .bind(entity.username_encrypt_key.as_deref())
                .bind(entity.submit_type.map(|value| value.code_str()))
                .bind(&other)
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }

    async fn save_saml_config(
        &self,
        mut entity: AppSamlConfigEntity,
    ) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_saml_config WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let ttl = duration_to_db(entity.assertion_time_to_live);
        if exists.is_some() {
            sqlx::query("UPDATE brainid_app_saml_config SET app_id = $2, sp_entity_id = $3, acs_url = $4, name_id_format = $5, name_id_value_type = $6, assertion_time_to_live = $7, sign_assertion = $8, slo_url = $9, sp_signing_certificate = $10, require_signed_requests = $11, encrypt_assertion = $12, sp_encryption_certificate = $13, update_by = COALESCE($14, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $15 WHERE id_ = $1")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.sp_entity_id.as_deref())
                .bind(entity.acs_url.as_deref())
                .bind(entity.name_id_format.map(|value| value.code_str()))
                .bind(entity.name_id_value_type.map(|value| value.code_str()))
                .bind(ttl)
                .bind(entity.sign_assertion)
                .bind(entity.slo_url.as_deref())
                .bind(entity.sp_signing_certificate.as_deref())
                .bind(entity.require_signed_requests)
                .bind(entity.encrypt_assertion)
                .bind(entity.sp_encryption_certificate.as_deref())
                .bind(entity.base.update_by.as_deref())
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        } else {
            sqlx::query("INSERT INTO brainid_app_saml_config (id_, app_id, sp_entity_id, acs_url, name_id_format, name_id_value_type, assertion_time_to_live, sign_assertion, slo_url, sp_signing_certificate, require_signed_requests, encrypt_assertion, sp_encryption_certificate, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, CURRENT_TIMESTAMP, $14, CURRENT_TIMESTAMP, $15, FALSE)")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(entity.sp_entity_id.as_deref())
                .bind(entity.acs_url.as_deref())
                .bind(entity.name_id_format.map(|value| value.code_str()))
                .bind(entity.name_id_value_type.map(|value| value.code_str()))
                .bind(ttl)
                .bind(entity.sign_assertion)
                .bind(entity.slo_url.as_deref())
                .bind(entity.sp_signing_certificate.as_deref())
                .bind(entity.require_signed_requests)
                .bind(entity.encrypt_assertion)
                .bind(entity.sp_encryption_certificate.as_deref())
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }
}

#[async_trait]
impl AppRepository for SqlxApplicationRepository {
    async fn save(&self, entity: AppEntity) -> Result<AppEntity, BrainIdException> {
        self.save_app_row(entity).await
    }

    async fn find_by_id(&self, app_id: &str) -> Result<Option<AppEntity>, BrainIdException> {
        self.load_app(app_id).await
    }

    async fn find_by_code(&self, app_code: &str) -> Result<Option<AppEntity>, BrainIdException> {
        let sql = format!(
            "SELECT {APP_COLUMNS} FROM brainid_app WHERE code_ = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1"
        );
        let row = sqlx::query(&sql)
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let entity = row
            .as_ref()
            .map(app_entity_from_row)
            .transpose()
            .map_err(db_error)?;
        match entity {
            Some(mut entity) => {
                entity.client_secret = self
                    .reveal_client_secret(entity.client_secret.take())
                    .await?;
                Ok(Some(entity))
            }
            None => Ok(None),
        }
    }

    async fn delete_by_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app SET is_deleted = TRUE WHERE id_ = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppAccountRepository for SqlxApplicationRepository {
    async fn find_by_app_id_and_user_id_and_defaulted_is_true(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, BrainIdException> {
        let row = sqlx::query("SELECT * FROM brainid_app_account WHERE app_id = $1 AND user_id = $2 AND default_ = TRUE AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .bind(user_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        match row {
            Some(row) => Self::app_account_entity_from_row(&row)
                .map(Some)
                .map_err(db_error),
            None => Ok(None),
        }
    }

    async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_account SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppGroupAssociationRepository for SqlxApplicationRepository {
    async fn save_all(
        &self,
        entities: Vec<AppGroupAssociationEntity>,
    ) -> Result<(), BrainIdException> {
        for entity in entities {
            let Some(app_id) = entity.app.as_ref().and_then(|app| app.base.id.clone()) else {
                continue;
            };
            sqlx::query("INSERT INTO brainid_app_group_association (id_, group_id, app_id, create_by, update_by, remark_, is_deleted, create_time, update_time) VALUES ($1, $2, $3, $4, $4, $5, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
                .bind(entity.base.id.clone().unwrap_or_else(|| Uuid::new_v4().to_string()))
                .bind(entity.group_id.as_deref())
                .bind(&app_id)
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }
}

#[async_trait]
impl AppAccessPolicyRepository for SqlxApplicationRepository {
    async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_access_policy SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppCertRepository for SqlxApplicationRepository {
    async fn save(&self, mut entity: AppCertEntity) -> Result<(), BrainIdException> {
        let id = entity
            .base
            .id
            .clone()
            .unwrap_or_else(|| Uuid::new_v4().to_string());
        entity.base.id = Some(id.clone());
        let private_key = self
            .encrypt_cert_private_key(entity.private_key.take())
            .await?;
        let exists: Option<i32> =
            sqlx::query_scalar("SELECT 1 FROM brainid_app_cert WHERE id_ = $1")
                .bind(&id)
                .fetch_optional(&self.pool)
                .await
                .map_err(db_error)?;
        let serial = entity.serial.as_ref().map(|value| value.to_string());
        let using_type = entity.using_type.map(|value| value.code_str().to_string());
        if exists.is_some() {
            sqlx::query("UPDATE brainid_app_cert SET app_id = $2, serial_ = $3, subject_ = $4, issuer_ = $5, begin_date = $6, end_date = $7, validity_ = $8, sign_algo = $9, key_long = $10, private_key = $11, public_key = $12, cert_ = $13, using_type = $14, update_by = COALESCE($15, update_by), update_time = CURRENT_TIMESTAMP, remark_ = $16 WHERE id_ = $1")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(serial.as_deref())
                .bind(entity.subject.as_deref())
                .bind(entity.issuer.as_deref())
                .bind(entity.begin_date)
                .bind(entity.end_date)
                .bind(entity.validity)
                .bind(entity.sign_algo.as_deref())
                .bind(entity.key_long)
                .bind(private_key.as_deref())
                .bind(entity.public_key.as_deref())
                .bind(entity.cert.as_deref())
                .bind(using_type.as_deref())
                .bind(entity.base.update_by.as_deref())
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        } else {
            sqlx::query("INSERT INTO brainid_app_cert (id_, app_id, serial_, subject_, issuer_, begin_date, end_date, validity_, sign_algo, key_long, private_key, public_key, cert_, using_type, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, CURRENT_TIMESTAMP, $15, CURRENT_TIMESTAMP, $16, FALSE)")
                .bind(&id)
                .bind(entity.app_id.as_deref())
                .bind(serial.as_deref())
                .bind(entity.subject.as_deref())
                .bind(entity.issuer.as_deref())
                .bind(entity.begin_date)
                .bind(entity.end_date)
                .bind(entity.validity)
                .bind(entity.sign_algo.as_deref())
                .bind(entity.key_long)
                .bind(private_key.as_deref())
                .bind(entity.public_key.as_deref())
                .bind(entity.cert.as_deref())
                .bind(using_type.as_deref())
                .bind(entity.base.create_by.as_deref().unwrap_or(SYSTEM))
                .bind(entity.base.remark.as_deref())
                .execute(&self.pool)
                .await
                .map_err(db_error)?;
        }
        Ok(())
    }

    async fn find_by_app_id_and_using_type(
        &self,
        app_id: &str,
        using_type: AppCertUsingType,
    ) -> Result<Option<AppCertEntity>, BrainIdException> {
        let row = sqlx::query("SELECT * FROM brainid_app_cert WHERE app_id = $1 AND using_type = $2 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY create_time DESC NULLS LAST LIMIT 1")
            .bind(app_id)
            .bind(using_type.code_str())
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        let entity = row
            .as_ref()
            .map(Self::cert_entity_from_row)
            .transpose()
            .map_err(db_error)?;
        match entity {
            Some(mut entity) => {
                entity.private_key = self
                    .decrypt_cert_private_key(entity.private_key.take())
                    .await?;
                Ok(Some(entity))
            }
            None => Ok(None),
        }
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_cert SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppCasConfigRepository for SqlxApplicationRepository {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppCasConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT cc.*, cc.service_urls::text AS service_urls, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_cas_config cc INNER JOIN brainid_app a ON a.id_ = cc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (cc.is_deleted IS NULL OR cc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.cas_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppCasConfigEntity>, BrainIdException> {
        let row = sqlx::query("SELECT cc.*, cc.service_urls::text AS service_urls FROM brainid_app_cas_config cc WHERE cc.app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.as_ref()
            .map(Self::cas_entity_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppCasConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT cc.*, cc.service_urls::text AS service_urls, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_cas_config cc INNER JOIN brainid_app a ON a.id_ = cc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE cc.app_id = $1 AND (cc.is_deleted IS NULL OR cc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.cas_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn save(&self, entity: AppCasConfigEntity) -> Result<(), BrainIdException> {
        self.save_cas_config(entity).await
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_cas_config SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

impl SqlxApplicationRepository {
    fn cas_po_from_row(&self, row: &PgRow) -> Result<AppCasConfigRow, sqlx::Error> {
        Ok(AppCasConfigRow {
            entity: Self::cas_entity_from_row(row)?,
            app_code: row.try_get("app_code")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: parse_auth_type(
                row.try_get::<Option<String>, _>("authorization_type")?
                    .as_deref(),
            ),
            enabled: row.try_get("enabled")?,
            configured: row.try_get("configured")?,
        })
    }

    fn form_po_from_row(&self, row: &PgRow) -> Result<AppFormConfigRow, sqlx::Error> {
        Ok(AppFormConfigRow {
            entity: Self::form_entity_from_row(row)?,
            app_code: row.try_get("app_code")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: parse_auth_type(
                row.try_get::<Option<String>, _>("authorization_type")?
                    .as_deref(),
            ),
            enabled: row.try_get("enabled")?,
            configured: row.try_get("configured")?,
        })
    }

    fn jwt_po_from_row(&self, row: &PgRow) -> Result<AppJwtConfigRow, sqlx::Error> {
        Ok(AppJwtConfigRow {
            entity: Self::jwt_entity_from_row(row)?,
            app_code: row.try_get("app_code")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: parse_auth_type(
                row.try_get::<Option<String>, _>("authorization_type")?
                    .as_deref(),
            ),
            enabled: row.try_get("enabled")?,
            configured: row.try_get("configured")?,
        })
    }

    fn saml_po_from_row(&self, row: &PgRow) -> Result<AppSamlConfigRow, sqlx::Error> {
        Ok(AppSamlConfigRow {
            entity: Self::saml_entity_from_row(row)?,
            app_code: row.try_get("app_code")?,
            app_name: row.try_get("app_name")?,
            app_template: row.try_get("app_template")?,
            client_id: row.try_get("client_id")?,
            client_secret: row.try_get("client_secret")?,
            init_login_url: row.try_get("init_login_url")?,
            authorization_type: parse_auth_type(
                row.try_get::<Option<String>, _>("authorization_type")?
                    .as_deref(),
            ),
            enabled: row.try_get("enabled")?,
            configured: row.try_get("configured")?,
        })
    }
}

#[async_trait]
impl AppFormConfigRepository for SqlxApplicationRepository {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppFormConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT fc.*, fc.other_field::text AS other_field, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_form_config fc INNER JOIN brainid_app a ON a.id_ = fc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (fc.is_deleted IS NULL OR fc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.form_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppFormConfigEntity>, BrainIdException> {
        let row = sqlx::query("SELECT fc.*, fc.other_field::text AS other_field FROM brainid_app_form_config fc WHERE fc.app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.as_ref()
            .map(Self::form_entity_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppFormConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT fc.*, fc.other_field::text AS other_field, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_form_config fc INNER JOIN brainid_app a ON a.id_ = fc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE fc.app_id = $1 AND (fc.is_deleted IS NULL OR fc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.form_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn save(&self, entity: AppFormConfigEntity) -> Result<(), BrainIdException> {
        self.save_form_config(entity).await
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_form_config SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppJwtConfigRepository for SqlxApplicationRepository {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppJwtConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT jc.*, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_jwt_config jc INNER JOIN brainid_app a ON a.id_ = jc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (jc.is_deleted IS NULL OR jc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.jwt_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppJwtConfigEntity>, BrainIdException> {
        let row = sqlx::query("SELECT * FROM brainid_app_jwt_config WHERE app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.as_ref()
            .map(Self::jwt_entity_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppJwtConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT jc.*, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_jwt_config jc INNER JOIN brainid_app a ON a.id_ = jc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE jc.app_id = $1 AND (jc.is_deleted IS NULL OR jc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.jwt_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn save(&self, entity: AppJwtConfigEntity) -> Result<(), BrainIdException> {
        self.save_jwt_config(entity).await
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_jwt_config SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppOidcConfigRepository for SqlxApplicationRepository {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppOidcConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT oc.*, oc.client_auth_methods::text AS client_auth_methods, oc.auth_grant_types::text AS auth_grant_types, oc.response_types::text AS response_types, oc.redirect_uris::text AS redirect_uris, oc.post_logout_redirect_uris::text AS post_logout_redirect_uris, oc.grant_scopes::text AS grant_scopes, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_oidc_config oc INNER JOIN brainid_app a ON a.id_ = oc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.oidc_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppOidcConfigEntity>, BrainIdException> {
        let row = sqlx::query("SELECT oc.*, oc.client_auth_methods::text AS client_auth_methods, oc.auth_grant_types::text AS auth_grant_types, oc.response_types::text AS response_types, oc.redirect_uris::text AS redirect_uris, oc.post_logout_redirect_uris::text AS post_logout_redirect_uris, oc.grant_scopes::text AS grant_scopes FROM brainid_app_oidc_config oc WHERE oc.app_id = $1 AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.as_ref()
            .map(Self::oidc_entity_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppOidcConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT oc.*, oc.client_auth_methods::text AS client_auth_methods, oc.auth_grant_types::text AS auth_grant_types, oc.response_types::text AS response_types, oc.redirect_uris::text AS redirect_uris, oc.post_logout_redirect_uris::text AS post_logout_redirect_uris, oc.grant_scopes::text AS grant_scopes, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_oidc_config oc INNER JOIN brainid_app a ON a.id_ = oc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE oc.app_id = $1 AND (oc.is_deleted IS NULL OR oc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.oidc_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn save(&self, entity: AppOidcConfigEntity) -> Result<(), BrainIdException> {
        self.save_oidc_config(entity).await
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_oidc_config SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

#[async_trait]
impl AppSamlConfigRepository for SqlxApplicationRepository {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppSamlConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT sc.*, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_saml_config sc INNER JOIN brainid_app a ON a.id_ = sc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE a.code_ = $1 AND (sc.is_deleted IS NULL OR sc.is_deleted = FALSE) LIMIT 1")
            .bind(app_code)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.saml_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppSamlConfigEntity>, BrainIdException> {
        let row = sqlx::query("SELECT * FROM brainid_app_saml_config WHERE app_id = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.as_ref()
            .map(Self::saml_entity_from_row)
            .transpose()
            .map_err(db_error)
    }

    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppSamlConfigRow>, BrainIdException> {
        let row = sqlx::query("SELECT sc.*, a.code_ AS app_code, a.name_ AS app_name, a.template_ AS app_template, a.client_id, a.client_secret, a.init_login_url, a.authorization_type, a.is_enabled AS enabled, a.is_configured AS configured FROM brainid_app_saml_config sc INNER JOIN brainid_app a ON a.id_ = sc.app_id AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) WHERE sc.app_id = $1 AND (sc.is_deleted IS NULL OR sc.is_deleted = FALSE) LIMIT 1")
            .bind(app_id)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?;
        row.map(|row| self.saml_po_from_row(&row))
            .transpose()
            .map_err(db_error)
    }

    async fn save(&self, entity: AppSamlConfigEntity) -> Result<(), BrainIdException> {
        self.save_saml_config(entity).await
    }

    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException> {
        sqlx::query("UPDATE brainid_app_saml_config SET is_deleted = TRUE WHERE app_id = $1")
            .bind(app_id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}

pub fn build_application_loader(
    pool: &PgPool,
    auth_public_base_url: &str,
    uc_public_base_url: &str,
) -> ApplicationServiceLoader {
    let repo = Arc::new(SqlxApplicationRepository::new(pool.clone()));
    let apps: Arc<dyn AppRepository> = repo.clone();
    let accounts: Arc<dyn AppAccountRepository> = repo.clone();
    let groups: Arc<dyn AppGroupAssociationRepository> = repo.clone();
    let policies: Arc<dyn AppAccessPolicyRepository> = repo.clone();
    let certs: Arc<dyn AppCertRepository> = repo.clone();
    let cas: Arc<dyn AppCasConfigRepository> = repo.clone();
    let form: Arc<dyn AppFormConfigRepository> = repo.clone();
    let jwt: Arc<dyn AppJwtConfigRepository> = repo.clone();
    let oidc: Arc<dyn AppOidcConfigRepository> = repo.clone();
    let saml: Arc<dyn AppSamlConfigRepository> = repo;
    let services: Vec<Arc<dyn ApplicationService>> = vec![
        Arc::new(CasStandardApplicationService::new(
            cas,
            accounts.clone(),
            groups.clone(),
            apps.clone(),
            policies.clone(),
            uc_public_base_url,
        )),
        Arc::new(FormStandardApplicationService::new(
            accounts.clone(),
            groups.clone(),
            form,
            apps.clone(),
            policies.clone(),
            uc_public_base_url,
        )),
        Arc::new(JwtStandardApplicationService::new(
            jwt,
            groups.clone(),
            certs.clone(),
            apps.clone(),
            accounts.clone(),
            policies.clone(),
            uc_public_base_url,
        )),
        Arc::new(OidcStandardApplicationService::new(
            certs.clone(),
            groups.clone(),
            accounts.clone(),
            policies.clone(),
            apps.clone(),
            oidc,
            auth_public_base_url,
        )),
        Arc::new(SamlStandardApplicationService::new(
            saml,
            certs.clone(),
            groups.clone(),
            accounts.clone(),
            policies.clone(),
            apps.clone(),
            uc_public_base_url,
        )),
    ];
    ApplicationServiceLoader::new(services, apps)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_json_arrays_and_tolerates_empty_values() {
        assert_eq!(parse_vec(Some("[\"a\",\"b\"]".to_string())), vec!["a", "b"]);
        assert!(parse_vec(None).is_empty());
        assert!(parse_vec(Some("null".to_string())).is_empty());
        assert!(parse_vec(Some(String::new())).is_empty());
        assert!(parse_vec(Some("not-json".to_string())).is_empty());
    }

    #[test]
    fn parses_authorization_type_names_and_codes() {
        assert_eq!(
            parse_auth_type(Some("authorization")),
            Some(AuthorizationType::Authorization)
        );
        assert_eq!(
            parse_auth_type(Some("ALL_ACCESS")),
            Some(AuthorizationType::AllAccess)
        );
        assert_eq!(
            parse_auth_type(Some("approval")),
            Some(AuthorizationType::Approval)
        );
        assert_eq!(
            parse_auth_type(Some("APPROVAL")),
            Some(AuthorizationType::Approval)
        );
        assert_eq!(parse_auth_type(None), None);
    }

    #[test]
    fn parses_saml_name_id_values_from_codes_or_names() {
        assert_eq!(
            parse_name_id_format(Some("unspecified")),
            Some(SamlNameIdFormat::Unspecified)
        );
        assert_eq!(
            parse_name_id_format(Some("PERSISTENT")),
            Some(SamlNameIdFormat::Persistent)
        );
        assert_eq!(
            parse_name_id_format(Some("EMAIL")),
            Some(SamlNameIdFormat::Email)
        );
        assert_eq!(parse_name_id_format(None), None);
        assert_eq!(
            parse_name_id_value_type(Some("user_id")),
            Some(SamlNameIdValueType::UserId)
        );
        assert_eq!(
            parse_name_id_value_type(Some("USERNAME")),
            Some(SamlNameIdValueType::Username)
        );
        assert_eq!(parse_name_id_value_type(Some("bogus")), None);
    }

    #[test]
    fn encodes_empty_lists_as_json_arrays() {
        assert_eq!(encode_vec(&[]), "[]");
        assert_eq!(encode_vec(&["x".to_string()]), "[\"x\"]");
    }

    #[test]
    fn hibernate_duration_columns_use_nanoseconds() {
        assert_eq!(
            duration_to_db(Some(Duration::seconds(60))),
            Some(60_000_000_000)
        );
        assert_eq!(
            duration_from_db(Some(60_000_000_000)),
            Some(Duration::seconds(60))
        );
        assert_eq!(duration_from_db(None), None);
        assert_eq!(duration_to_db(None), None);
    }
}
