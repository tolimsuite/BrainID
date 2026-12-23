use brainid_support::repository::page::{Page, PageModel, Pagination};
use brainid_support::util::date::date_time_to_local_date_time;

use crate::document::{
    AuditDocument, AuditGeoLocationDocument, AuditTargetDocument, AuditUserAgentDocument,
};
use crate::endpoint::payload::AuditListResult;
use crate::entity::{GeoLocation, GeoLocationProvider, Target, UserAgent};
use crate::enums::{EventStatus, TargetType};
use crate::error::AuditError;
use crate::event::localization::AuditLocalization;
use crate::event::types::EventType;
use crate::repository::AuditUserRepository;

pub const SORT_EVENT_TIME: &str = "eventTime";

pub struct AuditDataConverter;

impl AuditDataConverter {
    pub fn search_hits_convert_to_audit_list_result(
        search: &[AuditDocument],
        total: i64,
        page: &PageModel,
        users: &dyn AuditUserRepository,
    ) -> Result<Page<AuditListResult>, AuditError> {
        let list = search
            .iter()
            .map(|document| Self::to_audit_list_result(document, users))
            .collect::<Result<Vec<_>, _>>()?;
        let pagination = Pagination::new(
            total,
            total_pages(total, page.page_size),
            page.current_index() + 1,
        );
        Ok(Page::new(list, pagination))
    }

    pub fn to_audit_list_result(
        document: &AuditDocument,
        users: &dyn AuditUserRepository,
    ) -> Result<AuditListResult, AuditError> {
        let event = document
            .event
            .as_ref()
            .ok_or_else(|| AuditError::UnknownEventType(String::new()))?;
        let event_type_code = event.event_type.clone().unwrap_or_default();
        let event_type = EventType::from_code(&event_type_code)
            .ok_or_else(|| AuditError::UnknownEventType(event_type_code.clone()))?;
        let event_status_code = event.status.clone().unwrap_or_default();
        let event_status = EventStatus::from_code(&event_status_code)
            .ok_or_else(|| AuditError::UnknownEventStatus(event_status_code.clone()))?;
        let actor_id = document.actor.as_ref().and_then(|actor| actor.id.clone());
        let actor_type = document
            .actor
            .as_ref()
            .and_then(|actor| actor.actor_type.clone());
        let username = get_username(actor_type.as_deref(), actor_id.as_deref(), users);
        Ok(AuditListResult {
            id: document.id.clone(),
            username,
            user_id: actor_id,
            user_type: actor_type,
            user_agent: to_user_agent(document.user_agent.as_ref()),
            geo_location: to_geo_location(document.geo_location.as_ref()),
            event_type: Some(AuditLocalization::event_type_name(event_type.code_str())),
            event_time: event.time.map(date_time_to_local_date_time),
            event_status: Some(event_status),
            targets: to_targets(document.targets.as_deref())?,
        })
    }
}

fn get_username(
    actor_type: Option<&str>,
    actor_id: Option<&str>,
    users: &dyn AuditUserRepository,
) -> Option<String> {
    let actor_id = actor_id.filter(|actor_id| !actor_id.trim().is_empty())?;
    match actor_type {
        Some(actor_type)
            if actor_type == brainid_support::security::userdetails::UserType::USER_TYPE =>
        {
            users
                .find_by_id(actor_id)
                .and_then(|user| user.full_name.or(user.username))
        }
        Some(actor_type)
            if actor_type == brainid_support::security::userdetails::UserType::ADMIN_TYPE =>
        {
            users.find_by_id(actor_id).and_then(|user| user.username)
        }
        _ => Some(String::new()),
    }
}

fn to_targets(targets: Option<&[AuditTargetDocument]>) -> Result<Option<Vec<Target>>, AuditError> {
    let Some(targets) = targets else {
        return Ok(None);
    };
    let mut converted = Vec::with_capacity(targets.len());
    for target in targets {
        let id = target
            .id
            .clone()
            .ok_or(AuditError::MalformedDocument("target.id"))?;
        let target_type = TargetType::parse(target.target_type.as_deref().unwrap_or_default())?;
        converted.push(Target {
            id,
            name: target.name.clone(),
            r#type: target_type,
        });
    }
    Ok(Some(converted))
}

fn to_user_agent(user_agent: Option<&AuditUserAgentDocument>) -> Option<UserAgent> {
    user_agent.map(|user_agent| UserAgent {
        device_type: user_agent.device_type.clone(),
        platform: user_agent.platform.clone(),
        platform_version: user_agent.platform_version.clone(),
        browser: user_agent.browser.clone(),
        browser_type: user_agent.browser_type.clone(),
        browser_major_version: user_agent.browser_major_version.clone(),
    })
}

fn to_geo_location(geo_location: Option<&AuditGeoLocationDocument>) -> Option<GeoLocation> {
    geo_location.map(|geo_location| GeoLocation {
        ip: geo_location.ip.clone(),
        continent_code: geo_location.continent_code.clone(),
        continent_name: geo_location.continent_name.clone(),
        country_code: geo_location.country_code.clone(),
        country_name: geo_location.country_name.clone(),
        province_code: geo_location.province_code.clone(),
        province_name: geo_location.province_name.clone(),
        city_code: geo_location.city_code.clone(),
        city_name: geo_location.city_name.clone(),
        point: geo_location.point,
        provider: geo_location
            .provider
            .as_ref()
            .map(|provider| GeoLocationProvider {
                provider: Some(provider.clone()),
                name: geo_location.provider_name.clone(),
            }),
    })
}

fn total_pages(total: i64, page_size: i32) -> i32 {
    if page_size <= 0 {
        return 0;
    }
    let page_size = i64::from(page_size);
    let total = total.max(0);
    ((total + page_size - 1) / page_size) as i32
}

#[cfg(test)]
mod tests {
    use brainid_support::repository::page::PageModel;

    use crate::document::{
        AuditActorDocument, AuditDocument, AuditEventDocument, AuditTargetDocument,
    };
    use crate::repository::{AuditUserProfile, AuditUserRepository};

    use super::AuditDataConverter;

    struct FakeUsers;

    impl AuditUserRepository for FakeUsers {
        fn find_by_id(&self, id: &str) -> Option<AuditUserProfile> {
            match id {
                "user-1" => Some(AuditUserProfile {
                    full_name: Some("Alice".to_string()),
                    username: Some("alice".to_string()),
                }),
                "admin-1" => Some(AuditUserProfile {
                    full_name: Some("Administrator".to_string()),
                    username: Some("root".to_string()),
                }),
                _ => None,
            }
        }
    }

    fn document() -> AuditDocument {
        AuditDocument {
            id: Some("audit-1".to_string()),
            actor: Some(AuditActorDocument {
                id: Some("user-1".to_string()),
                actor_type: Some("user".to_string()),
                auth_type: None,
            }),
            event: Some(AuditEventDocument {
                event_type: Some("brainid:event:login:uc".to_string()),
                status: Some("success".to_string()),
                ..AuditEventDocument::default()
            }),
            targets: Some(vec![AuditTargetDocument {
                id: Some("app-1".to_string()),
                name: Some("Application".to_string()),
                target_type: Some("application".to_string()),
            }]),
            ..AuditDocument::default()
        }
    }

    #[test]
    fn converts_document_and_resolves_usernames() {
        let result = AuditDataConverter::to_audit_list_result(&document(), &FakeUsers).unwrap();
        assert_eq!(result.id.as_deref(), Some("audit-1"));
        assert_eq!(result.user_id.as_deref(), Some("user-1"));
        assert_eq!(result.username.as_deref(), Some("Alice"));
        assert_eq!(result.user_type.as_deref(), Some("user"));
        assert_eq!(result.event_type.as_deref(), Some("登录用户中心"));
        assert_eq!(
            result.targets.as_ref().unwrap()[0].r#type.code_str(),
            "application"
        );
    }

    #[test]
    fn rejects_unknown_event_type_and_status() {
        let mut unknown_type = document();
        unknown_type.event.as_mut().unwrap().event_type = Some("bogus".to_string());
        assert_eq!(
            AuditDataConverter::to_audit_list_result(&unknown_type, &FakeUsers)
                .unwrap_err()
                .to_string(),
            "未知的审计事件类型"
        );
        let mut unknown_status = document();
        unknown_status.event.as_mut().unwrap().status = Some("bogus".to_string());
        assert_eq!(
            AuditDataConverter::to_audit_list_result(&unknown_status, &FakeUsers)
                .unwrap_err()
                .to_string(),
            "未知的审计事件状态"
        );
    }

    #[test]
    fn converts_search_hits_with_pagination() {
        let page = PageModel {
            current: 2,
            page_size: 2,
            ..PageModel::default()
        };
        let result = AuditDataConverter::search_hits_convert_to_audit_list_result(
            &[document(), document()],
            5,
            &page,
            &FakeUsers,
        )
        .unwrap();
        assert_eq!(result.list.len(), 2);
        assert_eq!(result.pagination.total, 5);
        assert_eq!(result.pagination.total_pages, 3);
        assert_eq!(result.pagination.current, 2);
    }
}
