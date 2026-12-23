use brainid_support::repository::page::Pagination;
use serde::{Deserialize, Serialize};

/// legacy `Page` serialises omitted fields for an empty legacy Data page because the
/// application enables Jackson `NON_NULL`. The optional fields preserve that shape.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct OpenApiPage<T> {
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub list: Option<Vec<T>>,
    #[serde(skip_serializing_if = "Option::is_none", default)]
    pub pagination: Option<Pagination>,
}

impl<T> Default for OpenApiPage<T> {
    fn default() -> Self {
        Self {
            list: None,
            pagination: None,
        }
    }
}

impl<T> OpenApiPage<T> {
    pub fn empty() -> Self {
        Self::default()
    }

    pub fn of(list: Vec<T>, pagination: Pagination) -> Self {
        Self {
            list: Some(list),
            pagination: Some(pagination),
        }
    }
}

pub fn total_pages(total: i64, page_size: i32) -> i32 {
    if page_size == 0 {
        1
    } else {
        (total as f64 / f64::from(page_size)).ceil() as i32
    }
}

pub fn pagination(total: i64, current: i32, page_size: i32) -> Pagination {
    Pagination::new(total, total_pages(total, page_size), current)
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn empty_page_serialises_without_null_fields() {
        let page: OpenApiPage<String> = OpenApiPage::empty();
        assert_eq!(serde_json::to_value(page).unwrap(), json!({}));
    }

    #[test]
    fn page_serialises_list_and_camel_case_pagination() {
        let page = OpenApiPage::of(vec!["a"], pagination(5, 1, 2));
        let value = serde_json::to_value(page).unwrap();
        assert_eq!(value["list"][0], "a");
        assert_eq!(value["pagination"]["total"], 5);
        assert_eq!(value["pagination"]["totalPages"], 3);
        assert_eq!(value["pagination"]["current"], 1);
    }

    #[test]
    fn total_pages_rounds_up() {
        assert_eq!(total_pages(0, 10), 0);
        assert_eq!(total_pages(1, 10), 1);
        assert_eq!(total_pages(10, 10), 1);
        assert_eq!(total_pages(11, 10), 2);
    }
}
