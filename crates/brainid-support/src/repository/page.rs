use serde::{Deserialize, Serialize};

use crate::i18n::Messages;

pub const DEFAULT_CURRENT: i32 = 1;
pub const DEFAULT_PAGE_SIZE: i32 = 10;
pub const MAX_PAGE_SIZE: i32 = 200;
pub const MAX_LIST_LENGTH: usize = 10;
const MAX_SORTER_LENGTH: usize = 64;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Page<T> {
    pub list: Vec<T>,
    pub pagination: Pagination,
}

impl<T> Page<T> {
    pub fn new(list: Vec<T>, pagination: Pagination) -> Self {
        Self { list, pagination }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Pagination {
    pub total: i64,
    pub total_pages: i32,
    pub current: i32,
}

impl Pagination {
    pub fn new(total: i64, total_pages: i32, current: i32) -> Self {
        Self {
            total,
            total_pages,
            current,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PageModel {
    pub current: i32,
    pub page_size: i32,
    pub sorts: Vec<Sort>,
    pub filters: Vec<Filter>,
}

fn default_asc() -> bool {
    true
}

impl Default for PageModel {
    fn default() -> Self {
        Self {
            current: DEFAULT_CURRENT,
            page_size: DEFAULT_PAGE_SIZE,
            sorts: Vec::new(),
            filters: Vec::new(),
        }
    }
}

impl PageModel {
    pub fn current_index(&self) -> i32 {
        if self.current > 0 {
            self.current - 1
        } else {
            self.current
        }
    }

    pub fn validate(&self) -> Result<(), Vec<PageModelViolation>> {
        let mut violations = Vec::new();
        if self.current < 1 {
            violations.push(PageModelViolation::new(
                "current",
                "validation.support.page.current.range",
            ));
        }
        if self.page_size < 1 || self.page_size > MAX_PAGE_SIZE {
            violations.push(PageModelViolation::new(
                "pageSize",
                "validation.support.page.size.range",
            ));
        }
        if self.sorts.len() > MAX_LIST_LENGTH {
            violations.push(PageModelViolation::new(
                "sorts",
                "validation.support.page.list.limit",
            ));
        }
        if self.filters.len() > MAX_LIST_LENGTH {
            violations.push(PageModelViolation::new(
                "filters",
                "validation.support.page.list.limit",
            ));
        }
        for sort in &self.sorts {
            if let Some(sorter) = &sort.sorter
                && !is_valid_sorter(sorter)
            {
                violations.push(PageModelViolation::new(
                    "sorts[].sorter",
                    "validation.support.page.sorter.pattern",
                ));
            }
        }
        for filter in &self.filters {
            if let Some(sorter) = &filter.sorter
                && !is_valid_sorter(sorter)
            {
                violations.push(PageModelViolation::new(
                    "filters[].sorter",
                    "validation.support.page.sorter.pattern",
                ));
            }
        }
        if violations.is_empty() {
            Ok(())
        } else {
            Err(violations)
        }
    }
}

pub fn is_valid_sorter(sorter: &str) -> bool {
    let length = sorter.chars().count();
    if length == 0 || length > MAX_SORTER_LENGTH {
        return false;
    }
    sorter
        .chars()
        .all(|character| character.is_ascii_alphanumeric() || matches!(character, '_' | '.' | '-'))
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Sort {
    #[serde(default)]
    pub sorter: Option<String>,
    #[serde(default = "default_asc")]
    pub asc: bool,
}

impl Default for Sort {
    fn default() -> Self {
        Self {
            sorter: None,
            asc: default_asc(),
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Filter {
    #[serde(default)]
    pub sorter: Option<String>,
    #[serde(default)]
    pub value: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PageModelViolation {
    pub field: &'static str,
    pub message_key: &'static str,
}

impl PageModelViolation {
    pub fn new(field: &'static str, message_key: &'static str) -> Self {
        Self { field, message_key }
    }

    pub fn message(&self) -> String {
        Messages::get0(self.message_key)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn accepts_the_defaults() {
        let model = PageModel::default();
        assert!(model.validate().is_ok());
        assert_eq!(model.current_index(), 0);
        assert_eq!(model.page_size, 10);
    }

    #[test]
    fn rejects_page_size_above_the_limit() {
        let model = PageModel {
            page_size: 1_000_000,
            ..PageModel::default()
        };
        assert!(model.validate().is_err());
    }

    #[test]
    fn rejects_non_positive_page_values() {
        let model = PageModel {
            current: 0,
            page_size: 0,
            ..PageModel::default()
        };
        let violations = model.validate().unwrap_err();
        assert_eq!(violations.len(), 2);
        assert_eq!(
            violations[0].message_key,
            "validation.support.page.current.range"
        );
        assert_eq!(
            violations[1].message_key,
            "validation.support.page.size.range"
        );
    }

    #[test]
    fn rejects_overlong_sort_and_filter_lists() {
        let sorts = (0..=MAX_LIST_LENGTH)
            .map(|_| Sort {
                sorter: Some("event_time".to_string()),
                asc: true,
            })
            .collect();
        let model = PageModel {
            sorts,
            ..PageModel::default()
        };
        assert!(model.validate().is_err());
    }

    #[test]
    fn rejects_invalid_sort_fields() {
        let model = PageModel {
            sorts: vec![Sort {
                sorter: Some("event_time; DROP TABLE users".to_string()),
                asc: true,
            }],
            ..PageModel::default()
        };
        assert!(model.validate().is_err());
    }

    #[test]
    fn accepts_limit_and_identifier_shaped_sort_fields() {
        let model = PageModel {
            page_size: 200,
            sorts: vec![Sort {
                sorter: Some("event_time".to_string()),
                asc: true,
            }],
            ..PageModel::default()
        };
        assert!(model.validate().is_ok());
    }

    #[test]
    fn serializes_page_envelope_in_camel_case() {
        let page = Page::new(vec![1, 2], Pagination::new(2, 1, 1));
        let value = serde_json::to_value(page).unwrap();
        assert_eq!(value["list"][0], 1);
        assert_eq!(value["pagination"]["totalPages"], 1);
        assert_eq!(value["pagination"]["current"], 1);
    }

    #[test]
    fn deserializes_page_model_defaults() {
        let model: PageModel = serde_json::from_str(r#"{"pageSize":50}"#).unwrap();
        assert_eq!(model.current, 1);
        assert_eq!(model.page_size, 50);
        assert!(model.sorts.is_empty());
        let model = PageModel {
            current: 3,
            ..PageModel::default()
        };
        assert_eq!(model.current_index(), 2);
    }
}
