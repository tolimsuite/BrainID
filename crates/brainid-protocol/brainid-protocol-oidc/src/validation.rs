use std::collections::{BTreeMap, BTreeSet};

use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use brainid_support::crypto::{constant_time_equals, random_bytes, sha256};
use http::Method;
use serde_json::Value;

use crate::authorization::AuthorizationRequest;
use crate::client::RegisteredClient;
use crate::constants::{
    AUTHORIZATION_REQUEST_ERROR_URI, PKCE_ERROR_URI, TOKEN_REQUEST_ERROR_URI,
    client_authentication_methods, grant_types, parameter_names as params, pkce, response_types,
    scopes,
};
use crate::error::error_codes::*;
use crate::error::{ImplicitAuthorizationError, OAuth2Error};
use crate::principal::{PrincipalAuthentication, ascii_bytes};
use crate::request::{ImplicitRequestToken, PasswordGrantRequest};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct RequestParameters {
    values: BTreeMap<String, Vec<String>>,
}

impl RequestParameters {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn from_pairs<I, K, V>(pairs: I) -> Self
    where
        I: IntoIterator<Item = (K, V)>,
        K: Into<String>,
        V: Into<String>,
    {
        let mut parameters = Self::new();
        for (name, value) in pairs {
            parameters.add(name, value);
        }
        parameters
    }

    pub fn from_query(query: &str) -> Self {
        let mut parameters = Self::new();
        for (name, value) in url::form_urlencoded::parse(query.as_bytes()) {
            parameters.add(name.into_owned(), value.into_owned());
        }
        parameters
    }

    pub fn add(&mut self, name: impl Into<String>, value: impl Into<String>) {
        self.values
            .entry(name.into())
            .or_default()
            .push(value.into());
    }

    pub fn get_first(&self, name: &str) -> Option<&str> {
        self.values
            .get(name)
            .and_then(|values| values.first())
            .map(String::as_str)
    }

    pub fn values(&self, name: &str) -> &[String] {
        self.values.get(name).map(Vec::as_slice).unwrap_or(&[])
    }

    pub fn len(&self, name: &str) -> usize {
        self.values.get(name).map_or(0, Vec::len)
    }

    pub fn is_empty(&self) -> bool {
        self.values.is_empty()
    }

    pub fn iter(&self) -> impl Iterator<Item = (&String, &Vec<String>)> {
        self.values.iter()
    }
}

pub fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

fn split_scope(value: &str) -> BTreeSet<String> {
    value
        .split_whitespace()
        .filter(|entry| !entry.is_empty())
        .map(str::to_string)
        .collect()
}

fn additional_parameters(
    parameters: &RequestParameters,
    excluded: &[&str],
) -> BTreeMap<String, Value> {
    let mut additional = BTreeMap::new();
    for (name, values) in parameters.iter() {
        if excluded.iter().any(|excluded| excluded == name) {
            continue;
        }
        let value = if values.len() == 1 {
            Value::String(values[0].clone())
        } else {
            Value::Array(values.iter().cloned().map(Value::String).collect())
        };
        additional.insert(name.clone(), value);
    }
    additional
}

pub struct ImplicitRequestConverter;

impl ImplicitRequestConverter {
    pub fn convert(
        &self,
        method: &Method,
        parameters: &RequestParameters,
        authorization_uri: &str,
        current_principal: Option<PrincipalAuthentication>,
    ) -> Result<Option<ImplicitRequestToken>, ImplicitAuthorizationError> {
        let is_get = method == Method::GET;
        let is_oidc_post = method == Method::POST
            && parameters.get_first(params::RESPONSE_TYPE).is_some()
            && parameters
                .get_first(params::SCOPE)
                .is_some_and(|scope| has_text(scope) && scope.contains(scopes::OPENID));
        if !is_get && !is_oidc_post {
            return Ok(None);
        }
        let response_type = parameters.get_first(params::RESPONSE_TYPE);
        if !response_type.is_some_and(has_text) || parameters.len(params::RESPONSE_TYPE) != 1 {
            return Err(implicit_converter_error(
                INVALID_REQUEST,
                params::RESPONSE_TYPE,
            ));
        }
        let response_types: BTreeSet<String> = response_type.map(split_scope).unwrap_or_default();
        if response_types.is_empty()
            || response_types
                .iter()
                .any(|value| value != response_types::TOKEN && value != response_types::ID_TOKEN)
        {
            return Err(implicit_converter_error(
                UNSUPPORTED_RESPONSE_TYPE,
                params::RESPONSE_TYPE,
            ));
        }
        let client_id = parameters.get_first(params::CLIENT_ID);
        if !client_id.is_some_and(has_text) || parameters.len(params::CLIENT_ID) != 1 {
            return Err(implicit_converter_error(INVALID_REQUEST, params::CLIENT_ID));
        }
        let principal = current_principal.unwrap_or_else(PrincipalAuthentication::anonymous);
        let redirect_uri = parameters.get_first(params::REDIRECT_URI);
        if !redirect_uri.is_some_and(has_text) || parameters.len(params::REDIRECT_URI) != 1 {
            return Err(implicit_converter_error(
                INVALID_REQUEST,
                params::REDIRECT_URI,
            ));
        }
        let scope = parameters.get_first(params::SCOPE);
        if scope.is_some_and(has_text) && parameters.len(params::SCOPE) != 1 {
            return Err(implicit_converter_error(INVALID_REQUEST, params::SCOPE));
        }
        let scopes = scope.filter(|value| has_text(value)).map(split_scope);
        let state = parameters.get_first(params::STATE);
        if state.is_some_and(has_text) && parameters.len(params::STATE) != 1 {
            return Err(implicit_converter_error(INVALID_REQUEST, params::STATE));
        }
        let response_mode = parameters.get_first(params::RESPONSE_MODE);
        if response_mode.is_some_and(has_text) && parameters.len(params::RESPONSE_MODE) != 1 {
            return Err(implicit_converter_error(
                INVALID_REQUEST,
                params::RESPONSE_MODE,
            ));
        }
        let additional = additional_parameters(
            parameters,
            &[
                params::RESPONSE_TYPE,
                params::CLIENT_ID,
                params::REDIRECT_URI,
                params::SCOPE,
                params::RESPONSE_MODE,
                params::STATE,
            ],
        );
        Ok(Some(ImplicitRequestToken::new(
            authorization_uri,
            client_id.unwrap_or_default(),
            principal,
            redirect_uri.map(str::to_string),
            state.map(str::to_string),
            scopes,
            response_types,
            response_mode.map(str::to_string),
            Some(additional),
        )))
    }
}

fn implicit_converter_error(error_code: &str, parameter_name: &str) -> ImplicitAuthorizationError {
    ImplicitAuthorizationError::new(OAuth2Error::parameter(
        error_code,
        parameter_name,
        Some(AUTHORIZATION_REQUEST_ERROR_URI),
    ))
}

pub struct PasswordGrantConverter;

impl PasswordGrantConverter {
    pub fn convert(
        &self,
        parameters: &RequestParameters,
        client_principal: Option<crate::request::ClientPrincipal>,
    ) -> Result<Option<PasswordGrantRequest>, OAuth2Error> {
        let grant_type = parameters.get_first(params::GRANT_TYPE);
        if grant_type != Some(grant_types::PASSWORD) {
            return Ok(None);
        }
        let username = parameters.get_first(params::USERNAME);
        if !username.is_some_and(has_text) || parameters.len(params::USERNAME) != 1 {
            return Err(token_parameter_error(INVALID_REQUEST, params::USERNAME));
        }
        let password = parameters.get_first(params::PASSWORD);
        if !password.is_some_and(has_text) || parameters.len(params::PASSWORD) != 1 {
            return Err(token_parameter_error(INVALID_REQUEST, params::PASSWORD));
        }
        let scope = parameters.get_first(params::SCOPE);
        if scope.is_some_and(has_text) && parameters.len(params::SCOPE) != 1 {
            return Err(token_parameter_error(INVALID_REQUEST, params::SCOPE));
        }
        let requested_scopes = scope
            .filter(|value| has_text(value))
            .map(split_scope)
            .unwrap_or_default();
        let additional = additional_parameters(
            parameters,
            &[
                params::GRANT_TYPE,
                params::CLIENT_ID,
                params::USERNAME,
                params::PASSWORD,
            ],
        );
        Ok(Some(PasswordGrantRequest::new(
            username.unwrap_or_default(),
            password.unwrap_or_default(),
            requested_scopes,
            client_principal,
            additional,
        )))
    }
}

fn token_parameter_error(error_code: &str, parameter_name: &str) -> OAuth2Error {
    OAuth2Error::parameter(error_code, parameter_name, Some(TOKEN_REQUEST_ERROR_URI))
}

pub struct ImplicitRequestValidator;

impl ImplicitRequestValidator {
    pub fn validate(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        self.validate_redirect_uri(registered_client, request)?;
        self.validate_scope(registered_client, request)?;
        self.validate_grant_type(registered_client, request)?;
        self.validate_response_mode(registered_client, request)?;
        self.validate_nonce(registered_client, request)?;
        Ok(())
    }

    fn validate_nonce(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        if request
            .response_types
            .contains(crate::constants::response_types::ID_TOKEN)
            && !request
                .additional_parameter_str(params::NONCE)
                .is_some_and(has_text)
        {
            return Err(implicit_request_error(
                INVALID_REQUEST,
                params::NONCE,
                request,
                registered_client,
            ));
        }
        Ok(())
    }

    fn validate_scope(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        if !request.scopes.is_empty() && !request.scopes.is_subset(&registered_client.scopes) {
            return Err(implicit_request_error(
                INVALID_SCOPE,
                params::SCOPE,
                request,
                registered_client,
            ));
        }
        Ok(())
    }

    fn validate_grant_type(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        if !registered_client.has_grant_type(grant_types::IMPLICIT) {
            return Err(implicit_request_error(
                UNAUTHORIZED_CLIENT,
                params::CLIENT_ID,
                request,
                registered_client,
            ));
        }
        Ok(())
    }

    fn validate_redirect_uri(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        let requested_redirect_uri = request.redirect_uri.as_deref().unwrap_or_default();
        if has_text(requested_redirect_uri) {
            let requested = match url::Url::parse(requested_redirect_uri) {
                Ok(requested) if requested.fragment().is_none() => requested,
                _ => {
                    return Err(implicit_request_error(
                        INVALID_REQUEST,
                        params::REDIRECT_URI,
                        request,
                        registered_client,
                    ));
                }
            };
            let host = requested.host_str().unwrap_or_default().to_string();
            if !is_loopback_address(&host) {
                if !registered_client
                    .redirect_uris
                    .contains(requested_redirect_uri)
                {
                    return Err(implicit_request_error(
                        INVALID_REQUEST,
                        params::REDIRECT_URI,
                        request,
                        registered_client,
                    ));
                }
            } else {
                let mut valid = false;
                for registered_uri in &registered_client.redirect_uris {
                    if let Ok(mut registered) = url::Url::parse(registered_uri)
                        && registered.set_port(requested.port()).is_ok()
                        && registered == requested
                    {
                        valid = true;
                        break;
                    }
                }
                if !valid {
                    return Err(implicit_request_error(
                        INVALID_REQUEST,
                        params::REDIRECT_URI,
                        request,
                        registered_client,
                    ));
                }
            }
        } else if request.scopes.contains(scopes::OPENID)
            || registered_client.redirect_uris.len() != 1
        {
            return Err(implicit_request_error(
                INVALID_REQUEST,
                params::REDIRECT_URI,
                request,
                registered_client,
            ));
        }
        Ok(())
    }

    fn validate_response_mode(
        &self,
        registered_client: &RegisteredClient,
        request: &ImplicitRequestToken,
    ) -> Result<(), ImplicitAuthorizationError> {
        if let Some(response_mode) = request.response_mode.as_deref()
            && response_mode != params::FRAGMENT
        {
            return Err(implicit_request_error(
                INVALID_REQUEST,
                params::RESPONSE_MODE,
                request,
                registered_client,
            ));
        }
        Ok(())
    }
}

pub fn is_loopback_address(host: &str) -> bool {
    if !has_text(host) {
        return false;
    }
    if host == "[0:0:0:0:0:0:0:1]" || host == "[::1]" {
        return true;
    }
    let octets: Vec<&str> = host.split('.').collect();
    if octets.len() != 4 {
        return false;
    }
    let mut address = [0u16; 4];
    for (index, octet) in octets.iter().enumerate() {
        match octet.parse::<u16>() {
            Ok(value) => address[index] = value,
            Err(_) => return false,
        }
    }
    address[0] == 127 && address[1] <= 255 && address[2] <= 255 && (1..=255).contains(&address[3])
}

fn implicit_request_error(
    error_code: &str,
    parameter_name: &str,
    request: &ImplicitRequestToken,
    registered_client: &RegisteredClient,
) -> ImplicitAuthorizationError {
    let error = OAuth2Error::parameter(
        error_code,
        parameter_name,
        Some(AUTHORIZATION_REQUEST_ERROR_URI),
    );
    let mut redirect_uri = if has_text(request.redirect_uri.as_deref().unwrap_or_default()) {
        request.redirect_uri.clone()
    } else {
        registered_client.redirect_uris.iter().next().cloned()
    };
    if error_code == INVALID_REQUEST && parameter_name == params::REDIRECT_URI {
        redirect_uri = None;
    }
    let error_request = request
        .clone()
        .with_redirect_uri(redirect_uri)
        .with_authenticated();
    ImplicitAuthorizationError::with_request(error, error_request)
}

pub struct PasswordGrantValidator;

impl PasswordGrantValidator {
    pub fn validate(
        &self,
        registered_client: &RegisteredClient,
        request: &PasswordGrantRequest,
    ) -> Result<(), OAuth2Error> {
        if !request.scopes.is_empty() && !request.scopes.is_subset(&registered_client.scopes) {
            return Err(OAuth2Error::parameter(
                INVALID_SCOPE,
                params::SCOPE,
                Some(AUTHORIZATION_REQUEST_ERROR_URI),
            ));
        }
        if !registered_client.has_grant_type(grant_types::PASSWORD) {
            return Err(OAuth2Error::parameter(
                UNAUTHORIZED_CLIENT,
                params::CLIENT_ID,
                Some(AUTHORIZATION_REQUEST_ERROR_URI),
            ));
        }
        Ok(())
    }
}

pub fn generate_code_verifier() -> String {
    URL_SAFE_NO_PAD.encode(random_bytes(32))
}

pub fn code_challenge_s256(code_verifier: &str) -> String {
    let digest = sha256(&ascii_bytes(code_verifier));
    URL_SAFE_NO_PAD.encode(digest)
}

pub fn validate_pkce_authorization_request(
    registered_client: &RegisteredClient,
    additional_parameters: &BTreeMap<String, Value>,
) -> Result<(), OAuth2Error> {
    let code_challenge = additional_parameters
        .get(params::CODE_CHALLENGE)
        .and_then(Value::as_str);
    if code_challenge.is_some_and(has_text) {
        let code_challenge_method = additional_parameters
            .get(params::CODE_CHALLENGE_METHOD)
            .and_then(Value::as_str);
        if !code_challenge_method.is_some_and(has_text) || code_challenge_method != Some(pkce::S256)
        {
            return Err(OAuth2Error::parameter(
                INVALID_REQUEST,
                params::CODE_CHALLENGE_METHOD,
                Some(PKCE_ERROR_URI),
            ));
        }
    } else if registered_client.client_settings.require_proof_key {
        return Err(OAuth2Error::parameter(
            INVALID_REQUEST,
            params::CODE_CHALLENGE,
            Some(PKCE_ERROR_URI),
        ));
    }
    Ok(())
}

pub fn validate_pkce_token_request(
    registered_client: &RegisteredClient,
    authorization_request: &AuthorizationRequest,
    code_verifier: Option<&str>,
) -> Result<(), OAuth2Error> {
    let code_challenge = authorization_request
        .additional_parameters
        .get(params::CODE_CHALLENGE)
        .and_then(Value::as_str);
    if !code_challenge.is_some_and(has_text) {
        if registered_client.client_settings.require_proof_key
            || code_verifier.is_some_and(has_text)
        {
            return Err(OAuth2Error::parameter(
                INVALID_GRANT,
                params::CODE_CHALLENGE,
                None,
            ));
        }
        return Ok(());
    }
    let code_challenge = code_challenge.unwrap_or_default();
    let valid = match code_verifier.filter(|verifier| has_text(verifier)) {
        Some(verifier) => {
            let method = authorization_request
                .additional_parameters
                .get(params::CODE_CHALLENGE_METHOD)
                .and_then(Value::as_str);
            if method == Some(pkce::S256) {
                let computed = code_challenge_s256(verifier);
                constant_time_equals(computed.as_bytes(), code_challenge.as_bytes())
            } else {
                false
            }
        }
        None => false,
    };
    if valid {
        Ok(())
    } else {
        Err(OAuth2Error::parameter(
            INVALID_GRANT,
            params::CODE_VERIFIER,
            None,
        ))
    }
}

pub fn append_url(
    base: &str,
    query: &BTreeMap<String, String>,
    keys: &BTreeMap<String, String>,
    fragment: bool,
) -> Result<String, OAuth2Error> {
    let mut url = url::Url::parse(base).map_err(|_| OAuth2Error::new(SERVER_ERROR))?;
    let encoded_pairs: Vec<String> = query
        .iter()
        .map(|(key, value)| {
            let name = keys.get(key).map(String::as_str).unwrap_or(key.as_str());
            format!(
                "{}={}",
                urlencoding::encode(name),
                urlencoding::encode(value)
            )
        })
        .collect();
    if fragment {
        let existing = url.fragment().unwrap_or_default().to_string();
        let mut values = existing;
        for pair in encoded_pairs {
            if !values.is_empty() {
                values.push('&');
            }
            values.push_str(&pair);
        }
        url.set_fragment(if values.is_empty() {
            None
        } else {
            Some(&values)
        });
    } else {
        let existing = url.query().unwrap_or_default().to_string();
        let mut values = existing;
        for pair in encoded_pairs {
            if !values.is_empty() {
                values.push('&');
            }
            values.push_str(&pair);
        }
        url.set_query(if values.is_empty() {
            None
        } else {
            Some(&values)
        });
    }
    Ok(url.to_string())
}

pub fn form_parameters(method: &Method, query: &str, form_body: &str) -> RequestParameters {
    if method == Method::GET {
        RequestParameters::from_query(query)
    } else {
        RequestParameters::from_query(form_body)
    }
}

pub fn requires_authentication_method(client: &RegisteredClient) -> bool {
    client.has_authentication_method(client_authentication_methods::NONE)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::client::{ClientSettings, TokenSettings};

    fn implicit_client() -> RegisteredClient {
        RegisteredClient::builder()
            .id("registered-client")
            .client_id("client-id")
            .client_authentication_method(client_authentication_methods::NONE)
            .authorization_grant_type(grant_types::IMPLICIT)
            .redirect_uri("https://app.example.com/callback")
            .scope(scopes::OPENID)
            .client_settings(ClientSettings {
                require_authorization_consent: false,
                require_proof_key: false,
                token_endpoint_authentication_signing_algorithm: None,
                back_channel_logout_uri: None,
            })
            .token_settings(TokenSettings::default())
            .build()
    }

    fn implicit_request(response_mode: Option<&str>) -> ImplicitRequestToken {
        ImplicitRequestToken::new(
            "https://sso.example.com/oauth2/authorize",
            "client-id",
            PrincipalAuthentication::with_username("alice"),
            Some("https://app.example.com/callback".into()),
            Some("state".into()),
            Some(BTreeSet::from(["openid".to_string()])),
            BTreeSet::from(["id_token".to_string()]),
            response_mode.map(str::to_string),
            Some(BTreeMap::from([(
                "nonce".to_string(),
                Value::String("nonce-value".into()),
            )])),
        )
    }

    #[test]
    fn implicit_validator_requires_nonce_when_id_token_is_requested() {
        let validator = ImplicitRequestValidator;
        let client = implicit_client();
        let mut request = implicit_request(None);
        request.additional_parameters.clear();
        let error = validator.validate(&client, &request).unwrap_err();
        assert_eq!(error.error_code(), INVALID_REQUEST);
        let description = error.error.description.unwrap_or_default();
        assert!(description.contains("nonce"), "{description}");

        let token_only = ImplicitRequestToken::new(
            "https://sso.example.com/oauth2/authorize",
            "client-id",
            PrincipalAuthentication::with_username("alice"),
            Some("https://app.example.com/callback".into()),
            Some("state".into()),
            Some(BTreeSet::from(["openid".to_string()])),
            BTreeSet::from(["token".to_string()]),
            None,
            Some(BTreeMap::new()),
        );
        assert!(validator.validate(&client, &token_only).is_ok());
    }

    #[test]
    fn implicit_converter_rejects_hybrid_and_unknown_response_types() {
        for response_type in ["code id_token", "code token", "id_token token unknown"] {
            let parameters = RequestParameters::from_pairs([
                ("response_type", response_type),
                ("client_id", "client-id"),
                ("redirect_uri", "https://app.example.com/callback"),
                ("scope", "openid"),
                ("nonce", "nonce-value"),
            ]);
            let error = ImplicitRequestConverter
                .convert(
                    &Method::GET,
                    &parameters,
                    "https://sso.example.com/oauth2/authorize",
                    Some(PrincipalAuthentication::with_username("alice")),
                )
                .unwrap_err();
            assert_eq!(error.error_code(), UNSUPPORTED_RESPONSE_TYPE);
        }
    }

    #[test]
    fn implicit_converter_reads_parameters_and_additional_values() {
        let parameters = RequestParameters::from_pairs([
            ("response_type", "id_token"),
            ("client_id", "client-id"),
            ("redirect_uri", "https://app.example.com/callback"),
            ("scope", "openid profile"),
            ("state", "state-value"),
            ("nonce", "nonce-value"),
        ]);
        let converter = ImplicitRequestConverter;
        let token = converter
            .convert(
                &Method::GET,
                &parameters,
                "https://sso.example.com/oauth2/authorize",
                Some(PrincipalAuthentication::with_username("alice")),
            )
            .unwrap()
            .unwrap();
        assert_eq!(token.client_id, "client-id");
        assert_eq!(
            token.redirect_uri.as_deref(),
            Some("https://app.example.com/callback")
        );
        assert_eq!(
            token.scopes,
            BTreeSet::from(["openid".into(), "profile".into()])
        );
        assert_eq!(token.response_types, BTreeSet::from(["id_token".into()]));
        assert_eq!(token.state.as_deref(), Some("state-value"));
        assert_eq!(token.additional_parameters["nonce"], "nonce-value");
    }

    #[test]
    fn implicit_converter_rejects_requests_without_response_type() {
        let parameters = RequestParameters::from_pairs([
            ("client_id", "client-id"),
            ("redirect_uri", "https://app.example.com/callback"),
        ]);
        let error = ImplicitRequestConverter
            .convert(
                &Method::GET,
                &parameters,
                "https://sso.example.com/oauth2/authorize",
                None,
            )
            .unwrap_err();
        assert_eq!(error.error_code(), INVALID_REQUEST);
        assert!(error.error.description.is_some());
    }

    #[test]
    fn implicit_converter_ignores_unrelated_post_requests() {
        let parameters = RequestParameters::from_pairs([("response_type", "id_token")]);
        assert!(
            ImplicitRequestConverter
                .convert(
                    &Method::POST,
                    &parameters,
                    "https://sso.example.com/oauth2/authorize",
                    None
                )
                .unwrap()
                .is_none()
        );
    }

    #[test]
    fn implicit_validator_accepts_fragment_and_rejects_query_response_modes() {
        let client = implicit_client();
        let validator = ImplicitRequestValidator;
        assert!(validator.validate(&client, &implicit_request(None)).is_ok());
        assert!(
            validator
                .validate(&client, &implicit_request(Some("fragment")))
                .is_ok()
        );
        let query_error = validator
            .validate(&client, &implicit_request(Some("query")))
            .unwrap_err();
        assert_eq!(query_error.error_code(), INVALID_REQUEST);
        let mut token_request = implicit_request(Some("query"));
        token_request.response_types = BTreeSet::from(["token".to_string()]);
        let query_error = validator.validate(&client, &token_request).unwrap_err();
        assert_eq!(query_error.error_code(), INVALID_REQUEST);
        let mut token_fragment = token_request;
        token_fragment.response_mode = Some("fragment".into());
        assert!(validator.validate(&client, &token_fragment).is_ok());
        let error = validator
            .validate(&client, &implicit_request(Some("form_post")))
            .unwrap_err();
        assert_eq!(error.error_code(), INVALID_REQUEST);
    }

    #[test]
    fn implicit_validator_enforces_scope_grant_and_redirect_rules() {
        let client = implicit_client();
        let validator = ImplicitRequestValidator;
        let mut bad_scope = implicit_request(None);
        bad_scope.scopes.insert("admin".into());
        assert_eq!(
            validator
                .validate(&client, &bad_scope)
                .unwrap_err()
                .error_code(),
            INVALID_SCOPE
        );
        let mut request = implicit_request(None);
        request.redirect_uri = Some("https://evil.example.com/callback".into());
        assert_eq!(
            validator
                .validate(&client, &request)
                .unwrap_err()
                .error_code(),
            INVALID_REQUEST
        );
        request.redirect_uri = Some("https://app.example.com/callback#fragment".into());
        assert_eq!(
            validator
                .validate(&client, &request)
                .unwrap_err()
                .error_code(),
            INVALID_REQUEST
        );
        let mut authorization_grant_client = client.clone();
        authorization_grant_client
            .authorization_grant_types
            .remove(grant_types::IMPLICIT);
        assert_eq!(
            validator
                .validate(&authorization_grant_client, &implicit_request(None))
                .unwrap_err()
                .error_code(),
            UNAUTHORIZED_CLIENT
        );
        let loopback = RegisteredClient::builder()
            .id("registered-client")
            .client_id("client-id")
            .client_authentication_method(client_authentication_methods::NONE)
            .authorization_grant_type(grant_types::IMPLICIT)
            .redirect_uri("http://127.0.0.1/callback")
            .scope(scopes::OPENID)
            .client_settings(ClientSettings {
                require_proof_key: false,
                ..Default::default()
            })
            .build();
        let mut loopback_request = implicit_request(None);
        loopback_request.redirect_uri = Some("http://127.0.0.1:4321/callback".into());
        assert!(validator.validate(&loopback, &loopback_request).is_ok());
        loopback_request.redirect_uri = Some("http://127.0.0.2:4321/callback".into());
        assert!(validator.validate(&loopback, &loopback_request).is_err());
    }

    #[test]
    fn implicit_error_request_keeps_validated_redirect_and_drops_invalid_one() {
        let client = implicit_client();
        let mut request = implicit_request(None);
        request.scopes.insert("admin".into());
        let error = ImplicitRequestValidator
            .validate(&client, &request)
            .unwrap_err();
        let redirect = error.request.unwrap().redirect_uri;
        assert_eq!(
            redirect.as_deref(),
            Some("https://app.example.com/callback")
        );
        let mut invalid_redirect = implicit_request(None);
        invalid_redirect.redirect_uri = Some("https://evil.example.com/callback".into());
        let error = ImplicitRequestValidator
            .validate(&client, &invalid_redirect)
            .unwrap_err();
        assert!(error.request.unwrap().redirect_uri.is_none());
    }

    #[test]
    fn password_converter_reads_password_grant_and_rejects_missing_password() {
        let converter = PasswordGrantConverter;
        let parameters = RequestParameters::from_pairs([
            ("grant_type", "password"),
            ("username", "alice"),
            ("password", "secret"),
            ("scope", "openid profile"),
        ]);
        let request = converter.convert(&parameters, None).unwrap().unwrap();
        assert_eq!(request.username, "alice");
        assert_eq!(request.password, "secret");
        assert_eq!(
            request.scopes,
            BTreeSet::from(["openid".into(), "profile".into()])
        );
        assert_eq!(request.additional_parameters["scope"], "openid profile");
        let missing_password =
            RequestParameters::from_pairs([("grant_type", "password"), ("username", "alice")]);
        let error = converter.convert(&missing_password, None).unwrap_err();
        assert_eq!(error.error_code, INVALID_REQUEST);
        let other_grant = RequestParameters::from_pairs([("grant_type", "authorization_code")]);
        assert!(converter.convert(&other_grant, None).unwrap().is_none());
    }

    #[test]
    fn password_validator_checks_scope_and_grant_type() {
        let client = implicit_client();
        let validator = PasswordGrantValidator;
        let allowed = PasswordGrantRequest::new(
            "alice",
            "secret",
            BTreeSet::from(["openid".into()]),
            None,
            BTreeMap::new(),
        );
        assert_eq!(
            validator
                .validate(&client, &allowed)
                .unwrap_err()
                .error_code,
            UNAUTHORIZED_CLIENT
        );
        let mut password_client = client;
        password_client
            .authorization_grant_types
            .insert(grant_types::PASSWORD.into());
        assert!(validator.validate(&password_client, &allowed).is_ok());
        let too_wide = PasswordGrantRequest::new(
            "alice",
            "secret",
            BTreeSet::from(["admin".into()]),
            None,
            BTreeMap::new(),
        );
        assert_eq!(
            validator
                .validate(&password_client, &too_wide)
                .unwrap_err()
                .error_code,
            INVALID_SCOPE
        );
    }

    #[test]
    fn pkce_s256_challenge_round_trips_and_validates() {
        let verifier = generate_code_verifier();
        assert_eq!(verifier.len(), 43);
        assert!(
            verifier
                .chars()
                .all(|character| character.is_ascii_alphanumeric()
                    || character == '-'
                    || character == '_')
        );
        let challenge = code_challenge_s256(&verifier);
        assert_eq!(code_challenge_s256(&verifier), challenge);
        let request = AuthorizationRequest::authorization_code("client-id")
            .additional_parameter("code_challenge", challenge)
            .additional_parameter("code_challenge_method", "S256");
        let client = implicit_client();
        assert!(validate_pkce_token_request(&client, &request, Some(&verifier)).is_ok());
        assert_eq!(
            validate_pkce_token_request(&client, &request, Some("wrong"))
                .unwrap_err()
                .error_code,
            INVALID_GRANT
        );
    }

    #[test]
    fn pkce_authorization_validation_requires_s256_when_proof_key_is_required() {
        let mut client = implicit_client();
        client.client_settings.require_proof_key = true;
        let error = validate_pkce_authorization_request(&client, &BTreeMap::new()).unwrap_err();
        assert_eq!(error.error_code, INVALID_REQUEST);
        assert_eq!(
            error.description.unwrap(),
            OAuth2Error::parameter(INVALID_REQUEST, "code_challenge", Some(PKCE_ERROR_URI))
                .description
                .unwrap()
        );
        let challenge =
            BTreeMap::from([("code_challenge".to_string(), Value::String("abc".into()))]);
        assert!(validate_pkce_authorization_request(&client, &challenge).is_err());
        let s256 = BTreeMap::from([
            ("code_challenge".to_string(), Value::String("abc".into())),
            (
                "code_challenge_method".to_string(),
                Value::String("S256".into()),
            ),
        ]);
        assert!(validate_pkce_authorization_request(&client, &s256).is_ok());
    }

    #[test]
    fn append_url_encodes_query_and_fragment_payloads() {
        let query = BTreeMap::from([("token".to_string(), "access token".to_string())]);
        let keys = BTreeMap::new();
        let fragmented = append_url("https://app.example.com/cb", &query, &keys, true).unwrap();
        assert_eq!(
            fragmented,
            "https://app.example.com/cb#token=access%20token"
        );
        let queried = append_url(
            "https://app.example.com/cb?existing=1",
            &query,
            &keys,
            false,
        )
        .unwrap();
        assert_eq!(
            queried,
            "https://app.example.com/cb?existing=1&token=access%20token"
        );
        let renamed = BTreeMap::from([("token".to_string(), "access_token".to_string())]);
        let output = append_url("https://app.example.com/cb#keep", &query, &renamed, true).unwrap();
        assert_eq!(
            output,
            "https://app.example.com/cb#keep&access_token=access%20token"
        );
    }
}
