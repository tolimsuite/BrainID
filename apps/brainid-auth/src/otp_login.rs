use std::collections::HashMap;
use std::sync::Arc;

use async_trait::async_trait;
use axum::body::Bytes;
use axum::extract::{Extension, Query, State};
use axum::http::HeaderMap;
use axum::response::Response;
use brainid_communal::entity::account::UserEntity;
use brainid_communal::enums::{MailType, MessageNoticeChannel, SmsType};
use brainid_core::web;
use brainid_support::constant::API_PATH;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::result::ApiRestResult;
use brainid_support::util::phone;

use crate::auth_flow::remember_me_requested;
use crate::error::exception_response;
use crate::identity::SsoUserDetails;
use crate::login_flow::{
    LoginClientIp, LoginCompleter, LoginCompletionRequest, attach_session_cookie,
    form_parameter_map, is_html_request, otp_failure_response, resolve_or_create_session,
};
use crate::ports::OtpPort;

pub fn login_mail_send_path() -> String {
    format!("{API_PATH}/login/mail/send")
}

pub fn login_sms_send_path() -> String {
    format!("{API_PATH}/login/sms/send")
}

pub fn login_mail_otp_path() -> String {
    format!("{API_PATH}/login/otp/mail")
}

pub fn login_sms_otp_path() -> String {
    format!("{API_PATH}/login/otp/sms")
}

#[async_trait]
pub trait OtpRecipientLookup: Send + Sync {
    async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException>;
    async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException>;
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OtpChannel {
    Mail,
    Sms,
}

impl OtpChannel {
    pub fn provider_type(self) -> &'static str {
        match self {
            Self::Mail => "mail",
            Self::Sms => "sms",
        }
    }

    fn notice_channel(self) -> MessageNoticeChannel {
        match self {
            Self::Mail => MessageNoticeChannel::Mail,
            Self::Sms => MessageNoticeChannel::Sms,
        }
    }

    fn otp_type(self) -> &'static str {
        match self {
            Self::Mail => MailType::Login.code_str(),
            Self::Sms => SmsType::Login.code_str(),
        }
    }

    fn failure_log_key(self) -> &'static str {
        match self {
            Self::Mail => "log.authentication.mail.otp_failed",
            Self::Sms => "log.authentication.sms.otp_failed",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SmsSendOutcome {
    SentOrSkipped,
    InvalidPhoneNumber,
}

#[derive(Clone)]
pub struct OtpLoginState {
    pub recipients: Arc<dyn OtpRecipientLookup>,
    pub otp: Arc<dyn OtpPort>,
    pub completer: Arc<dyn LoginCompleter>,
}

pub fn otp_failed_exception() -> BrainIdException {
    BrainIdException::detailed("EX000102", Messages::get0("error.status.ex000102"), 400)
}

fn is_otp_send_too_frequent(error: &BrainIdException) -> bool {
    error.error_code() == "otp_send_too_frequently"
        || error.description() == Messages::get0("error.core.otp.send_too_frequently")
}

impl OtpLoginState {
    /// Port of `SendMailOtpFilter.sendOtp`.
    pub async fn send_mail(&self, recipient: Option<&str>) -> Result<(), BrainIdException> {
        let Some(recipient) = recipient.filter(|value| !value.trim().is_empty()) else {
            return Ok(());
        };
        if self.recipients.find_by_email(recipient).await?.is_none() {
            return Ok(());
        }
        match self
            .otp
            .send_otp(
                recipient,
                MailType::Login.code_str(),
                MessageNoticeChannel::Mail,
            )
            .await
        {
            Ok(()) => Ok(()),
            Err(error) if is_otp_send_too_frequent(&error) => {
                tracing::debug!("{}", Messages::get0("error.core.otp.send_too_frequently"));
                Ok(())
            }
            Err(error) => Err(error),
        }
    }

    /// Port of `SendSmsOtpFilter.sendOtp`.
    pub async fn send_sms(
        &self,
        recipient: Option<&str>,
    ) -> Result<SmsSendOutcome, BrainIdException> {
        let Some(recipient) = recipient.filter(|value| !value.trim().is_empty()) else {
            return Ok(SmsSendOutcome::SentOrSkipped);
        };
        if !phone::is_phone_validate(recipient) {
            return Ok(SmsSendOutcome::InvalidPhoneNumber);
        }
        let national = phone::get_phone_number(recipient)?;
        if self.recipients.find_by_phone(&national).await?.is_none() {
            return Ok(SmsSendOutcome::SentOrSkipped);
        }
        match self
            .otp
            .send_otp(
                recipient,
                SmsType::Login.code_str(),
                MessageNoticeChannel::Sms,
            )
            .await
        {
            Ok(()) => Ok(SmsSendOutcome::SentOrSkipped),
            Err(error) if is_otp_send_too_frequent(&error) => {
                tracing::debug!("{}", Messages::get0("error.core.otp.send_too_frequently"));
                Ok(SmsSendOutcome::SentOrSkipped)
            }
            Err(error) => Err(error),
        }
    }

    /// Port of `MailOtpAuthenticationFilter.attemptAuthentication` / `SmsOtpAuthenticationFilter`.
    pub async fn authenticate(
        &self,
        channel: OtpChannel,
        recipient: &str,
        code: &str,
    ) -> Result<SsoUserDetails, BrainIdException> {
        let recipient = recipient.trim();
        let code = code.trim();
        if recipient.is_empty() || code.is_empty() {
            return Err(otp_failed_exception());
        }
        let user = match channel {
            OtpChannel::Mail => self.recipients.find_by_email(recipient).await?,
            OtpChannel::Sms => {
                let Ok(phone) = phone::get_phone_number(recipient) else {
                    return Err(otp_failed_exception());
                };
                self.recipients.find_by_phone(&phone).await?
            }
        };
        let Some(user) = user else {
            tracing::info!("{}", Messages::get0("log.uc.userdetail.account_not_found"));
            return Err(otp_failed_exception());
        };
        let details = SsoUserDetails::from_user(&user, Vec::new());
        if !details.account_non_locked {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.uc.userdetail.user_locked",
                    &[user.base.id.clone().unwrap_or_default()]
                )
            );
        }
        if !details.enabled {
            tracing::info!(
                "{}",
                Messages::get(
                    "log.uc.userdetail.user_disabled",
                    &[user.base.id.clone().unwrap_or_default()]
                )
            );
        }
        if !(details.enabled
            && details.account_non_locked
            && details.account_non_expired
            && details.credentials_non_expired)
        {
            return Err(otp_failed_exception());
        }
        let valid = self
            .otp
            .check_otp(
                channel.otp_type(),
                channel.notice_channel(),
                recipient,
                code,
            )
            .await?;
        if !valid {
            tracing::warn!("{}", Messages::get0(channel.failure_log_key()));
            return Err(otp_failed_exception());
        }
        Ok(details)
    }
}

pub async fn send_mail_handler(
    State(state): State<OtpLoginState>,
    Query(query): Query<HashMap<String, String>>,
    body: Bytes,
) -> Response {
    let query_string = urlencoded_query(&query);
    let params = form_parameter_map(Some(&query_string), &body);
    match state
        .send_mail(params.get("recipient").map(String::as_str))
        .await
    {
        Ok(()) => web::json_response(&ApiRestResult::<()>::ok_empty()),
        Err(error) => exception_response(&error),
    }
}

fn urlencoded_query(params: &HashMap<String, String>) -> String {
    let mut serializer = url::form_urlencoded::Serializer::new(String::new());
    for (key, value) in params {
        serializer.append_pair(key, value);
    }
    serializer.finish()
}

pub async fn send_sms_handler(
    State(state): State<OtpLoginState>,
    Query(query): Query<HashMap<String, String>>,
    body: Bytes,
) -> Response {
    let query_string = urlencoded_query(&query);
    let params = form_parameter_map(Some(&query_string), &body);
    match state
        .send_sms(params.get("recipient").map(String::as_str))
        .await
    {
        Ok(SmsSendOutcome::SentOrSkipped) => web::json_response(&ApiRestResult::<()>::ok_empty()),
        Ok(SmsSendOutcome::InvalidPhoneNumber) => {
            web::json_response(&ApiRestResult::<()>::err().message(Messages::get0(
                "error.authentication.sms.invalid_phone_number",
            )))
        }
        Err(error) => exception_response(&error),
    }
}

async fn otp_login_handler(
    state: OtpLoginState,
    channel: OtpChannel,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    query: HashMap<String, String>,
    body: Bytes,
) -> Response {
    let query_string = urlencoded_query(&query);
    let params = form_parameter_map(Some(&query_string), &body);
    let recipient = params.get("recipient").map(String::as_str).unwrap_or("");
    let code = params.get("code").map(String::as_str).unwrap_or("");
    let details = match state.authenticate(channel, recipient, code).await {
        Ok(details) => details,
        Err(error) if error.error_code() == "EX000102" => return otp_failure_response(),
        Err(error) => {
            tracing::error!(error = %error, "{}", Messages::get0("log.auth.otp.check_failed"));
            return exception_response(&error);
        }
    };
    let (session_id, created) = resolve_or_create_session(&headers);
    let response = state
        .completer
        .complete(LoginCompletionRequest {
            session_id: session_id.clone(),
            details,
            provider_type: channel.provider_type().to_string(),
            remember_me: remember_me_requested(params.get("remember-me").map(String::as_str)),
            is_html: is_html_request(&headers),
            bind_redirect: false,
            bind_after_auth: false,
            client_ip: client_ip.map(|Extension(LoginClientIp(ip))| ip),
            user_agent: crate::audit::user_agent_header(&headers),
        })
        .await;
    attach_session_cookie(response, &session_id, created)
}

pub async fn mail_otp_login_handler(
    State(state): State<OtpLoginState>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    Query(query): Query<HashMap<String, String>>,
    body: Bytes,
) -> Response {
    otp_login_handler(state, OtpChannel::Mail, headers, client_ip, query, body).await
}

pub async fn sms_otp_login_handler(
    State(state): State<OtpLoginState>,
    headers: HeaderMap,
    client_ip: Option<Extension<LoginClientIp>>,
    Query(query): Query<HashMap<String, String>>,
    body: Bytes,
) -> Response {
    otp_login_handler(state, OtpChannel::Sms, headers, client_ip, query, body).await
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use axum::Router;
    use axum::body::Body;
    use axum::http::{Request as HttpRequest, StatusCode};
    use axum::routing::post;
    use brainid_support::enums::BaseEnum;
    use brainid_support::repository::base::BaseEntity;
    use chrono::Utc;
    use http_body_util::BodyExt;
    use serde_json::Value;
    use tower::ServiceExt;

    use super::*;

    struct FakeUsers {
        email_user: Option<UserEntity>,
        phone_user: Option<UserEntity>,
        emails: Mutex<Vec<String>>,
        phones: Mutex<Vec<String>>,
    }

    #[async_trait]
    impl OtpRecipientLookup for FakeUsers {
        async fn find_by_email(&self, email: &str) -> Result<Option<UserEntity>, BrainIdException> {
            self.emails.lock().unwrap().push(email.to_string());
            Ok(self.email_user.clone())
        }
        async fn find_by_phone(&self, phone: &str) -> Result<Option<UserEntity>, BrainIdException> {
            self.phones.lock().unwrap().push(phone.to_string());
            Ok(self.phone_user.clone())
        }
    }

    #[derive(Default)]
    struct FakeOtp {
        sent: Mutex<Vec<(String, String, MessageNoticeChannel)>>,
        checked: Mutex<Vec<(String, MessageNoticeChannel, String, String)>>,
        send_error: Mutex<Option<BrainIdException>>,
        check_error: Mutex<Option<BrainIdException>>,
        check_result: Mutex<bool>,
    }

    #[async_trait]
    impl OtpPort for FakeOtp {
        async fn send_otp(
            &self,
            recipient: &str,
            otp_type: &str,
            channel: MessageNoticeChannel,
        ) -> Result<(), BrainIdException> {
            self.sent
                .lock()
                .unwrap()
                .push((recipient.to_string(), otp_type.to_string(), channel));
            if let Some(error) = self.send_error.lock().unwrap().clone() {
                return Err(error);
            }
            Ok(())
        }

        async fn check_otp(
            &self,
            otp_type: &str,
            channel: MessageNoticeChannel,
            recipient: &str,
            code: &str,
        ) -> Result<bool, BrainIdException> {
            self.checked.lock().unwrap().push((
                otp_type.to_string(),
                channel,
                recipient.to_string(),
                code.to_string(),
            ));
            if let Some(error) = self.check_error.lock().unwrap().clone() {
                return Err(error);
            }
            Ok(*self.check_result.lock().unwrap())
        }
    }

    struct RecordingCompleter {
        requests: Mutex<Vec<LoginCompletionRequest>>,
        success: bool,
    }

    #[async_trait]
    impl LoginCompleter for RecordingCompleter {
        async fn complete(&self, request: LoginCompletionRequest) -> Response {
            self.requests.lock().unwrap().push(request);
            let mut response = web::json_response(&ApiRestResult::<()>::ok_empty());
            if !self.success {
                *response.status_mut() = StatusCode::FORBIDDEN;
            }
            response
        }
    }

    fn user() -> UserEntity {
        UserEntity {
            base: BaseEntity {
                id: Some("user-1".into()),
                ..Default::default()
            },
            username: Some("alice".into()),
            email: Some("alice@example.com".into()),
            phone: Some("13800138000".into()),
            password: Some("encoded".into()),
            ..Default::default()
        }
    }

    struct Fixture {
        otp: Arc<FakeOtp>,
        users: Arc<FakeUsers>,
        completer: Arc<RecordingCompleter>,
        app: Router,
    }

    fn fixture(with_user: bool, check_result: bool) -> Fixture {
        let otp = Arc::new(FakeOtp::default());
        *otp.check_result.lock().unwrap() = check_result;
        let user = with_user.then(user);
        let users = Arc::new(FakeUsers {
            email_user: user.clone(),
            phone_user: user,
            emails: Mutex::new(Vec::new()),
            phones: Mutex::new(Vec::new()),
        });
        let completer = Arc::new(RecordingCompleter {
            requests: Mutex::new(Vec::new()),
            success: true,
        });
        let state = OtpLoginState {
            recipients: users.clone(),
            otp: otp.clone(),
            completer: completer.clone(),
        };
        let app = Router::new()
            .route("/login/mail/send", post(send_mail_handler))
            .route("/login/sms/send", post(send_sms_handler))
            .route("/login/otp/mail", post(mail_otp_login_handler))
            .route("/login/otp/sms", post(sms_otp_login_handler))
            .layer(axum::middleware::from_fn(web::context_middleware))
            .with_state(state.clone());
        Fixture {
            otp,
            users,
            completer,
            app,
        }
    }

    async fn post_form(app: &Router, uri: &str, body: &str) -> Response {
        app.clone()
            .oneshot(
                HttpRequest::builder()
                    .method("POST")
                    .uri(uri)
                    .header("content-type", "application/x-www-form-urlencoded")
                    .body(Body::from(body.to_string()))
                    .unwrap(),
            )
            .await
            .unwrap()
    }

    async fn json(response: Response) -> Value {
        let bytes = response.into_body().collect().await.unwrap().to_bytes();
        serde_json::from_slice(&bytes).unwrap()
    }

    #[tokio::test]
    async fn mail_send_looks_up_the_email_and_sends_the_login_code() {
        let fixture = fixture(true, true);
        let response = post_form(
            &fixture.app,
            "/login/mail/send",
            "recipient=alice%40example.com",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = json(response).await;
        assert_eq!(body["success"], true);
        assert_eq!(body["status"], "200");
        let sent = fixture.otp.sent.lock().unwrap();
        assert_eq!(sent.len(), 1);
        assert_eq!(sent[0].0, "alice@example.com");
        assert_eq!(sent[0].1, "login");
        assert_eq!(sent[0].2, MessageNoticeChannel::Mail);
    }

    #[tokio::test]
    async fn mail_send_is_generic_success_for_unknown_blank_and_throttled() {
        let unknown = fixture(false, true);
        let response = post_form(
            &unknown.app,
            "/login/mail/send",
            "recipient=nobody%40example.com",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(unknown.otp.sent.lock().unwrap().is_empty());

        let blank = fixture(true, true);
        let response = post_form(&blank.app, "/login/mail/send", "").await;
        assert_eq!(response.status(), StatusCode::OK);
        assert!(blank.otp.sent.lock().unwrap().is_empty());

        let throttled = fixture(true, true);
        *throttled.otp.send_error.lock().unwrap() = Some(BrainIdException::new(Messages::get0(
            "error.core.otp.send_too_frequently",
        )));
        let response = post_form(
            &throttled.app,
            "/login/mail/send",
            "recipient=alice%40example.com",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = json(response).await;
        assert_eq!(body["success"], true);
    }

    #[tokio::test]
    async fn mail_send_returns_the_legacy_shaped_error_when_delivery_is_unconfigured() {
        let fixture = fixture(true, true);
        *fixture.otp.send_error.lock().unwrap() = Some(BrainIdException::detailed(
            "otp_send_error",
            Messages::get0("error.core.mail.not_configured"),
            500,
        ));
        let response = post_form(
            &fixture.app,
            "/login/mail/send",
            "recipient=alice%40example.com",
        )
        .await;
        assert_eq!(response.status(), StatusCode::INTERNAL_SERVER_ERROR);
        let body = json(response).await;
        assert_eq!(body["success"], false);
        assert_eq!(body["status"], "500");
        assert_eq!(
            body["message"],
            Messages::get0("error.core.mail.not_configured")
        );
    }

    #[tokio::test]
    async fn sms_send_validates_phone_and_uses_the_national_number_for_lookup() {
        let sent_fixture = fixture(true, true);
        let response = post_form(
            &sent_fixture.app,
            "/login/sms/send",
            "recipient=13800138000",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            sent_fixture.users.phones.lock().unwrap().as_slice(),
            ["13800138000"]
        );
        {
            let sent = sent_fixture.otp.sent.lock().unwrap();
            assert_eq!(sent.len(), 1);
            assert_eq!(sent[0].1, "login");
            assert_eq!(sent[0].2, MessageNoticeChannel::Sms);
        }

        let invalid = fixture(true, true);
        let response = post_form(&invalid.app, "/login/sms/send", "recipient=12345").await;
        assert_eq!(response.status(), StatusCode::OK);
        let body = json(response).await;
        assert_eq!(body["success"], false);
        assert_eq!(
            body["message"],
            Messages::get0("error.authentication.sms.invalid_phone_number")
        );
        assert!(invalid.otp.sent.lock().unwrap().is_empty());
        assert!(invalid.users.phones.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn mail_otp_login_checks_the_code_and_completes_with_the_mail_factor() {
        let fixture = fixture(true, true);
        let response = post_form(
            &fixture.app,
            "/login/otp/mail",
            "recipient=alice%40example.com&code=123456&remember-me=true",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let checked = fixture.otp.checked.lock().unwrap();
        assert_eq!(checked.len(), 1);
        assert_eq!(checked[0].0, "login");
        assert_eq!(checked[0].1, MessageNoticeChannel::Mail);
        assert_eq!(checked[0].2, "alice@example.com");
        assert_eq!(checked[0].3, "123456");
        let requests = fixture.completer.requests.lock().unwrap();
        assert_eq!(requests.len(), 1);
        assert_eq!(requests[0].provider_type, "mail");
        assert!(requests[0].remember_me);
        assert_eq!(requests[0].details.id, "user-1");
        // a new session cookie header (envelope) is attached on first login
        assert!(response.headers().contains_key("set-cookie"));
    }

    #[tokio::test]
    async fn sms_otp_login_checks_the_code_and_completes_with_the_sms_factor() {
        let fixture = fixture(true, true);
        let response = post_form(
            &fixture.app,
            "/login/otp/sms",
            "recipient=13800138000&code=654321",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
        let requests = fixture.completer.requests.lock().unwrap();
        assert_eq!(requests[0].provider_type, "sms");
        assert!(!requests[0].remember_me);
    }

    #[tokio::test]
    async fn otp_login_looks_up_users_only_by_the_code_channel() {
        let otp = Arc::new(FakeOtp::default());
        *otp.check_result.lock().unwrap() = true;
        let completer = Arc::new(RecordingCompleter {
            requests: Mutex::new(Vec::new()),
            success: true,
        });
        let email_users = Arc::new(FakeUsers {
            email_user: None,
            phone_user: Some(user()),
            emails: Mutex::new(Vec::new()),
            phones: Mutex::new(Vec::new()),
        });
        let mail_state = OtpLoginState {
            recipients: email_users.clone(),
            otp: otp.clone(),
            completer: completer.clone(),
        };
        let error = mail_state
            .authenticate(OtpChannel::Mail, "13800138000", "123456")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "EX000102");
        assert_eq!(
            email_users.emails.lock().unwrap().as_slice(),
            ["13800138000"]
        );
        assert!(email_users.phones.lock().unwrap().is_empty());
        assert!(otp.checked.lock().unwrap().is_empty());

        let phone_users = Arc::new(FakeUsers {
            email_user: Some(user()),
            phone_user: None,
            emails: Mutex::new(Vec::new()),
            phones: Mutex::new(Vec::new()),
        });
        let sms_state = OtpLoginState {
            recipients: phone_users.clone(),
            otp: otp.clone(),
            completer,
        };
        let error = sms_state
            .authenticate(OtpChannel::Sms, "13800138000", "123456")
            .await
            .unwrap_err();
        assert_eq!(error.error_code(), "EX000102");
        assert_eq!(
            phone_users.phones.lock().unwrap().as_slice(),
            ["13800138000"]
        );
        assert!(phone_users.emails.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn sms_otp_login_finds_the_user_by_the_national_phone_number() {
        let otp = Arc::new(FakeOtp::default());
        *otp.check_result.lock().unwrap() = true;
        let users = Arc::new(FakeUsers {
            email_user: None,
            phone_user: Some(user()),
            emails: Mutex::new(Vec::new()),
            phones: Mutex::new(Vec::new()),
        });
        let state = OtpLoginState {
            recipients: users.clone(),
            otp: otp.clone(),
            completer: Arc::new(RecordingCompleter {
                requests: Mutex::new(Vec::new()),
                success: true,
            }),
        };
        let details = state
            .authenticate(OtpChannel::Sms, "+8613800138000", "123456")
            .await
            .unwrap();
        assert_eq!(details.id, "user-1");
        assert_eq!(users.phones.lock().unwrap().as_slice(), ["13800138000"]);
        assert!(users.emails.lock().unwrap().is_empty());
        assert_eq!(otp.checked.lock().unwrap()[0].2, "+8613800138000");
    }

    #[tokio::test]
    async fn otp_login_returns_ex000102_for_missing_bad_or_inactive_accounts() {
        for (uri, body) in [
            ("/login/otp/mail", "code=123456"),
            ("/login/otp/sms", "recipient=13800138000"),
            (
                "/login/otp/mail",
                "recipient=alice%40example.com&code=000000",
            ),
        ] {
            let fixture = fixture(true, false);
            let response = post_form(&fixture.app, uri, body).await;
            assert_eq!(response.status(), StatusCode::BAD_REQUEST);
            let value = json(response).await;
            assert_eq!(value["status"], "EX000102");
            assert_eq!(value["success"], false);
            assert!(fixture.completer.requests.lock().unwrap().is_empty());
        }

        let missing_user = fixture(false, true);
        let response = post_form(
            &missing_user.app,
            "/login/otp/mail",
            "recipient=x%40y.com&code=123456",
        )
        .await;
        assert_eq!(response.status(), StatusCode::BAD_REQUEST);
        let value = json(response).await;
        assert_eq!(value["status"], "EX000102");

        let mut disabled_user = user();
        disabled_user.status = Some(brainid_communal::enums::UserStatus::Disabled);
        let otp = Arc::new(FakeOtp::default());
        *otp.check_result.lock().unwrap() = true;
        let users = Arc::new(FakeUsers {
            email_user: Some(disabled_user),
            phone_user: None,
            emails: Mutex::new(Vec::new()),
            phones: Mutex::new(Vec::new()),
        });
        let completer = Arc::new(RecordingCompleter {
            requests: Mutex::new(Vec::new()),
            success: true,
        });
        let state = OtpLoginState {
            recipients: users,
            otp: otp.clone(),
            completer: completer.clone(),
        };
        let error = state
            .authenticate(OtpChannel::Mail, "alice@example.com", "123456")
            .await;
        assert_eq!(error.unwrap_err().error_code(), "EX000102");
        assert!(otp.checked.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn true_send_returns_error_in_envelope() {
        let _ = Utc::now();
        let _ = BaseEnum::code(&MailType::Login);
        let fixture = fixture(false, true);
        let response = post_form(
            &fixture.app,
            "/login/mail/send",
            "recipient=ghost%40example.com",
        )
        .await;
        assert_eq!(response.status(), StatusCode::OK);
    }

    #[tokio::test]
    async fn otp_infrastructure_failure_returns_server_error_instead_of_invalid_code() {
        let fixture = fixture(true, true);
        *fixture.otp.check_error.lock().unwrap() = Some(BrainIdException::detailed(
            "redis_unavailable",
            "redis down",
            503,
        ));
        let response = post_form(
            &fixture.app,
            "/login/otp/mail",
            "recipient=alice%40example.com&code=123456",
        )
        .await;
        assert_eq!(response.status(), StatusCode::SERVICE_UNAVAILABLE);
        let value = json(response).await;
        assert_eq!(value["success"], false);
        assert_eq!(value["status"], "503");
        assert!(fixture.completer.requests.lock().unwrap().is_empty());
    }
}
