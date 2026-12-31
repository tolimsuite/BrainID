use brainid_support::i18n::Messages;

use crate::event::types::{EventType, Resource};

const EVENT_PREFIX: &str = "brainid:event:";
const RESOURCE_PREFIX: &str = "brainid:event:resource:";

pub struct AuditLocalization;

impl AuditLocalization {
    pub fn event_type_name(code: &str) -> String {
        let suffix = code.strip_prefix(EVENT_PREFIX).unwrap_or(code);
        Messages::get0(&format!("display.audit.event.{}", normalize(suffix)))
    }

    pub fn event_type_label(event_type: EventType) -> String {
        Self::event_type_name(event_type.code_str())
    }

    pub fn resource_name(code: &str) -> String {
        let suffix = code.strip_prefix(RESOURCE_PREFIX).unwrap_or(code);
        Messages::get0(&format!("display.audit.resource.{}", normalize(suffix)))
    }

    pub fn resource_label(resource: Resource) -> String {
        Self::resource_name(resource.code())
    }
}

fn normalize(value: &str) -> String {
    value.replace(':', ".")
}

#[cfg(test)]
mod tests {
    use brainid_support::i18n::{Locale, with_locale};

    use crate::enums::{EventStatus, TargetType};
    use crate::event::types::{EventType, MgtResource};

    use super::AuditLocalization;

    #[tokio::test]
    async fn localizes_all_audit_dictionary_and_list_labels() {
        with_locale(Locale::ZhCn, async {
            for event_type in EventType::ALL {
                assert!(
                    !AuditLocalization::event_type_name(event_type.code_str())
                        .starts_with("display.")
                );
                assert!(
                    !AuditLocalization::resource_label(event_type.resource())
                        .starts_with("display.")
                );
            }
            for target_type in TargetType::ALL {
                assert!(!target_type.desc().starts_with("display."));
            }
            for event_status in EventStatus::ALL {
                assert!(!event_status.desc().starts_with("display."));
            }
            assert_eq!(
                AuditLocalization::event_type_label(EventType::LoginUc),
                "登录用户中心"
            );
            assert_eq!(
                AuditLocalization::resource_label(MgtResource::AUTHENTICATION_RESOURCE),
                "认证管理"
            );
            assert_eq!(TargetType::MailTemplate.desc(), "邮件模板");
            assert_eq!(EventStatus::Success.desc(), "成功");
        })
        .await;
    }

    #[tokio::test]
    async fn keeps_english_labels_for_english_locale() {
        with_locale(Locale::EnUs, async {
            assert_eq!(
                AuditLocalization::event_type_name(EventType::LoginUc.code_str()),
                "Sign in to User Center"
            );
            assert_eq!(
                AuditLocalization::resource_label(MgtResource::AUTHENTICATION_RESOURCE),
                "Authentication management"
            );
            assert_eq!(TargetType::MailTemplate.desc(), "Mail template");
            assert_eq!(EventStatus::Success.desc(), "Success");
        })
        .await;
    }
}
