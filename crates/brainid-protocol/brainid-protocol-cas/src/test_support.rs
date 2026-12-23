use brainid_application_cas::CasProtocolConfig;
use brainid_protocol_core::ProtocolUser;
use chrono::Duration;

pub(crate) fn test_config(app_id: &str) -> CasProtocolConfig {
    CasProtocolConfig {
        app_id: app_id.to_string(),
        app_name: "App".to_string(),
        client_id: "client-id".to_string(),
        client_secret: "client-secret".to_string(),
        app_code: "app-code".to_string(),
        app_template: "CAS".to_string(),
        service_urls: vec![
            "https://app.example.com/cas".to_string(),
            "https://target.example.com/app".to_string(),
        ],
        ticket_time_to_live: Some(Duration::seconds(60)),
        pgt_time_to_live: Some(Duration::seconds(28800)),
        configured: Some(true),
    }
}

pub(crate) fn user() -> ProtocolUser {
    ProtocolUser {
        id: "user-id".to_string(),
        username: "alice".to_string(),
        email: Some("alice@example.com".to_string()),
        ..ProtocolUser::default()
    }
}
