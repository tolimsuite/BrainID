mod support;

use std::collections::BTreeSet;
use std::sync::{Arc, Barrier, Condvar, Mutex};

use brainid_protocol_oidc::authorization::OAuth2Authorization;
use brainid_protocol_oidc::client::{RegisteredClient, TokenSettings};
use brainid_protocol_oidc::constants::OIDC_PROTOCOL_CACHE_PREFIX;
use brainid_protocol_oidc::error::{OidcError, error_codes};
use brainid_protocol_oidc::providers::RefreshTokenAuthenticationProvider;
use brainid_protocol_oidc::request::{ClientPrincipal, RefreshTokenGrantRequest};
use brainid_protocol_oidc::services::{
    AuthorizationService, InMemoryAuthorizationService, generate_key,
};
use brainid_protocol_oidc::token::{OAuth2AccessToken, OAuth2RefreshToken, TokenType};
use brainid_protocol_oidc::token_generation::ExchangeLock;
use chrono::{Duration, Utc};
use serde_json::Value;
use support::*;

const STORED_REFRESH_TOKEN: &str = "stored-refresh-token";
const PRESENTED_REFRESH_TOKEN: &str = "presented-refresh-token";
const RETIRED_REFRESH_TOKEN: &str = "retired-refresh-token";

fn registered_client(reuse_refresh_tokens: bool) -> RegisteredClient {
    let mut client = client(
        &["refresh_token"],
        &["openid"],
        "https://app.example.com/callback",
    );
    client.token_settings = TokenSettings {
        reuse_refresh_tokens,
        ..TokenSettings::default()
    };
    client
}

fn authorization(client: &RegisteredClient, refresh_token: &str) -> OAuth2Authorization {
    let now = Utc::now();
    OAuth2Authorization::new(
        client.id.clone(),
        "alice",
        "refresh_token",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_refresh_token(OAuth2RefreshToken::new(
        refresh_token,
        Some(now),
        Some(now + Duration::seconds(3600)),
    ))
}

fn request(
    client: &RegisteredClient,
    token: &str,
    requested_scopes: BTreeSet<String>,
) -> RefreshTokenGrantRequest {
    RefreshTokenGrantRequest::new(
        token,
        Some(ClientPrincipal::authenticated(client.clone(), "none")),
        requested_scopes,
    )
}

struct AlwaysReturnsAuthorization(Arc<InMemoryAuthorizationService>);

impl AuthorizationService for AlwaysReturnsAuthorization {
    fn save(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.0.save(authorization)
    }

    fn remove(&self, authorization: &OAuth2Authorization) -> Result<(), OidcError> {
        self.0.remove(authorization)
    }

    fn find_by_id(&self, id: &str) -> Result<Option<OAuth2Authorization>, OidcError> {
        self.0.find_by_id(id)
    }

    fn find_by_token(
        &self,
        _token: &str,
        _token_type: Option<TokenType>,
    ) -> Result<Option<OAuth2Authorization>, OidcError> {
        self.0.find_by_id("authorization-id")
    }
}

#[test]
fn rejects_refresh_token_that_does_not_match_the_authorization() {
    let client = registered_client(true);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&client, STORED_REFRESH_TOKEN))
        .unwrap();
    let service: Arc<dyn AuthorizationService> = Arc::new(AlwaysReturnsAuthorization(service));
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = RefreshTokenAuthenticationProvider::new(service, generator.clone(), lock);
    let error = provider
        .authenticate(&request(&client, PRESENTED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(generator.call_count(), 0);
}

#[test]
fn rejects_concurrent_refresh_while_another_request_holds_the_lease() {
    let client = registered_client(true);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&client, STORED_REFRESH_TOKEN))
        .unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::contended());
    let provider =
        RefreshTokenAuthenticationProvider::new(service.clone(), generator.clone(), lock.clone());
    let error = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(generator.call_count(), 0);
    assert_eq!(lock.unlock_count(), 0);
}

#[test]
fn hashes_the_authorization_for_the_refresh_lease_and_releases_it() {
    let client = registered_client(true);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&client, PRESENTED_REFRESH_TOKEN))
        .unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = RefreshTokenAuthenticationProvider::new(service, generator, lock.clone());
    provider
        .authenticate(&request(&client, PRESENTED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap();
    let (key, ttl) = lock.last_try().unwrap();
    assert_eq!(
        key,
        format!(
            "{OIDC_PROTOCOL_CACHE_PREFIX}refresh_token_exchange_lock:{}",
            generate_key("authorization-id")
        )
    );
    assert!(!key.contains(PRESENTED_REFRESH_TOKEN));
    assert_eq!(ttl, Duration::seconds(30));
    assert_eq!(
        lock.unlock_calls.lock().unwrap().as_slice(),
        &[(key, "lease-token".to_string())]
    );
}

#[derive(Default)]
struct BlockingRefreshLock {
    held: Mutex<BTreeSet<String>>,
    released: Condvar,
    keys: Mutex<Vec<String>>,
}

impl ExchangeLock for BlockingRefreshLock {
    fn try_lock(&self, key: &str, _ttl: Duration) -> Result<Option<String>, OidcError> {
        let mut held = self.held.lock().unwrap();
        self.keys.lock().unwrap().push(key.to_string());
        while held.contains(key) {
            held = self.released.wait(held).unwrap();
        }
        held.insert(key.to_string());
        Ok(Some("lease-token".to_string()))
    }

    fn unlock(&self, key: &str, _lease_token: &str) -> Result<(), OidcError> {
        self.held.lock().unwrap().remove(key);
        self.released.notify_all();
        Ok(())
    }
}

#[test]
fn concurrent_replay_and_refresh_do_not_resurrect_the_family() {
    let client = registered_client(false);
    let service = Arc::new(InMemoryAuthorizationService::new());
    let now = Utc::now();
    let mut authorization = authorization(&client, STORED_REFRESH_TOKEN);
    authorization
        .tokens
        .previous_refresh_tokens
        .push(OAuth2RefreshToken::new(
            RETIRED_REFRESH_TOKEN,
            Some(now),
            Some(now + Duration::seconds(3600)),
        ));
    let authorization = authorization.with_access_token(OAuth2AccessToken::bearer(
        "access-token",
        Some(now),
        Some(now + Duration::seconds(300)),
        scopes(&["openid"]),
    ));
    service.save(&authorization).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(BlockingRefreshLock::default());
    let barrier = Arc::new(Barrier::new(2));
    let spawn = |token: &'static str| {
        let client = client.clone();
        let service = service.clone();
        let generator = generator.clone();
        let lock = lock.clone();
        let barrier = barrier.clone();
        std::thread::spawn(move || {
            let provider = RefreshTokenAuthenticationProvider::new(service, generator, lock);
            barrier.wait();
            provider.authenticate(&request(&client, token, BTreeSet::new()))
        })
    };
    let replay = spawn(RETIRED_REFRESH_TOKEN);
    let refresh = spawn(STORED_REFRESH_TOKEN);
    let replay = replay.join().unwrap();
    let replay_error = replay.expect_err("retired refresh token must be rejected");
    assert_eq!(replay_error.error_code(), Some(error_codes::INVALID_GRANT));
    if let Err(error) = refresh.join().unwrap() {
        assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    }
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(saved.refresh_token().unwrap().is_invalidated());
    assert!(saved.access_token().unwrap().is_invalidated());
    if let Some(id_token) = saved.id_token() {
        assert!(id_token.is_invalidated());
    }
    let expected_key = format!(
        "{OIDC_PROTOCOL_CACHE_PREFIX}refresh_token_exchange_lock:{}",
        generate_key("authorization-id")
    );
    let keys = lock.keys.lock().unwrap();
    assert_eq!(keys.len(), 2);
    assert!(keys.iter().all(|key| key == &expected_key));
}

#[test]
fn rotates_refresh_token_and_issues_id_token_when_reuse_is_disabled() {
    let client = registered_client(false);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&client, STORED_REFRESH_TOKEN))
        .unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider =
        RefreshTokenAuthenticationProvider::new(service.clone(), generator.clone(), lock);
    let result = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap();
    assert_eq!(result.access_token.token_value, "access-token");
    assert_eq!(result.refresh_token.unwrap().token_value, "refresh-token");
    assert_eq!(
        result.additional_parameters["id_token"],
        Value::String("id-token".into())
    );
    let types: Vec<String> = generator
        .calls
        .lock()
        .unwrap()
        .iter()
        .map(|call| call.token_type.clone())
        .collect();
    assert_eq!(types, vec!["access_token", "refresh_token", "id_token"]);
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert_eq!(
        saved.refresh_token().unwrap().token.token_value,
        "refresh-token"
    );
    assert_eq!(saved.id_token().unwrap().token.token_value, "id-token");
}

#[test]
fn reuses_refresh_token_when_configured() {
    let client = registered_client(true);
    let mut authorization = authorization(&client, STORED_REFRESH_TOKEN);
    authorization.authorized_scopes = scopes(&["read"]);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = RefreshTokenAuthenticationProvider::new(service, generator.clone(), lock);
    let result = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap();
    assert_eq!(
        result.refresh_token.unwrap().token_value,
        STORED_REFRESH_TOKEN
    );
    assert_eq!(generator.call_count(), 1);
}

#[test]
fn replaying_a_rotated_refresh_token_revokes_the_authorization() {
    let client = registered_client(false);
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&client, STORED_REFRESH_TOKEN))
        .unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider =
        RefreshTokenAuthenticationProvider::new(service.clone(), generator.clone(), lock);
    let rotated = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap();
    assert_eq!(rotated.refresh_token.unwrap().token_value, "refresh-token");
    assert_eq!(generator.call_count(), 3);

    let error = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(generator.call_count(), 3);
    let saved = service.find_by_id("authorization-id").unwrap().unwrap();
    assert!(saved.refresh_token().unwrap().is_invalidated());
    assert!(saved.access_token().unwrap().is_invalidated());
    assert!(saved.id_token().unwrap().is_invalidated());

    assert_eq!(
        saved.refresh_token().unwrap().token.token_value,
        "refresh-token"
    );
    let error = provider
        .authenticate(&request(&client, "refresh-token", BTreeSet::new()))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(generator.call_count(), 3);
}

#[test]
fn rejects_clients_without_refresh_grant_and_scope_escalation() {
    let no_refresh_client = client(
        &["authorization_code"],
        &["openid"],
        "https://app.example.com/callback",
    );
    let service = Arc::new(InMemoryAuthorizationService::new());
    service
        .save(&authorization(&no_refresh_client, STORED_REFRESH_TOKEN))
        .unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider =
        RefreshTokenAuthenticationProvider::new(service.clone(), generator.clone(), lock);
    let error = provider
        .authenticate(&request(
            &no_refresh_client,
            STORED_REFRESH_TOKEN,
            BTreeSet::new(),
        ))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::UNAUTHORIZED_CLIENT));
    let client = registered_client(true);
    let error = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, scopes(&["admin"])))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_SCOPE));
    assert_eq!(generator.call_count(), 0);
}

#[test]
fn rejects_expired_refresh_token() {
    let client = registered_client(true);
    let now = Utc::now();
    let authorization = OAuth2Authorization::new(
        client.id.clone(),
        "alice",
        "refresh_token",
        scopes(&["openid"]),
    )
    .with_id("authorization-id")
    .with_refresh_token(OAuth2RefreshToken::new(
        STORED_REFRESH_TOKEN,
        Some(now - Duration::seconds(100)),
        Some(now - Duration::seconds(10)),
    ));
    let service = Arc::new(InMemoryAuthorizationService::new());
    service.save(&authorization).unwrap();
    let generator = Arc::new(ScriptedGenerator::standard());
    let lock = Arc::new(RecordingLock::granted());
    let provider = RefreshTokenAuthenticationProvider::new(service, generator.clone(), lock);
    let error = provider
        .authenticate(&request(&client, STORED_REFRESH_TOKEN, BTreeSet::new()))
        .unwrap_err();
    assert_eq!(error.error_code(), Some(error_codes::INVALID_GRANT));
    assert_eq!(generator.call_count(), 0);
}
