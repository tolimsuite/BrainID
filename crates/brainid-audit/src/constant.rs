use chrono::NaiveDate;

pub struct AuditIndex;

impl AuditIndex {
    pub const PREFIX: &'static str = "brainid-audit-";
    pub const SEARCH_PATTERN: &'static str = "brainid-audit-*";
    pub const TEMPLATE_NAME: &'static str = "brainid-audit-template";

    pub fn daily_index(date: NaiveDate) -> String {
        format!("{}{}", Self::PREFIX, date.format("%Y.%m.%d"))
    }
}

#[cfg(test)]
mod tests {
    use chrono::NaiveDate;

    use super::AuditIndex;

    #[test]
    fn builds_daily_index_from_date() {
        let date = NaiveDate::from_ymd_opt(2026, 12, 9).unwrap();
        assert_eq!(AuditIndex::daily_index(date), "brainid-audit-2026.12.09");
        assert_eq!(AuditIndex::SEARCH_PATTERN, "brainid-audit-*");
        assert_eq!(AuditIndex::PREFIX, "brainid-audit-");
        assert_eq!(AuditIndex::TEMPLATE_NAME, "brainid-audit-template");
    }
}
