use std::fmt;

use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AuditError {
    UnknownEventType(String),
    UnknownEventStatus(String),
    InvalidTargetType(String),
    InvalidUserType(String),
    MissingAggregation(String),
    MissingAggregationResults,
    IndexTemplateCreateFailed(String),
    RequiredUserType,
    InvalidTimeRange,
    MalformedDocument(&'static str),
    Dependency(String),
}

impl AuditError {
    fn message_key(&self) -> Option<&'static str> {
        match self {
            Self::UnknownEventType(_) => Some("error.audit.event_type.unknown"),
            Self::UnknownEventStatus(_) => Some("error.audit.event_status.unknown"),
            Self::InvalidTargetType(_) => Some("error.audit.target_type.invalid"),
            Self::InvalidUserType(_) => Some("error.audit.user_type.invalid"),
            Self::MissingAggregation(_) => Some("error.audit.aggregation_missing"),
            Self::MissingAggregationResults => Some("error.audit.aggregation_results_missing"),
            Self::IndexTemplateCreateFailed(_) => Some("error.audit.index_template_create_failed"),
            Self::RequiredUserType => Some("validation.audit.user_type.required"),
            Self::InvalidTimeRange => Some("error.audit.time_range.invalid"),
            Self::MalformedDocument(_) => Some("error.support.params.invalid"),
            Self::Dependency(_) => None,
        }
    }

    fn message_arguments(&self) -> Vec<String> {
        match self {
            Self::MissingAggregation(name) | Self::IndexTemplateCreateFailed(name) => {
                vec![name.clone()]
            }
            Self::MalformedDocument(field) => vec![field.to_string()],
            Self::UnknownEventType(value)
            | Self::UnknownEventStatus(value)
            | Self::InvalidTargetType(value)
            | Self::InvalidUserType(value) => vec![value.clone()],
            Self::MissingAggregationResults
            | Self::RequiredUserType
            | Self::InvalidTimeRange
            | Self::Dependency(_) => Vec::new(),
        }
    }

    pub fn brain_id_exception(self) -> BrainIdException {
        BrainIdException::new(self.to_string())
    }
}

impl fmt::Display for AuditError {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        if let Self::Dependency(message) = self {
            return formatter.write_str(message);
        }
        let key = self.message_key().unwrap_or("unknown_exception");
        let message = Messages::get(key, &self.message_arguments());
        if let Self::MalformedDocument(field) = self {
            write!(formatter, "{message} [{field}]")
        } else {
            formatter.write_str(&message)
        }
    }
}

impl std::error::Error for AuditError {}

impl From<AuditError> for BrainIdException {
    fn from(error: AuditError) -> Self {
        error.brain_id_exception()
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, with_locale};

    use super::AuditError;

    #[tokio::test]
    async fn localizes_audit_errors_for_both_locales() {
        let error = AuditError::MissingAggregation("providers".to_string());
        with_locale(Locale::ZhCn, async {
            assert_eq!(error.to_string(), "缺少审计聚合 [providers]");
        })
        .await;
        with_locale(Locale::EnUs, async {
            assert_eq!(
                error.to_string(),
                "Audit aggregation [providers] is missing"
            );
        })
        .await;
        assert_eq!(AuditError::RequiredUserType.to_string(), "用户类型不能为空");
        assert_eq!(
            AuditError::InvalidTargetType("bad".to_string()).to_string(),
            "无效的目标类型"
        );
        assert_eq!(
            AuditError::Dependency("redis unavailable".to_string()).to_string(),
            "redis unavailable"
        );
    }
}
