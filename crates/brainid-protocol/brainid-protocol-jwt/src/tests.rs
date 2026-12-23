use std::collections::{HashMap, HashSet};
use std::sync::{Arc, Mutex};
use std::time::Duration as StdDuration;

use base64::Engine;
use chrono::{Duration, Utc};
use serde_json::{Value, json};

use brainid_application_jwt::JwtProtocolConfig;
use brainid_communal::constant::protocol_constants::jwt_endpoint_constants::JWT_SSO_PATH;
use brainid_communal::enums::app::{JwtBindingType, JwtIdTokenSubjectType};
use brainid_support::crypto::{
    generate_rsa_key_pair, pem_encode, private_key_der, public_key_der, sha256_hex,
};
use brainid_support::i18n::Messages;

use crate::authentication::{
    JwtLoginAuthenticationToken, JwtLoginAuthenticationTokenProvider, JwtLoginOutcome,
    JwtLogoutAuthenticationConverter, JwtLogoutAuthenticationProvider,
    JwtLogoutAuthenticationToken, JwtRequestAuthenticationTokenConverter,
};
use crate::authorization::{
    InMemoryJwtAuthorizationService, JwtAuthentication, JwtAuthorizationService, JwtLoginAccount,
    JwtRedisStore, JwtStoreError, RedisJwtAuthorizationService,
};
use crate::constant::{JWT_ERROR_URI, JWT_PROTOCOL_CACHE_PREFIX};
use crate::endpoint::{failure_response, render_login_redirect_page};
use crate::error::{JwtAuthenticationException, JwtError, JwtErrorCodes};
use crate::principal::JwtPrincipal;
use crate::token::{
    IdTokenContext, IdTokenGenerator, JwtIdTokenGenerator, JwtTokenErrorKind, JwtUtils,
};

fn rsa_key_pair() -> (String, String) {
    let (private_key, public_key) =
        generate_rsa_key_pair(2048).expect("RSA key generation succeeds");
    let private_pem = pem_encode(
        "PRIVATE KEY",
        &private_key_der(&private_key).expect("private key DER"),
    );
    let public_pem = pem_encode(
        "PUBLIC KEY",
        &public_key_der(&public_key).expect("public key DER"),
    );
    (private_pem, public_pem)
}

#[test]
fn generates_verifiable_id_token_with_expected_claims() {
    let (private_key, public_key) = rsa_key_pair();
    let context = IdTokenContext {
        issuer: "https://idp.example.com".to_string(),
        subject: "alice".to_string(),
        audience: "app-code".to_string(),
        session_id: "session-id".to_string(),
        id_token_time_to_live: Duration::minutes(5),
        private_key,
    };
    let id_token = JwtIdTokenGenerator
        .generate(&context)
        .expect("token generation succeeds");
    let claims = JwtUtils::parser_token(&id_token.token_value, &public_key).expect("token parses");

    let header_part = id_token.token_value.split('.').next().expect("header part");
    let header: serde_json::Value = serde_json::from_slice(
        &base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(header_part)
            .expect("header base64"),
    )
    .expect("header json");
    assert_eq!(header, json!({"alg": "RS256"}));

    assert_eq!(claims.issuer(), Some("https://idp.example.com"));
    assert_eq!(claims.subject(), Some("alice"));
    assert_eq!(claims.audience(), vec!["app-code".to_string()]);
    assert_eq!(
        claims.issue_time().expect("iat").timestamp(),
        id_token.issued_at.timestamp()
    );
    assert_eq!(
        claims.expiration_time().expect("exp").timestamp(),
        id_token.expires_at.timestamp()
    );
    assert_eq!(
        claims.expiration_time().expect("exp").timestamp()
            - claims.issue_time().expect("iat").timestamp(),
        300
    );
    assert_eq!(claims.additional_claims().len(), 0);
    assert!(!claims.additional_claims().contains_key("sid"));
}

#[test]
fn rejects_tampered_expired_and_wrong_key_tokens() {
    let (private_key, public_key) = rsa_key_pair();
    let (_, other_public_key) = rsa_key_pair();
    let context = IdTokenContext {
        issuer: "https://idp.example.com".to_string(),
        subject: "alice".to_string(),
        audience: "app-code".to_string(),
        session_id: String::new(),
        id_token_time_to_live: Duration::minutes(5),
        private_key: private_key.clone(),
    };
    let id_token = JwtIdTokenGenerator
        .generate(&context)
        .expect("token generation succeeds");
    let mut tampered = id_token.token_value.clone();
    let last = tampered.pop().expect("token is not empty");
    tampered.push(if last == 'A' { 'B' } else { 'A' });
    let error =
        JwtUtils::parser_token(&tampered, &public_key).expect_err("tampered token rejected");
    assert_eq!(error.kind(), JwtTokenErrorKind::InvalidSignature);
    assert_eq!(
        error.message(),
        Messages::get0("error.protocol.jwt.invalid_token")
    );
    assert!(JwtUtils::parser_token(&id_token.token_value, &other_public_key).is_err());

    let expired_context = IdTokenContext {
        id_token_time_to_live: Duration::seconds(-5),
        ..context
    };
    let expired = JwtIdTokenGenerator
        .generate(&expired_context)
        .expect("expired token still signs");
    let error = JwtUtils::parser_token(&expired.token_value, &public_key)
        .expect_err("expired token rejected");
    assert_eq!(error.kind(), JwtTokenErrorKind::Expired);
}

#[test]
fn token_generation_failure_uses_jwt_error_format() {
    let context = IdTokenContext {
        issuer: "https://idp.example.com".to_string(),
        subject: "alice".to_string(),
        audience: "app-code".to_string(),
        session_id: String::new(),
        id_token_time_to_live: Duration::minutes(1),
        private_key: "not-a-private-key".to_string(),
    };
    let error = JwtIdTokenGenerator
        .generate(&context)
        .expect_err("invalid key rejected");
    assert_eq!(
        error.error().error_code(),
        JwtErrorCodes::GENERATE_ID_TOKEN_ERROR
    );
    assert_eq!(error.error().uri(), Some(JWT_ERROR_URI));
}

#[test]
fn jwt_error_round_trips_through_json_parameters() {
    let error = JwtError::new(
        "invalid_request",
        Some("Invalid request".to_string()),
        Some(JWT_ERROR_URI.to_string()),
    );
    let json = error.to_json().expect("error serializes");
    let value: Value = serde_json::from_str(&json).expect("valid JSON");
    assert_eq!(value["error"], "invalid_request");
    assert_eq!(value["error_description"], "Invalid request");
    assert_eq!(value["error_uri"], JWT_ERROR_URI);
    let restored = JwtError::from_json(&json).expect("error deserializes");
    assert_eq!(restored, error);

    let without_optional = JwtError::with_code("server_error");
    let json = without_optional.to_json().expect("error serializes");
    assert!(!json.contains("error_description"));
    assert!(!json.contains("error_uri"));
    assert!(JwtError::from_json("{}").is_err());
    assert!(JwtError::from_json("not json").is_err());
    assert_eq!(error.to_string(), "[invalid_request] Invalid request");
}

#[test]
fn jwt_authentication_round_trips_as_java_polymorphic_json() {
    let issued_at = Utc::now();
    let authentication = JwtAuthentication::new(
        "token-value",
        "https://idp.example.com",
        "alice",
        "app-code",
        "client-id",
        JwtPrincipal::authenticated("user-id", "alice"),
        issued_at,
        issued_at + Duration::seconds(300),
    );
    assert!(!authentication.id.is_empty());
    let json = serde_json::to_string(&authentication).expect("authentication serializes");
    assert!(json.contains("clientId"));
    let value: Value = serde_json::from_str(&json).expect("valid JSON");
    assert_eq!(
        value["@class"],
        Value::String("cn.tolim.brainid.protocol.jwt.JwtAuthentication".to_string())
    );
    assert_eq!(
        value["principal"]["@class"],
        Value::String(
            "org.springframework.security.authentication.UsernamePasswordAuthenticationToken"
                .to_string()
        )
    );
    assert_eq!(
        value["principal"]["principal"]["@class"],
        Value::String("cn.tolim.brainid.support.security.userdetails.UserDetails".to_string())
    );
    assert_eq!(value["principal"]["principal"]["id"], "user-id");
    assert_eq!(value["principal"]["principal"]["username"], "alice");
    assert!(value["issuedAt"].is_number());
    assert!(value["expiresAt"].is_number());
    assert!(value.get("issued_at").is_none());
    let restored: JwtAuthentication =
        serde_json::from_str(&json).expect("authentication deserializes");
    assert_eq!(restored, authentication);
    assert_eq!(restored.principal.username, "alice");
    assert_eq!(restored.principal.id, "user-id");
    assert_eq!(restored.java_principal(), value["principal"]);
}

#[test]
fn jwt_authentication_keeps_the_java_polymorphic_principal_object() {
    let issued_at = Utc::now();
    let java_principal = json!({
        "@class": "org.springframework.security.authentication.UsernamePasswordAuthenticationToken",
        "authenticated": true,
        "authorities": ["java.util.Collections$UnmodifiableRandomAccessList", []],
        "credentials": null,
        "details": {
            "@class": "cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails",
            "sessionId": "session-1"
        },
        "principal": {
            "@class": "cn.tolim.brainid.support.security.userdetails.UserDetails",
            "id": "user-id",
            "username": "alice",
            "enabled": true,
            "authorities": ["java.util.Collections$UnmodifiableSet", []]
        }
    });
    let authentication = JwtAuthentication::new(
        "token-value",
        "https://idp.example.com",
        "alice",
        "app-code",
        "client-id",
        JwtPrincipal::authenticated("user-id", "alice"),
        issued_at,
        issued_at + Duration::seconds(300),
    )
    .with_java_principal(java_principal.clone());
    let serialized = serde_json::to_value(&authentication).expect("serializes");
    assert_eq!(serialized["principal"], java_principal);
    let restored: JwtAuthentication = serde_json::from_value(serialized).expect("deserializes");
    assert_eq!(
        restored.principal,
        JwtPrincipal::authenticated("user-id", "alice")
    );
    assert_eq!(restored.java_principal(), java_principal);
    assert_eq!(restored, authentication);
}

#[test]
fn jwt_authentication_accepts_the_java_mapper_json_layout() {
    let java_json = json!({
        "@class": "cn.tolim.brainid.protocol.jwt.JwtAuthentication",
        "audience": "app-code",
        "clientId": "client-id",
        "expiresAt": 1767225900.0,
        "id": "auth-id",
        "issuedAt": 1767225600.0,
        "issuer": "https://idp.example.com",
        "principal": {
            "@class": "org.springframework.security.authentication.UsernamePasswordAuthenticationToken",
            "authenticated": true,
            "authorities": ["java.util.Collections$UnmodifiableRandomAccessList", []],
            "credentials": null,
            "details": null,
            "principal": "alice"
        },
        "subject": "alice",
        "token": "token-value"
    });
    let restored: JwtAuthentication =
        serde_json::from_value(java_json).expect("Java mapper JSON deserializes");
    assert_eq!(restored.id, "auth-id");
    assert_eq!(restored.principal.username, "alice");
    assert_eq!(restored.issued_at.timestamp(), 1767225600);
    assert_eq!(restored.expires_at.timestamp(), 1767225900);
}

#[test]
fn in_memory_authorization_service_is_stateless() {
    let service = InMemoryJwtAuthorizationService;
    let authentication = sample_authentication();
    service.save(&authentication).expect("save is a no-op");
    assert_eq!(
        service.find_by_id(&authentication.id).expect("no error"),
        None
    );
    assert_eq!(
        service
            .find_by_token(&authentication.token)
            .expect("no error"),
        None
    );
    service.remove(&authentication).expect("remove is a no-op");
}

#[derive(Clone, Default)]
struct FakeRedisStore {
    values: Arc<Mutex<HashMap<String, String>>>,
    sets: Arc<Mutex<HashMap<String, HashSet<String>>>>,
    ttls: Arc<Mutex<HashMap<String, u64>>>,
}

impl JwtRedisStore for FakeRedisStore {
    fn set(&self, key: &str, value: &str, ttl: StdDuration) -> Result<(), String> {
        self.values
            .lock()
            .unwrap()
            .insert(key.to_string(), value.to_string());
        self.ttls
            .lock()
            .unwrap()
            .insert(key.to_string(), ttl.as_secs());
        Ok(())
    }

    fn get(&self, key: &str) -> Result<Option<String>, String> {
        Ok(self.values.lock().unwrap().get(key).cloned())
    }

    fn delete(&self, key: &str) -> Result<(), String> {
        self.values.lock().unwrap().remove(key);
        self.sets.lock().unwrap().remove(key);
        Ok(())
    }

    fn set_add(&self, key: &str, member: &str, ttl: StdDuration) -> Result<(), String> {
        self.sets
            .lock()
            .unwrap()
            .entry(key.to_string())
            .or_default()
            .insert(member.to_string());
        self.ttls
            .lock()
            .unwrap()
            .insert(key.to_string(), ttl.as_secs());
        Ok(())
    }

    fn set_remove(&self, key: &str, member: &str) -> Result<(), String> {
        if let Some(set) = self.sets.lock().unwrap().get_mut(key) {
            set.remove(member);
        }
        Ok(())
    }
}

fn sample_authentication() -> JwtAuthentication {
    let issued_at = Utc::now();
    JwtAuthentication::with_id(
        "auth-1",
        "token-value",
        "https://idp.example.com",
        "alice",
        "app-code",
        "client-1",
        JwtPrincipal::authenticated("user-id", "alice"),
        issued_at,
        issued_at + Duration::seconds(300),
    )
}

#[test]
fn redis_authorization_service_stores_correlation_keys_and_indexes() {
    let store = FakeRedisStore::default();
    let service = RedisJwtAuthorizationService::new(store.clone());
    let authentication = sample_authentication();
    service.save(&authentication).expect("save succeeds");

    let cid_key = format!("{JWT_PROTOCOL_CACHE_PREFIX}cid_to_authorizations:client-1");
    let id_key = format!("{JWT_PROTOCOL_CACHE_PREFIX}id_to_authorization:auth-1");
    let token_key = format!(
        "{JWT_PROTOCOL_CACHE_PREFIX}uid_to_authorizations:{}",
        sha256_hex("token-value")
    );
    let correlations_key = format!("{JWT_PROTOCOL_CACHE_PREFIX}id_to_correlations:auth-1");
    assert_eq!(service.cid_to_authorizations("client-1"), cid_key);
    let values = store.values.lock().unwrap();
    assert_eq!(values.get(&token_key), values.get(&id_key));
    drop(values);
    assert!(store.values.lock().unwrap().contains_key(&id_key));
    assert!(store.sets.lock().unwrap()[&cid_key].contains("auth-1"));
    let correlations = store.sets.lock().unwrap()[&correlations_key].clone();
    for key in [&cid_key, &id_key, &token_key, &correlations_key] {
        assert!(correlations.contains(key), "missing correlation {key}");
    }
    for key in [&cid_key, &id_key, &token_key, &correlations_key] {
        assert_eq!(store.ttls.lock().unwrap().get(key), Some(&300));
    }

    let by_id = service
        .find_by_id("auth-1")
        .expect("lookup succeeds")
        .expect("found");
    assert_eq!(by_id, authentication);
    let by_token = service
        .find_by_token("token-value")
        .expect("lookup succeeds")
        .expect("found");
    assert_eq!(by_token, authentication);

    service.remove(&authentication).expect("remove succeeds");
    assert!(
        service
            .find_by_id("auth-1")
            .expect("lookup succeeds")
            .is_none()
    );
    assert!(
        service
            .find_by_token("token-value")
            .expect("lookup succeeds")
            .is_none()
    );
    assert!(store.values.lock().unwrap().get(&id_key).is_none());
    assert!(store.values.lock().unwrap().get(&token_key).is_none());
    assert!(!store.sets.lock().unwrap().contains_key(&correlations_key));
    assert!(!store.sets.lock().unwrap()[&cid_key].contains("auth-1"));
}

#[test]
fn login_redirect_page_html_escapes_target_url() {
    let html = render_login_redirect_page(
        "https://sp.example.com/sso",
        "POST",
        "id-token",
        Some("\"><script>alert(document.domain)</script>"),
        "nonce-1",
    );
    assert!(!html.contains("<script>alert(document.domain)</script>"));
    assert!(html.contains("&lt;script&gt;alert(document.domain)&lt;/script&gt;"));
    assert!(html.contains("name=\"id_token\" value=\"id-token\""));
    assert!(html.contains("name=\"target_url\""));
    assert!(html.contains("action=\"https://sp.example.com/sso\" method=\"POST\""));
    let without_target = render_login_redirect_page(
        "https://sp.example.com/sso",
        "GET",
        "id-token",
        None,
        "nonce-2",
    );
    assert!(!without_target.contains("name=\"target_url\""));
    assert!(without_target.contains("method=\"GET\""));
}

#[test]
fn failure_response_maps_codes_and_formats() {
    let error = JwtError::new(
        "invalid_request",
        Some("Invalid request".to_string()),
        Some(JWT_ERROR_URI.to_string()),
    );
    let response = failure_response(&error, false).expect("response formats");
    assert_eq!(response.status, 400);
    assert_eq!(response.content_type, Some("application/json"));
    let value: Value = serde_json::from_str(&response.body).expect("JSON body");
    assert_eq!(value["error"], "invalid_request");

    let server_error = JwtError::new(
        JwtErrorCodes::SERVER_ERROR,
        Some("Failed".to_string()),
        Some(JWT_ERROR_URI.to_string()),
    );
    let response = failure_response(&server_error, false).expect("response formats");
    assert_eq!(response.status, 500);
    let html = failure_response(&server_error, true).expect("response formats");
    assert_eq!(html.status, 400);
    assert_eq!(html.content_type, None);
    assert_eq!(html.body, "[server_error] Failed");
    let exception = JwtAuthenticationException::new(error);
    assert_eq!(exception.to_string(), "Invalid request");
}

fn protocol_config(
    private_key: &str,
    public_key: &str,
    subject_type: JwtIdTokenSubjectType,
) -> JwtProtocolConfig {
    JwtProtocolConfig {
        app_id: "app-id".to_string(),
        app_name: "App".to_string(),
        client_id: "client-id".to_string(),
        client_secret: "client-secret".to_string(),
        app_code: "app-code".to_string(),
        app_template: "JWT".to_string(),
        redirect_url: Some("https://sp.example.com/sso".to_string()),
        target_link_url: Some("https://sp.example.com/target".to_string()),
        binding_type: Some(JwtBindingType::Post),
        id_token_time_to_live: Some("600".to_string()),
        jwt_public_key: Some(public_key.to_string()),
        jwt_private_key: Some(private_key.to_string()),
        id_token_subject_type: Some(subject_type),
        post_logout_redirect_uri: Some("https://app.example.com/logout".to_string()),
        configured: Some(true),
    }
}

#[test]
fn login_provider_uses_user_id_subject_and_generates_claims() {
    let (private_key, public_key) = rsa_key_pair();
    let config = protocol_config(&private_key, &public_key, JwtIdTokenSubjectType::UserId);
    let principal = JwtPrincipal::authenticated("user-id", "alice");
    let token = JwtLoginAuthenticationToken::new(
        principal.clone(),
        Some("https://sp.example.com/target".to_string()),
        config.clone(),
    );
    let provider = JwtLoginAuthenticationTokenProvider::new(&InMemoryJwtAuthorizationService);
    let outcome = provider
        .authenticate(token, "https://uc.example.com", "session-id")
        .expect("login succeeds");
    let JwtLoginOutcome::Authenticated(result) = outcome else {
        panic!("expected authenticated outcome");
    };
    let expected_issuer = format!(
        "https://uc.example.com{}",
        JWT_SSO_PATH.replace("{appCode}", "app-code")
    );
    let claims = JwtUtils::parser_token(&result.id_token.token_value, &public_key)
        .expect("generated token parses");
    assert_eq!(claims.subject(), Some("user-id"));
    assert_eq!(claims.issuer(), Some(expected_issuer.as_str()));
    assert_eq!(claims.audience(), vec!["app-code".to_string()]);
    assert_eq!(
        claims.expiration_time().expect("exp").timestamp()
            - claims.issue_time().expect("iat").timestamp(),
        600
    );
    assert_eq!(
        result.target_url.as_deref(),
        Some("https://sp.example.com/target")
    );
    assert_eq!(result.principal, principal);
    assert_eq!(result.config, config);
    assert!(!result.id.is_empty());
}

struct AccountAuthorizationService {
    account: Option<JwtLoginAccount>,
}

impl JwtAuthorizationService for AccountAuthorizationService {
    fn save(&self, _token: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn remove(&self, _authorization: &JwtAuthentication) -> Result<(), JwtStoreError> {
        Ok(())
    }

    fn find_by_id(&self, _id: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }

    fn find_by_token(&self, _token: &str) -> Result<Option<JwtAuthentication>, JwtStoreError> {
        Ok(None)
    }

    fn get_default_login_account(
        &self,
        _client: &crate::client::JwtRegisteredClient,
        _user: &JwtPrincipal,
    ) -> Option<JwtLoginAccount> {
        self.account.clone()
    }
}

#[test]
fn login_provider_resolves_app_user_subject_and_errors() {
    let (private_key, public_key) = rsa_key_pair();
    let config = protocol_config(&private_key, &public_key, JwtIdTokenSubjectType::AppUser);
    let principal = JwtPrincipal::authenticated("user-id", "alice");
    let account = JwtLoginAccount {
        app_id: "app-id".to_string(),
        user_id: "user-id".to_string(),
        username: "app-alice".to_string(),
        password: String::new(),
        is_default: true,
    };
    let service = AccountAuthorizationService {
        account: Some(account),
    };
    let provider = JwtLoginAuthenticationTokenProvider::new(&service);
    let outcome = provider
        .authenticate(
            JwtLoginAuthenticationToken::new(principal.clone(), None, config.clone()),
            "https://uc.example.com",
            "session-id",
        )
        .expect("login succeeds");
    let JwtLoginOutcome::Authenticated(result) = outcome else {
        panic!("expected authenticated outcome");
    };
    let claims = JwtUtils::parser_token(&result.id_token.token_value, &public_key)
        .expect("generated token parses");
    assert_eq!(claims.subject(), Some("app-alice"));

    let missing = AccountAuthorizationService { account: None };
    let provider = JwtLoginAuthenticationTokenProvider::new(&missing);
    let error = provider
        .authenticate(
            JwtLoginAuthenticationToken::new(principal, None, config),
            "https://uc.example.com",
            "session-id",
        )
        .expect_err("missing app account rejected");
    assert_eq!(
        error.error().error_code(),
        JwtErrorCodes::APP_ACCOUNT_NOT_EXIST
    );

    let provider = JwtLoginAuthenticationTokenProvider::new(&InMemoryJwtAuthorizationService);
    let outcome = provider
        .authenticate(
            JwtLoginAuthenticationToken::new(
                JwtPrincipal::anonymous(),
                None,
                protocol_config(&private_key, &public_key, JwtIdTokenSubjectType::UserId),
            ),
            "https://uc.example.com",
            "session-id",
        )
        .expect("anonymous principal is not authenticated");
    assert!(matches!(outcome, JwtLoginOutcome::NotAuthenticated));
}

#[test]
fn logout_provider_accepts_matching_redirect_uri_and_rejects_other() {
    let (private_key, public_key) = rsa_key_pair();
    let config = protocol_config(&private_key, &public_key, JwtIdTokenSubjectType::UserId);
    let principal = JwtPrincipal::authenticated("user-id", "alice");
    let token = JwtLogoutAuthenticationToken::new(
        principal.clone(),
        config.clone(),
        Some("https://app.example.com/logout".to_string()),
        Some("session-id".to_string()),
    );
    let accepted = JwtLogoutAuthenticationProvider
        .authenticate(token)
        .expect("matching redirect accepted");
    assert_eq!(
        accepted.post_logout_redirect_uri.as_deref(),
        Some("https://app.example.com/logout")
    );
    assert!(accepted.is_principal_authenticated());
    assert!(accepted.requires_session_logout());

    let token = JwtLogoutAuthenticationToken::new(
        principal,
        config,
        Some("https://evil.example.com".to_string()),
        Some("session-id".to_string()),
    );
    let error = JwtLogoutAuthenticationProvider
        .authenticate(token)
        .expect_err("mismatched redirect rejected");
    assert_eq!(error.error().error_code(), JwtErrorCodes::SERVER_ERROR);
    assert_eq!(
        error.error().description(),
        Some(Messages::get0("error.protocol.jwt.invalid_logout_request").as_str())
    );
}

#[test]
fn endpoint_converters_build_login_and_logout_tokens() {
    let (private_key, public_key) = rsa_key_pair();
    let config = protocol_config(&private_key, &public_key, JwtIdTokenSubjectType::UserId);
    let principal = JwtPrincipal::authenticated("user-id", "alice");
    let login = JwtRequestAuthenticationTokenConverter::convert(
        Some(principal.clone()),
        Some("https://sp.example.com/target".to_string()),
        Some(config.clone()),
    )
    .expect("login request converted");
    assert_eq!(login.principal, principal);
    assert_eq!(
        login.target_url.as_deref(),
        Some("https://sp.example.com/target")
    );
    assert_eq!(login.config, config);

    let error = JwtRequestAuthenticationTokenConverter::convert(None, None, None)
        .expect_err("missing context rejected");
    assert_eq!(error.error().error_code(), JwtErrorCodes::SERVER_ERROR);
    assert_eq!(error.error().uri(), Some(JWT_ERROR_URI));

    let logout = JwtLogoutAuthenticationConverter::convert(
        &["https://app.example.com/logout".to_string()],
        Some(config.clone()),
        Some(principal.clone()),
        Some("session-id".to_string()),
    )
    .expect("logout request converted");
    assert_eq!(logout.config.app_code, "app-code");
    assert_eq!(
        logout.post_logout_redirect_uri.as_deref(),
        Some("https://app.example.com/logout")
    );
    assert_eq!(logout.session_id.as_deref(), Some("session-id"));
    assert!(logout.is_principal_authenticated());

    let error = JwtLogoutAuthenticationConverter::convert(&[], Some(config.clone()), None, None)
        .expect_err("missing redirect rejected");
    assert_eq!(error.error().error_code(), JwtErrorCodes::INVALID_REQUEST);
    assert!(
        error
            .error()
            .description()
            .expect("description present")
            .contains("post_logout_redirect_uri")
    );
    let anonymous = JwtLogoutAuthenticationConverter::convert(
        &["https://app.example.com/logout".to_string()],
        Some(config),
        None,
        None,
    )
    .expect("anonymous logout converted");
    assert!(!anonymous.is_principal_authenticated());
    assert!(!anonymous.requires_session_logout());
}
