use brainid_communal::entity::account::row::UserRow;
use brainid_communal::entity::account::{OrganizationEntity, UserDetailEntity, UserEntity};
use brainid_communal::entity::app::AppAccountEntity;
use brainid_communal::entity::app::query::AppAccountQueryParam;
use brainid_communal::entity::app::row::AppAccountRow;
use brainid_communal::enums::UserStatus;
use brainid_support::constant::ROOT_NODE;
use brainid_support::enums::BaseEnum;
use brainid_support::repository::base::BaseEntity;
use brainid_support::repository::page::PageModel;
use brainid_support::security::userdetails::{DataOrigin, UserType};
use brainid_support::util::phone::{get_phone_area_code, get_phone_number};
use chrono::{Local, NaiveDate};
use uuid::Uuid;

use crate::api_models::app_account::{
    AppAccountCreateParam, AppAccountListResult, OapiV1AppAccountQuery,
};
use crate::api_models::organization::{
    OrganizationChildResult, OrganizationCreateParam, OrganizationResult, OrganizationUpdateParam,
};
use crate::api_models::page::{OpenApiPage, pagination};
use crate::api_models::user::{UserCreateParam, UserListResult, UserResult, UserUpdateParam};
use crate::error::{ServiceError, ServiceResult};
use crate::password::PasswordEncoder;
use crate::service::Paged;
use crate::status::OpenApiStatus;

pub const RANDOM_AVATAR: &str = "https://joeschmoe.io/api/v1/random";

pub fn has_text(value: Option<&str>) -> bool {
    value.is_some_and(|text| text.chars().any(|character| !character.is_whitespace()))
}

pub fn app_account_po_to_result(po: &AppAccountRow) -> AppAccountListResult {
    AppAccountListResult {
        id: po.entity.base.id.clone(),
        app_id: po.entity.app_id.clone(),
        app_name: po.app_name.clone(),
        app_template: po.app_template.clone(),
        app_protocol: po
            .app_protocol
            .map(|protocol| protocol.code_str().to_string()),
        app_type: po.app_type.map(|app_type| app_type.code_str().to_string()),
        user_id: po.entity.user_id.clone(),
        username: po.username.clone(),
        account: po.entity.account.clone(),
        create_time: po.entity.base.create_time,
    }
}

pub fn app_account_page_to_result(
    paged: Paged<AppAccountRow>,
    page: &PageModel,
) -> OpenApiPage<AppAccountListResult> {
    if paged.items.is_empty() {
        return OpenApiPage::empty();
    }
    let list = paged.items.iter().map(app_account_po_to_result).collect();
    OpenApiPage::of(list, pagination(paged.total, page.current, page.page_size))
}

pub fn app_account_create_param_to_entity(param: &AppAccountCreateParam) -> AppAccountEntity {
    AppAccountEntity {
        app_id: param.app_id.clone(),
        user_id: param.user_id.clone(),
        account: param.account.clone(),
        defaulted: param.defaulted,
        ..AppAccountEntity::default()
    }
}

pub fn app_account_query_to_query_param(query: &OapiV1AppAccountQuery) -> AppAccountQueryParam {
    AppAccountQueryParam {
        app_id: query.app_id.clone(),
        user_id: query.user_id.clone(),
        username: query.username.clone(),
        account: query.account.clone(),
        app_name: query.app_name.clone(),
    }
}

pub fn organization_to_child_result(entity: &OrganizationEntity) -> OrganizationChildResult {
    OrganizationChildResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        parent_id: entity.parent_id.clone(),
        display_path: entity.display_path.clone(),
        code: entity.code.clone(),
        external_id: entity.external_id.clone(),
        r#type: entity
            .r#type
            .map(|organization_type| organization_type.desc()),
        data_origin: entity.data_origin.clone(),
        order: entity.order.map(|order| order as i32),
        enabled: entity.enabled,
        leaf: entity.leaf,
    }
}

pub fn organizations_to_child_results(
    entities: &[OrganizationEntity],
) -> Vec<OrganizationChildResult> {
    entities.iter().map(organization_to_child_result).collect()
}

pub fn org_create_param_to_entity(param: &OrganizationCreateParam) -> OrganizationEntity {
    let parent_id = if has_text(param.parent_id.as_deref()) {
        param.parent_id.clone().unwrap_or_default()
    } else {
        ROOT_NODE.to_string()
    };
    let external_id = if has_text(param.external_id.as_deref()) {
        param.external_id.clone().unwrap_or_default()
    } else {
        Uuid::new_v4().to_string()
    };
    OrganizationEntity {
        base: BaseEntity {
            remark: param.desc.clone(),
            ..BaseEntity::default()
        },
        name: param.name.clone(),
        code: param.code.clone(),
        r#type: param.r#type,
        parent_id: Some(parent_id),
        external_id: Some(external_id),
        data_origin: Some(DataOrigin::Input.get_type().to_string()),
        leaf: Some(true),
        enabled: Some(param.enabled.unwrap_or(true)),
        order: Some(parse_order(param.order.as_deref())),
        custom_fields: param.custom_fields.clone(),
        ..OrganizationEntity::default()
    }
}

pub fn org_update_param_to_entity(param: &OrganizationUpdateParam) -> OrganizationEntity {
    OrganizationEntity {
        base: BaseEntity {
            id: param.id.clone(),
            remark: param.desc.clone(),
            ..BaseEntity::default()
        },
        name: param.name.clone(),
        r#type: param.r#type,
        order: Some(parse_order(param.order.as_deref())),
        enabled: param.enabled,
        custom_fields: param.custom_fields.clone(),
        ..OrganizationEntity::default()
    }
}

pub fn organization_to_result(entity: &OrganizationEntity) -> OrganizationResult {
    OrganizationResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        display_path: entity.display_path.clone(),
        code: entity.code.clone(),
        order: entity.order.map(|order| order.to_string()),
        r#type: entity.r#type,
        remark: entity.base.remark.clone(),
        custom_fields: Some(entity.custom_fields.clone().unwrap_or_default()),
    }
}

pub fn parse_order(order: Option<&str>) -> i64 {
    if !has_text(order) {
        return 9999;
    }
    order
        .and_then(|value| value.parse::<i64>().ok())
        .unwrap_or(9999)
}

pub fn user_create_param_to_user_entity(
    param: &UserCreateParam,
    encoder: &dyn PasswordEncoder,
) -> ServiceResult<UserEntity> {
    let mut entity = UserEntity {
        base: BaseEntity {
            remark: param.remark.clone(),
            ..BaseEntity::default()
        },
        user_type: Some(UserType::user()),
        username: param.username.clone(),
        full_name: param.full_name.clone(),
        nick_name: param.nick_name.clone(),
        last_update_password_time: Some(Local::now().naive_local()),
        status: Some(UserStatus::Enabled),
        avatar: Some(RANDOM_AVATAR.to_string()),
        data_origin: Some(DataOrigin::Input.get_type().to_string()),
        expire_date: Some(param.expire_date.unwrap_or_else(|| {
            NaiveDate::from_ymd_opt(2116, 12, 31).expect("2116-12-31 is a valid date")
        })),
        auth_total: Some(0),
        password: Some(
            encoder
                .encode(param.password.as_deref().unwrap_or_default())
                .map_err(ServiceError::Internal)?,
        ),
        ..UserEntity::default()
    };
    if has_text(param.email.as_deref()) {
        entity.email = param.email.clone();
        entity.email_verified = Some(true);
    }
    if has_text(param.phone.as_deref()) {
        let phone = param.phone.as_deref().unwrap_or_default();
        entity.phone = Some(
            get_phone_number(phone)
                .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?,
        );
        entity.phone_area_code = Some(
            get_phone_area_code(phone)
                .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?,
        );
        entity.phone_verified = Some(true);
    }
    Ok(entity)
}

pub fn user_update_param_to_user_entity(param: &UserUpdateParam) -> ServiceResult<UserEntity> {
    let mut entity = UserEntity {
        base: BaseEntity {
            remark: param.remark.clone(),
            ..BaseEntity::default()
        },
        full_name: param.full_name.clone(),
        nick_name: param.nick_name.clone(),
        avatar: param.avatar.clone(),
        status: param.status,
        expire_date: param.expire_date,
        ..UserEntity::default()
    };
    if param.id.is_some() {
        entity.base.id = param.id.clone();
    }
    if has_text(param.email.as_deref()) {
        entity.email = param.email.clone();
        entity.email_verified = Some(true);
    }
    if has_text(param.phone.as_deref()) {
        let phone = param.phone.as_deref().unwrap_or_default();
        entity.phone = Some(
            get_phone_number(phone)
                .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?,
        );
        entity.phone_area_code = Some(
            get_phone_area_code(phone)
                .map_err(|_| ServiceError::from(OpenApiStatus::MobileNotValid))?,
        );
    }
    Ok(entity)
}

pub fn user_update_param_to_detail_entity(param: &UserUpdateParam) -> UserDetailEntity {
    UserDetailEntity {
        user_id: param.id.clone(),
        id_card: param.id_card.clone(),
        address: param.address.clone(),
        ..UserDetailEntity::default()
    }
}

pub fn user_create_param_to_detail_entity(_param: &UserCreateParam) -> UserDetailEntity {
    UserDetailEntity::default()
}

pub fn user_to_result(
    user: Option<&UserEntity>,
    detail: Option<&UserDetailEntity>,
) -> Option<UserResult> {
    let user = user?;
    let mut result = UserResult {
        id: user.base.id.clone(),
        username: user.username.clone(),
        data_origin: user.data_origin.clone(),
        email_verified: user.email_verified,
        phone_verified: user.phone_verified,
        expire_date: user.expire_date,
        remark: user.base.remark.clone(),
        create_time: user.base.create_time,
        external_id: user.external_id.clone(),
        update_time: user.base.update_time,
        status: user.status.map(|status| status.code_str().to_string()),
        avatar: user.avatar.clone(),
        email: user.email.clone(),
        nick_name: user.nick_name.clone(),
        last_auth_ip: user.last_auth_ip.clone(),
        last_auth_time: user.last_auth_time,
        full_name: user.full_name.clone(),
        auth_total: Some(
            user.auth_total
                .map(|value| value.to_string())
                .unwrap_or_else(|| "0".to_string()),
        ),
        custom_fields: Some(brainid_core::custom_field::parse_custom_fields(
            user.expand.as_deref(),
        )),
        ..UserResult::default()
    };
    if let Some(detail) = detail {
        result.id_card = detail.id_card.clone();
        result.address = detail.address.clone();
    }
    Some(result)
}

pub fn user_po_to_user_list_result(po: &UserRow) -> UserListResult {
    let entity = &po.entity;
    UserListResult {
        id: entity.base.id.clone(),
        username: entity.username.clone(),
        full_name: entity.full_name.clone(),
        email: entity.email.clone(),
        avatar: entity.avatar.clone(),
        status: entity.status.map(|status| status.code_str().to_string()),
        email_verified: entity.email_verified,
        phone_verified: entity.phone_verified,
        auth_total: Some(entity.auth_total.unwrap_or(0)),
        data_origin: entity.data_origin.clone(),
        last_auth_time: entity.last_auth_time,
        org_display_path: po.org_display_path.clone(),

        last_update_password_time: None,
        ..UserListResult::default()
    }
}

pub fn user_page_to_list_result(
    paged: Paged<UserRow>,
    page: &PageModel,
) -> OpenApiPage<UserListResult> {
    if paged.items.is_empty() {
        return OpenApiPage::empty();
    }
    let list = paged
        .items
        .iter()
        .map(|po| {
            let mut result = user_po_to_user_list_result(po);
            if let Some(phone) = po.entity.phone.as_deref()
                && !phone.is_empty()
            {
                let area_code = po
                    .entity
                    .phone_area_code
                    .as_deref()
                    .filter(|value| !value.is_empty())
                    .map(|value| format!("+{value}"))
                    .unwrap_or_default();
                result.phone = Some(format!("{area_code}{phone}"));
            }
            result
        })
        .collect();
    OpenApiPage::of(list, pagination(paged.total, page.current, page.page_size))
}

#[cfg(test)]
mod tests {
    use chrono::NaiveDate;

    use super::*;
    use crate::api_models::organization::OrganizationCreateParam;
    use crate::api_models::organization::OrganizationUpdateParam;
    use brainid_communal::enums::account::OrganizationType;
    use brainid_communal::enums::app::{AppProtocol, AppType};

    struct StubEncoder;

    impl PasswordEncoder for StubEncoder {
        fn encode(&self, raw: &str) -> Result<String, String> {
            Ok(format!("encoded-{raw}"))
        }
    }

    #[test]
    fn maps_app_account_entity_to_result() {
        let create_time = NaiveDate::from_ymd_opt(2026, 1, 1)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap();
        let po = AppAccountRow {
            entity: AppAccountEntity {
                base: BaseEntity {
                    id: Some("account-id".to_string()),
                    create_time: Some(create_time),
                    ..BaseEntity::default()
                },
                app_id: Some("app-id".to_string()),
                user_id: Some("user-id".to_string()),
                account: Some("account-name".to_string()),
                defaulted: Some(true),
                ..AppAccountEntity::default()
            },
            username: Some("alice".to_string()),
            app_name: Some("App".to_string()),
            app_protocol: Some(AppProtocol::Form),
            app_type: Some(AppType::Standard),
            ..AppAccountRow::default()
        };
        let result = app_account_po_to_result(&po);
        assert_eq!(result.id.as_deref(), Some("account-id"));
        assert_eq!(result.app_id.as_deref(), Some("app-id"));
        assert_eq!(result.user_id.as_deref(), Some("user-id"));
        assert_eq!(result.username.as_deref(), Some("alice"));
        assert_eq!(result.account.as_deref(), Some("account-name"));
        assert_eq!(result.app_protocol.as_deref(), Some("FORM"));
        assert_eq!(result.app_type.as_deref(), Some("standard"));
        assert_eq!(result.create_time, Some(create_time));
    }

    #[test]
    fn maps_app_account_create_param_to_entity() {
        let param = AppAccountCreateParam {
            app_id: Some("app-id".to_string()),
            user_id: Some("user-id".to_string()),
            account: Some("account-name".to_string()),
            defaulted: Some(true),
        };
        let entity = app_account_create_param_to_entity(&param);
        assert_eq!(entity.app_id.as_deref(), Some("app-id"));
        assert_eq!(entity.user_id.as_deref(), Some("user-id"));
        assert_eq!(entity.account.as_deref(), Some("account-name"));
        assert_eq!(entity.defaulted, Some(true));
    }

    #[test]
    fn maps_organization_create_param_with_defaults() {
        let param = OrganizationCreateParam {
            code: Some("engineering".to_string()),
            parent_id: None,
            name: Some("Engineering".to_string()),
            r#type: Some(OrganizationType::Department),
            external_id: None,
            area: None,
            desc: Some("note".to_string()),
            order: None,
            enabled: None,
            custom_fields: None,
        };
        let entity = org_create_param_to_entity(&param);
        assert_eq!(entity.name.as_deref(), Some("Engineering"));
        assert_eq!(entity.code.as_deref(), Some("engineering"));
        assert_eq!(entity.r#type, Some(OrganizationType::Department));
        assert_eq!(entity.parent_id.as_deref(), Some("root"));
        assert!(entity.external_id.as_deref().is_some_and(|v| !v.is_empty()));
        assert_eq!(entity.data_origin.as_deref(), Some("input"));
        assert_eq!(entity.leaf, Some(true));
        assert_eq!(entity.enabled, Some(true));
        assert_eq!(entity.order, Some(9999));
        assert_eq!(entity.base.remark.as_deref(), Some("note"));
    }

    #[test]
    fn maps_organization_create_disabled_flag_and_update_param() {
        let create = OrganizationCreateParam {
            name: Some("Disabled".to_string()),
            r#type: Some(OrganizationType::Department),
            enabled: Some(false),
            ..OrganizationCreateParam::default()
        };
        assert_eq!(org_create_param_to_entity(&create).enabled, Some(false));

        let update = OrganizationUpdateParam {
            id: Some("organization-id".to_string()),
            name: Some("Platform".to_string()),
            r#type: Some(OrganizationType::Group),
            desc: None,
            order: Some("10".to_string()),
            enabled: Some(false),
            custom_fields: None,
        };
        let entity = org_update_param_to_entity(&update);
        assert_eq!(entity.base.id.as_deref(), Some("organization-id"));
        assert_eq!(entity.name.as_deref(), Some("Platform"));
        assert_eq!(entity.r#type, Some(OrganizationType::Group));
        assert_eq!(entity.order, Some(10));
        assert_eq!(entity.enabled, Some(false));
    }

    #[test]
    fn parse_order_falls_back_to_9999() {
        assert_eq!(parse_order(None), 9999);
        assert_eq!(parse_order(Some("  ")), 9999);
        assert_eq!(parse_order(Some("abc")), 9999);
        assert_eq!(parse_order(Some("42")), 42);
    }

    #[test]
    fn maps_create_param_to_user_entity() {
        let param = UserCreateParam {
            username: Some("alice".to_string()),
            password: Some("secret".to_string()),
            email: Some("alice@example.com".to_string()),
            phone: Some("+8613800138000".to_string()),
            full_name: Some("Alice".to_string()),
            nick_name: Some("alice".to_string()),
            ..UserCreateParam::default()
        };
        let entity = user_create_param_to_user_entity(&param, &StubEncoder).unwrap();
        assert_eq!(entity.username.as_deref(), Some("alice"));
        assert_eq!(entity.user_type, Some(UserType::user()));
        assert_eq!(entity.password.as_deref(), Some("encoded-secret"));
        assert_eq!(entity.email.as_deref(), Some("alice@example.com"));
        assert_eq!(entity.phone.as_deref(), Some("13800138000"));
        assert_eq!(entity.phone_area_code.as_deref(), Some("86"));
        assert_eq!(entity.status, Some(UserStatus::Enabled));
        assert_eq!(entity.data_origin.as_deref(), Some("input"));
        assert!(
            entity
                .avatar
                .as_deref()
                .is_some_and(|v| v.starts_with("https://"))
        );
        assert_eq!(entity.email_verified, Some(true));
        assert_eq!(entity.phone_verified, Some(true));
        assert_eq!(entity.auth_total, Some(0));
        assert_eq!(entity.expire_date, NaiveDate::from_ymd_opt(2116, 12, 31));
    }

    #[test]
    fn maps_user_po_to_list_result() {
        let mut entity = UserEntity {
            username: Some("alice".to_string()),
            full_name: Some("Alice".to_string()),
            email: Some("alice@example.com".to_string()),
            phone: Some("13800138000".to_string()),
            phone_area_code: Some("86".to_string()),
            status: Some(UserStatus::Enabled),
            data_origin: Some("input".to_string()),
            auth_total: Some(3),
            last_update_password_time: Some(
                NaiveDate::from_ymd_opt(2026, 1, 1)
                    .unwrap()
                    .and_hms_opt(0, 0, 0)
                    .unwrap(),
            ),
            ..UserEntity::default()
        };
        entity.base.id = Some("user-id".to_string());
        let po = UserRow {
            entity,
            org_display_path: Some("/Root/Engineering".to_string()),
        };
        let result = user_po_to_user_list_result(&po);
        assert_eq!(result.id.as_deref(), Some("user-id"));
        assert_eq!(result.username.as_deref(), Some("alice"));
        assert_eq!(result.status.as_deref(), Some("enabled"));
        assert_eq!(result.data_origin.as_deref(), Some("input"));
        assert_eq!(result.auth_total, Some(3));
        assert_eq!(
            result.org_display_path.as_deref(),
            Some("/Root/Engineering")
        );
        assert_eq!(result.phone, None);
        assert_eq!(result.last_update_password_time, None);

        let page = PageModel::default();
        let converted = user_page_to_list_result(
            Paged {
                items: vec![po],
                total: 1,
            },
            &page,
        );
        let list = converted.list.unwrap();
        assert_eq!(list[0].phone.as_deref(), Some("+8613800138000"));
    }

    #[test]
    fn maps_user_detail_and_result() {
        let mut entity = UserEntity {
            username: Some("alice".to_string()),
            ..UserEntity::default()
        };
        entity.base.id = Some("user-1".to_string());
        let detail = UserDetailEntity {
            id_card: Some("id-card".to_string()),
            address: Some("address".to_string()),
            ..UserDetailEntity::default()
        };
        let result = user_to_result(Some(&entity), Some(&detail)).unwrap();
        assert_eq!(result.id.as_deref(), Some("user-1"));
        assert_eq!(result.id_card.as_deref(), Some("id-card"));
        assert_eq!(result.address.as_deref(), Some("address"));
        assert_eq!(result.auth_total.as_deref(), Some("0"));
        assert!(user_to_result(None, None).is_none());
    }
}
