pub mod converter;

use brainid_support::repository::page::{Page, PageModel};
use brainid_support::security::userdetails::UserType;

use crate::endpoint::payload::{AuditListQuery, AuditListResult, AuditType, DictResult};
use crate::error::AuditError;
use crate::event::localization::AuditLocalization;
use crate::event::types::EventType;
use crate::search::{AuditPrincipal, AuditSearchService};

pub trait AuditService {
    fn get_audit_list(
        &self,
        query: &AuditListQuery,
        page: &PageModel,
        current_user: &AuditPrincipal,
    ) -> Result<Page<AuditListResult>, AuditError>;

    fn get_audit_dict(&self, user_type: &str) -> Vec<DictResult>;
}

pub struct AuditServiceDefault<S> {
    audit_search_service: S,
}

impl<S: AuditSearchService> AuditServiceDefault<S> {
    pub fn new(audit_search_service: S) -> Self {
        Self {
            audit_search_service,
        }
    }

    pub fn get_audit_list(
        &self,
        query: &AuditListQuery,
        page: &PageModel,
        current_user: &AuditPrincipal,
    ) -> Result<Page<AuditListResult>, AuditError> {
        query.validate()?;
        if current_user.is_user() && query.user_type.as_deref() != Some(UserType::USER_TYPE) {
            return Err(AuditError::InvalidUserType(
                query.user_type.clone().unwrap_or_default(),
            ));
        }
        self.audit_search_service
            .get_audit_list(query, page, current_user)
    }

    pub fn get_audit_dict(&self, user_type: &str) -> Vec<DictResult> {
        build_audit_dict(user_type)
    }
}

impl<S: AuditSearchService> AuditService for AuditServiceDefault<S> {
    fn get_audit_list(
        &self,
        query: &AuditListQuery,
        page: &PageModel,
        current_user: &AuditPrincipal,
    ) -> Result<Page<AuditListResult>, AuditError> {
        AuditServiceDefault::get_audit_list(self, query, page, current_user)
    }

    fn get_audit_dict(&self, user_type: &str) -> Vec<DictResult> {
        AuditServiceDefault::get_audit_dict(self, user_type)
    }
}

pub fn build_audit_dict(user_type: &str) -> Vec<DictResult> {
    let mut dictionaries: Vec<DictResult> = Vec::new();
    for event_type in EventType::ALL {
        let resource = event_type.resource();
        if dictionaries
            .iter()
            .any(|dictionary| dictionary.code == resource.code())
        {
            continue;
        }
        dictionaries.push(DictResult {
            name: AuditLocalization::resource_label(resource),
            code: resource.code().to_string(),
            types: Vec::new(),
        });
    }
    for dictionary in &mut dictionaries {
        for event_type in EventType::ALL {
            if event_type.resource().code() != dictionary.code {
                continue;
            }
            let allowed = event_type
                .user_types()
                .iter()
                .any(|kind| kind.code() == user_type);
            if !allowed {
                continue;
            }
            let code = event_type.code_str().to_string();
            if dictionary
                .types
                .iter()
                .any(|audit_type| audit_type.code == code)
            {
                continue;
            }
            dictionary.types.push(AuditType {
                name: AuditLocalization::event_type_label(*event_type),
                code,
            });
        }
    }
    dictionaries.retain(|dictionary| !dictionary.types.is_empty());
    dictionaries
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;
    use std::rc::Rc;

    use brainid_support::repository::page::{Page, PageModel, Pagination};
    use chrono::NaiveDateTime;

    use crate::document::AuditDocument;
    use crate::endpoint::payload::AuditListQuery;
    use crate::enums::AuditTimeInterval;
    use crate::error::AuditError;
    use crate::event::types::EventType;
    use crate::repository::{AuditStatisticsResult, AuthnQuantityResult};
    use crate::search::{AuditPrincipal, AuditSearchService};
    use crate::service::{AuditService, AuditServiceDefault, build_audit_dict};

    struct RecordingSearch {
        called: Rc<RefCell<bool>>,
    }

    impl AuditSearchService for RecordingSearch {
        fn get_audit_list(
            &self,
            _query: &AuditListQuery,
            _page: &PageModel,
            _current_user: &AuditPrincipal,
        ) -> Result<Page<crate::endpoint::payload::AuditListResult>, AuditError> {
            *self.called.borrow_mut() = true;
            Ok(Page::new(Vec::new(), Pagination::new(0, 0, 1)))
        }

        fn find_user_login_audits(
            &self,
            _user_id: &str,
            _page: &PageModel,
        ) -> Result<Page<AuditDocument>, AuditError> {
            Ok(Page::new(Vec::new(), Pagination::new(0, 0, 1)))
        }

        fn count_by_type_and_time(
            &self,
            _event_type: EventType,
            _start_time: NaiveDateTime,
            _end_time: NaiveDateTime,
        ) -> Result<i64, AuditError> {
            Ok(0)
        }

        fn authn_hot_provider(
            &self,
            _types: &[EventType],
            _start_time: NaiveDateTime,
            _end_time: NaiveDateTime,
        ) -> Result<Vec<AuditStatisticsResult>, AuditError> {
            Ok(Vec::new())
        }

        fn authn_quantity(
            &self,
            _types: &[EventType],
            _start_time: NaiveDateTime,
            _end_time: NaiveDateTime,
            _interval: AuditTimeInterval,
        ) -> Result<Vec<AuthnQuantityResult>, AuditError> {
            Ok(Vec::new())
        }

        fn app_visit_rank(
            &self,
            _event_type: EventType,
            _start_time: NaiveDateTime,
            _end_time: NaiveDateTime,
        ) -> Result<Vec<AuditStatisticsResult>, AuditError> {
            Ok(Vec::new())
        }

        fn authn_zone(
            &self,
            _types: &[EventType],
            _start_time: NaiveDateTime,
            _end_time: NaiveDateTime,
        ) -> Result<Vec<AuditStatisticsResult>, AuditError> {
            Ok(Vec::new())
        }
    }

    #[test]
    fn builds_audit_dictionary_groups_for_all_resources() {
        let admin_dictionaries = build_audit_dict("admin");
        let user_dictionaries = build_audit_dict("user");
        let admin_types: usize = admin_dictionaries
            .iter()
            .map(|dictionary| dictionary.types.len())
            .sum();
        let user_types: usize = user_dictionaries
            .iter()
            .map(|dictionary| dictionary.types.len())
            .sum();
        assert_eq!(admin_types + user_types, EventType::ALL.len());
        assert_eq!(user_types, 16);
        for dictionaries in [&admin_dictionaries, &user_dictionaries] {
            assert!(
                dictionaries
                    .iter()
                    .all(|dictionary| !dictionary.types.is_empty())
            );
            assert!(
                dictionaries
                    .iter()
                    .all(|dictionary| !dictionary.name.is_empty())
            );
            assert!(
                dictionaries
                    .iter()
                    .flat_map(|dictionary| dictionary.types.iter())
                    .all(|audit_type| !audit_type.name.starts_with("display."))
            );
        }
        let authentication = admin_dictionaries
            .iter()
            .find(|dictionary| dictionary.code == "brainid:event:resource:authentication")
            .unwrap();
        assert_eq!(authentication.name, "认证管理");
        assert!(
            authentication
                .types
                .iter()
                .any(|audit_type| audit_type.code == "brainid:event:login:mgt")
        );
    }

    #[test]
    fn filters_audit_dictionary_by_user_type() {
        let user_dictionaries = build_audit_dict("user");
        let user_codes: Vec<&str> = user_dictionaries
            .iter()
            .flat_map(|dictionary| {
                dictionary
                    .types
                    .iter()
                    .map(|audit_type| audit_type.code.as_str())
            })
            .collect();
        assert!(user_codes.contains(&"brainid:event:app:sso"));
        assert!(user_codes.contains(&"brainid:event:account:update_password"));
        assert!(!user_codes.contains(&"brainid:event:app:create"));
        assert!(build_audit_dict("unknown").is_empty());
    }

    #[test]
    fn rejects_user_querying_another_user_type() {
        let called = Rc::new(RefCell::new(false));
        let service = AuditServiceDefault::new(RecordingSearch {
            called: called.clone(),
        });
        let query = AuditListQuery {
            user_type: Some("admin".to_string()),
            ..AuditListQuery::default()
        };
        let user = AuditPrincipal::new("user-1", "user");
        assert_eq!(
            service
                .get_audit_list(&query, &PageModel::default(), &user)
                .unwrap_err(),
            AuditError::InvalidUserType("admin".to_string())
        );
        assert!(!*called.borrow());
        let mut allowed = query.clone();
        allowed.user_type = Some("user".to_string());
        assert!(
            service
                .get_audit_list(&allowed, &PageModel::default(), &user)
                .is_ok()
        );
        assert!(*called.borrow());
        let admin = AuditPrincipal::new("admin-1", "admin");
        assert!(
            service
                .get_audit_list(&query, &PageModel::default(), &admin)
                .is_ok()
        );
        let missing = AuditListQuery::default();
        assert_eq!(
            AuditService::get_audit_list(&service, &missing, &PageModel::default(), &admin)
                .unwrap_err(),
            AuditError::RequiredUserType
        );
    }
}
