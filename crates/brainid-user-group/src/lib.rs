pub mod error;
pub mod evaluation;
pub mod references;
pub mod refresh_state;
pub mod rule;
pub mod service;
mod time;

pub use error::DynamicGroupError;
pub use evaluation::{CandidateOrganization, UserCandidate, evaluate_rule};
pub use references::{collect_references, validate_rule_references};
pub use refresh_state::{
    REFRESH_STATUS_FAILED, REFRESH_STATUS_IDLE, REFRESH_STATUS_PENDING, REFRESH_STATUS_RUNNING,
    REFRESH_STATUS_SUCCESS, process_pending_refresh, request_group_refresh,
    request_group_refresh_in_transaction, request_refresh_all, request_refresh_all_in_transaction,
};
pub use rule::{
    ACCOUNT_STATUSES, GroupRule, MAX_CONDITIONS, MAX_CUSTOM_FIELD_KEY_CHARS, MAX_NESTING_DEPTH,
    MAX_WITHIN_DAYS, RuleCondition, RuleField, RuleMatch, RuleNode, RuleOperator, parse_rule,
    validate_rule,
};
pub use service::{
    PreviewUser, RefreshResult, RulePreview, preview_rule, refresh_all_dynamic_groups,
    refresh_group, refresh_group_in_transaction,
};

pub const GROUP_TYPE_STATIC: &str = "static";
pub const GROUP_TYPE_DYNAMIC: &str = "dynamic";
