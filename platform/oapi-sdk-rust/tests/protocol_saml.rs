mod common;

use std::collections::HashMap;
use std::io::Read;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use brainid_oapi_sdk::{
    BrainIDAuth, BrainIDConfig, BrainIDError, InMemoryLogoutStore, InMemoryPendingLoginStore,
    InMemorySessionStore, PendingLogin, PendingLoginStore,
};
use flate2::read::DeflateDecoder;
use rsa::pkcs1v15::{Signature, VerifyingKey};
use rsa::pkcs8::{DecodePublicKey, EncodePrivateKey, LineEnding};
use rsa::signature::Verifier;
use rsa::{RsaPrivateKey, RsaPublicKey};
use serde_json::json;
use sha2::Sha256;
use url::Url;
use x509_parser::parse_x509_certificate;

use common::{MockAuthServer, TestAuth, now_seconds};

const SIGNED_XML: &str = include_str!("../../contract-fixtures/saml-response-signed.xml");
const SIGNED_B64: &str = include_str!("../../contract-fixtures/saml-response-signed.b64");
const ASSERTION_SIGNED_XML: &str =
    include_str!("../../contract-fixtures/saml-response-assertion-signed.xml");
const ASSERTION_SIGNED_B64: &str =
    include_str!("../../contract-fixtures/saml-response-assertion-signed.b64");
const ENCRYPTED_XML: &str = include_str!("../../contract-fixtures/saml-response-encrypted.xml");
const ENCRYPTED_B64: &str = include_str!("../../contract-fixtures/saml-response-encrypted.b64");
const CERT_PEM: &str = include_str!("../../contract-fixtures/saml-test-cert.pem");
const CERT_B64: &str = include_str!("../../contract-fixtures/saml-test-cert.b64");
const KEY_PEM: &str = include_str!("../../contract-fixtures/saml-test-key.pem");
const OTHER_CERT_PEM: &str = r#"-----BEGIN CERTIFICATE-----
MIICpjCCAY4CCQCbIIuhSg2cZTANBgkqhkiG9w0BAQsFADAVMRMwEQYDVQQDDApv
dGhlci10ZXN0MB4XDTI2MTIyODA3MjQwOVoXDTI2MTIyOTA3MjQwOVowFTETMBEG
A1UEAwwKb3RoZXItdGVzdDCCASIwDQYJKoZIhvcNAQEBBQADggEPADCCAQoCggEB
AOuW5ZYI+oslCUWjMfd2495ChLN0YqMQhZUGo+VemTstz3b43dMJhRXxYzLuGb9F
qW+HwVbVNLuVPuO2+1edH8kZqrOmtD7F+ezdSw0MvKsns3/4Qrc0MnB9mcSW9YsH
cBwKnvqb2Cb053bV65Cydci3Iz9Jgd28KGKJcuPq4d+zBp/mnWTj7c2lFILmCrGD
6y6+rtSDrDm1r8vEq4OgPtA2TFrDS8ecrFNbaPrHsa6AvfW2xQrhtxX6NpFHYOms
ZwPV/nw+ExciCs4xncJnxIHIAZznDe28HcHVcsVfpOImILg4IeAJnABqRtuV3PTT
7ZKpk8R9TsSIa+Sb+SlCNmECAwEAATANBgkqhkiG9w0BAQsFAAOCAQEAHzKJT6St
4zKrpQ/qeF5YDoO1PF5T1/i2UavdnATNx7WvjQNZ/JXG7h/E5vPvw/uM7mKFcd6w
9wXuXpWZqMCV0kJAV4b9dXAyUxXF7I8Uot9tRJZSBZLdpghxbprDcnp8hJVfZXeQ
V5Tg5YnBWjUFsmNdHysmYm8nRAKfHztkhO00V7QdLS3OLVEJMBPL9WX0b94UPYUK
6F81JV9XGI4ZHd82pmSl2Mr4smVxyr5JSRH4GpZRd62jZvNoRnbKCNT2GT9QBqej
SCuK585yQ+9cLJ84uEzQwXkIaPLgL612qM9w4neB02+v9UN4EVFKKFveXIHiB23k
lGEz/tc9wGf6ZA==
-----END CERTIFICATE-----
"#;

const FIXTURE_BASE_NOW: u64 = 1_798_441_600;
const FIXED_NOW: u64 = FIXTURE_BASE_NOW + 60;
const FIXTURE_REQUEST_ID: &str = "_req-fixture-1";
const FIXTURE_RELAY_STATE: &str = "relay-fixture-1";

fn fixture_config() -> BrainIDConfig {
    let mut config = BrainIDConfig::new(
        "https://auth.example.com",
        "demo-app",
        "client-1",
        "secret-value",
        "https://app.example.com/auth/callback",
        "https://app.example.com/after-logout",
    );
    config.protocol = "saml".to_string();
    config.saml_sp_entity_id = "https://app.example.com/saml/metadata".to_string();
    // The shared fixtures were generated with the entity ID without the /saml suffix;
    // the real BrainID default (and config default) includes /saml.
    config.saml_idp_entity_id = "https://auth.example.com/connect/demo-app".to_string();
    config.saml_idp_certificate = CERT_PEM.to_string();
    config.saml_sp_encryption_private_key = KEY_PEM.to_string();
    config
}

struct FixedAuth {
    stores: TestAuth,
    clock: Arc<AtomicU64>,
}

fn auth_at(config: BrainIDConfig, now: u64) -> FixedAuth {
    let clock = Arc::new(AtomicU64::new(now));
    let clock_ref = clock.clone();
    let clock_fn: brainid_oapi_sdk::ClockFn =
        Arc::new(move || clock_ref.load(Ordering::SeqCst));
    let sessions = Arc::new(InMemorySessionStore::with_clock(clock_fn.clone()));
    let pending = Arc::new(InMemoryPendingLoginStore::with_clock(clock_fn.clone()));
    let logout = Arc::new(InMemoryLogoutStore::with_clock(clock_fn.clone()));
    let auth = Arc::new(
        BrainIDAuth::with_stores(config, sessions.clone(), pending.clone(), logout.clone())
            .unwrap()
            .with_clock(clock_fn),
    );
    FixedAuth {
        stores: TestAuth {
            auth,
            sessions,
            pending,
            logout,
        },
        clock,
    }
}

async fn seed_pending(
    stores: &TestAuth,
    state: &str,
    request_id: &str,
    redirect_after: &str,
    now: u64,
) {
    let pending = PendingLogin {
        state: state.to_string(),
        nonce: String::new(),
        code_verifier: String::new(),
        redirect_after: redirect_after.to_string(),
        created_at: now,
        request_id: request_id.to_string(),
        state_cookie_hash: String::new(),
    };
    stores
        .pending
        .save_pending_login(pending, 600)
        .await
        .unwrap();
}

fn params(pairs: &[(&str, &str)]) -> HashMap<String, String> {
    pairs
        .iter()
        .map(|(key, value)| ((*key).to_string(), (*value).to_string()))
        .collect()
}

fn saml_response_params(b64: &str, relay_state: Option<&str>) -> HashMap<String, String> {
    let mut result = HashMap::new();
    result.insert("SAMLResponse".to_string(), b64.trim().to_string());
    if let Some(relay_state) = relay_state {
        result.insert("RelayState".to_string(), relay_state.to_string());
    }
    result
}

fn encode_xml(xml: &str) -> String {
    STANDARD.encode(xml.as_bytes())
}

fn strip_signatures(xml: &str) -> String {
    let mut output = xml.to_string();
    while let Some(start) = output.find("<ds:Signature") {
        let Some(relative_end) = output[start..].find("</ds:Signature>") else {
            break;
        };
        let end = start + relative_end + "</ds:Signature>".len();
        output.replace_range(start..end, "");
    }
    output
}

fn replace_once(xml: &str, from: &str, to: &str) -> String {
    assert!(xml.contains(from), "expected to find {from:?}");
    xml.replacen(from, to, 1)
}

fn fixture_cert_public_key() -> RsaPublicKey {
    let pem = CERT_PEM.trim();
    let body: String = pem
        .lines()
        .filter(|line| !line.starts_with("-----"))
        .collect();
    let der = STANDARD.decode(body).unwrap();
    let (_, certificate) = parse_x509_certificate(&der).unwrap();
    RsaPublicKey::from_public_key_der(certificate.public_key().raw).unwrap()
}

fn metadata_xml(entity_id: &str, certificate_b64: &str) -> String {
    let certificate: String = certificate_b64
        .chars()
        .filter(|character| !character.is_whitespace())
        .collect();
    format!(
        "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\" entityID=\"{entity_id}\"><md:IDPSSODescriptor protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\"><md:KeyDescriptor use=\"signing\"><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{certificate}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></md:KeyDescriptor></md:IDPSSODescriptor></md:EntityDescriptor>"
    )
}

#[tokio::test]
async fn saml_start_login_builds_deflated_authn_request_and_signature() {
    let fixed = auth_at(fixture_config(), FIXTURE_BASE_NOW);
    let start = fixed
        .stores
        .auth
        .start_login(Some("/saml-dashboard"))
        .await
        .unwrap();
    let url = Url::parse(&start.url).unwrap();
    assert_eq!(url.path(), "/connect/demo-app/login");
    let query = url.query().unwrap();
    let pairs: HashMap<String, String> = url::form_urlencoded::parse(query.as_bytes())
        .map(|(key, value)| (key.into_owned(), value.into_owned()))
        .collect();
    assert_eq!(pairs.get("RelayState").map(String::as_str), Some(start.state.as_str()));
    assert!(!pairs.contains_key("SigAlg"));
    assert!(!pairs.contains_key("Signature"));
    let encoded_request = pairs.get("SAMLRequest").unwrap();
    let compressed = STANDARD.decode(encoded_request).unwrap();
    let mut decoder = DeflateDecoder::new(compressed.as_slice());
    let mut xml = String::new();
    decoder.read_to_string(&mut xml).unwrap();
    let document = roxmltree::Document::parse(&xml).unwrap();
    let root = document.root_element();
    assert_eq!(root.tag_name().name(), "AuthnRequest");
    assert_eq!(
        root.tag_name().namespace(),
        Some("urn:oasis:names:tc:SAML:2.0:protocol")
    );
    let request_id = root.attribute("ID").unwrap();
    assert!(request_id.starts_with('_'));
    assert_eq!(root.attribute("Version"), Some("2.0"));
    assert_eq!(root.attribute("IssueInstant"), Some("2026-12-28T07:06:40Z"));
    assert_eq!(
        root.attribute("Destination"),
        Some("https://auth.example.com/connect/demo-app/saml/sso")
    );
    assert_eq!(
        root.attribute("ProtocolBinding"),
        Some("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")
    );
    assert_eq!(
        root.attribute("AssertionConsumerServiceURL"),
        Some("https://app.example.com/auth/callback")
    );
    let issuer = root
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "Issuer")
        .unwrap();
    assert_eq!(issuer.text(), Some("https://app.example.com/saml/metadata"));
    let name_id_policy = root
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "NameIDPolicy")
        .unwrap();
    assert_eq!(
        name_id_policy.attribute("Format"),
        Some("urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified")
    );
    assert_eq!(name_id_policy.attribute("AllowCreate"), Some("true"));

    let pending = fixed
        .stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .expect("pending saved");
    assert_eq!(pending.request_id, request_id);
    assert_eq!(pending.redirect_after, "/saml-dashboard");
    assert_eq!(pending.created_at, FIXTURE_BASE_NOW);

    // Signed redirect request with custom fields.
    let mut signed_config = fixture_config();
    signed_config.saml_sp_private_key = KEY_PEM.to_string();
    signed_config.saml_sp_entity_id = "https://sp.example.com/custom".to_string();
    signed_config.saml_acs_url = "https://sp.example.com/acs".to_string();
    signed_config.saml_idp_sso_url = "https://idp.example.com/sso".to_string();
    signed_config.saml_name_id_format =
        "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent".to_string();
    let signed = auth_at(signed_config, FIXTURE_BASE_NOW);
    let start = signed.stores.auth.start_login(None).await.unwrap();
    let url = Url::parse(&start.url).unwrap();
    let raw_query = url.query().unwrap().to_string();
    let signature_marker = "&Signature=";
    let signature_index = raw_query.find(signature_marker).expect("Signature present");
    let signed_content = raw_query[..signature_index].to_string();
    let encoded_signature = &raw_query[signature_index + signature_marker.len()..];
    assert!(signed_content.contains("&SigAlg="));
    let decoded: HashMap<String, String> =
        url::form_urlencoded::parse(raw_query.as_bytes())
            .map(|(key, value)| (key.into_owned(), value.into_owned()))
            .collect();
    assert_eq!(
        decoded.get("SigAlg").map(String::as_str),
        Some("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256")
    );
    let sig_value: String = url::form_urlencoded::parse(
        format!("s={encoded_signature}").as_bytes(),
    )
    .next()
    .unwrap()
    .1
    .into_owned();
    let signature_bytes = STANDARD.decode(sig_value).unwrap();
    let verification_key = VerifyingKey::<Sha256>::new(fixture_cert_public_key());
    let signature = Signature::try_from(signature_bytes.as_slice()).unwrap();
    verification_key
        .verify(signed_content.as_bytes(), &signature)
        .expect("AuthnRequest redirect signature verifies");
    let tampered = signed_content.replace("RelayState=", "RelayState=x");
    assert!(verification_key
        .verify(tampered.as_bytes(), &signature)
        .is_err());

    let encoded_request = decoded.get("SAMLRequest").unwrap();
    let compressed = STANDARD.decode(encoded_request).unwrap();
    let mut xml = String::new();
    DeflateDecoder::new(compressed.as_slice())
        .read_to_string(&mut xml)
        .unwrap();
    let document = roxmltree::Document::parse(&xml).unwrap();
    let root = document.root_element();
    assert_eq!(root.attribute("Destination"), Some("https://idp.example.com/sso"));
    assert_eq!(root.attribute("AssertionConsumerServiceURL"), Some("https://sp.example.com/acs"));
    let issuer = root
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "Issuer")
        .unwrap();
    assert_eq!(issuer.text(), Some("https://sp.example.com/custom"));
    let name_id_policy = root
        .children()
        .find(|node| node.is_element() && node.tag_name().name() == "NameIDPolicy")
        .unwrap();
    assert_eq!(
        name_id_policy.attribute("Format"),
        Some("urn:oasis:names:tc:SAML:2.0:nameid-format:persistent")
    );
}

async fn assert_fixture_success(fixed: &FixedAuth, b64: &str, relay: &str) -> brainid_oapi_sdk::Session {
    seed_pending(
        &fixed.stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/saml-after",
        fixed.clock.load(Ordering::SeqCst),
    )
    .await;
    let result = fixed
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(b64, Some(relay)), Some(relay))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/saml-after");
    let session = &result.session;
    assert_eq!(session.subject, "user-1");
    assert_eq!(session.sid.as_deref(), Some("sid-fixture-hash-1"));
    assert_eq!(session.id_token, "");
    assert_eq!(session.access_token, "");
    assert_eq!(session.claims.get("sub"), Some(&json!("user-1")));
    assert_eq!(session.claims.get("username"), Some(&json!("alice")));
    assert_eq!(session.claims.get("preferred_username"), Some(&json!("alice")));
    assert_eq!(session.claims.get("name"), Some(&json!("Alice Example")));
    assert_eq!(session.claims.get("email"), Some(&json!("alice@example.com")));
    assert_eq!(session.claims.get("phone"), Some(&json!("13800000000")));
    assert_eq!(session.claims.get("userId"), Some(&json!("user-1")));
    assert_eq!(session.claims.get("displayName"), Some(&json!("Alice Example")));
    assert_eq!(session.claims.get("nickName"), Some(&json!("alice")));
    assert_eq!(session.claims.get("name_id"), Some(&json!("user-1")));
    assert_eq!(session.claims.get("sid"), Some(&json!("sid-fixture-hash-1")));
    assert_eq!(
        fixed
            .stores
            .pending
            .peek_pending_login(FIXTURE_RELAY_STATE)
            .await
            .unwrap(),
        None
    );
    let loaded = fixed
        .stores
        .auth
        .authenticate_session(&session.session_id)
        .await
        .unwrap()
        .expect("SAML session exists");
    assert_eq!(loaded.subject, "user-1");
    let check = fixed
        .stores
        .auth
        .handle_session_check(
            Some(&format!("brainid_session={}", session.session_id)),
            None,
        )
        .await;
    assert_eq!(check.status, 200);
    assert_eq!(check.json_body().unwrap()["subject"], json!("user-1"));
    session.clone()
}

#[tokio::test]
async fn saml_signed_fixtures_create_sessions_and_support_logout_by_sid() {
    // Response-signed fixture.
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    let _ = assert_fixture_success(&fixed, SIGNED_B64, FIXTURE_RELAY_STATE).await;

    // Replay of the same response is rejected.
    seed_pending(
        &fixed.stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/saml-after",
        FIXED_NOW,
    )
    .await;
    let replay = fixed
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidToken(_)));

    // Recreate a session via another fixture to test sid logout in a fresh auth.
    let server = MockAuthServer::start().await;
    let mut logout_config = fixture_config();
    logout_config.auth_internal_base_url = server.base_url.clone();
    let logout_fixed = auth_at(logout_config, FIXED_NOW);
    let saml_session = assert_fixture_success(
        &logout_fixed,
        ASSERTION_SIGNED_B64,
        FIXTURE_RELAY_STATE,
    )
    .await;
    let mut saml_logout_claims = common::logout_claims(
        "https://auth.example.com/connect/demo-app",
        "jti-saml-sid",
        Some("user-1"),
        Some("sid-fixture-hash-1"),
    );
    saml_logout_claims["iat"] = json!(FIXED_NOW);
    saml_logout_claims["exp"] = json!(FIXED_NOW + 120);
    let token = common::sign_logout_token(common::logout_key(), saml_logout_claims);
    let response = logout_fixed
        .stores
        .auth
        .handle_logout_notification(brainid_oapi_sdk::SdkRequest::new(
            "POST",
            Some("application/jwt"),
            HashMap::new(),
            token.into_bytes(),
        ))
        .await;
    assert_eq!(response.status, 200);
    assert_eq!(
        logout_fixed
            .stores
            .auth
            .handle_session_check(
                Some(&format!("brainid_session={}", saml_session.session_id)),
                None
            )
            .await
            .status,
        401
    );

    // Assertion-signed fixture succeeds in its own auth.
    let assertion_fixed = auth_at(fixture_config(), FIXED_NOW);
    let _ = assert_fixture_success(
        &assertion_fixed,
        ASSERTION_SIGNED_B64,
        FIXTURE_RELAY_STATE,
    )
    .await;

    // Encrypted assertion fixture decrypts and succeeds.
    let encrypted_fixed = auth_at(fixture_config(), FIXED_NOW);
    let _ = assert_fixture_success(
        &encrypted_fixed,
        ENCRYPTED_B64,
        FIXTURE_RELAY_STATE,
    )
    .await;
}

#[tokio::test]
async fn saml_subject_confirmation_in_response_to_drives_pending_validation() {
    let root_attr = " InResponseTo=\"_req-fixture-1\"";
    let assertion_only_xml = replace_once(ASSERTION_SIGNED_XML, root_attr, "");
    assert_eq!(
        assertion_only_xml
            .matches("InResponseTo=\"_req-fixture-1\"")
            .count(),
        1
    );

    // Assertion InResponseTo without root InResponseTo must not take the IdP-initiated path.
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    let error = fixed
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&assertion_only_xml), None))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    let fixed = auth_at(fixture_config(), FIXED_NOW);
    let start = fixed
        .stores
        .auth
        .start_login(Some("/scd-pending-redirect"))
        .await
        .unwrap();
    let mut pending = fixed
        .stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .expect("start_login saved pending");
    pending.request_id = FIXTURE_REQUEST_ID.to_string();
    fixed
        .stores
        .pending
        .save_pending_login(pending, 600)
        .await
        .unwrap();
    let callback_params = saml_response_params(&encode_xml(&assertion_only_xml), Some(&start.state));
    let result = fixed
        .stores
        .auth
        .handle_callback_with_state(&callback_params, Some(&start.state))
        .await
        .expect("assertion InResponseTo matches pending");
    assert_eq!(result.redirect_after, "/scd-pending-redirect");
    assert!(fixed
        .stores
        .pending
        .peek_pending_login(&start.state)
        .await
        .unwrap()
        .is_none());
    let replay_error = fixed
        .stores
        .auth
        .handle_callback_with_state(&callback_params, Some(&start.state))
        .await
        .unwrap_err();
    assert!(matches!(replay_error, BrainIDError::InvalidToken(_)));

    // Both Response and SubjectConfirmationData lacking InResponseTo remain valid IdP-initiated.
    let mut idp_xml = unsigned_base();
    idp_xml = replace_once(&idp_xml, root_attr, "");
    idp_xml = replace_once(&idp_xml, root_attr, "");
    let mut idp_config = fixture_config();
    idp_config.saml_require_signature = false;
    let strict_fixed = auth_at(idp_config.clone(), FIXED_NOW);
    let strict_error = strict_fixed
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&idp_xml), None))
        .await
        .unwrap_err();
    assert!(
        matches!(strict_error, BrainIDError::InvalidToken(_)),
        "unsolicited SAML responses must be rejected unless opted in"
    );
    idp_config.saml_allow_unsolicited = true;
    let idp_fixed = auth_at(idp_config, FIXED_NOW);
    let idp_result = idp_fixed
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&idp_xml), None))
        .await
        .expect("IdP-initiated without any InResponseTo allowed when opted in");
    assert_eq!(idp_result.redirect_after, "/");
}

#[tokio::test]
async fn saml_fixture_xml_shapes_are_as_expected() {
    assert!(SIGNED_XML.contains("<ds:Signature"));
    assert!(ASSERTION_SIGNED_XML.contains("<saml2:Assertion"));
    assert!(ENCRYPTED_XML.contains("<saml2:EncryptedAssertion"));
    assert!(CERT_B64.contains("MIIC"));
    assert!(now_seconds() > 0);
}

#[tokio::test]
async fn saml_signed_fixture_time_skew_and_missing_relay_state() {
    // At clock = expiry + skew, the token is expired.
    let expired = auth_at(fixture_config(), 1_798_441_960);
    seed_pending(
        &expired.stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/after",
        1_798_441_960,
    )
    .await;
    let error = expired
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Just before expiry + skew is still accepted.
    let valid = auth_at(fixture_config(), 1_798_441_959);
    seed_pending(
        &valid.stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/after",
        1_798_441_959,
    )
    .await;
    assert!(valid
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .is_ok());

    // InResponseTo present without RelayState matches pending by request ID.
    let no_relay = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(
        &no_relay.stores,
        "some-state",
        FIXTURE_REQUEST_ID,
        "/no-relay-after",
        FIXED_NOW,
    )
    .await;
    let result = no_relay
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, None), Some("some-state"))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/no-relay-after");

    // InResponseTo present without any matching pending fails.
    let missing = auth_at(fixture_config(), FIXED_NOW);
    let error = missing
        .stores
        .auth
        .handle_callback(&saml_response_params(SIGNED_B64, None))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Wrong RelayState fails even with matching pending state under a different key.
    let wrong_relay = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(
        &wrong_relay.stores,
        "other-state",
        FIXTURE_REQUEST_ID,
        "/x",
        FIXED_NOW,
    )
    .await;
    let error = wrong_relay
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Matching RelayState but pending request_id mismatches InResponseTo fails.
    let mismatched = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(
        &mismatched.stores,
        FIXTURE_RELAY_STATE,
        "_other-request",
        "/x",
        FIXED_NOW,
    )
    .await;
    let error = mismatched
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));
}

#[tokio::test]
async fn saml_xml_signature_rejections_and_encryption_errors() {
    // Tampered signed response.
    let tampered = replace_once(SIGNED_XML, ">user-1</saml2:NameID>", ">user-2</saml2:NameID>");
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    let error = fixed
        .stores
        .auth
        .handle_callback_with_state(
            &saml_response_params(&encode_xml(&tampered), Some(FIXTURE_RELAY_STATE)),
            Some(FIXTURE_RELAY_STATE),
        )
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Wrong configured certificate.
    let mut wrong_cert_config = fixture_config();
    wrong_cert_config.saml_idp_certificate = OTHER_CERT_PEM.to_string();
    let wrong_cert = auth_at(wrong_cert_config, FIXED_NOW);
    seed_pending(&wrong_cert.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    let error = wrong_cert
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Base64 DER certificate is accepted too.
    let mut b64_config = fixture_config();
    b64_config.saml_idp_certificate = CERT_B64.trim().to_string();
    let b64_auth = auth_at(b64_config, FIXED_NOW);
    let _ = assert_fixture_success(&b64_auth, SIGNED_B64, FIXTURE_RELAY_STATE).await;

    // Duplicate ID wrapping attempt.
    let duplicate = replace_once(
        SIGNED_XML,
        "<saml2p:Status>",
        "<saml2p:Status ID=\"_489a6fcc-2d1c-47fa-bbd8-207391828964\">",
    );
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(
                &encode_xml(&duplicate),
                Some(FIXTURE_RELAY_STATE)
            ), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Second assertion (wrapping) attempt.
    let wrapped = replace_once(
        SIGNED_XML,
        "</saml2p:Response>",
        "<saml2:Assertion ID=\"_evil\"></saml2:Assertion></saml2p:Response>",
    );
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(
                &encode_xml(&wrapped),
                Some(FIXTURE_RELAY_STATE)
            ), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Unexpected extra signature node.
    let extra_sig = replace_once(
        SIGNED_XML,
        "<saml2p:StatusCode",
        "<ds:Signature xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\"></ds:Signature><saml2p:StatusCode",
    );
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(
                &encode_xml(&extra_sig),
                Some(FIXTURE_RELAY_STATE)
            ), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Both plaintext Assertion and EncryptedAssertion are rejected.
    let both = replace_once(
        ENCRYPTED_XML,
        "<saml2:EncryptedAssertion",
        "<saml2:Assertion ID=\"_plain\"></saml2:Assertion><saml2:EncryptedAssertion",
    );
    let fixed = auth_at(fixture_config(), FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(
                &encode_xml(&both),
                Some(FIXTURE_RELAY_STATE)
            ), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Encrypted assertion without SP encryption private key.
    let mut no_key_config = fixture_config();
    no_key_config.saml_sp_encryption_private_key.clear();
    let no_key = auth_at(no_key_config, FIXED_NOW);
    seed_pending(&no_key.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        no_key
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(ENCRYPTED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Encrypted assertion with the wrong SP private key.
    let wrong_key = RsaPrivateKey::new(&mut rand::thread_rng(), 2048).unwrap();
    let wrong_key_pem = wrong_key.to_pkcs8_pem(LineEnding::LF).unwrap().to_string();
    let mut wrong_key_config = fixture_config();
    wrong_key_config.saml_sp_encryption_private_key = wrong_key_pem;
    let wrong_key_auth = auth_at(wrong_key_config, FIXED_NOW);
    seed_pending(&wrong_key_auth.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        wrong_key_auth
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(ENCRYPTED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    let _ = ASSERTION_SIGNED_XML;
}

fn unsigned_base() -> String {
    strip_signatures(SIGNED_XML)
}

async fn expect_unsigned_xml(xml: &str, require_signature: bool) -> Result<(), BrainIDError> {
    let mut config = fixture_config();
    config.saml_require_signature = require_signature;
    let fixed = auth_at(config, FIXED_NOW);
    seed_pending(&fixed.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/unsigned-ok", FIXED_NOW)
        .await;
    fixed
        .stores
        .auth
        .handle_callback_with_state(
            &saml_response_params(&encode_xml(xml), Some(FIXTURE_RELAY_STATE)),
            Some(FIXTURE_RELAY_STATE),
        )
        .await
        .map(|result| {
            assert_eq!(result.session.subject, "user-1");
            assert_eq!(result.session.sid.as_deref(), Some("sid-fixture-hash-1"));
        })
}

#[tokio::test]
async fn saml_unsigned_and_claim_validation() {
    let base = unsigned_base();
    assert!(!base.contains("<ds:Signature"));

    // Unsigned response rejected when signatures are required.
    let error = expect_unsigned_xml(&base, true).await.unwrap_err();
    assert!(matches!(error, BrainIDError::InvalidToken(_)));

    // Unsigned response accepted when saml_require_signature = false.
    expect_unsigned_xml(&base, false).await.unwrap();

    type XmlMutation = Box<dyn Fn(&str) -> String>;
    let cases: Vec<(&str, XmlMutation)> = vec![
        (
            "wrong status",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "urn:oasis:names:tc:SAML:2.0:status:Success",
                    "urn:oasis:names:tc:SAML:2.0:status:Requester",
                )
            }),
        ),
        (
            "wrong response issuer",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "<saml2:Issuer>https://auth.example.com/connect/demo-app</saml2:Issuer>",
                    "<saml2:Issuer>https://evil.example/connect/demo-app</saml2:Issuer>",
                )
            }),
        ),
        (
            "wrong destination",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "Destination=\"https://app.example.com/auth/callback\"",
                    "Destination=\"https://evil.example/auth/callback\"",
                )
            }),
        ),
        (
            "wrong audience",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "<saml2:Audience>https://app.example.com/saml/metadata</saml2:Audience>",
                    "<saml2:Audience>https://other.example.com/metadata</saml2:Audience>",
                )
            }),
        ),
        (
            "expired conditions",
            Box::new(|xml| {
                replace_once(xml, "NotOnOrAfter=\"2026-12-28T07:11:40.000Z\"", "NotOnOrAfter=\"2026-12-28T07:06:00.000Z\"")
            }),
        ),
        (
            "missing conditions NotOnOrAfter",
            Box::new(|xml| {
                replace_once(
                    xml,
                    " NotOnOrAfter=\"2026-12-28T07:11:40.000Z\"><saml2:AudienceRestriction",
                    "><saml2:AudienceRestriction",
                )
            }),
        ),
        (
            "future NotBefore",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "NotBefore=\"2026-12-28T07:06:10.000Z\"",
                    "NotBefore=\"2026-12-28T08:00:00.000Z\"",
                )
            }),
        ),
        (
            "missing conditions",
            Box::new(|xml| {
                let start = xml.find("<saml2:Conditions").unwrap();
                let end = xml.find("</saml2:Conditions>").unwrap() + "</saml2:Conditions>".len();
                format!("{}{}", &xml[..start], &xml[end..])
            }),
        ),
        (
            "empty NameID",
            Box::new(|xml| {
                replace_once(
                    xml,
                    ">user-1</saml2:NameID>",
                    "></saml2:NameID>",
                )
            }),
        ),
        (
            "wrong Recipient",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "Recipient=\"https://app.example.com/auth/callback\"",
                    "Recipient=\"https://evil.example/auth/callback\"",
                )
            }),
        ),
        (
            "expired SubjectConfirmationData",
            Box::new(|xml| {
                // The SCD NotOnOrAfter appears immediately before Conditions; replace second occurrence style.
                let marker = " InResponseTo=\"_req-fixture-1\" NotOnOrAfter=\"2026-12-28T07:11:40.000Z\"></saml2:SubjectConfirmationData>";
                let replacement = " InResponseTo=\"_req-fixture-1\" NotOnOrAfter=\"2026-12-28T07:06:00.000Z\"></saml2:SubjectConfirmationData>";
                replace_once(xml, marker, replacement)
            }),
        ),
        (
            "Response InResponseTo mismatch",
            Box::new(|xml| {
                replace_once(
                    xml,
                    "InResponseTo=\"_req-fixture-1\"><saml2:Issuer>",
                    "InResponseTo=\"_other-request\"><saml2:Issuer>",
                )
            }),
        ),
    ];
    for (name, mutate) in cases {
        let mutated = mutate(&base);
        let error = expect_unsigned_xml(&mutated, false)
            .await
            .expect_err(&format!("case {name} should fail"));
        assert!(
            matches!(error, BrainIDError::InvalidToken(_)),
            "case {name} got {error:?}"
        );
    }

    // Missing SAMLResponse and invalid base64 / XML.
    let config = {
        let mut config = fixture_config();
        config.saml_require_signature = false;
        config
    };
    let fixed = auth_at(config, FIXED_NOW);
    assert!(matches!(
        fixed.stores.auth.handle_callback(&HashMap::new()).await.unwrap_err(),
        BrainIDError::InvalidRequest(_)
    ));
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback(&params(&[("SAMLResponse", "%%%")]))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
    assert!(matches!(
        fixed
            .stores
            .auth
            .handle_callback(&params(&[("SAMLResponse", &encode_xml("<bad"))]))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
}

#[tokio::test]
async fn saml_idp_initiated_and_pending_relay_state() {
    let mut base = unsigned_base();
    base = replace_once(
        &base,
        " InResponseTo=\"_req-fixture-1\"",
        "",
    );
    base = replace_once(
        &base,
        " InResponseTo=\"_req-fixture-1\"",
        "",
    );
    let mut config = fixture_config();
    config.saml_require_signature = false;

    // IdP-initiated responses are rejected unless explicitly opted in.
    let strict = auth_at(config.clone(), FIXED_NOW);
    let strict_error = strict
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&base), None))
        .await
        .unwrap_err();
    assert!(matches!(strict_error, BrainIDError::InvalidToken(_)));

    config.saml_allow_unsolicited = true;

    // IdP-initiated without RelayState -> redirect "/".
    let fixed = auth_at(config.clone(), FIXED_NOW);
    let result = fixed
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&base), None))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/");

    // IdP-initiated with matching RelayState consumes pending and uses its redirect_after.
    let fixed = auth_at(config.clone(), FIXED_NOW);
    seed_pending(&fixed.stores, "idp-relay", "", "/idp-after", FIXED_NOW).await;
    let result = fixed
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(&encode_xml(&base), Some("idp-relay")), Some("idp-relay"))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/idp-after");
    assert_eq!(
        fixed.stores.pending.peek_pending_login("idp-relay").await.unwrap(),
        None
    );

    // IdP-initiated with unknown RelayState still succeeds and redirects "/".
    let fixed = auth_at(config.clone(), FIXED_NOW);
    let result = fixed
        .stores
        .auth
        .handle_callback_with_state(&saml_response_params(&encode_xml(&base), Some("unknown-relay")), Some("unknown-relay"))
        .await
        .unwrap();
    assert_eq!(result.redirect_after, "/");

    // Replay of an IdP-initiated response with the same IDs is rejected.
    let replay = fixed
        .stores
        .auth
        .handle_callback(&saml_response_params(&encode_xml(&base), None))
        .await
        .unwrap_err();
    assert!(matches!(replay, BrainIDError::InvalidToken(_)));
}

#[tokio::test]
async fn saml_metadata_fetch_cache_errors_and_certificate_resolution() {
    let server = MockAuthServer::start().await;
    let expected_entity = "https://auth.example.com/connect/demo-app";

    let mut config = fixture_config();
    config.saml_idp_certificate.clear();
    config.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
    config.jwks_cache_ttl_seconds = 10;
    config.saml_sp_private_key = KEY_PEM.to_string();
    let clock = Arc::new(AtomicU64::new(FIXED_NOW));
    let clock_ref = clock.clone();
    let clock_fn: brainid_oapi_sdk::ClockFn =
        Arc::new(move || clock_ref.load(Ordering::SeqCst));
    let sessions = Arc::new(InMemorySessionStore::with_clock(clock_fn.clone()));
    let pending = Arc::new(InMemoryPendingLoginStore::with_clock(clock_fn.clone()));
    let logout = Arc::new(InMemoryLogoutStore::with_clock(clock_fn.clone()));
    let auth = Arc::new(
        BrainIDAuth::with_stores(config, sessions.clone(), pending.clone(), logout.clone())
            .unwrap()
            .with_clock(clock_fn),
    );
    let stores = TestAuth {
        auth,
        sessions,
        pending,
        logout,
    };

    server
        .state
        .set_metadata_response(200, &metadata_xml(expected_entity, CERT_B64));

    // First fixture uses metadata fetch.
    seed_pending(&stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/m1", FIXED_NOW).await;
    let result = stores
        .auth
        .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "user-1");
    assert_eq!(server.state.metadata_calls(), 1);
    assert_eq!(server.state.metadata_requests()[0].path, "/saml/metadata");

    // Second fixture uses the cached certificate.
    seed_pending(&stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/m2", FIXED_NOW).await;
    let result = stores
        .auth
        .handle_callback_with_state(
            &saml_response_params(ASSERTION_SIGNED_B64, Some(FIXTURE_RELAY_STATE)),
            Some(FIXTURE_RELAY_STATE),
        )
        .await
        .unwrap();
    assert_eq!(result.session.subject, "user-1");
    assert_eq!(server.state.metadata_calls(), 1);

    // Advance past cache TTL -> refetch and accept the encrypted fixture.
    clock.store(FIXED_NOW + 11, Ordering::SeqCst);
    seed_pending(
        &stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/m3",
        FIXED_NOW + 11,
    )
    .await;
    let result = stores
        .auth
        .handle_callback_with_state(&saml_response_params(ENCRYPTED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
        .await
        .unwrap();
    assert_eq!(result.session.subject, "user-1");
    assert_eq!(server.state.metadata_calls(), 2);

    // Metadata HTTP failure -> ServerError (fresh auth without cert cache).
    server.state.set_metadata_response(500, "down");
    let failing = auth_at({
        let mut c = fixture_config();
        c.saml_idp_certificate.clear();
        c.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
        c
    }, FIXED_NOW);
    seed_pending(&failing.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        failing
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::ServerError(_)
    ));

    // Metadata entityID mismatch -> InvalidToken.
    server.state.set_metadata_response(
        200,
        &metadata_xml("https://wrong.example.com/connect/demo-app", CERT_B64),
    );
    let mismatched = auth_at({
        let mut c = fixture_config();
        c.saml_idp_certificate.clear();
        c.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
        c
    }, FIXED_NOW);
    seed_pending(&mismatched.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        mismatched
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Metadata missing certificate -> InvalidToken.
    server.state.set_metadata_response(
        200,
        "<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\" entityID=\"https://auth.example.com/connect/demo-app\"></md:EntityDescriptor>",
    );
    let missing_cert = auth_at({
        let mut c = fixture_config();
        c.saml_idp_certificate.clear();
        c.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
        c
    }, FIXED_NOW);
    seed_pending(&missing_cert.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        missing_cert
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));

    // Metadata with wrong (valid) certificate causes signature failure.
    server.state.set_metadata_response(200, &metadata_xml(expected_entity, ""));
    let empty_cert = auth_at({
        let mut c = fixture_config();
        c.saml_idp_certificate.clear();
        c.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
        c
    }, FIXED_NOW);
    seed_pending(&empty_cert.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        empty_cert
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(SIGNED_B64, Some(FIXTURE_RELAY_STATE)), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
}

#[tokio::test]
async fn saml_default_idp_entity_includes_brainid_saml_suffix() {
    let base = common::test_config("https://auth.example.com");
    assert_eq!(
        base.saml_idp_entity_id(),
        "https://auth.example.com/connect/demo/saml"
    );
    let normalized = base.clone().validated().unwrap();
    assert_eq!(
        normalized.saml_idp_entity_id,
        "https://auth.example.com/connect/demo/saml"
    );

    // Real BrainID metadata/issuer uses {auth_base_url}/connect/{app_code}/saml.
    let server = MockAuthServer::start().await;
    let real_entity = "https://auth.example.com/connect/demo-app/saml";
    server
        .state
        .set_metadata_response(200, &metadata_xml(real_entity, CERT_B64));
    let mut config = fixture_config();
    config.saml_idp_entity_id.clear();
    config.saml_idp_certificate.clear();
    config.saml_idp_metadata_url = format!("{}/saml/metadata", server.base_url);
    config.saml_require_signature = false;
    let fixed = auth_at(config, FIXED_NOW);
    let xml = unsigned_base().replace(
        "<saml2:Issuer>https://auth.example.com/connect/demo-app</saml2:Issuer>",
        "<saml2:Issuer>https://auth.example.com/connect/demo-app/saml</saml2:Issuer>",
    );
    seed_pending(
        &fixed.stores,
        FIXTURE_RELAY_STATE,
        FIXTURE_REQUEST_ID,
        "/real-entity",
        FIXED_NOW,
    )
    .await;
    let result = fixed
        .stores
        .auth
        .handle_callback_with_state(
            &saml_response_params(&encode_xml(&xml), Some(FIXTURE_RELAY_STATE)),
            Some(FIXTURE_RELAY_STATE),
        )
        .await
        .unwrap();
    assert_eq!(result.session.subject, "user-1");
    assert_eq!(result.redirect_after, "/real-entity");
    assert_eq!(server.state.metadata_calls(), 1);

    // With the default /saml entity ID, the legacy no-suffix issuer is rejected.
    let mut strict_config = fixture_config();
    strict_config.saml_idp_entity_id.clear();
    strict_config.saml_require_signature = false;
    let strict = auth_at(strict_config, FIXED_NOW);
    seed_pending(&strict.stores, FIXTURE_RELAY_STATE, FIXTURE_REQUEST_ID, "/", FIXED_NOW).await;
    assert!(matches!(
        strict
            .stores
            .auth
            .handle_callback_with_state(&saml_response_params(
                &encode_xml(&unsigned_base()),
                Some(FIXTURE_RELAY_STATE)
            ), Some(FIXTURE_RELAY_STATE))
            .await
            .unwrap_err(),
        BrainIDError::InvalidToken(_)
    ));
}
