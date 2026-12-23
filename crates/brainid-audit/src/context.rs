use std::cell::RefCell;

use serde_json::{Map, Value};

use crate::entity::Target;
use crate::event::authentication::Authentication;

#[derive(Debug, Clone, Default)]
struct AuditContextData {
    content: Option<String>,
    authentication: Option<Authentication>,
    targets: Option<Vec<Target>>,
    additional_data: Map<String, Value>,
}

thread_local! {
    static AUDIT_CONTEXT: RefCell<AuditContextData> = RefCell::new(AuditContextData::default());
}

pub struct AuditContext;

impl AuditContext {
    pub fn content() -> Option<String> {
        AUDIT_CONTEXT.with(|context| context.borrow().content.clone())
    }

    pub fn set_content(content: impl Into<String>) {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().content = Some(content.into()));
    }

    pub fn remove_content() {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().content = None);
    }

    pub fn additional_data_value(key: &str) -> Option<Value> {
        AUDIT_CONTEXT.with(|context| context.borrow().additional_data.get(key).cloned())
    }

    pub fn additional_data() -> Map<String, Value> {
        AUDIT_CONTEXT.with(|context| context.borrow().additional_data.clone())
    }

    pub fn put_additional_data(key: impl Into<String>, value: Value) {
        AUDIT_CONTEXT.with(|context| {
            context
                .borrow_mut()
                .additional_data
                .insert(key.into(), value);
        });
    }

    pub fn put_additional_data_map(values: Map<String, Value>) {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().additional_data = values);
    }

    pub fn remove_additional_data() {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().additional_data.clear());
    }

    pub fn remove_additional_data_key(key: &str) {
        AUDIT_CONTEXT.with(|context| {
            context.borrow_mut().additional_data.remove(key);
        });
    }

    pub fn authentication() -> Option<Authentication> {
        AUDIT_CONTEXT.with(|context| context.borrow().authentication.clone())
    }

    pub fn set_authentication(authentication: Authentication) {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().authentication = Some(authentication));
    }

    pub fn remove_authentication() {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().authentication = None);
    }

    pub fn targets() -> Option<Vec<Target>> {
        AUDIT_CONTEXT.with(|context| context.borrow().targets.clone())
    }

    pub fn set_targets(targets: Vec<Target>) {
        if !targets.is_empty() {
            AUDIT_CONTEXT.with(|context| context.borrow_mut().targets = Some(targets));
        }
    }

    pub fn add_target(target: Target) {
        AUDIT_CONTEXT.with(|context| {
            let mut context = context.borrow_mut();
            let targets = context.targets.get_or_insert_with(Vec::new);
            targets.push(target);
        });
    }

    pub fn remove_target() {
        AUDIT_CONTEXT.with(|context| context.borrow_mut().targets = None);
    }

    pub fn remove_audit_context() {
        AUDIT_CONTEXT.with(|context| *context.borrow_mut() = AuditContextData::default());
    }
}

#[cfg(test)]
mod tests {
    use brainid_support::security::userdetails::UserType;
    use serde_json::json;

    use crate::entity::Target;
    use crate::enums::TargetType;
    use crate::event::authentication::Authentication;

    use super::AuditContext;

    #[test]
    fn stores_and_clears_audit_context_data() {
        AuditContext::remove_audit_context();
        AuditContext::set_content("content");
        AuditContext::put_additional_data("key", json!("value"));
        let target = Target::new("app-1", "Application", TargetType::Application);
        AuditContext::add_target(target.clone());
        AuditContext::set_authentication(Authentication::user_details(
            "user-1",
            "alice",
            UserType::user(),
            None,
        ));

        assert_eq!(AuditContext::content().as_deref(), Some("content"));
        assert_eq!(
            AuditContext::additional_data_value("key"),
            Some(json!("value"))
        );
        assert_eq!(AuditContext::targets(), Some(vec![target]));
        assert_eq!(
            AuditContext::authentication().unwrap().principal.id(),
            "user-1"
        );

        AuditContext::remove_additional_data_key("key");
        assert!(AuditContext::additional_data().is_empty());
        AuditContext::remove_target();
        assert!(AuditContext::targets().is_none());
        AuditContext::remove_audit_context();
        assert!(AuditContext::content().is_none());
        assert!(AuditContext::authentication().is_none());
    }
}
