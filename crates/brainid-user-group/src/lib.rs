pub mod error;
pub mod evaluation;
pub mod rule;
pub mod service;
mod time;

pub use error::DynamicGroupError;
pub use evaluation::{CandidateOrganization, UserCandidate, evaluate_rule};
pub use rule::{
    ACCOUNT_STATUSES, GroupRule, MAX_CONDITIONS, MAX_NESTING_DEPTH, MAX_WITHIN_DAYS, RuleCondition,
    RuleField, RuleMatch, RuleNode, RuleOperator, parse_rule, validate_rule,
};
pub use service::{
    PreviewUser, RefreshResult, RulePreview, preview_rule, refresh_all_dynamic_groups,
    refresh_group, refresh_group_in_transaction,
};

pub const GROUP_TYPE_STATIC: &str = "static";
pub const GROUP_TYPE_DYNAMIC: &str = "dynamic";
