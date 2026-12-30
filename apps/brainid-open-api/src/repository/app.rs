use async_trait::async_trait;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::enums::app::{AppProtocol, AppType, AuthorizationType};
use brainid_support::repository::base::BaseEntity;
use sqlx::{FromRow, PgPool};

use crate::authorization::AppLookup;

#[derive(Clone)]
pub struct SqlxAppRepository {
    pool: PgPool,
}

impl SqlxAppRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[derive(FromRow)]
struct AppRow {
    id_: String,
    name_: Option<String>,
    code_: Option<String>,
    client_id: Option<String>,
    client_secret: Option<String>,
    protocol_: Option<String>,
    type_: Option<String>,
    template_: Option<String>,
    icon_: Option<String>,
    init_login_url: Option<String>,
    authorization_type: Option<String>,
    is_enabled: Option<bool>,
    is_configured: Option<bool>,
    open_api_scopes: Option<String>,
    open_api_organization_ids: Option<String>,
}

fn parse_string_array(raw: Option<String>) -> Result<Vec<String>, sqlx::Error> {
    let Some(text) = raw else {
        return Ok(Vec::new());
    };
    let trimmed = text.trim();
    if trimmed.is_empty() || trimmed == "null" {
        return Ok(Vec::new());
    }
    serde_json::from_str(trimmed).map_err(|error| sqlx::Error::Decode(Box::new(error)))
}

fn parse_authorization_type(raw: Option<&str>) -> Option<AuthorizationType> {
    let raw = raw?;
    if let Some(value) = AuthorizationType::from_code(raw) {
        return Some(value);
    }
    match raw.to_ascii_uppercase().as_str() {
        "AUTHORIZATION" => Some(AuthorizationType::Authorization),
        "ALL_ACCESS" => Some(AuthorizationType::AllAccess),
        "APPROVAL" => Some(AuthorizationType::Approval),
        _ => None,
    }
}

fn row_to_app(row: AppRow) -> Result<AppEntity, sqlx::Error> {
    Ok(AppEntity {
        base: BaseEntity {
            id: Some(row.id_),
            ..BaseEntity::default()
        },
        name: row.name_,
        code: row.code_,
        client_id: row.client_id,
        client_secret: row.client_secret,
        template: row.template_,
        protocol: row.protocol_.as_deref().and_then(AppProtocol::from_code),
        r#type: row
            .type_
            .as_deref()
            .and_then(|value| AppType::from_code(value).or_else(|| AppType::from_name(value))),
        icon: row.icon_,
        init_login_url: row.init_login_url,
        authorization_type: parse_authorization_type(row.authorization_type.as_deref()),
        require_auth_consent: None,
        enabled: row.is_enabled,
        configured: row.is_configured,
        open_api_scopes: parse_string_array(row.open_api_scopes)?,
        open_api_organization_ids: parse_string_array(row.open_api_organization_ids)?,
        groups: Vec::new(),
    })
}

#[async_trait]
impl AppLookup for SqlxAppRepository {
    async fn find_by_client_id(&self, client_id: &str) -> Result<Option<AppEntity>, sqlx::Error> {
        let row: Option<AppRow> = sqlx::query_as(
            "SELECT id_, name_::text AS name_, code_::text AS code_, client_id::text AS client_id, client_secret, protocol_, type_, template_, icon_, init_login_url, authorization_type, is_enabled, is_configured, open_api_scopes, open_api_organization_ids FROM brainid_app WHERE LOWER(client_id::text) = LOWER($1::text) AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1",
        )
        .bind(client_id)
        .fetch_optional(&self.pool)
        .await?;
        row.map(row_to_app).transpose()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_json_scope_arrays_and_empty_values() {
        assert_eq!(
            parse_string_array(Some(r#"["user:read","user:write"]"#.to_string())).unwrap(),
            vec!["user:read".to_string(), "user:write".to_string()]
        );
        assert!(parse_string_array(None).unwrap().is_empty());
        assert!(
            parse_string_array(Some("null".to_string()))
                .unwrap()
                .is_empty()
        );
        assert!(parse_string_array(Some(String::new())).unwrap().is_empty());
    }

    #[test]
    fn parses_authorization_type_from_code_or_enum_name() {
        assert_eq!(
            parse_authorization_type(Some("authorization")),
            Some(AuthorizationType::Authorization)
        );
        assert_eq!(
            parse_authorization_type(Some("ALL_ACCESS")),
            Some(AuthorizationType::AllAccess)
        );
        assert_eq!(
            parse_authorization_type(Some("APPROVAL")),
            Some(AuthorizationType::Approval)
        );
        assert_eq!(
            parse_authorization_type(Some("approval")),
            Some(AuthorizationType::Approval)
        );
        assert_eq!(parse_authorization_type(None), None);
    }
}
