use brainid_application_form::FormProtocolConfig;
use brainid_communal::constant::protocol_constants::APP_CODE;
use brainid_communal::constant::protocol_constants::form_endpoint_constants::{
    FORM_SSO_PATH, IDP_FORM_SSO_INITIATOR,
};
use brainid_protocol_core::access::{EndpointAccess, check_endpoint_access};
use brainid_protocol_core::endpoint::{EndpointMatcher, match_endpoint};
use brainid_protocol_core::{ProtocolPrincipal, ProtocolUser};
use http::{Method, StatusCode};

use crate::authentication::{
    FormAuthenticationOutcome, FormAuthenticationToken, FormAuthenticationTokenProvider,
    FormRequestAuthenticationToken,
};
use crate::constant::FORM_ERROR_URI;
use crate::context;
use crate::error::{
    FormAuthenticationException, FormError, FormErrorCodes, FormErrorWriteError, write_form_error,
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormEndpointResponse {
    pub status: StatusCode,
    pub content_type: Option<&'static str>,
    pub body: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum FormAuthenticationEndpointResult {
    Continue,
    Response(FormEndpointResponse),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FormAuthenticationEndpointOutcome {
    pub result: FormAuthenticationEndpointResult,
    /// Value of the username field posted to the application; matches the SDK session subject.
    pub authenticated_subject: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum FormEndpointAccess {
    Continue,
    Forbidden(String),
    Context { app_code: Option<String> },
}

pub fn endpoint_matchers() -> Vec<EndpointMatcher> {
    vec![
        EndpointMatcher::get_post(IDP_FORM_SSO_INITIATOR, true),
        EndpointMatcher::get_post(FORM_SSO_PATH, true),
    ]
}

pub fn convert_form_request(
    principal: Option<ProtocolPrincipal>,
    config: Option<&FormProtocolConfig>,
) -> Result<FormRequestAuthenticationToken, FormAuthenticationException> {
    let Some(config) = config else {
        return Err(FormAuthenticationException::new(FormError::with_details(
            FormErrorCodes::SERVER_ERROR,
            None,
            Some(FORM_ERROR_URI.to_string()),
        )));
    };
    Ok(FormRequestAuthenticationToken {
        principal,
        config: config.clone(),
    })
}

pub fn convert_current_form_request(
    principal: Option<ProtocolPrincipal>,
) -> Result<FormRequestAuthenticationToken, FormAuthenticationException> {
    let config = context::current_config();
    convert_form_request(principal, config.as_ref())
}

pub async fn handle_form_authentication_request(
    config: Option<&FormProtocolConfig>,
    principal: Option<ProtocolPrincipal>,
    provider: &FormAuthenticationTokenProvider,
    is_html_request: bool,
) -> Result<FormAuthenticationEndpointResult, FormErrorWriteError> {
    Ok(handle_form_authentication_request_with_subject(
        config,
        principal,
        provider,
        is_html_request,
    )
    .await?
    .result)
}

pub async fn handle_form_authentication_request_with_subject(
    config: Option<&FormProtocolConfig>,
    principal: Option<ProtocolPrincipal>,
    provider: &FormAuthenticationTokenProvider,
    is_html_request: bool,
) -> Result<FormAuthenticationEndpointOutcome, FormErrorWriteError> {
    let request = match convert_form_request(principal, config) {
        Ok(request) => request,
        Err(exception) => {
            return Ok(FormAuthenticationEndpointOutcome {
                result: FormAuthenticationEndpointResult::Response(form_error_response(
                    &exception.error,
                    is_html_request,
                )?),
                authenticated_subject: None,
            });
        }
    };
    match provider.authenticate(request).await {
        Ok(FormAuthenticationOutcome::Skipped(_)) => Ok(FormAuthenticationEndpointOutcome {
            result: FormAuthenticationEndpointResult::Continue,
            authenticated_subject: None,
        }),
        Ok(FormAuthenticationOutcome::Authenticated(token)) => {
            let subject = token.account_username.clone();
            Ok(FormAuthenticationEndpointOutcome {
                result: FormAuthenticationEndpointResult::Response(form_success_response(
                    &token.config,
                    &token,
                )),
                authenticated_subject: Some(subject),
            })
        }
        Err(exception) => Ok(FormAuthenticationEndpointOutcome {
            result: FormAuthenticationEndpointResult::Response(form_error_response(
                &exception.error,
                is_html_request,
            )?),
            authenticated_subject: None,
        }),
    }
}

pub fn form_error_response(
    error: &FormError,
    is_html_request: bool,
) -> Result<FormEndpointResponse, FormErrorWriteError> {
    if is_html_request {
        return Ok(FormEndpointResponse {
            status: StatusCode::BAD_REQUEST,
            content_type: Some("text/plain"),
            body: error.to_string(),
        });
    }
    let body = write_form_error(error)?;
    Ok(FormEndpointResponse {
        status: StatusCode::OK,
        content_type: Some("application/json"),
        body: String::from_utf8_lossy(&body).into_owned(),
    })
}

pub fn form_success_response(
    config: &FormProtocolConfig,
    token: &FormAuthenticationToken,
) -> FormEndpointResponse {
    let nonce = uuid::Uuid::new_v4().to_string();
    form_success_response_with_nonce(config, token, &nonce)
}

pub fn form_success_response_with_nonce(
    config: &FormProtocolConfig,
    token: &FormAuthenticationToken,
    nonce: &str,
) -> FormEndpointResponse {
    FormEndpointResponse {
        status: StatusCode::OK,
        content_type: Some("text/html"),
        body: render_form_redirect(config, token, nonce),
    }
}

pub fn render_form_redirect(
    config: &FormProtocolConfig,
    token: &FormAuthenticationToken,
    nonce: &str,
) -> String {
    let mut html = String::from(
        "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<title>Redirect - BrainID</title>\n<meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge\"/>\n<meta name=\"robots\" content=\"noindex, nofollow, nocache, noarchive\"/>\n<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>\n</head>\n<body>\n<div id=\"root\">\n<form ",
    );
    let login_url = config.login_url.as_deref().unwrap_or_default();
    // Credentials must never be submitted through the URL query string; legacy `get` configs are
    // upgraded to POST unconditionally.
    let submit_type = "post";
    html.push_str(&format!(
        "action=\"{}\" method=\"{}\" hidden>\n",
        escape_html(login_url),
        submit_type,
    ));
    let username_field = config.username_field.as_deref().unwrap_or_default();
    html.push_str(&format!(
        "<input type=\"hidden\" name=\"{}\" value=\"{}\"/>\n",
        escape_html(username_field),
        escape_html(&token.account_username),
    ));
    let password_field = config.password_field.as_deref().unwrap_or_default();
    html.push_str(&format!(
        "<input type=\"hidden\" name=\"{}\" value=\"{}\"/>\n",
        escape_html(password_field),
        escape_html(&token.account_credential),
    ));
    for field in &config.other_field {
        let Some(field_name) = field
            .field_name
            .as_deref()
            .filter(|value| !value.is_empty())
        else {
            continue;
        };
        html.push_str(&format!(
            "<input type=\"hidden\" name=\"{}\" value=\"{}\"/>\n",
            escape_html(field_name),
            escape_html(field.field_value.as_deref().unwrap_or_default()),
        ));
    }
    html.push_str("</form>\n</div>\n<script type=\"text/javascript\" nonce=\"");
    html.push_str(&escape_html(nonce));
    html.push_str("\">\n    document.forms[0].submit();\n</script>\n</body>\n</html>");
    html
}

pub fn authorize_form_request(
    matchers: &[EndpointMatcher],
    method: &Method,
    path: &str,
    user: Option<&ProtocolUser>,
) -> FormEndpointAccess {
    let Some(matched) = match_endpoint(matchers, method, path) else {
        return FormEndpointAccess::Continue;
    };
    match check_endpoint_access(&matched, user) {
        EndpointAccess::Forbidden { message } => FormEndpointAccess::Forbidden(message),
        EndpointAccess::Allowed => FormEndpointAccess::Context {
            app_code: matched.variable(APP_CODE).map(str::to_string),
        },
    }
}

fn escape_html(value: &str) -> String {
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
    use std::sync::Arc;
    use std::sync::Mutex;

    use async_trait::async_trait;
    use brainid_communal::constant::protocol_constants::form_endpoint_constants::FORM_SSO_PATH;
    use brainid_support::exception::BrainIdException;
    use brainid_support::i18n::Messages;
    use brainid_support::security::userdetails::Application;

    use super::*;
    use crate::authentication::FormCredentialDecoder;
    use crate::authorization::FormAuthorizationService;
    use crate::client::FormRegisteredClient;
    use crate::error::read_form_error;

    struct AcceptingDecoder;

    impl FormCredentialDecoder for AcceptingDecoder {
        fn decrypt(&self, content: Option<&str>) -> Result<Option<String>, String> {
            Ok(content.map(|_| "secret".to_string()))
        }
    }

    struct StubAuthorizationService {
        result: Result<brainid_protocol_core::LoginAccount, BrainIdException>,
        calls: Mutex<usize>,
    }

    #[async_trait]
    impl FormAuthorizationService for StubAuthorizationService {
        async fn get_default_login_account(
            &self,
            _client: &FormRegisteredClient,
            _user: &ProtocolUser,
        ) -> Result<brainid_protocol_core::LoginAccount, BrainIdException> {
            *self.calls.lock().unwrap() += 1;
            self.result.clone()
        }
    }

    fn form_config() -> FormProtocolConfig {
        FormProtocolConfig {
            app_id: "app-id".to_string(),
            app_name: "App".to_string(),
            client_id: "client-id".to_string(),
            client_secret: "client-secret".to_string(),
            app_code: "app-code".to_string(),
            app_template: "form".to_string(),
            login_url: Some("https://login.example.com/sso?a=1&b=2".to_string()),
            username_field: Some("username".to_string()),
            password_field: Some("password".to_string()),
            submit_type: Some(brainid_communal::enums::app::FormSubmitType::Post),
            other_field: vec![brainid_communal::entity::app::OtherField {
                field_name: Some("tenant".to_string()),
                field_value: Some("brainid".to_string()),
            }],
            ..Default::default()
        }
    }

    fn user() -> ProtocolUser {
        ProtocolUser {
            id: "user-id".to_string(),
            username: "alice".to_string(),
            ..ProtocolUser::default()
        }
    }

    fn authenticated_principal() -> ProtocolPrincipal {
        ProtocolPrincipal::authenticated(user())
    }

    fn new_provider(
        result: Result<brainid_protocol_core::LoginAccount, BrainIdException>,
    ) -> FormAuthenticationTokenProvider {
        let service = Arc::new(StubAuthorizationService {
            result,
            calls: Mutex::new(0),
        });
        FormAuthenticationTokenProvider::new(service, Arc::new(AcceptingDecoder))
    }

    fn account_result() -> Result<brainid_protocol_core::LoginAccount, BrainIdException> {
        Ok(brainid_protocol_core::LoginAccount {
            username: Some("account".to_string()),
            password: Some("encrypted".to_string()),
            ..Default::default()
        })
    }

    #[test]
    fn converts_request_using_application_configuration() {
        let config = form_config();
        let request = convert_form_request(Some(authenticated_principal()), Some(&config)).unwrap();
        assert_eq!(request.principal, Some(authenticated_principal()));
        assert_eq!(request.config, config);
    }

    #[test]
    fn rejects_request_without_form_configuration() {
        let error = convert_form_request(Some(authenticated_principal()), None).unwrap_err();
        assert_eq!(error.error.error_code, FormErrorCodes::SERVER_ERROR);
        assert!(error.error.description.is_none());
        assert_eq!(error.error.uri.as_deref(), Some(FORM_ERROR_URI));
    }

    #[tokio::test]
    async fn converts_request_from_scoped_application_context() {
        let config = form_config();
        let token = crate::context::with_config(config.clone(), async {
            convert_current_form_request(Some(authenticated_principal())).unwrap()
        })
        .await;
        assert_eq!(token.principal, Some(authenticated_principal()));
        assert_eq!(token.config, config);
        assert!(convert_current_form_request(None).is_err());
    }

    #[test]
    fn renders_form_redirect_response_with_escaped_fields() {
        let config = form_config();
        let token = FormAuthenticationToken {
            principal: authenticated_principal(),
            account_username: "alice<&\"".to_string(),
            account_credential: "secret".to_string(),
            config: config.clone(),
        };
        let response = form_success_response_with_nonce(&config, &token, "nonce-1");
        assert_eq!(response.status, StatusCode::OK);
        assert_eq!(response.content_type, Some("text/html"));
        assert!(response.body.contains(
            "action=\"https://login.example.com/sso?a=1&amp;b=2\" method=\"post\" hidden"
        ));
        assert!(
            response
                .body
                .contains("name=\"username\" value=\"alice&lt;&amp;&quot;\"")
        );
        assert!(response.body.contains("name=\"password\" value=\"secret\""));
        assert!(response.body.contains("name=\"tenant\" value=\"brainid\""));
        assert!(response.body.contains("nonce=\"nonce-1\""));
        assert!(response.body.contains("document.forms[0].submit();"));

        let legacy_get_config = FormProtocolConfig {
            submit_type: Some(brainid_communal::enums::app::FormSubmitType::Get),
            ..config
        };
        let legacy = render_form_redirect(&legacy_get_config, &token, "nonce-2");
        assert!(
            legacy.contains("method=\"post\""),
            "legacy GET submissions must be upgraded to POST"
        );
        assert!(!legacy.contains("method=\"get\""));
    }

    #[test]
    fn formats_error_response_for_json_and_html_requests() {
        let error = FormError::with_details(
            "invalid_request",
            Some("Invalid request".to_string()),
            Some(FORM_ERROR_URI.to_string()),
        );
        let response = form_error_response(&error, false).unwrap();
        assert_eq!(response.status, StatusCode::OK);
        assert_eq!(response.content_type, Some("application/json"));
        let decoded = read_form_error(response.body.as_bytes()).unwrap();
        assert_eq!(decoded, error);

        let response = form_error_response(&error, true).unwrap();
        assert_eq!(response.status, StatusCode::BAD_REQUEST);
        assert_eq!(response.body, "[invalid_request] Invalid request");
    }

    #[tokio::test]
    async fn endpoint_returns_continue_or_success_or_error_response() {
        let config = form_config();
        let provider = new_provider(account_result());
        let result = handle_form_authentication_request(
            Some(&config),
            Some(ProtocolPrincipal::anonymous()),
            &provider,
            false,
        )
        .await
        .unwrap();
        assert_eq!(result, FormAuthenticationEndpointResult::Continue);

        let result = handle_form_authentication_request(
            Some(&config),
            Some(authenticated_principal()),
            &provider,
            false,
        )
        .await
        .unwrap();
        let FormAuthenticationEndpointResult::Response(response) = result else {
            panic!("expected response");
        };
        assert_eq!(response.content_type, Some("text/html"));
        assert!(response.body.contains("value=\"account\""));
        assert!(response.body.contains("value=\"secret\""));

        let result = handle_form_authentication_request(
            None,
            Some(authenticated_principal()),
            &provider,
            false,
        )
        .await
        .unwrap();
        let FormAuthenticationEndpointResult::Response(response) = result else {
            panic!("expected response");
        };
        let decoded = read_form_error(response.body.as_bytes()).unwrap();
        assert_eq!(decoded.error_code, FormErrorCodes::SERVER_ERROR);
    }

    #[tokio::test]
    async fn endpoint_returns_authentication_failure_response() {
        let config = form_config();
        let provider = new_provider(Err(BrainIdException::detailed(
            "app_account_not_exist",
            "missing",
            404,
        )));
        let result = handle_form_authentication_request(
            Some(&config),
            Some(authenticated_principal()),
            &provider,
            false,
        )
        .await
        .unwrap();
        let FormAuthenticationEndpointResult::Response(response) = result else {
            panic!("expected response");
        };
        let decoded = read_form_error(response.body.as_bytes()).unwrap();
        assert_eq!(decoded.error_code, FormErrorCodes::APP_ACCOUNT_NOT_EXIST);
    }

    #[test]
    fn context_access_allows_granted_application_and_rejects_unknown() {
        let matcher = EndpointMatcher::get(FORM_SSO_PATH, true);
        let path = "/connect/app-code/form/sso";
        let denied = authorize_form_request(
            std::slice::from_ref(&matcher),
            &Method::GET,
            path,
            Some(&user()),
        );
        assert_eq!(
            denied,
            FormEndpointAccess::Forbidden(Messages::get0("error.communal.app.access_denied"))
        );

        let mut granted_user = user();
        granted_user.applications = vec![Application::new("app-id", "app-code", "App", Vec::new())];
        let granted = authorize_form_request(
            std::slice::from_ref(&matcher),
            &Method::GET,
            path,
            Some(&granted_user),
        );
        assert_eq!(
            granted,
            FormEndpointAccess::Context {
                app_code: Some("app-code".to_string()),
            }
        );
        assert_eq!(
            authorize_form_request(std::slice::from_ref(&matcher), &Method::GET, path, None),
            FormEndpointAccess::Context {
                app_code: Some("app-code".to_string()),
            }
        );
        assert_eq!(
            authorize_form_request(&[matcher], &Method::POST, path, None),
            FormEndpointAccess::Continue
        );
    }

    #[test]
    fn endpoint_matchers_cover_form_sso_and_initiator_paths() {
        let matchers = endpoint_matchers();
        for path in [
            "/connect/app-code/form/sso",
            "/connect/app-code/form/initiator",
        ] {
            let allowed = authorize_form_request(&matchers, &Method::POST, path, None);
            assert_eq!(
                allowed,
                FormEndpointAccess::Context {
                    app_code: Some("app-code".to_string()),
                }
            );
        }
        assert_eq!(
            authorize_form_request(&matchers, &Method::GET, "/unknown", None),
            FormEndpointAccess::Continue
        );
    }
}
