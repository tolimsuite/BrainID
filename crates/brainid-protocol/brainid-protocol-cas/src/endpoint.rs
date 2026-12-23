use brainid_application_cas::CasProtocolConfig;
use brainid_communal::constant::protocol_constants::APP_CODE;
use brainid_communal::constant::protocol_constants::cas_endpoint_constants::{
    CAS_LOGIN_PATH, CAS_LOGOUT_PATH, CAS_P3_PROXY_VALIDATE_PATH, CAS_P3_SERVICE_VALIDATE_PATH,
    CAS_PROXY_PATH, CAS_PROXY_VALIDATE_PATH, CAS_SERVICE_VALIDATE_PATH, CAS_VALIDATE_PATH,
};
use brainid_protocol_core::ProtocolUser;
use brainid_protocol_core::access::{EndpointAccess, check_endpoint_access};
use brainid_protocol_core::endpoint::{EndpointMatcher, match_endpoint};
use brainid_protocol_core::http::append_query_parameter;
use brainid_support::i18n::Messages;
use http::Method;
use http::StatusCode;
use url::Url;

use crate::constant::{PROXY_GRANTING_TICKET_IOU_PREFIX, TICKET};
use crate::error::CasError;
use crate::proxy_callback::CasProxyCallback;
use crate::registry::CasServiceRegistry;
use crate::service::CasTicketService;
use crate::ticket::CasTicket;
use crate::token::prefixed_random_token;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CasResponse {
    pub status: StatusCode,
    pub content_type: Option<&'static str>,
    pub body: String,
}

impl CasResponse {
    fn xml(body: String) -> Self {
        Self {
            status: StatusCode::OK,
            content_type: Some("application/xml"),
            body,
        }
    }

    fn text(body: String) -> Self {
        Self {
            status: StatusCode::OK,
            content_type: Some("text/plain"),
            body,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CasAuditEventKind {
    Sso,
    Slo,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CasAuditEvent {
    pub kind: CasAuditEventKind,
    pub app_id: String,
    pub app_name: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CasLoginOutcome {
    Continue,
    BadRequest(String),
    Redirect {
        location: String,
        ticket: String,
        audit: Option<CasAuditEvent>,
    },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CasLogoutOutcome {
    BadRequest(String),
    Redirect {
        location: String,
        audit: Option<CasAuditEvent>,
    },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CasEndpointAccess {
    Continue,
    Forbidden(String),
    Context { app_code: Option<String> },
}

pub fn endpoint_matchers() -> Vec<EndpointMatcher> {
    vec![
        EndpointMatcher::get_post(CAS_LOGIN_PATH, true),
        EndpointMatcher::get_post(CAS_LOGOUT_PATH, true),
        EndpointMatcher::get_post(CAS_SERVICE_VALIDATE_PATH, false),
        EndpointMatcher::get_post(CAS_P3_SERVICE_VALIDATE_PATH, false),
        EndpointMatcher::get_post(CAS_VALIDATE_PATH, false),
        EndpointMatcher::get_post(CAS_PROXY_VALIDATE_PATH, false),
        EndpointMatcher::get_post(CAS_P3_PROXY_VALIDATE_PATH, false),
        EndpointMatcher::get_post(CAS_PROXY_PATH, false),
    ]
}

pub fn authorize_cas_request(
    matchers: &[EndpointMatcher],
    method: &Method,
    path: &str,
    user: Option<&ProtocolUser>,
) -> CasEndpointAccess {
    let Some(matched) = match_endpoint(matchers, method, path) else {
        return CasEndpointAccess::Continue;
    };
    match check_endpoint_access(&matched, user) {
        EndpointAccess::Forbidden { message } => CasEndpointAccess::Forbidden(message),
        EndpointAccess::Allowed => CasEndpointAccess::Context {
            app_code: matched.variable(APP_CODE).map(str::to_string),
        },
    }
}

#[derive(Debug, Clone, Copy)]
pub struct CasValidationRequest<'a> {
    pub path: &'a str,
    pub service: Option<&'a str>,
    pub ticket: Option<&'a str>,
    pub pgt_url: Option<&'a str>,
}

pub async fn handle_login(
    config: &CasProtocolConfig,
    ticket_service: &dyn CasTicketService,
    user: Option<&ProtocolUser>,
    service: Option<&str>,
) -> Result<CasLoginOutcome, CasError> {
    if !is_allowed_service(config, service) {
        return Ok(CasLoginOutcome::BadRequest(Messages::get0(
            "error.protocol.cas.invalid_service",
        )));
    }
    let (Some(user), Some(service)) = (user, service) else {
        return Ok(CasLoginOutcome::Continue);
    };
    let ticket = ticket_service.issue(config, user, service).await?;
    let location = append_query_parameter(service, TICKET, &ticket);
    let audit = Some(CasAuditEvent {
        kind: CasAuditEventKind::Sso,
        app_id: config.app_id.clone(),
        app_name: config.app_name.clone(),
    });
    Ok(CasLoginOutcome::Redirect {
        location,
        ticket,
        audit,
    })
}

pub fn handle_logout(
    config: &CasProtocolConfig,
    service: Option<&str>,
    user: Option<&ProtocolUser>,
    uc_login_url: &str,
) -> CasLogoutOutcome {
    if let Some(service) = service
        && !is_allowed_service(config, Some(service))
    {
        return CasLogoutOutcome::BadRequest(Messages::get0("error.protocol.cas.invalid_service"));
    }
    let audit = user.map(|_| CasAuditEvent {
        kind: CasAuditEventKind::Slo,
        app_id: config.app_id.clone(),
        app_name: config.app_name.clone(),
    });
    let location = service
        .filter(|value| !value.trim().is_empty())
        .unwrap_or(uc_login_url)
        .to_string();
    CasLogoutOutcome::Redirect { location, audit }
}

pub async fn handle_service_validation(
    config: &CasProtocolConfig,
    ticket_service: &dyn CasTicketService,
    proxy_callback: &dyn CasProxyCallback,
    request: CasValidationRequest<'_>,
) -> Result<CasResponse, CasError> {
    let path = request.path;
    let v1 = path.ends_with("/validate");
    let proxy_validate = path.ends_with("/proxyValidate");
    let p3 = path.ends_with("/p3/serviceValidate") || path.ends_with("/p3/proxyValidate");
    let (Some(service), Some(ticket)) = (request.service, request.ticket) else {
        return Ok(validation_error(
            v1,
            "INVALID_REQUEST",
            "error.protocol.cas.invalid_request",
        ));
    };
    if service.trim().is_empty() || ticket.trim().is_empty() {
        return Ok(validation_error(
            v1,
            "INVALID_REQUEST",
            "error.protocol.cas.invalid_request",
        ));
    }
    let service_valid = is_allowed_service(config, Some(service))
        || (proxy_validate && is_valid_target_service(Some(service)));
    if !service_valid {
        return Ok(validation_error(
            v1,
            "INVALID_SERVICE",
            "error.protocol.cas.invalid_service",
        ));
    }
    let Some(authorization) = ticket_service.validate(config, service, ticket).await? else {
        return Ok(validation_error(
            v1,
            "INVALID_TICKET",
            "error.protocol.cas.invalid_ticket",
        ));
    };
    let ticket_type = authorization.ticket_type.as_deref().unwrap_or("ST");
    if v1 || (!proxy_validate && ticket_type != "ST") {
        return Ok(validation_error(
            v1,
            "INVALID_TICKET",
            "error.protocol.cas.invalid_ticket",
        ));
    }
    let mut pgt_iou = None;
    if let Some(pgt_url) = request.pgt_url.filter(|value| !value.trim().is_empty()) {
        if !is_allowed_proxy_callback(Some(pgt_url), Some(service)) {
            return Ok(validation_error(
                false,
                "INVALID_REQUEST",
                "error.protocol.cas.invalid_pgt_url",
            ));
        }
        let pgt_id = ticket_service
            .create_proxy_granting_ticket(config, &authorization, &authorization.proxies)
            .await?;
        let iou = prefixed_random_token(PROXY_GRANTING_TICKET_IOU_PREFIX);
        if !proxy_callback.validate(pgt_url, &pgt_id, &iou).await {
            ticket_service
                .delete_proxy_granting_ticket(config, &pgt_id)
                .await?;
            return Ok(validation_error(
                false,
                "INVALID_TICKET",
                "error.protocol.cas.proxy_callback_failed",
            ));
        }
        pgt_iou = Some(iou);
    }
    Ok(xml_success(&authorization, p3, pgt_iou.as_deref()))
}

pub async fn handle_proxy(
    config: &CasProtocolConfig,
    ticket_service: &dyn CasTicketService,
    service_registry: &dyn CasServiceRegistry,
    pgt_id: Option<&str>,
    target_service: Option<&str>,
) -> Result<CasResponse, CasError> {
    let (Some(pgt_id), Some(target_service)) = (pgt_id, target_service) else {
        return Ok(proxy_failure(
            "INVALID_REQUEST",
            "error.protocol.cas.invalid_request",
        ));
    };
    if pgt_id.trim().is_empty() || target_service.trim().is_empty() {
        return Ok(proxy_failure(
            "INVALID_REQUEST",
            "error.protocol.cas.invalid_request",
        ));
    }
    if !is_valid_target_service(Some(target_service))
        || !service_registry.is_registered_service(target_service)
    {
        return Ok(proxy_failure(
            "INVALID_SERVICE",
            "error.protocol.cas.invalid_service",
        ));
    }
    let Some(pgt) = ticket_service
        .find_proxy_granting_ticket(config, pgt_id)
        .await?
    else {
        return Ok(proxy_failure(
            "INVALID_TICKET",
            "error.protocol.cas.invalid_ticket",
        ));
    };
    let proxy_ticket = ticket_service
        .issue_proxy_ticket(config, &pgt, target_service)
        .await?;
    let body = format!(
        "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\"><cas:proxySuccess><cas:proxyTicket>{}</cas:proxyTicket></cas:proxySuccess></cas:serviceResponse>",
        escape(&proxy_ticket)
    );
    Ok(CasResponse::xml(body))
}

pub fn is_allowed_service(config: &CasProtocolConfig, service: Option<&str>) -> bool {
    service.is_some_and(|service| {
        config
            .service_urls
            .iter()
            .any(|candidate| candidate == service)
    })
}

pub fn is_valid_target_service(target_service: Option<&str>) -> bool {
    target_service.is_some_and(|value| parse_http_url(value).is_some())
}

pub fn is_allowed_proxy_callback(pgt_url: Option<&str>, service_url: Option<&str>) -> bool {
    let (Some(pgt_url), Some(service_url)) = (pgt_url, service_url) else {
        return false;
    };
    let (Some(callback), Some(service)) = (parse_http_url(pgt_url), parse_http_url(service_url))
    else {
        return false;
    };
    let (Some(callback_host), Some(service_host)) = (callback.host_str(), service.host_str())
    else {
        return false;
    };
    callback.scheme().eq_ignore_ascii_case(service.scheme())
        && callback_host.eq_ignore_ascii_case(service_host)
        && callback.port_or_known_default() == service.port_or_known_default()
}

fn parse_http_url(value: &str) -> Option<Url> {
    let url = Url::parse(value).ok()?;
    if !matches!(url.scheme(), "http" | "https") {
        return None;
    }
    if url.host_str().is_none_or(str::is_empty) {
        return None;
    }
    Some(url)
}

fn validation_error(v1: bool, code: &str, message_key: &str) -> CasResponse {
    if v1 {
        return CasResponse::text("no\n\n".to_string());
    }
    let message = Messages::get0(message_key);
    CasResponse::xml(format!(
        "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\"><cas:authenticationFailure code=\"{}\">{}</cas:authenticationFailure></cas:serviceResponse>",
        escape(code),
        escape(&message),
    ))
}

fn proxy_failure(code: &str, message_key: &str) -> CasResponse {
    let message = Messages::get0(message_key);
    CasResponse::xml(format!(
        "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\"><cas:proxyFailure code=\"{}\">{}</cas:proxyFailure></cas:serviceResponse>",
        escape(code),
        escape(&message),
    ))
}

fn xml_success(ticket: &CasTicket, include_attributes: bool, pgt_iou: Option<&str>) -> CasResponse {
    let mut xml = String::from(
        "<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\"><cas:authenticationSuccess><cas:user>",
    );
    xml.push_str(&escape(ticket.username.as_deref().unwrap_or("")));
    xml.push_str("</cas:user>");
    if include_attributes {
        let attributes = [
            ("userId", ticket.user_id.as_deref()),
            ("username", ticket.username.as_deref()),
            ("email", ticket.email.as_deref()),
            ("phone", ticket.phone.as_deref()),
            ("displayName", ticket.full_name.as_deref()),
            ("nickName", ticket.nick_name.as_deref()),
        ];
        let present: Vec<(&str, &str)> = attributes
            .into_iter()
            .filter_map(|(name, value)| {
                value
                    .filter(|value| !value.trim().is_empty())
                    .map(|value| (name, value))
            })
            .collect();
        if !present.is_empty() {
            xml.push_str("<cas:attributes>");
            for (name, value) in present {
                xml.push_str("<cas:");
                xml.push_str(name);
                xml.push('>');
                xml.push_str(&escape(value));
                xml.push_str("</cas:");
                xml.push_str(name);
                xml.push('>');
            }
            xml.push_str("</cas:attributes>");
        }
    }
    if let Some(pgt_iou) = pgt_iou.filter(|value| !value.trim().is_empty()) {
        xml.push_str("<cas:proxyGrantingTicket>");
        xml.push_str(&escape(pgt_iou));
        xml.push_str("</cas:proxyGrantingTicket>");
    }
    if !ticket.proxies.is_empty() {
        xml.push_str("<cas:proxies>");
        for proxy in &ticket.proxies {
            xml.push_str("<cas:proxy>");
            xml.push_str(&escape(proxy));
            xml.push_str("</cas:proxy>");
        }
        xml.push_str("</cas:proxies>");
    }
    xml.push_str("</cas:authenticationSuccess></cas:serviceResponse>");
    CasResponse::xml(xml)
}

fn escape(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => escaped.push_str("&amp;"),
            '<' => escaped.push_str("&lt;"),
            '>' => escaped.push_str("&gt;"),
            '"' => escaped.push_str("&quot;"),
            '\'' => escaped.push_str("&#39;"),
            _ => escaped.push(character),
        }
    }
    escaped
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicUsize, Ordering};

    use async_trait::async_trait;

    use super::*;
    use crate::in_memory::InMemoryCasTicketService;
    use crate::test_support::{test_config, user};

    const SERVICE: &str = "https://app.example.com/cas";
    const TARGET_SERVICE: &str = "https://target.example.com/app";
    const P3_SERVICE_VALIDATE: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/p3/serviceValidate";
    const SERVICE_VALIDATE: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/serviceValidate";
    const PROXY_VALIDATE: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/proxyValidate";
    const VALIDATE: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/validate";

    #[derive(Default)]
    struct RecordingTicketService {
        calls: AtomicUsize,
    }

    #[async_trait]
    impl CasTicketService for RecordingTicketService {
        async fn issue(
            &self,
            _config: &CasProtocolConfig,
            _user: &ProtocolUser,
            _service_url: &str,
        ) -> Result<String, CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }

        async fn validate(
            &self,
            _config: &CasProtocolConfig,
            _service_url: &str,
            _ticket: &str,
        ) -> Result<Option<CasTicket>, CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }

        async fn create_proxy_granting_ticket(
            &self,
            _config: &CasProtocolConfig,
            _source: &CasTicket,
            _proxies: &[String],
        ) -> Result<String, CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }

        async fn delete_proxy_granting_ticket(
            &self,
            _config: &CasProtocolConfig,
            _pgt_id: &str,
        ) -> Result<(), CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }

        async fn find_proxy_granting_ticket(
            &self,
            _config: &CasProtocolConfig,
            _pgt_id: &str,
        ) -> Result<Option<CasTicket>, CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }

        async fn issue_proxy_ticket(
            &self,
            _config: &CasProtocolConfig,
            _pgt: &CasTicket,
            _target_service: &str,
        ) -> Result<String, CasError> {
            self.calls.fetch_add(1, Ordering::SeqCst);
            Err(CasError::Store("unexpected call".to_string()))
        }
    }

    fn accept_callback() -> impl CasProxyCallback {
        |_: &str, _: &str, _: &str| true
    }

    #[tokio::test]
    async fn unauthenticated_request_continues_without_issuing_ticket() {
        let service = RecordingTicketService::default();
        let result = handle_login(&test_config("app-id"), &service, None, Some(SERVICE))
            .await
            .unwrap();
        assert_eq!(result, CasLoginOutcome::Continue);
        assert_eq!(service.calls.load(Ordering::SeqCst), 0);
    }

    #[tokio::test]
    async fn authenticated_request_redirects_with_issued_service_ticket() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let result = handle_login(&config, &ticket_service, Some(&user()), Some(SERVICE))
            .await
            .unwrap();
        let CasLoginOutcome::Redirect {
            location,
            ticket,
            audit,
        } = result
        else {
            panic!("expected redirect");
        };
        assert!(location.starts_with(&format!("{SERVICE}?ticket=ST-")));
        assert!(ticket.starts_with("ST-"));
        assert!(
            ticket_service
                .validate(&config, SERVICE, &ticket)
                .await
                .unwrap()
                .is_some()
        );
        let audit = audit.unwrap();
        assert_eq!(audit.kind, CasAuditEventKind::Sso);
        assert_eq!(audit.app_id, "app-id");
    }

    #[tokio::test]
    async fn rejects_unknown_service_before_checking_authentication() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let expected =
            CasLoginOutcome::BadRequest(Messages::get0("error.protocol.cas.invalid_service"));
        assert_eq!(
            handle_login(
                &config,
                &ticket_service,
                Some(&user()),
                Some("https://evil.example.com/cas"),
            )
            .await
            .unwrap(),
            expected
        );
        assert_eq!(
            handle_login(
                &config,
                &ticket_service,
                None,
                Some("https://evil.example.com/cas"),
            )
            .await
            .unwrap(),
            expected
        );
    }

    #[test]
    fn logout_validates_service_and_redirects_to_service_or_login() {
        let config = test_config("app-id");
        assert!(matches!(
            handle_logout(
                &config,
                Some("https://evil.example.com/cas"),
                None,
                "/login"
            ),
            CasLogoutOutcome::BadRequest(_)
        ));
        let CasLogoutOutcome::Redirect { location, audit } =
            handle_logout(&config, Some(SERVICE), Some(&user()), "/login")
        else {
            panic!("expected redirect");
        };
        assert_eq!(location, SERVICE);
        assert_eq!(audit.unwrap().kind, CasAuditEventKind::Slo);
        let CasLogoutOutcome::Redirect { location, audit } =
            handle_logout(&config, None, None, "https://uc.example.com/login")
        else {
            panic!("expected redirect");
        };
        assert_eq!(location, "https://uc.example.com/login");
        assert!(audit.is_none());
    }

    #[tokio::test]
    async fn returns_cas3_attributes_and_consumes_ticket() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: P3_SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert_eq!(response.status, StatusCode::OK);
        assert_eq!(response.content_type, Some("application/xml"));
        assert!(response.body.contains("<cas:user>alice</cas:user>"));
        assert!(
            response
                .body
                .contains("<cas:email>alice@example.com</cas:email>")
        );
        assert!(response.body.contains("<cas:userId>user-id</cas:userId>"));
        assert!(!response.body.contains("authenticationFailure"));
        assert!(
            ticket_service
                .validate(&config, SERVICE, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_unknown_service_and_blank_parameters() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some("https://evil.example.com/cas"),
                ticket: Some("ST-invalid"),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_SERVICE\"")
        );
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some(" "),
                ticket: Some("ST-invalid"),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_REQUEST\"")
        );
    }

    #[tokio::test]
    async fn returns_cas1_no_for_invalid_and_valid_tickets() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: VALIDATE,
                service: Some(SERVICE),
                ticket: Some("ST-invalid"),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert_eq!(response.status, StatusCode::OK);
        assert_eq!(response.content_type, Some("text/plain"));
        assert_eq!(response.body, "no\n\n");

        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert_eq!(response.body, "no\n\n");
        assert!(
            ticket_service
                .validate(&config, SERVICE, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn returns_invalid_ticket_xml_for_unknown_ticket() {
        let ticket_service = InMemoryCasTicketService::new();
        let response = handle_service_validation(
            &test_config("app-id"),
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some("ST-invalid"),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_TICKET\"")
        );
    }

    #[tokio::test]
    async fn issues_proxy_ticket_and_validates_proxy_chain() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let captured = Mutex::new(Vec::<(String, String)>::new());
        let callback = |_: &str, pgt_id: &str, pgt_iou: &str| {
            captured
                .lock()
                .unwrap()
                .push((pgt_id.to_string(), pgt_iou.to_string()));
            true
        };
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &callback,
            CasValidationRequest {
                path: P3_SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: Some("https://app.example.com/pgt"),
            },
        )
        .await
        .unwrap();
        let (pgt_id, iou) = captured.lock().unwrap().first().cloned().unwrap();
        assert!(pgt_id.starts_with("PGT-"));
        assert!(response.body.contains(&format!(
            "<cas:proxyGrantingTicket>{iou}</cas:proxyGrantingTicket>"
        )));
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, &pgt_id)
                .await
                .unwrap()
                .is_some()
        );

        let registry = |url: &str| url == TARGET_SERVICE;
        let response = handle_proxy(
            &config,
            &ticket_service,
            &registry,
            Some(&pgt_id),
            Some(TARGET_SERVICE),
        )
        .await
        .unwrap();
        let marker = "<cas:proxyTicket>";
        let start = response.body.find(marker).unwrap() + marker.len();
        let end = response.body.find("</cas:proxyTicket>").unwrap();
        let proxy_ticket = &response.body[start..end];
        assert!(proxy_ticket.starts_with("PT-"));

        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: PROXY_VALIDATE,
                service: Some(TARGET_SERVICE),
                ticket: Some(proxy_ticket),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(response.body.contains("<cas:user>alice</cas:user>"));
        assert!(response.body.contains(&format!(
            "<cas:proxies><cas:proxy>{SERVICE}</cas:proxy></cas:proxies>"
        )));
    }

    #[tokio::test]
    async fn rejects_proxy_callback_outside_service_origin() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: Some("https://evil.example.com/pgt"),
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_REQUEST\"")
        );
        assert!(
            ticket_service
                .validate(&config, SERVICE, &ticket)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn deletes_proxy_granting_ticket_when_callback_fails() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let captured = Mutex::new(Vec::<String>::new());
        let callback = |_: &str, pgt_id: &str, _: &str| {
            captured.lock().unwrap().push(pgt_id.to_string());
            false
        };
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &callback,
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: Some("https://app.example.com/pgt"),
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_TICKET\"")
        );
        let pgt_id = captured.lock().unwrap().first().cloned().unwrap();
        assert!(
            ticket_service
                .find_proxy_granting_ticket(&config, &pgt_id)
                .await
                .unwrap()
                .is_none()
        );
    }

    #[tokio::test]
    async fn rejects_proxy_ticket_on_service_validation_and_bad_proxy_requests() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let ticket = ticket_service
            .issue(&config, &user(), SERVICE)
            .await
            .unwrap();
        let source = ticket_service
            .validate(&config, SERVICE, &ticket)
            .await
            .unwrap()
            .unwrap();
        let pgt_id = ticket_service
            .create_proxy_granting_ticket(&config, &source, &[])
            .await
            .unwrap();
        let pgt = ticket_service
            .find_proxy_granting_ticket(&config, &pgt_id)
            .await
            .unwrap()
            .unwrap();
        let proxy_ticket = ticket_service
            .issue_proxy_ticket(&config, &pgt, TARGET_SERVICE)
            .await
            .unwrap();
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: SERVICE_VALIDATE,
                service: Some(TARGET_SERVICE),
                ticket: Some(&proxy_ticket),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("authenticationFailure code=\"INVALID_TICKET\"")
        );

        let registry = |_: &str| true;
        let response = handle_proxy(
            &config,
            &ticket_service,
            &registry,
            None,
            Some(TARGET_SERVICE),
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("proxyFailure code=\"INVALID_REQUEST\"")
        );
        let response = handle_proxy(
            &config,
            &ticket_service,
            &registry,
            Some(&pgt_id),
            Some("not a url"),
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("proxyFailure code=\"INVALID_SERVICE\"")
        );
        let deny = |_: &str| false;
        let response = handle_proxy(
            &config,
            &ticket_service,
            &deny,
            Some(&pgt_id),
            Some(TARGET_SERVICE),
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("proxyFailure code=\"INVALID_SERVICE\"")
        );
        let response = handle_proxy(
            &config,
            &ticket_service,
            &registry,
            Some("PGT-missing"),
            Some(TARGET_SERVICE),
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("proxyFailure code=\"INVALID_TICKET\"")
        );
    }

    #[test]
    fn validates_service_and_callback_urls() {
        let config = test_config("app-id");
        assert!(is_allowed_service(&config, Some(SERVICE)));
        assert!(!is_allowed_service(
            &config,
            Some("https://evil.example.com/cas")
        ));
        assert!(!is_allowed_service(&config, None));
        assert!(is_valid_target_service(Some(
            "http://target.example.com/app"
        )));
        assert!(!is_valid_target_service(Some(
            "ftp://target.example.com/app"
        )));
        assert!(!is_valid_target_service(Some("not a url")));
        assert!(!is_valid_target_service(None));
        assert!(is_allowed_proxy_callback(
            Some("https://app.example.com/other"),
            Some(SERVICE)
        ));
        assert!(is_allowed_proxy_callback(
            Some("https://app.example.com:443/pgt"),
            Some(SERVICE)
        ));
        assert!(!is_allowed_proxy_callback(
            Some("http://app.example.com/pgt"),
            Some(SERVICE)
        ));
        assert!(!is_allowed_proxy_callback(
            Some("https://app.example.com:8443/pgt"),
            Some(SERVICE)
        ));
        assert!(!is_allowed_proxy_callback(
            Some("https://evil.example.com/pgt"),
            Some(SERVICE)
        ));
        assert!(!is_allowed_proxy_callback(None, Some(SERVICE)));
    }

    #[tokio::test]
    async fn escapes_xml_values() {
        let ticket_service = InMemoryCasTicketService::new();
        let config = test_config("app-id");
        let mut special_user = user();
        special_user.username = "a<&\"'b".to_string();
        let ticket = ticket_service
            .issue(&config, &special_user, SERVICE)
            .await
            .unwrap();
        let response = handle_service_validation(
            &config,
            &ticket_service,
            &accept_callback(),
            CasValidationRequest {
                path: P3_SERVICE_VALIDATE,
                service: Some(SERVICE),
                ticket: Some(&ticket),
                pgt_url: None,
            },
        )
        .await
        .unwrap();
        assert!(
            response
                .body
                .contains("<cas:user>a&lt;&amp;&quot;&#39;b</cas:user>")
        );
    }

    #[test]
    fn endpoint_matchers_expose_login_access_and_validation_paths() {
        let matchers = endpoint_matchers();
        let login = match_endpoint(
            &matchers,
            &Method::GET,
            "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login",
        )
        .unwrap();
        assert!(login.access);
        assert_eq!(login.variable("appCode"), Some("app-code"));
        let validation = match_endpoint(
            &matchers,
            &Method::POST,
            "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/p3/serviceValidate",
        )
        .unwrap();
        assert!(!validation.access);
        assert_eq!(
            authorize_cas_request(&matchers, &Method::GET, "/unknown", None),
            CasEndpointAccess::Continue
        );
    }
}
