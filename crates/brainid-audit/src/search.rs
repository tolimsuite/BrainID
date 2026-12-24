use std::sync::Mutex;
use std::sync::atomic::{AtomicBool, Ordering};

use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel};
use brainid_support::security::userdetails::UserType;
use brainid_support::util::date::local_date_time_to_utc;
use chrono::{DateTime, Local, NaiveDate, NaiveDateTime, SecondsFormat, Utc};

use crate::constant::AuditIndex;
use crate::document::{AuditDocument, AuditDocumentFields};
use crate::endpoint::payload::{AuditListQuery, AuditListResult};
use crate::enums::{AuditTimeInterval, CalendarInterval, EventStatus};
use crate::error::AuditError;
use crate::event::types::EventType;
use crate::repository::{AuditStatisticsResult, AuthnQuantityResult};

pub const STATUS_GROUP_AGGREGATION: &str = "statusGroup";
pub const STATUS_COUNT_AGGREGATION: &str = "count";
pub const PROVIDER_AGGREGATION: &str = "providers";
pub const ZONE_AGGREGATION: &str = "zones";
pub const APP_AGGREGATION: &str = "apps";

const STATUS_TERMS_SIZE: usize = 10;
const DIMENSION_TERMS_SIZE: usize = 100;
const TOP_APP_SIZE: usize = 10;

pub trait AuditIndexManager {
    fn save(&self, document: &AuditDocument, date: NaiveDate) -> Result<(), AuditError>;
}

pub trait AuditIndexOperations {
    fn put_index_template(&self, name: &str, index_pattern: &str) -> Result<bool, AuditError>;

    fn save_document(&self, document: &AuditDocument, index: &str) -> Result<(), AuditError>;
}

impl<T: AuditIndexOperations + ?Sized> AuditIndexOperations for &T {
    fn put_index_template(&self, name: &str, index_pattern: &str) -> Result<bool, AuditError> {
        (**self).put_index_template(name, index_pattern)
    }

    fn save_document(&self, document: &AuditDocument, index: &str) -> Result<(), AuditError> {
        (**self).save_document(document, index)
    }
}

pub struct TemplateAuditIndexManager<O> {
    operations: O,
    template_ready: AtomicBool,
    template_lock: Mutex<()>,
}

impl<O: AuditIndexOperations> TemplateAuditIndexManager<O> {
    pub fn new(operations: O) -> Self {
        Self {
            operations,
            template_ready: AtomicBool::new(false),
            template_lock: Mutex::new(()),
        }
    }

    fn ensure_template(&self) -> Result<(), AuditError> {
        if self.template_ready.load(Ordering::Acquire) {
            return Ok(());
        }
        let _guard = self
            .template_lock
            .lock()
            .unwrap_or_else(|poisoned| poisoned.into_inner());
        if self.template_ready.load(Ordering::Acquire) {
            return Ok(());
        }
        if !self
            .operations
            .put_index_template(AuditIndex::TEMPLATE_NAME, AuditIndex::SEARCH_PATTERN)?
        {
            return Err(AuditError::IndexTemplateCreateFailed(
                AuditIndex::TEMPLATE_NAME.to_string(),
            ));
        }
        self.template_ready.store(true, Ordering::Release);
        Ok(())
    }
}

impl<O: AuditIndexOperations> AuditIndexManager for TemplateAuditIndexManager<O> {
    fn save(&self, document: &AuditDocument, date: NaiveDate) -> Result<(), AuditError> {
        self.ensure_template()?;
        self.operations
            .save_document(document, &AuditIndex::daily_index(date))
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AuditPrincipal {
    pub id: String,
    pub user_type: String,
}

impl AuditPrincipal {
    pub fn new(id: impl Into<String>, user_type: impl Into<String>) -> Self {
        Self {
            id: id.into(),
            user_type: user_type.into(),
        }
    }

    pub fn is_admin(&self) -> bool {
        self.user_type == UserType::ADMIN_TYPE
    }

    pub fn is_user(&self) -> bool {
        self.user_type == UserType::USER_TYPE
    }
}

pub trait AuditSearchService {
    fn get_audit_list(
        &self,
        query: &AuditListQuery,
        page: &PageModel,
        current_user: &AuditPrincipal,
    ) -> Result<Page<AuditListResult>, AuditError>;

    fn find_user_login_audits(
        &self,
        user_id: &str,
        page: &PageModel,
    ) -> Result<Page<AuditDocument>, AuditError>;

    fn count_by_type_and_time(
        &self,
        event_type: EventType,
        start_time: NaiveDateTime,
        end_time: NaiveDateTime,
    ) -> Result<i64, AuditError>;

    fn authn_hot_provider(
        &self,
        types: &[EventType],
        start_time: NaiveDateTime,
        end_time: NaiveDateTime,
    ) -> Result<Vec<AuditStatisticsResult>, AuditError>;

    fn authn_quantity(
        &self,
        types: &[EventType],
        start_time: NaiveDateTime,
        end_time: NaiveDateTime,
        interval: AuditTimeInterval,
    ) -> Result<Vec<AuthnQuantityResult>, AuditError>;

    fn app_visit_rank(
        &self,
        event_type: EventType,
        start_time: NaiveDateTime,
        end_time: NaiveDateTime,
    ) -> Result<Vec<AuditStatisticsResult>, AuditError>;

    fn authn_zone(
        &self,
        types: &[EventType],
        start_time: NaiveDateTime,
        end_time: NaiveDateTime,
    ) -> Result<Vec<AuditStatisticsResult>, AuditError>;
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AuditListScope {
    Empty,
    Filter {
        actor_ids: Option<Vec<String>>,
        actor_type: Option<String>,
    },
}

pub trait AuditUserDirectory {
    fn find_ids_by_full_name_like(&self, pattern: &str) -> Vec<String>;
}

pub fn resolve_audit_list_scope(
    login_user: &AuditPrincipal,
    query: &AuditListQuery,
    users: &dyn AuditUserDirectory,
) -> AuditListScope {
    if login_user.is_admin() {
        let actor_type = query.user_type.clone();
        if let Some(username) = query
            .username
            .as_deref()
            .filter(|username| !username.trim().is_empty())
        {
            let actor_ids = users.find_ids_by_full_name_like(&format!("%{username}%"));
            if actor_ids.is_empty() {
                return AuditListScope::Empty;
            }
            return AuditListScope::Filter {
                actor_ids: Some(actor_ids),
                actor_type,
            };
        }
        if query.user_type.as_deref() == Some(UserType::ADMIN_TYPE) {
            return AuditListScope::Filter {
                actor_ids: Some(vec![login_user.id.clone()]),
                actor_type,
            };
        }
        return AuditListScope::Filter {
            actor_ids: None,
            actor_type,
        };
    }
    if login_user.is_user() {
        return AuditListScope::Filter {
            actor_ids: Some(vec![login_user.id.clone()]),
            actor_type: None,
        };
    }
    AuditListScope::Filter {
        actor_ids: None,
        actor_type: None,
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PageRequest {
    pub page: usize,
    pub size: usize,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum QueryFilter {
    Term {
        field: &'static str,
        value: String,
    },
    Terms {
        field: &'static str,
        values: Vec<String>,
    },
    DateRange {
        field: &'static str,
        gte: Option<String>,
        lte: Option<String>,
    },
}

impl QueryFilter {
    pub fn field(&self) -> &'static str {
        match self {
            Self::Term { field, .. }
            | Self::Terms { field, .. }
            | Self::DateRange { field, .. } => field,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SortDirection {
    Asc,
    Desc,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct QuerySort {
    pub field: &'static str,
    pub direction: SortDirection,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TermsAggregation {
    pub field: &'static str,
    pub size: usize,
    pub order: Option<(String, SortDirection)>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DateHistogramAggregation {
    pub field: &'static str,
    pub calendar_interval: CalendarInterval,
    pub time_zone: String,
    pub min_doc_count: u64,
    pub extended_bounds: Option<(i64, i64)>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AggregationKind {
    Terms(TermsAggregation),
    DateHistogram(DateHistogramAggregation),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AggregationPlan {
    pub name: String,
    pub kind: AggregationKind,
    pub aggregations: Vec<AggregationPlan>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AuditQuery {
    pub filters: Vec<QueryFilter>,
    pub sort: Option<QuerySort>,
    pub page: Option<PageRequest>,
    pub track_total_hits: bool,
    pub max_results: Option<usize>,
    pub aggregations: Vec<AggregationPlan>,
}

impl AuditQuery {
    pub fn aggregation(&self, name: &str) -> Option<&AggregationPlan> {
        self.aggregations
            .iter()
            .find(|aggregation| aggregation.name == name)
    }
}

pub struct AuditQueryFactory;

impl AuditQueryFactory {
    pub fn audit_list_query(
        actor_ids: Option<&[String]>,
        actor_type: Option<&str>,
        event_types: Option<&[EventType]>,
        event_status: Option<EventStatus>,
        start_event_time: Option<NaiveDateTime>,
        end_event_time: Option<NaiveDateTime>,
        page: &PageModel,
    ) -> Result<AuditQuery, AuditError> {
        let mut filters = Vec::new();
        if let Some(actor_ids) = actor_ids {
            filters.push(terms_filter(
                AuditDocumentFields::ACTOR_ID,
                actor_ids.to_vec(),
            ));
        }
        if let Some(actor_type) = actor_type {
            filters.push(term_filter(
                AuditDocumentFields::ACTOR_TYPE,
                actor_type.to_string(),
            ));
        }
        if let Some(event_types) = event_types.filter(|types| !types.is_empty()) {
            filters.push(terms_filter(
                AuditDocumentFields::EVENT_TYPE,
                event_type_terms(event_types),
            ));
        }
        if let Some(event_status) = event_status {
            filters.push(term_filter(
                AuditDocumentFields::EVENT_STATUS,
                event_status.code_str().to_string(),
            ));
        }
        add_range_filter(&mut filters, start_event_time, end_event_time)?;
        Ok(AuditQuery {
            filters,
            sort: Some(event_time_sort(page)),
            page: Some(page_request(page)?),
            track_total_hits: true,
            max_results: None,
            aggregations: Vec::new(),
        })
    }

    pub fn user_login_audit_query(
        actor_id: &str,
        page: &PageModel,
    ) -> Result<AuditQuery, AuditError> {
        let filters = vec![
            term_filter(AuditDocumentFields::ACTOR_ID, actor_id.to_string()),
            terms_filter(
                AuditDocumentFields::EVENT_TYPE,
                event_type_terms(&login_event_types()),
            ),
        ];
        Ok(AuditQuery {
            filters,
            sort: Some(event_time_sort(page)),
            page: Some(page_request(page)?),
            track_total_hits: true,
            max_results: None,
            aggregations: Vec::new(),
        })
    }

    pub fn event_count_query(
        event_type: EventType,
        start: NaiveDateTime,
        end: NaiveDateTime,
    ) -> Result<AuditQuery, AuditError> {
        let mut filters = vec![terms_filter(
            AuditDocumentFields::EVENT_TYPE,
            event_type_terms(&[event_type]),
        )];
        add_range_filter(&mut filters, Some(start), Some(end))?;
        Ok(AuditQuery {
            filters,
            sort: None,
            page: None,
            track_total_hits: false,
            max_results: None,
            aggregations: Vec::new(),
        })
    }

    pub fn authn_hot_provider_query(
        types: &[EventType],
        start: NaiveDateTime,
        end: NaiveDateTime,
    ) -> Result<AuditQuery, AuditError> {
        Ok(audit_query_with_aggregation(
            authentication_query(types, start, end)?,
            terms_aggregation(
                PROVIDER_AGGREGATION,
                AuditDocumentFields::ACTOR_AUTH_TYPE,
                DIMENSION_TERMS_SIZE,
                None,
            ),
        ))
    }

    pub fn authn_zone_query(
        types: &[EventType],
        start: NaiveDateTime,
        end: NaiveDateTime,
    ) -> Result<AuditQuery, AuditError> {
        Ok(audit_query_with_aggregation(
            authentication_query(types, start, end)?,
            terms_aggregation(
                ZONE_AGGREGATION,
                AuditDocumentFields::GEO_PROVINCE_CODE,
                DIMENSION_TERMS_SIZE,
                None,
            ),
        ))
    }

    pub fn app_visit_rank_query(
        event_type: EventType,
        start: NaiveDateTime,
        end: NaiveDateTime,
    ) -> Result<AuditQuery, AuditError> {
        let mut filters = vec![terms_filter(
            AuditDocumentFields::EVENT_TYPE,
            event_type_terms(&[event_type]),
        )];
        add_range_filter(&mut filters, Some(start), Some(end))?;
        Ok(audit_query_with_aggregation(
            filters,
            terms_aggregation(
                APP_AGGREGATION,
                AuditDocumentFields::TARGET_ID,
                TOP_APP_SIZE,
                Some(("_count".to_string(), SortDirection::Desc)),
            ),
        ))
    }

    pub fn authn_quantity_query(
        types: &[EventType],
        start: NaiveDateTime,
        end: NaiveDateTime,
        interval: AuditTimeInterval,
    ) -> Result<AuditQuery, AuditError> {
        let extended_bounds = (
            to_instant(start)?.timestamp_millis(),
            to_instant(end)?.timestamp_millis(),
        );
        let count = AggregationPlan {
            name: STATUS_COUNT_AGGREGATION.to_string(),
            kind: AggregationKind::DateHistogram(DateHistogramAggregation {
                field: AuditDocumentFields::EVENT_TIME,
                calendar_interval: interval.calendar_interval(),
                time_zone: local_time_zone(),
                min_doc_count: 0,
                extended_bounds: Some(extended_bounds),
            }),
            aggregations: Vec::new(),
        };
        let status_group = AggregationPlan {
            name: STATUS_GROUP_AGGREGATION.to_string(),
            kind: AggregationKind::Terms(TermsAggregation {
                field: AuditDocumentFields::EVENT_STATUS,
                size: STATUS_TERMS_SIZE,
                order: None,
            }),
            aggregations: vec![count],
        };
        Ok(AuditQuery {
            filters: authentication_query(types, start, end)?,
            sort: None,
            page: None,
            track_total_hits: false,
            max_results: Some(0),
            aggregations: vec![status_group],
        })
    }
}

fn audit_query_with_aggregation(
    filters: Vec<QueryFilter>,
    aggregation: AggregationPlan,
) -> AuditQuery {
    AuditQuery {
        filters,
        sort: None,
        page: None,
        track_total_hits: false,
        max_results: Some(0),
        aggregations: vec![aggregation],
    }
}

fn terms_aggregation(
    name: &str,
    field: &'static str,
    size: usize,
    order: Option<(String, SortDirection)>,
) -> AggregationPlan {
    AggregationPlan {
        name: name.to_string(),
        kind: AggregationKind::Terms(TermsAggregation { field, size, order }),
        aggregations: Vec::new(),
    }
}

fn authentication_query(
    types: &[EventType],
    start: NaiveDateTime,
    end: NaiveDateTime,
) -> Result<Vec<QueryFilter>, AuditError> {
    let mut filters = vec![terms_filter(
        AuditDocumentFields::EVENT_TYPE,
        event_type_terms(types),
    )];
    add_range_filter(&mut filters, Some(start), Some(end))?;
    Ok(filters)
}

fn term_filter(field: &'static str, value: String) -> QueryFilter {
    QueryFilter::Term { field, value }
}

fn terms_filter(field: &'static str, values: Vec<String>) -> QueryFilter {
    QueryFilter::Terms { field, values }
}

fn add_range_filter(
    filters: &mut Vec<QueryFilter>,
    start: Option<NaiveDateTime>,
    end: Option<NaiveDateTime>,
) -> Result<(), AuditError> {
    // Legacy `AuditQueryFactory.addRangeFilter` only adds a filter when both
    // bounds are present. A reversed range is still sent to Elasticsearch and
    // naturally matches no documents instead of being rejected.
    let (Some(start), Some(end)) = (start, end) else {
        return Ok(());
    };
    filters.push(QueryFilter::DateRange {
        field: AuditDocumentFields::EVENT_TIME,
        gte: Some(to_instant(start)?.to_rfc3339_opts(SecondsFormat::AutoSi, true)),
        lte: Some(to_instant(end)?.to_rfc3339_opts(SecondsFormat::AutoSi, true)),
    });
    Ok(())
}

fn event_time_sort(page: &PageModel) -> QuerySort {
    let ascending = page
        .sorts
        .iter()
        .any(|sort| sort.sorter.as_deref() == Some("eventTime") && sort.asc);
    QuerySort {
        field: AuditDocumentFields::EVENT_TIME,
        direction: if ascending {
            SortDirection::Asc
        } else {
            SortDirection::Desc
        },
    }
}

fn page_request(page: &PageModel) -> Result<PageRequest, AuditError> {
    let current = page.current_index();
    if current < 0 {
        return Err(AuditError::Dependency(Messages::get0(
            "validation.support.page.current.range",
        )));
    }
    if page.page_size <= 0 {
        return Err(AuditError::Dependency(Messages::get0(
            "validation.support.page.size.range",
        )));
    }
    Ok(PageRequest {
        page: current as usize,
        size: page.page_size as usize,
    })
}

fn to_instant(time: NaiveDateTime) -> Result<DateTime<Utc>, AuditError> {
    local_date_time_to_utc(time).map_err(|error| AuditError::Dependency(error.to_string()))
}

fn local_time_zone() -> String {
    brainid_support::config::var("TZ")
        .ok()
        .filter(|time_zone| !time_zone.is_empty())
        .unwrap_or_else(|| Local::now().offset().to_string())
}

fn login_event_types() -> [EventType; 3] {
    [EventType::LoginUc, EventType::AppSso, EventType::LoginMgt]
}

fn event_type_terms(types: &[EventType]) -> Vec<String> {
    let mut values = Vec::new();
    for event_type in types {
        values.push(event_type.code_str().to_string());
        values.extend(
            event_type
                .legacy_codes()
                .iter()
                .map(|code| (*code).to_string()),
        );
    }
    values
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;

    use brainid_support::repository::page::{PageModel, Sort};

    use super::*;

    fn start() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 12, 1)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap()
    }

    fn end() -> NaiveDateTime {
        NaiveDate::from_ymd_opt(2026, 12, 9)
            .unwrap()
            .and_hms_opt(23, 59, 0)
            .unwrap()
    }

    #[test]
    fn builds_audit_list_query_with_filters_and_default_sort() {
        let page = PageModel::default();
        let query = AuditQueryFactory::audit_list_query(
            Some(&["user-1".to_string()]),
            Some("user"),
            Some(&[EventType::LoginUc]),
            Some(EventStatus::Success),
            Some(start()),
            Some(end()),
            &page,
        )
        .unwrap();
        let fields: Vec<&str> = query.filters.iter().map(QueryFilter::field).collect();
        assert_eq!(
            fields,
            vec![
                AuditDocumentFields::ACTOR_ID,
                AuditDocumentFields::ACTOR_TYPE,
                AuditDocumentFields::EVENT_TYPE,
                AuditDocumentFields::EVENT_STATUS,
                AuditDocumentFields::EVENT_TIME,
            ]
        );
        assert_eq!(
            query.filters[0],
            QueryFilter::Terms {
                field: AuditDocumentFields::ACTOR_ID,
                values: vec!["user-1".to_string()],
            }
        );
        assert_eq!(
            query.filters[1],
            QueryFilter::Term {
                field: AuditDocumentFields::ACTOR_TYPE,
                value: "user".to_string(),
            }
        );
        assert!(matches!(
            &query.filters[2],
            QueryFilter::Terms { values, .. }
                if values.contains(&EventType::LoginUc.code_str().to_string())
                    && values.contains(&"brainid:event:login:portal".to_string())
        ));
        assert_eq!(
            query.filters[3],
            QueryFilter::Term {
                field: AuditDocumentFields::EVENT_STATUS,
                value: EventStatus::Success.code_str().to_string(),
            }
        );
        assert!(matches!(
            &query.filters[4],
            QueryFilter::DateRange { gte: Some(gte), lte: Some(lte), .. } if gte.ends_with('Z') && lte.ends_with('Z')
        ));
        assert_eq!(query.page, Some(PageRequest { page: 0, size: 10 }));
        assert_eq!(
            query.sort,
            Some(QuerySort {
                field: AuditDocumentFields::EVENT_TIME,
                direction: SortDirection::Desc,
            })
        );
        assert!(query.track_total_hits);
    }

    #[test]
    fn builds_ascending_sort_when_requested() {
        let page = PageModel {
            sorts: vec![Sort {
                sorter: Some("eventTime".to_string()),
                asc: true,
            }],
            ..PageModel::default()
        };
        let query = AuditQueryFactory::user_login_audit_query("user-1", &page).unwrap();
        assert_eq!(query.sort.as_ref().unwrap().direction, SortDirection::Asc);
        let QueryFilter::Terms { values, .. } = &query.filters[1] else {
            panic!("login query has a terms filter");
        };
        for event_type in login_event_types() {
            assert!(values.contains(&event_type.code_str().to_string()));
        }
        assert!(values.contains(&"brainid:event:login:portal".to_string()));
        let QueryFilter::Term { field, value } = &query.filters[0] else {
            panic!("login query has a term filter");
        };
        assert_eq!(*field, AuditDocumentFields::ACTOR_ID);
        assert_eq!(value, "user-1");
    }

    #[test]
    fn audit_list_query_matches_legacy_time_range_handling() {
        let page = PageModel::default();
        let only_start =
            AuditQueryFactory::audit_list_query(None, None, None, None, Some(start()), None, &page)
                .unwrap();
        assert!(only_start.filters.is_empty());
        let only_end =
            AuditQueryFactory::audit_list_query(None, None, None, None, None, Some(end()), &page)
                .unwrap();
        assert!(only_end.filters.is_empty());
        let both = AuditQueryFactory::audit_list_query(
            None,
            None,
            None,
            None,
            Some(start()),
            Some(end()),
            &page,
        )
        .unwrap();
        assert!(matches!(
            &both.filters[0],
            QueryFilter::DateRange { gte: Some(gte), lte: Some(lte), .. }
                if gte.ends_with('Z') && lte.ends_with('Z')
        ));
        let reversed = AuditQueryFactory::audit_list_query(
            None,
            None,
            None,
            None,
            Some(end()),
            Some(start()),
            &page,
        )
        .unwrap();
        let QueryFilter::DateRange {
            gte: Some(gte),
            lte: Some(lte),
            ..
        } = &reversed.filters[0]
        else {
            panic!("reversed range keeps the date filter");
        };
        assert!(
            gte > lte,
            "reversed range is sent to Elasticsearch and matches nothing"
        );
    }

    #[test]
    fn builds_status_terms_with_date_histogram_sub_aggregation() {
        let query = AuditQueryFactory::authn_quantity_query(
            &[EventType::LoginUc, EventType::AppSso],
            start(),
            end(),
            AuditTimeInterval::Hour,
        )
        .unwrap();
        let status_group = query.aggregation(STATUS_GROUP_AGGREGATION).unwrap();
        let AggregationKind::Terms(terms) = &status_group.kind else {
            panic!("status group is a terms aggregation");
        };
        assert_eq!(terms.field, AuditDocumentFields::EVENT_STATUS);
        assert_eq!(terms.size, 10);
        let count = status_group
            .aggregations
            .iter()
            .find(|aggregation| aggregation.name == STATUS_COUNT_AGGREGATION)
            .unwrap();
        let AggregationKind::DateHistogram(histogram) = &count.kind else {
            panic!("count is a date histogram");
        };
        assert_eq!(histogram.field, AuditDocumentFields::EVENT_TIME);
        assert_eq!(histogram.calendar_interval, CalendarInterval::Hour);
        assert_eq!(histogram.min_doc_count, 0);
        assert!(histogram.extended_bounds.is_some());
        assert_eq!(query.max_results, Some(0));
    }

    struct FakeDirectory {
        ids: Vec<String>,
        last_pattern: RefCell<Option<String>>,
    }

    impl AuditUserDirectory for FakeDirectory {
        fn find_ids_by_full_name_like(&self, pattern: &str) -> Vec<String> {
            *self.last_pattern.borrow_mut() = Some(pattern.to_string());
            self.ids.clone()
        }
    }

    #[test]
    fn resolves_admin_and_user_audit_scopes() {
        let mut query = AuditListQuery {
            user_type: Some("user".to_string()),
            ..AuditListQuery::default()
        };
        let admin = AuditPrincipal::new("admin-1", "admin");
        let directory = FakeDirectory {
            ids: vec!["user-1".to_string()],
            last_pattern: RefCell::new(None),
        };
        assert_eq!(
            resolve_audit_list_scope(&admin, &query, &directory),
            AuditListScope::Filter {
                actor_ids: None,
                actor_type: Some("user".to_string()),
            }
        );
        query.username = Some("Alice".to_string());
        assert_eq!(
            resolve_audit_list_scope(&admin, &query, &directory),
            AuditListScope::Filter {
                actor_ids: Some(vec!["user-1".to_string()]),
                actor_type: Some("user".to_string()),
            }
        );
        assert_eq!(directory.last_pattern.borrow().as_deref(), Some("%Alice%"));
        let empty_directory = FakeDirectory {
            ids: Vec::new(),
            last_pattern: RefCell::new(None),
        };
        assert_eq!(
            resolve_audit_list_scope(&admin, &query, &empty_directory),
            AuditListScope::Empty
        );
        query.username = None;
        query.user_type = Some("admin".to_string());
        assert_eq!(
            resolve_audit_list_scope(&admin, &query, &directory),
            AuditListScope::Filter {
                actor_ids: Some(vec!["admin-1".to_string()]),
                actor_type: Some("admin".to_string()),
            }
        );
        let user = AuditPrincipal::new("user-1", "user");
        assert_eq!(
            resolve_audit_list_scope(&user, &query, &directory),
            AuditListScope::Filter {
                actor_ids: Some(vec!["user-1".to_string()]),
                actor_type: None,
            }
        );
    }

    #[test]
    fn builds_provider_zone_and_app_rank_aggregations() {
        let providers =
            AuditQueryFactory::authn_hot_provider_query(&[EventType::LoginUc], start(), end())
                .unwrap();
        let AggregationKind::Terms(terms) =
            &providers.aggregation(PROVIDER_AGGREGATION).unwrap().kind
        else {
            panic!("providers is a terms aggregation");
        };
        assert_eq!(terms.field, AuditDocumentFields::ACTOR_AUTH_TYPE);
        assert_eq!(terms.size, 100);
        let zones =
            AuditQueryFactory::authn_zone_query(&[EventType::LoginUc], start(), end()).unwrap();
        let AggregationKind::Terms(terms) = &zones.aggregation(ZONE_AGGREGATION).unwrap().kind
        else {
            panic!("zones is a terms aggregation");
        };
        assert_eq!(terms.field, AuditDocumentFields::GEO_PROVINCE_CODE);
        let apps =
            AuditQueryFactory::app_visit_rank_query(EventType::AppSso, start(), end()).unwrap();
        let AggregationKind::Terms(terms) = &apps.aggregation(APP_AGGREGATION).unwrap().kind else {
            panic!("apps is a terms aggregation");
        };
        assert_eq!(terms.field, AuditDocumentFields::TARGET_ID);
        assert_eq!(terms.size, 10);
        assert_eq!(terms.order.as_ref().unwrap().0, "_count");
        assert_eq!(terms.order.as_ref().unwrap().1, SortDirection::Desc);
    }

    #[derive(Default)]
    struct FakeIndexOperations {
        template_puts: RefCell<Vec<(String, String)>>,
        saved_documents: RefCell<Vec<(String, AuditDocument)>>,
        template_created: bool,
    }

    impl AuditIndexOperations for FakeIndexOperations {
        fn put_index_template(&self, name: &str, index_pattern: &str) -> Result<bool, AuditError> {
            self.template_puts
                .borrow_mut()
                .push((name.to_string(), index_pattern.to_string()));
            Ok(self.template_created)
        }

        fn save_document(&self, document: &AuditDocument, index: &str) -> Result<(), AuditError> {
            self.saved_documents
                .borrow_mut()
                .push((index.to_string(), document.clone()));
            Ok(())
        }
    }

    #[test]
    fn creates_the_index_template_once_before_saving_daily_documents() {
        let operations = FakeIndexOperations {
            template_created: true,
            ..FakeIndexOperations::default()
        };
        let manager = TemplateAuditIndexManager::new(&operations);
        let document = AuditDocument::default();
        let first_day = NaiveDate::from_ymd_opt(2026, 12, 9).unwrap();
        let second_day = NaiveDate::from_ymd_opt(2026, 12, 10).unwrap();
        manager.save(&document, first_day).unwrap();
        manager.save(&document, second_day).unwrap();
        assert_eq!(
            operations.template_puts.borrow().as_slice(),
            &[(
                AuditIndex::TEMPLATE_NAME.to_string(),
                AuditIndex::SEARCH_PATTERN.to_string()
            )]
        );
        let saved = operations.saved_documents.borrow();
        assert_eq!(saved.len(), 2);
        assert_eq!(saved[0].0, "brainid-audit-2026.12.09");
        assert_eq!(saved[1].0, "brainid-audit-2026.12.10");
    }

    #[test]
    fn fails_when_the_index_template_cannot_be_created() {
        let operations = FakeIndexOperations::default();
        let manager = TemplateAuditIndexManager::new(&operations);
        let error = manager
            .save(
                &AuditDocument::default(),
                NaiveDate::from_ymd_opt(2026, 12, 9).unwrap(),
            )
            .unwrap_err();
        assert_eq!(
            error,
            AuditError::IndexTemplateCreateFailed("brainid-audit-template".to_string())
        );
        assert!(operations.saved_documents.borrow().is_empty());
        assert_eq!(operations.template_puts.borrow().len(), 1);
    }
}
