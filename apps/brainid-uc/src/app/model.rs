use brainid_communal::constant::protocol_constants::APP_CODE_VARIABLE;
use brainid_communal::constant::protocol_constants::form_endpoint_constants::IDP_FORM_SSO_INITIATOR;
use brainid_communal::constant::protocol_constants::jwt_endpoint_constants::IDP_JWT_SSO_INITIATOR;
use brainid_communal::constant::protocol_constants::oidc_endpoint_constants::AUTHORIZATION_ENDPOINT;
use brainid_communal::entity::app::AppEntity;
use brainid_communal::entity::app::query::AppGroupQueryParam;
use brainid_communal::entity::app::row::AppGroupRow;
use brainid_communal::enums::app::{
    AppAccessRequestStatus, AppGroupType, AppProtocol, AppType, AuthorizationType,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel, Pagination};
use chrono::NaiveDateTime;
use serde::{Deserialize, Serialize};

use crate::error::ApiError;

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GetAppListQuery {
    pub name: Option<String>,
    pub group_id: Option<String>,
    pub protocol: Option<AppProtocol>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GetAppGroupListQuery {
    pub name: Option<String>,
    pub app_name: Option<String>,
    pub code: Option<String>,
    #[serde(rename = "type")]
    pub r#type: Option<AppGroupType>,
}

pub fn to_query_param(query: &GetAppGroupListQuery) -> AppGroupQueryParam {
    AppGroupQueryParam {
        name: query.name.clone(),
        app_name: query.app_name.clone(),
        code: query.code.clone(),
        r#type: query.r#type,
    }
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum AppLoginState {
    #[default]
    All,
    LoggedIn,
    NeverLoggedIn,
}

impl AppLoginState {
    pub fn from_code(code: &str) -> Option<Self> {
        match code.trim() {
            "all" => Some(Self::All),
            "logged_in" => Some(Self::LoggedIn),
            "never_logged_in" => Some(Self::NeverLoggedIn),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum AppAccessStatus {
    Authorized,
    Pending,
    Rejected,
    Apply,
}

impl AppAccessStatus {
    pub const fn code_str(self) -> &'static str {
        match self {
            Self::Authorized => "authorized",
            Self::Pending => "pending",
            Self::Rejected => "rejected",
            Self::Apply => "apply",
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AppAccessRequestSummary {
    pub id: Option<String>,
    pub status: Option<AppAccessRequestStatus>,
    pub reason: Option<String>,
    pub review_remark: Option<String>,
    pub reviewed_time: Option<NaiveDateTime>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct CatalogApp {
    pub entity: AppEntity,
    pub group_ids: Vec<String>,
    pub authorized: bool,
    pub latest_request: Option<AppAccessRequestSummary>,
    pub login_count: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct GetAppListResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub code: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub r#type: Option<AppType>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub protocol: Option<AppProtocol>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub template: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub icon: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub init_login_url: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub description: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub authorization_type: Option<AuthorizationType>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub access_status: Option<AppAccessStatus>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub request_id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub request_reason: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub review_remark: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reviewed_time: Option<NaiveDateTime>,
    pub login_count: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AppGroupListResult {
    #[serde(skip_serializing_if = "Option::is_none")]
    pub id: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub name: Option<String>,
    pub app_count: i32,
}

pub trait TemplateCatalog: Send + Sync {
    fn base64_icon(&self, template: &str) -> Option<String>;
    fn description(&self, template: &str) -> Option<String>;
}

#[derive(Debug, Clone, Copy, Default)]
pub struct EmptyTemplateCatalog;

impl TemplateCatalog for EmptyTemplateCatalog {
    fn base64_icon(&self, _template: &str) -> Option<String> {
        None
    }

    fn description(&self, _template: &str) -> Option<String> {
        None
    }
}

fn is_blank(value: Option<&str>) -> bool {
    value.is_none_or(|text| text.trim().is_empty())
}

pub fn get_idp_init_url(
    protocol: Option<AppProtocol>,
    app_code: Option<&str>,
    uc_public_base_url: &str,
) -> Option<String> {
    let path = match protocol? {
        AppProtocol::Oidc => AUTHORIZATION_ENDPOINT,
        AppProtocol::Form => IDP_FORM_SSO_INITIATOR,
        AppProtocol::Jwt => IDP_JWT_SSO_INITIATOR,
        AppProtocol::Cas | AppProtocol::Saml => return None,
    };
    let app_code = app_code?;
    let path = path.replace(APP_CODE_VARIABLE, app_code);
    Some(format!("{uc_public_base_url}{path}"))
}

pub fn to_app_list_result(
    entity: &AppEntity,
    catalog: &dyn TemplateCatalog,
    uc_public_base_url: &str,
) -> GetAppListResult {
    let generated_init_url =
        get_idp_init_url(entity.protocol, entity.code.as_deref(), uc_public_base_url);
    let init_login_url = if is_blank(entity.init_login_url.as_deref()) {
        generated_init_url
    } else {
        entity.init_login_url.clone()
    };
    let template = entity.template.as_deref().unwrap_or_default();
    let mut icon = entity.icon.clone();
    if is_blank(icon.as_deref()) {
        icon = catalog.base64_icon(template);
    }
    let mut description = entity.base.remark.clone();
    if is_blank(description.as_deref()) {
        description = catalog.description(template);
    }
    GetAppListResult {
        id: entity.base.id.clone(),
        code: entity.code.clone(),
        r#type: entity.r#type,
        protocol: entity.protocol,
        template: entity.template.clone(),
        name: entity.name.clone(),
        icon,
        init_login_url,
        description,
        authorization_type: entity.authorization_type,
        access_status: None,
        request_id: None,
        request_reason: None,
        review_remark: None,
        reviewed_time: None,
        login_count: 0,
    }
}

pub fn access_status_for(
    authorized: bool,
    authorization_type: Option<AuthorizationType>,
    latest_status: Option<AppAccessRequestStatus>,
) -> AppAccessStatus {
    if authorized {
        return AppAccessStatus::Authorized;
    }
    if authorization_type != Some(AuthorizationType::Approval) {
        return AppAccessStatus::Apply;
    }
    match latest_status {
        Some(AppAccessRequestStatus::Pending) => AppAccessStatus::Pending,
        Some(AppAccessRequestStatus::Rejected) => AppAccessStatus::Rejected,
        _ => AppAccessStatus::Apply,
    }
}

pub fn to_catalog_app_list_result(
    app: &CatalogApp,
    catalog: &dyn TemplateCatalog,
    uc_public_base_url: &str,
) -> GetAppListResult {
    let latest_status = app
        .latest_request
        .as_ref()
        .and_then(|request| request.status);
    let mut result = to_app_list_result(&app.entity, catalog, uc_public_base_url);
    result.login_count = app.login_count;
    result.access_status = Some(access_status_for(
        app.authorized,
        app.entity.authorization_type,
        latest_status,
    ));
    if let Some(request) = &app.latest_request {
        result.request_id = request.id.clone();
        result.request_reason = request.reason.clone();
        result.review_remark = request.review_remark.clone();
        result.reviewed_time = request.reviewed_time;
    }
    result
}

fn paginate_results(list: Vec<GetAppListResult>, page_model: &PageModel) -> Page<GetAppListResult> {
    let current = page_model.current_index();
    let page_size = page_model.page_size.max(1) as usize;
    let start = (current.max(0) as usize).saturating_mul(page_size);
    let end = (start + page_size).min(list.len());
    let slice = if start >= list.len() {
        Vec::new()
    } else {
        list[start..end].to_vec()
    };
    let total = list.len() as i64;
    let total_pages = list.len().div_ceil(page_size) as i32;
    Page::new(slice, Pagination::new(total, total_pages, current + 1))
}

pub fn to_app_list_page(
    entities: &[AppEntity],
    page_model: &PageModel,
    catalog: &dyn TemplateCatalog,
    uc_public_base_url: &str,
) -> Page<GetAppListResult> {
    let list: Vec<GetAppListResult> = entities
        .iter()
        .map(|entity| to_app_list_result(entity, catalog, uc_public_base_url))
        .collect();
    paginate_results(list, page_model)
}

pub fn to_catalog_app_list_page(
    apps: &[CatalogApp],
    page_model: &PageModel,
    catalog: &dyn TemplateCatalog,
    uc_public_base_url: &str,
) -> Page<GetAppListResult> {
    let list: Vec<GetAppListResult> = apps
        .iter()
        .map(|app| to_catalog_app_list_result(app, catalog, uc_public_base_url))
        .collect();
    paginate_results(list, page_model)
}

pub fn to_app_group(po: &AppGroupRow) -> Result<AppGroupListResult, ApiError> {
    let app_count = match po.app_count.as_deref() {
        None => 0,
        Some(value) => value.trim().parse::<i32>().map_err(|_| {
            ApiError::from(BrainIdException::new(Messages::get0(
                "error.uc.userdetail.operation_failed",
            )))
        })?,
    };
    Ok(AppGroupListResult {
        id: po.entity.base.id.clone(),
        name: po.entity.name.clone(),
        app_count,
    })
}

pub fn to_app_group_list(po_list: &[AppGroupRow]) -> Result<Vec<AppGroupListResult>, ApiError> {
    po_list.iter().map(to_app_group).collect()
}

#[cfg(test)]
mod tests {
    use brainid_support::repository::base::BaseEntity;

    use super::*;

    fn app(id: &str) -> AppEntity {
        AppEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            name: Some(id.to_string()),
            code: Some(id.to_string()),
            icon: Some("https://example.com/icon.png".to_string()),
            init_login_url: Some("https://example.com/login".to_string()),
            ..AppEntity::default()
        }
    }

    fn page(current: i32, page_size: i32) -> PageModel {
        PageModel {
            current,
            page_size,
            ..PageModel::default()
        }
    }

    #[test]
    fn app_list_page_beyond_data_returns_empty_list() {
        let result = to_app_list_page(
            &[app("app-1"), app("app-2")],
            &page(3, 10),
            &EmptyTemplateCatalog,
            "https://uc.example.com",
        );
        assert!(result.list.is_empty());
        assert_eq!(result.pagination.total, 2);
        assert_eq!(result.pagination.total_pages, 1);
        assert_eq!(result.pagination.current, 3);
    }

    #[test]
    fn app_list_page_returns_requested_slice_with_one_based_current() {
        let result = to_app_list_page(
            &[app("app-1"), app("app-2")],
            &page(2, 1),
            &EmptyTemplateCatalog,
            "https://uc.example.com",
        );
        assert_eq!(result.list.len(), 1);
        assert_eq!(result.list[0].id.as_deref(), Some("app-2"));
        assert_eq!(result.pagination.current, 2);
    }

    #[test]
    fn app_list_first_page_is_current_one() {
        let result = to_app_list_page(
            &[app("app-1"), app("app-2")],
            &PageModel::default(),
            &EmptyTemplateCatalog,
            "https://uc.example.com",
        );
        let ids: Vec<_> = result.list.iter().map(|item| item.id.as_deref()).collect();
        assert_eq!(ids, [Some("app-1"), Some("app-2")]);
        assert_eq!(result.pagination.current, 1);
    }

    #[test]
    fn generates_init_urls_for_hosted_protocols() {
        assert_eq!(
            get_idp_init_url(
                Some(AppProtocol::Oidc),
                Some("app"),
                "https://uc.example.com"
            )
            .as_deref(),
            Some("https://uc.example.com/connect/app/authorize")
        );
        assert_eq!(
            get_idp_init_url(
                Some(AppProtocol::Form),
                Some("app"),
                "https://uc.example.com"
            )
            .as_deref(),
            Some("https://uc.example.com/connect/app/form/initiator")
        );
        assert_eq!(
            get_idp_init_url(
                Some(AppProtocol::Jwt),
                Some("app"),
                "https://uc.example.com"
            )
            .as_deref(),
            Some("https://uc.example.com/connect/app/jwt/initiator")
        );
        assert!(
            get_idp_init_url(
                Some(AppProtocol::Cas),
                Some("app"),
                "https://uc.example.com"
            )
            .is_none()
        );
    }

    struct Catalog;

    impl TemplateCatalog for Catalog {
        fn base64_icon(&self, template: &str) -> Option<String> {
            Some(format!("icon:{template}"))
        }

        fn description(&self, template: &str) -> Option<String> {
            Some(format!("description:{template}"))
        }
    }

    #[test]
    fn converter_fills_icon_and_description_from_template_when_blank() {
        let entity = AppEntity {
            base: BaseEntity {
                id: Some("app-1".to_string()),
                ..BaseEntity::default()
            },
            name: Some("Console".to_string()),
            code: Some("console".to_string()),
            protocol: Some(AppProtocol::Oidc),
            template: Some("oidc".to_string()),
            ..AppEntity::default()
        };
        let result = to_app_list_result(&entity, &Catalog, "https://uc.example.com");
        assert_eq!(result.icon.as_deref(), Some("icon:oidc"));
        assert_eq!(result.description.as_deref(), Some("description:oidc"));
        assert_eq!(
            result.init_login_url.as_deref(),
            Some("https://uc.example.com/connect/console/authorize")
        );
    }

    #[test]
    fn converter_keeps_explicit_icon_description_and_init_url() {
        let mut entity = app("app-1");
        entity.base.remark = Some("explicit".to_string());
        let result = to_app_list_result(&entity, &Catalog, "https://uc.example.com");
        assert_eq!(result.icon.as_deref(), Some("https://example.com/icon.png"));
        assert_eq!(result.description.as_deref(), Some("explicit"));
        assert_eq!(
            result.init_login_url.as_deref(),
            Some("https://example.com/login")
        );
    }

    #[test]
    fn catalog_result_serializes_access_fields_in_camel_case() {
        let mut catalog_app = CatalogApp {
            entity: app("app-1"),
            group_ids: Vec::new(),
            authorized: false,
            latest_request: Some(AppAccessRequestSummary {
                id: Some("req-1".to_string()),
                status: Some(AppAccessRequestStatus::Pending),
                reason: Some("need access".to_string()),
                review_remark: None,
                reviewed_time: Some(
                    chrono::NaiveDate::from_ymd_opt(2026, 12, 30)
                        .unwrap()
                        .and_hms_opt(10, 0, 0)
                        .unwrap(),
                ),
            }),
            login_count: 3,
        };
        catalog_app.entity.authorization_type = Some(AuthorizationType::Approval);
        let result = to_catalog_app_list_result(
            &catalog_app,
            &EmptyTemplateCatalog,
            "https://uc.example.com",
        );
        let value = serde_json::to_value(&result).unwrap();
        assert_eq!(value["authorizationType"], "approval");
        assert_eq!(value["accessStatus"], "pending");
        assert_eq!(value["requestId"], "req-1");
        assert_eq!(value["requestReason"], "need access");
        assert!(value["reviewedTime"].is_string());
        assert_eq!(value["loginCount"], 3);
        assert!(value.get("reviewRemark").is_none());
    }

    #[test]
    fn login_state_parses_the_supported_filter_codes() {
        assert_eq!(AppLoginState::from_code("all"), Some(AppLoginState::All));
        assert_eq!(
            AppLoginState::from_code("logged_in"),
            Some(AppLoginState::LoggedIn)
        );
        assert_eq!(
            AppLoginState::from_code("never_logged_in"),
            Some(AppLoginState::NeverLoggedIn)
        );
        assert_eq!(AppLoginState::from_code("unknown"), None);
    }

    #[test]
    fn groups_map_app_count_and_query_param() {
        let query = GetAppGroupListQuery {
            name: Some("Default".to_string()),
            app_name: Some("Console".to_string()),
            code: Some("default".to_string()),
            r#type: Some(AppGroupType::Default),
        };
        let param = to_query_param(&query);
        assert_eq!(param.name.as_deref(), Some("Default"));
        assert_eq!(param.app_name.as_deref(), Some("Console"));
        assert_eq!(param.r#type, Some(AppGroupType::Default));
        let po = AppGroupRow {
            entity: brainid_communal::entity::app::AppGroupEntity {
                base: BaseEntity {
                    id: Some("group-1".to_string()),
                    ..BaseEntity::default()
                },
                name: Some("Default".to_string()),
                ..Default::default()
            },
            app_count: Some("3".to_string()),
        };
        let result = to_app_group(&po).unwrap();
        assert_eq!(result.id.as_deref(), Some("group-1"));
        assert_eq!(result.name.as_deref(), Some("Default"));
        assert_eq!(result.app_count, 3);
    }
}
