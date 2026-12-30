use std::sync::Arc;

use async_trait::async_trait;
use axum::extract::Request;
use axum::extract::{Path, State};
use axum::response::{IntoResponse, Response};
use brainid_application_core::exception::{app_not_config_exception, app_not_exist_exception};
use brainid_application_form::FormProtocolConfig;
use brainid_audit::enums::EventStatus;
use brainid_audit::event::types::EventType;
use brainid_communal::entity::app::OtherField;
use brainid_communal::enums::app::{FormEncryptType, FormSubmitType};
use brainid_protocol_core::registered_client::RegisteredClient;
use brainid_protocol_core::{LoginAccount, ProtocolPrincipal, ProtocolUser};
use brainid_protocol_form::authentication::AesSecretCredentialDecoder;
use brainid_protocol_form::client::FormRegisteredClient;
use brainid_protocol_form::constant::FORM_ERROR_URI;
use brainid_protocol_form::error::{FormError, FormErrorCodes};
use brainid_protocol_form::{
    FormAuthenticationEndpointResult, FormAuthenticationTokenProvider, FormAuthorizationService,
    FormEndpointResponse, form_error_response, handle_form_authentication_request,
};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use sqlx::{PgPool, Row};

use crate::AppState;
use crate::app_account::service::AppAccountStore;
use crate::app_account::store::PostgresAppAccountStore;
use crate::error::ApiError;
use crate::protocol_support::{
    ProtocolRequest, html_content_type, protocol_unauthorized_response, response_with_content_type,
};

fn parse_form_encrypt_type(raw: &str) -> Option<FormEncryptType> {
    FormEncryptType::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "AES" => Some(FormEncryptType::Aes),
        "MD5" => Some(FormEncryptType::Md5),
        "BASE64" => Some(FormEncryptType::Base64),
        _ => None,
    })
}

fn parse_form_submit_type(raw: &str) -> Option<FormSubmitType> {
    FormSubmitType::from_code(raw).or_else(|| match raw.to_ascii_uppercase().as_str() {
        "POST" => Some(FormSubmitType::Post),
        "GET" => Some(FormSubmitType::Get),
        _ => None,
    })
}

pub async fn load_form_config(
    pool: &PgPool,
    app_code: &str,
) -> Result<Option<FormProtocolConfig>, ApiError> {
    let row = sqlx::query(
        "SELECT a.id_, a.name_, a.code_, a.client_id, a.client_secret, a.template_, a.is_configured, a.logout_notification_url, fc.login_url, fc.username_field, fc.password_field, fc.password_encrypt_type, fc.password_encrypt_key, fc.username_encrypt_type, fc.username_encrypt_key, fc.submit_type, fc.other_field::text AS other_field FROM brainid_app a JOIN brainid_app_form_config fc ON fc.app_id = a.id_ AND (fc.is_deleted IS NULL OR fc.is_deleted = FALSE) WHERE a.code_ = $1 AND (a.is_deleted IS NULL OR a.is_deleted = FALSE) LIMIT 1",
    )
    .bind(app_code)
    .fetch_optional(pool)
    .await?;
    let Some(row) = row else {
        return Ok(None);
    };
    let logout_notification_url: Option<String> = row.try_get("logout_notification_url")?;
    if !logout_notification_url.is_some_and(|value| !value.trim().is_empty()) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let other_field_text: Option<String> = row.try_get("other_field")?;
    let other_field: Vec<OtherField> = other_field_text
        .as_deref()
        .and_then(|text| serde_json::from_str::<Vec<OtherField>>(text).ok())
        .unwrap_or_default();
    let encrypt_code = |name: &str| -> Result<Option<FormEncryptType>, sqlx::Error> {
        Ok(row
            .try_get::<Option<String>, _>(name)?
            .as_deref()
            .and_then(parse_form_encrypt_type))
    };
    let submit_code: Option<String> = row.try_get("submit_type")?;
    let config = FormProtocolConfig {
        app_id: row.try_get::<String, _>("id_")?,
        app_name: row
            .try_get::<Option<String>, _>("name_")?
            .unwrap_or_default(),
        client_id: row
            .try_get::<Option<String>, _>("client_id")?
            .unwrap_or_default(),
        client_secret: row
            .try_get::<Option<String>, _>("client_secret")?
            .unwrap_or_default(),
        app_code: row
            .try_get::<Option<String>, _>("code_")?
            .unwrap_or_default(),
        app_template: row
            .try_get::<Option<String>, _>("template_")?
            .unwrap_or_default(),
        login_url: row.try_get("login_url")?,
        username_field: row.try_get("username_field")?,
        password_field: row.try_get("password_field")?,
        username_encrypt_type: encrypt_code("username_encrypt_type")?,
        username_encrypt_key: row.try_get("username_encrypt_key")?,
        password_encrypt_type: encrypt_code("password_encrypt_type")?,
        password_encrypt_key: row.try_get("password_encrypt_key")?,
        submit_type: submit_code.as_deref().and_then(parse_form_submit_type),
        other_field,
        configured: row.try_get("is_configured")?,
    };
    Ok(Some(config))
}

struct UcFormAuthorizationService {
    store: PostgresAppAccountStore,
}

#[async_trait]
impl FormAuthorizationService for UcFormAuthorizationService {
    async fn get_default_login_account(
        &self,
        client: &FormRegisteredClient,
        user: &ProtocolUser,
    ) -> Result<LoginAccount, BrainIdException> {
        match self
            .store
            .find_by_app_id_and_user_id_and_defaulted_is_true(client.id(), &user.id)
            .await
        {
            Ok(Some(account)) => Ok(LoginAccount {
                app_id: account.app_id,
                user_id: account.user_id,
                username: account.account,
                password: account.password,
                is_default: account.defaulted,
            }),
            Ok(None) => Err(BrainIdException::detailed(
                "app_account_not_exist",
                Messages::get0("error.communal.app.account_not_exist"),
                404,
            )),
            Err(_) => Err(BrainIdException::new(Messages::get0(
                "error.protocol.form.authentication_failed",
            ))),
        }
    }
}

fn form_error_response_to_http(error: &FormError, is_html: bool) -> Response {
    match form_error_response(error, is_html) {
        Ok(response) => form_endpoint_response_to_http(response),
        Err(write_error) => ApiError::Internal(Box::new(write_error)).into_response(),
    }
}

fn form_endpoint_response_to_http(response: FormEndpointResponse) -> Response {
    let content_type = response.content_type.map(html_content_type);
    response_with_content_type(response.status, content_type.as_deref(), response.body)
}

fn form_server_error(is_html: bool) -> Response {
    let error = FormError::with_details(
        FormErrorCodes::SERVER_ERROR,
        Some(Messages::get0("error.protocol.form.authentication_failed")),
        Some(FORM_ERROR_URI.to_string()),
    );
    form_error_response_to_http(&error, is_html)
}

pub async fn form_dispatch(
    State(state): State<AppState>,
    Path(app_code): Path<String>,
    request: Request,
) -> Response {
    match form_dispatch_inner(&state, &app_code, request).await {
        Ok(response) => response,
        Err(error) => error.into_response(),
    }
}

async fn form_dispatch_inner(
    state: &AppState,
    app_code: &str,
    request: Request,
) -> Result<Response, ApiError> {
    let request = ProtocolRequest::from_request(request).await?;
    let Some(config) = load_form_config(&state.pool, app_code).await? else {
        return Err(ApiError::from(app_not_exist_exception()));
    };
    if config.configured != Some(true) {
        return Err(ApiError::from(app_not_config_exception()));
    }
    let session_user = crate::cas_hosting::optional_protocol_user(state, &request.headers).await?;
    if let Some(session_user) = session_user.as_ref()
        && !crate::cas_hosting::has_application_access(state, &session_user.user.id, app_code)
            .await?
    {
        return Err(ApiError::forbidden(Messages::get0(
            "error.communal.app.access_denied",
        )));
    }
    let Some(session_user) = session_user else {
        return Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await);
    };
    let gate = crate::consent::enforce_consent_gate(
        state.consent.as_ref(),
        crate::consent::ConsentGateRequest {
            app_id: &config.app_id,
            app_code,
            protocol: crate::consent::ConsentProtocol::Form,
            scopes: &[],
            user_id: &session_user.user.id,
            resume: request.resume_request(),
            redirect_uri: None,
            state: None,
            prompt_none: false,
            auth_public_base_url: &crate::auth_public_base_url(),
        },
    )
    .await
    .map_err(ApiError::from)?;
    match gate {
        crate::consent::ConsentGateOutcome::Proceed => {}
        crate::consent::ConsentGateOutcome::Redirect { url, .. } => {
            return Ok(crate::cas_hosting::redirect_response(url));
        }
        crate::consent::ConsentGateOutcome::ConsentRequired => {
            return Err(ApiError::rejection(
                axum::http::StatusCode::INTERNAL_SERVER_ERROR,
                Messages::get0("error.auth.consent.save_failed"),
            ));
        }
    }
    let is_html = request.is_html();
    let store = PostgresAppAccountStore::new(state.pool.clone());
    let secret = match store.aes_secret().await {
        Ok(secret) => secret,
        Err(_) => return Ok(form_server_error(is_html)),
    };
    let authorization_service = Arc::new(UcFormAuthorizationService {
        store: PostgresAppAccountStore::new(state.pool.clone()),
    });
    let provider = FormAuthenticationTokenProvider::new(
        authorization_service,
        Arc::new(AesSecretCredentialDecoder::new(secret)),
    );
    let principal = ProtocolPrincipal::authenticated(session_user.user.clone());
    let audit_actor = crate::protocol_audit::actor_from_session_user(&session_user);
    let audit_failure_actor = crate::protocol_audit::ProtocolAuditActor {
        provider_type: Some("form"),
        ..crate::protocol_audit::actor_from_session_user(&session_user)
    };
    let audit_target = crate::protocol_audit::application_target(&config.app_id, &config.app_name);
    match handle_form_authentication_request(Some(&config), Some(principal), &provider, is_html)
        .await
    {
        Ok(FormAuthenticationEndpointResult::Continue) => Ok(protocol_unauthorized_response(
            state,
            &request.headers,
            &request.unauthorized_context(),
        )
        .await),
        Ok(FormAuthenticationEndpointResult::Response(response)) => {
            let success = response.status == axum::http::StatusCode::OK
                && response.content_type == Some("text/html");
            crate::protocol_audit::publish_protocol_authentication(
                state,
                &request.headers,
                EventType::AppSso,
                if success {
                    EventStatus::Success
                } else {
                    EventStatus::Fail
                },
                audit_target,
                if success {
                    &audit_actor
                } else {
                    &audit_failure_actor
                },
            );
            if success {
                crate::logout_notification::register_session_application(
                    state,
                    &session_user.session_id,
                    &config.app_id,
                    &session_user.user.id,
                    "form",
                )
                .await;
            }
            Ok(form_endpoint_response_to_http(response))
        }
        Err(error) => Err(ApiError::Internal(Box::new(error))),
    }
}

#[cfg(test)]
mod tests {
    use axum::http::StatusCode;

    use super::*;

    #[test]
    fn maps_form_endpoint_responses_to_http_with_utf8_charset() {
        let response = form_endpoint_response_to_http(FormEndpointResponse {
            status: StatusCode::OK,
            content_type: Some("text/html"),
            body: "<html></html>".to_string(),
        });
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get(axum::http::header::CONTENT_TYPE)
                .unwrap(),
            "text/html;charset=UTF-8"
        );
    }

    #[test]
    fn maps_json_form_errors_with_json_content_type() {
        let error = FormError::with_details(
            FormErrorCodes::APP_ACCOUNT_NOT_EXIST,
            Some("missing".to_string()),
            Some(FORM_ERROR_URI.to_string()),
        );
        let response = form_error_response_to_http(&error, false);
        assert_eq!(response.status(), StatusCode::OK);
        assert_eq!(
            response
                .headers()
                .get(axum::http::header::CONTENT_TYPE)
                .unwrap(),
            "application/json;charset=UTF-8"
        );
        let html = form_error_response_to_http(&error, true);
        assert_eq!(html.status(), StatusCode::BAD_REQUEST);
    }

    #[test]
    fn converts_protocol_enum_codes_and_legacy_enum_names_from_database_values() {
        assert_eq!(parse_form_encrypt_type("aes"), Some(FormEncryptType::Aes));
        assert_eq!(parse_form_encrypt_type("AES"), Some(FormEncryptType::Aes));
        assert_eq!(
            parse_form_encrypt_type("Base64"),
            Some(FormEncryptType::Base64)
        );
        assert_eq!(parse_form_submit_type("post"), Some(FormSubmitType::Post));
        assert_eq!(parse_form_submit_type("GET"), Some(FormSubmitType::Get));
        assert_eq!(parse_form_encrypt_type("unknown"), None);
    }
}
