use std::collections::BTreeMap;

use serde_json::Value;

use crate::constants::{OIDC_ERROR_URI, parameter_names as params};
use crate::error::{OAuth2Error, error_codes};
use crate::request::ImplicitAccessTokenAuthentication;
use crate::token::OAuth2Token;
use crate::validation::{append_url, has_text};

pub fn authorization_code_success_redirect(
    redirect_uri: &str,
    code: Option<&str>,
    state: Option<&str>,
) -> Result<String, OAuth2Error> {
    let mut query = BTreeMap::new();
    query.insert(
        params::CODE.to_string(),
        code.unwrap_or_default().to_string(),
    );
    if let Some(state) = state.filter(|state| has_text(state)) {
        query.insert(params::STATE.to_string(), state.to_string());
    }
    append_url(redirect_uri, &query, &BTreeMap::new(), false)
}

pub fn authorization_error_redirect(
    redirect_uri: &str,
    error: &OAuth2Error,
    state: Option<&str>,
) -> Result<String, OAuth2Error> {
    let mut query = BTreeMap::new();
    query.insert(params::ERROR.to_string(), error.error_code.clone());
    if let Some(description) = error
        .description
        .as_deref()
        .filter(|description| has_text(description))
    {
        query.insert(
            params::ERROR_DESCRIPTION.to_string(),
            description.to_string(),
        );
    }
    query.insert(params::ERROR_URI.to_string(), OIDC_ERROR_URI.to_string());
    if let Some(state) = state.filter(|state| has_text(state)) {
        query.insert(params::STATE.to_string(), state.to_string());
    }
    append_url(redirect_uri, &query, &BTreeMap::new(), false)
}

pub fn implicit_success_redirect(
    authentication: &ImplicitAccessTokenAuthentication,
) -> Result<String, OAuth2Error> {
    let additional = &authentication.additional_parameters;
    let redirect_uri = additional
        .get(params::REDIRECT_URI)
        .and_then(Value::as_str)
        .ok_or_else(|| OAuth2Error::new(error_codes::SERVER_ERROR))?;
    let response_type = additional
        .get(params::RESPONSE_TYPE)
        .and_then(Value::as_str)
        .unwrap_or_default();
    let response_types: Vec<&str> = response_type.split_whitespace().collect();
    let mut vars = BTreeMap::new();
    if response_types.contains(&crate::constants::response_types::TOKEN) {
        let access_token = authentication
            .access_token
            .as_ref()
            .ok_or_else(|| OAuth2Error::new(error_codes::SERVER_ERROR))?;
        vars.insert(
            params::TOKEN_TYPE.to_string(),
            access_token.token_type.clone(),
        );
        vars.insert(
            params::ACCESS_TOKEN.to_string(),
            access_token.token_value.clone(),
        );
        if let (Some(issued_at), Some(expires_at)) =
            (access_token.issued_at(), access_token.expires_at())
        {
            vars.insert(
                params::EXPIRES_IN.to_string(),
                (expires_at - issued_at).num_seconds().to_string(),
            );
        }
    }
    if response_types.contains(&crate::constants::response_types::ID_TOKEN) {
        let id_token = additional
            .get(params::ID_TOKEN)
            .and_then(Value::as_str)
            .ok_or_else(|| OAuth2Error::new(error_codes::SERVER_ERROR))?;
        vars.insert(params::ID_TOKEN.to_string(), id_token.to_string());
    }
    if let Some(state) = additional
        .get(params::STATE)
        .and_then(Value::as_str)
        .filter(|state| has_text(state))
    {
        vars.insert(params::STATE.to_string(), state.to_string());
    }
    let response_mode = additional
        .get(params::RESPONSE_MODE)
        .and_then(Value::as_str)
        .unwrap_or_default();
    let fragment = response_mode.is_empty() || response_mode == params::FRAGMENT;
    append_url(redirect_uri, &vars, &BTreeMap::new(), fragment)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::client::{ClientSettings, RegisteredClient, TokenSettings};
    use crate::constants::client_authentication_methods;
    use crate::request::ClientPrincipal;
    use crate::token::OAuth2AccessToken;
    use chrono::{Duration, Utc};

    fn implicit_authentication(
        response_types: &str,
        response_mode: Option<&str>,
    ) -> ImplicitAccessTokenAuthentication {
        let client = RegisteredClient::builder()
            .id("app")
            .client_id("client-id")
            .client_authentication_method(client_authentication_methods::NONE)
            .client_settings(ClientSettings {
                require_proof_key: false,
                ..Default::default()
            })
            .token_settings(TokenSettings::default())
            .build();
        let issued_at = Utc::now();
        let mut additional = BTreeMap::new();
        additional.insert(
            params::REDIRECT_URI.to_string(),
            Value::String("https://app.example.com/callback".into()),
        );
        additional.insert(
            params::STATE.to_string(),
            Value::String("state value".into()),
        );
        additional.insert(
            params::RESPONSE_TYPE.to_string(),
            Value::String(response_types.into()),
        );
        additional.insert(
            params::ID_TOKEN.to_string(),
            Value::String("id-token".into()),
        );
        if let Some(response_mode) = response_mode {
            additional.insert(
                params::RESPONSE_MODE.to_string(),
                Value::String(response_mode.into()),
            );
        }
        ImplicitAccessTokenAuthentication {
            registered_client: client.clone(),
            client_principal: ClientPrincipal::authenticated(client, "none"),
            access_token: Some(OAuth2AccessToken::bearer(
                "access-token",
                Some(issued_at),
                Some(issued_at + Duration::seconds(300)),
                Default::default(),
            )),
            additional_parameters: additional,
        }
    }

    #[test]
    fn builds_code_success_and_error_redirects() {
        let success = authorization_code_success_redirect(
            "https://app.example.com/callback?existing=1",
            Some("code-value"),
            Some("state value"),
        )
        .unwrap();
        assert_eq!(
            success,
            "https://app.example.com/callback?existing=1&code=code-value&state=state%20value"
        );
        let error = OAuth2Error::described(error_codes::INVALID_REQUEST, "bad request")
            .with_uri("https://ignored.example.com");
        let redirect =
            authorization_error_redirect("https://app.example.com/callback", &error, Some("state"))
                .unwrap();
        assert!(redirect.contains("error=invalid_request"));
        assert!(redirect.contains("error_description=bad%20request"));
        assert!(redirect.contains(&format!(
            "error_uri={}",
            urlencoding::encode(OIDC_ERROR_URI)
        )));
        assert!(redirect.contains("state=state"));
    }

    #[test]
    fn implicit_redirect_defaults_to_fragment_and_honors_query_mode() {
        let authentication = implicit_authentication("token id_token", None);
        let redirect = implicit_success_redirect(&authentication).unwrap();
        let url = url::Url::parse(&redirect).unwrap();
        assert!(url.query().is_none());
        let fragment = url.fragment().unwrap();
        assert!(fragment.contains("access_token=access-token"));
        assert!(fragment.contains("token_type=Bearer"));
        assert!(fragment.contains("expires_in=300"));
        assert!(fragment.contains("id_token=id-token"));
        assert!(fragment.contains("state=state%20value"));

        let query_authentication = implicit_authentication("token", Some("query"));
        let redirect = implicit_success_redirect(&query_authentication).unwrap();
        let url = url::Url::parse(&redirect).unwrap();
        assert!(url.fragment().is_none());
        let query = url.query().unwrap();
        assert!(query.contains("access_token=access-token"));
        assert!(query.contains("token_type=Bearer"));
        assert!(!query.contains("id_token"));
    }

    #[test]
    fn implicit_redirect_fails_without_redirect_uri_or_tokens() {
        let mut authentication = implicit_authentication("token", None);
        authentication.access_token = None;
        let error = implicit_success_redirect(&authentication).unwrap_err();
        assert_eq!(error.error_code, error_codes::SERVER_ERROR);
    }
}
