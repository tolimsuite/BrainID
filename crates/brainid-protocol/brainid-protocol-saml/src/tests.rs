use std::collections::BTreeMap;
use std::sync::Arc;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use chrono::{Duration, Utc};
use roxmltree::Document;

use brainid_application_saml::SamlProtocolConfig;
use brainid_communal::enums::app::{SamlNameIdFormat, SamlNameIdValueType};
use brainid_support::crypto;

use crate::constant::{
    AES256_CBC_URI, DSIG_NS, ENVELOPED_SIGNATURE_URI, EXC_C14N_URI, EXC_C14N_WITH_COMMENTS_URI,
    MAX_REDIRECT_MESSAGE_BYTES, MAX_XML_DEPTH, MAX_XML_NODES, MIN_REDIRECT_MESSAGE_BYTES,
    POST_BINDING, REDIRECT_BINDING, RSA_OAEP_URI, RSA_SHA256_URI, SAML_ASSERTION_NS,
    SAML_METADATA_NS, SAML_PROTOCOL_NS, SHA256_DIGEST_URI, STATUS_NO_PASSIVE,
    redirect_message_limit,
};
use crate::credentials::SamlSigningCredentials;
use crate::decoder::{SamlAuthnRequestDecoder, SamlLogoutMessageDecoder, SamlMessageDecoder};
use crate::endpoint::render_post_redirect_page;
use crate::error::SamlAuthenticationException;
use crate::logout_message::SamlLogoutMessageGenerator;
use crate::message::{
    SamlAuthnRequest, build_logout_request, build_logout_response, format_instant,
    parse_authn_request, parse_logout_request,
};
use crate::metadata::SamlMetadataGenerator;
use crate::redirect::{SamlRedirectBinding, deflate_and_base64, form_url_encode};
use crate::replay::{InMemorySamlReplayCache, SamlReplayCache};
use crate::request::SamlHttpRequest;
use crate::response_generator::{SamlResponseGenerator, SamlResponseOptions};
use crate::signature::SamlSignatureValidator;
use crate::test_support::{idp, sp, sp_credentials};
use crate::urls::SamlEndpointUrls;
use crate::user::SamlUser;
use crate::validator::SamlRequestValidator;
use crate::xml_security::{
    XmlSignatureAlgorithm, XmlSignatureError, exclusive_c14n, exclusive_c14n_with_prefixes,
    parse_xml_bounded, sign_bytes_for, sign_enveloped, validate_xml_signature,
    validate_xml_signature_for_element,
};

fn assert_code(result: Result<(), SamlAuthenticationException>, expected: &str) {
    let error = result.expect_err("error expected");
    assert_eq!(error.code(), expected);
}

fn authn_xml(destination: Option<&str>, acs: Option<&str>) -> String {
    let destination = destination
        .map(|value| format!(" Destination=\"{value}\""))
        .unwrap_or_default();
    let acs = acs
        .map(|value| format!(" AssertionConsumerServiceURL=\"{value}\""))
        .unwrap_or_default();
    format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_req1\" Version=\"2.0\" IssueInstant=\"{}\"{destination}{acs}><saml2:Issuer>https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>",
        format_instant(Utc::now())
    )
}

fn query_of(redirect: &str) -> String {
    redirect
        .split_once('?')
        .expect("redirect has query")
        .1
        .to_string()
}

fn post_saml(parameter: &str, xml: &str) -> SamlHttpRequest {
    let parameters =
        BTreeMap::from([(parameter.to_string(), vec![STANDARD.encode(xml.as_bytes())])]);
    SamlHttpRequest::from_parts("POST", None, parameters)
}

fn sample_user() -> SamlUser {
    SamlUser::new("user-id", "alice").with_email("alice@example.com")
}

fn sample_authn_request() -> SamlAuthnRequest {
    SamlAuthnRequest {
        id: Some("_req1".to_string()),
        issuer: Some("https://sp.example.com".to_string()),
        destination: None,
        assertion_consumer_service_url: Some("https://sp.example.com/acs".to_string()),
        relay_state: Some("relay-1".to_string()),
        issue_instant: Some(Utc::now()),
        force_authn: false,
        is_passive: false,
    }
}

fn response_options(sign_assertion: bool, encrypt_assertion: bool) -> SamlResponseOptions {
    SamlResponseOptions {
        acs_url: "https://sp.example.com/acs".to_string(),
        sp_entity_id: "https://sp.example.com".to_string(),
        name_id_format: SamlNameIdFormat::Unspecified,
        name_id_value_type: SamlNameIdValueType::Username,
        assertion_time_to_live: Duration::minutes(5),
        sign_assertion,
        encrypt_assertion,
        signing_certificate: Some(idp().certificate_pem.clone()),
        signing_private_key: Some(idp().private_key_pem.clone()),
        sp_encryption_certificate: Some(sp().certificate_pem.clone()),
    }
}

#[test]
fn replay_cache_rejects_duplicate_and_tracks_apps_separately() {
    let cache = InMemorySamlReplayCache::new();
    assert!(cache.mark_processed("app-1", "_req1"));
    assert!(!cache.mark_processed("app-1", "_req1"));
    assert!(cache.mark_processed("app-2", "_req1"));
    assert!(cache.mark_processed("app-1", "_req2"));
}

struct ClockReplayCache {
    inner: InMemorySamlReplayCache,
    now: std::sync::Mutex<chrono::DateTime<Utc>>,
}

impl SamlReplayCache for ClockReplayCache {
    fn mark_processed(&self, app_id: &str, request_id: &str) -> bool {
        let now = *self.now.lock().expect("clock lock");
        self.inner.mark_processed_at(app_id, request_id, now)
    }
}

#[test]
fn replay_key_outlives_acceptance_window_of_max_future_skewed_request() {
    use crate::constant::{MAX_FUTURE_SECONDS, MAX_PAST_SECONDS, REPLAY_TTL_SECONDS};

    const { assert!(REPLAY_TTL_SECONDS >= MAX_PAST_SECONDS + MAX_FUTURE_SECONDS) };

    let t0 = Utc::now();
    let clock_cache = Arc::new(ClockReplayCache {
        inner: InMemorySamlReplayCache::new(),
        now: std::sync::Mutex::new(t0),
    });
    let validator = SamlRequestValidator::new(clock_cache.clone());
    let request = SamlAuthnRequest {
        id: Some("_future-skew-req".to_string()),
        issuer: Some("https://sp.example.com".to_string()),
        destination: Some("https://uc.example.com/sso".to_string()),
        assertion_consumer_service_url: Some("https://sp.example.com/acs".to_string()),
        relay_state: None,
        issue_instant: Some(t0 + Duration::seconds(MAX_FUTURE_SECONDS)),
        force_authn: false,
        is_passive: false,
    };

    validator
        .validate_at(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/acs",
            "https://uc.example.com/sso",
            t0,
        )
        .expect("initial request at t0 is valid");

    let latest_accepted =
        request.issue_instant.expect("issue instant") + Duration::seconds(MAX_PAST_SECONDS);
    for now in [
        t0 + Duration::seconds(MAX_PAST_SECONDS + 1),
        latest_accepted,
    ] {
        *clock_cache.now.lock().expect("clock lock") = now;
        validator
            .validate_checks_at(
                &request,
                "app-id",
                "https://sp.example.com",
                "https://sp.example.com/acs",
                "https://uc.example.com/sso",
                now,
            )
            .expect("IssueInstant is still inside the accepted time window");
        assert_code(
            validator.validate_at(
                &request,
                "app-id",
                "https://sp.example.com",
                "https://sp.example.com/acs",
                "https://uc.example.com/sso",
                now,
            ),
            "REPLAYED_REQUEST",
        );
    }

    let after_ttl = t0 + Duration::seconds(REPLAY_TTL_SECONDS + 1);
    assert!(
        clock_cache
            .inner
            .mark_processed_at("app-id", "_future-skew-req", after_ttl)
    );
}

#[test]
fn redirect_binding_signs_query_and_rejects_tampering() {
    let xml = authn_xml(
        Some("https://uc.example.com/sso"),
        Some("https://sp.example.com/acs"),
    );
    let redirect = SamlRedirectBinding::encode_signed_redirect(
        "https://uc.example.com/sso",
        "SAMLRequest",
        &xml,
        Some("relay-1"),
        &sp_credentials(),
    )
    .expect("redirect signed");
    let query = query_of(&redirect);
    let request = SamlHttpRequest::redirect(&query);
    let validator = SamlSignatureValidator::new();
    validator
        .validate_message(&request, &xml, Some(&sp().certificate_pem), true, false)
        .expect("valid signature");
    assert!(query.contains("SigAlg="));
    assert!(query.contains("Signature="));

    let tampered = query.replace("RelayState=relay-1", "RelayState=evil");
    let request = SamlHttpRequest::redirect(&tampered);
    assert_code(
        validator.validate_message(&request, &xml, Some(&sp().certificate_pem), true, false),
        "SIGNATURE_INVALID",
    );
    let with_query_endpoint = SamlRedirectBinding::encode_signed_redirect(
        "https://uc.example.com/sso?lang=en",
        "SAMLRequest",
        &xml,
        None,
        &sp_credentials(),
    )
    .expect("redirect signed");
    assert!(with_query_endpoint.contains("?lang=en&SAMLRequest="));
}

#[test]
fn signature_validator_enforces_required_signature_and_certificate() {
    let validator = SamlSignatureValidator::new();
    let xml = authn_xml(None, None);
    let unsigned = SamlHttpRequest::redirect(&format!(
        "SAMLRequest={}",
        form_url_encode(&deflate_and_base64(&xml).expect("deflate"))
    ));
    assert_code(
        validator.validate_message(&unsigned, &xml, Some(&sp().certificate_pem), true, false),
        "SIGNATURE_REQUIRED",
    );
    validator
        .validate_message(&unsigned, &xml, Some(&sp().certificate_pem), false, false)
        .expect("signature optional");

    let signed_redirect = SamlRedirectBinding::encode_signed_redirect(
        "https://uc.example.com/sso",
        "SAMLRequest",
        &xml,
        None,
        &sp_credentials(),
    )
    .expect("redirect signed");
    let signed = SamlHttpRequest::redirect(&query_of(&signed_redirect));
    assert_code(
        validator.validate_message(&signed, &xml, None, true, false),
        "SIGNING_CERTIFICATE_MISSING",
    );
    assert_code(
        validator.validate_message(&signed, &xml, Some("not a certificate"), true, false),
        "SIGNING_CERTIFICATE_INVALID",
    );
    let bad_algorithm = SamlHttpRequest::redirect("SAMLRequest=abc&SigAlg=bad&Signature=abc");
    assert_code(
        validator.validate_message(
            &bad_algorithm,
            &xml,
            Some(&sp().certificate_pem),
            true,
            false,
        ),
        "SIGNATURE_ALGORITHM_INVALID",
    );
}

#[test]
fn decodes_redirect_and_post_authn_requests() {
    let xml = authn_xml(
        Some("https://uc.example.com/sso"),
        Some("https://sp.example.com/acs"),
    );
    let query = format!(
        "SAMLRequest={}&RelayState=relay-1",
        form_url_encode(&deflate_and_base64(&xml).expect("deflate"))
    );
    let decoded = SamlAuthnRequestDecoder::new()
        .decode_with_policy(&SamlHttpRequest::redirect(&query), None, false)
        .expect("request decoded");
    assert_eq!(decoded.id.as_deref(), Some("_req1"));
    assert_eq!(decoded.issuer.as_deref(), Some("https://sp.example.com"));
    assert_eq!(decoded.relay_state.as_deref(), Some("relay-1"));
    assert_eq!(
        decoded.assertion_consumer_service_url.as_deref(),
        Some("https://sp.example.com/acs")
    );
    assert!(decoded.issue_instant.is_some());

    let post_body = format!(
        "SAMLRequest={}&RelayState=relay-2",
        form_url_encode(&STANDARD.encode(xml.as_bytes()))
    );
    let decoded = SamlMessageDecoder::new()
        .decode(&SamlHttpRequest::post(&post_body))
        .expect("post decoded");
    assert_eq!(decoded.xml, xml);
    assert_eq!(decoded.relay_state.as_deref(), Some("relay-2"));
    let post_request = SamlAuthnRequestDecoder::new()
        .decode_with_policy(&SamlHttpRequest::post(&post_body), None, false)
        .expect("post request decoded");
    assert_eq!(post_request.id.as_deref(), Some("_req1"));

    let error = SamlMessageDecoder::new()
        .decode(&SamlHttpRequest::from_parts("PUT", None, BTreeMap::new()))
        .expect_err("unsupported method");
    assert_eq!(error.code(), "INVALID_REQUEST");
    assert_eq!(
        error.message(),
        brainid_support::i18n::Messages::get0("error.protocol.saml.unsupported_method")
    );
    let bad_version = authn_xml(None, None).replace("Version=\"2.0\"", "Version=\"1.1\"");
    let query = format!(
        "SAMLRequest={}",
        form_url_encode(&deflate_and_base64(&bad_version).expect("deflate"))
    );
    let error = SamlAuthnRequestDecoder::new()
        .decode_with_policy(&SamlHttpRequest::redirect(&query), None, false)
        .expect_err("bad version rejected");
    assert_eq!(error.code(), "INVALID_REQUEST");
}

#[test]
fn parses_force_authn_and_is_passive_attributes_as_xml_booleans() {
    let base = authn_xml(None, None);
    let enabled = base.replacen(
        "Version=\"2.0\"",
        "Version=\"2.0\" ForceAuthn=\"true\" IsPassive=\"1\"",
        1,
    );
    let parsed = parse_authn_request(&enabled, Some("relay-1".to_string())).expect("parsed");
    assert!(parsed.force_authn);
    assert!(parsed.is_passive);

    let defaults = parse_authn_request(&base, None).expect("parsed defaults");
    assert!(!defaults.force_authn);
    assert!(!defaults.is_passive);

    let disabled = base.replacen(
        "Version=\"2.0\"",
        "Version=\"2.0\" ForceAuthn=\"false\" IsPassive=\"0\"",
        1,
    );
    let parsed = parse_authn_request(&disabled, None).expect("parsed disabled");
    assert!(!parsed.force_authn);
    assert!(!parsed.is_passive);

    let invalid = base.replacen("Version=\"2.0\"", "Version=\"2.0\" ForceAuthn=\"yes\"", 1);
    let error = parse_authn_request(&invalid, None).expect_err("invalid boolean");
    assert_eq!(error.code(), "INVALID_REQUEST");
}

#[test]
fn request_validator_checks_issuer_time_destination_acs_and_replay() {
    let cache = Arc::new(InMemorySamlReplayCache::new());
    let validator = SamlRequestValidator::new(cache);
    let now = Utc::now();
    let base = SamlAuthnRequest {
        id: Some("_req1".to_string()),
        issuer: Some("https://sp.example.com".to_string()),
        destination: Some("https://uc.example.com/sso".to_string()),
        assertion_consumer_service_url: Some("https://sp.example.com/acs".to_string()),
        relay_state: None,
        issue_instant: Some(now),
        force_authn: false,
        is_passive: false,
    };
    let validate = |request: &SamlAuthnRequest| {
        validator.validate_at(
            request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/acs",
            "https://uc.example.com/sso",
            now,
        )
    };
    validate(&base).expect("valid request");
    assert_code(validate(&base), "REPLAYED_REQUEST");
    let mut mismatched = base.clone();
    mismatched.id = Some("_req2".to_string());
    mismatched.issuer = Some("https://evil.example.com".to_string());
    assert_code(validate(&mismatched), "INVALID_ISSUER");
    let mut expired = base.clone();
    expired.id = Some("_req3".to_string());
    expired.issue_instant = Some(now - Duration::minutes(10));
    assert_code(validate(&expired), "REQUEST_EXPIRED");
    let mut acs = base.clone();
    acs.id = Some("_req4".to_string());
    acs.assertion_consumer_service_url = Some("https://evil.example.com/acs".to_string());
    assert_code(validate(&acs), "INVALID_ACS");
    let mut destination = base.clone();
    destination.id = Some("_req5".to_string());
    destination.destination = Some("https://evil.example.com/sso".to_string());
    assert_code(validate(&destination), "INVALID_DESTINATION");
    let mut missing = base.clone();
    missing.id = Some("_req6".to_string());
    missing.issue_instant = None;
    assert_code(validate(&missing), "INVALID_REQUEST");
}

#[test]
fn request_validator_checks_do_not_consume_replay_before_final_validation() {
    let cache = Arc::new(InMemorySamlReplayCache::new());
    let validator = SamlRequestValidator::new(cache);
    let now = Utc::now();
    let request = SamlAuthnRequest {
        id: Some("_req-checks".to_string()),
        issuer: Some("https://sp.example.com".to_string()),
        destination: Some("https://uc.example.com/sso".to_string()),
        assertion_consumer_service_url: Some("https://sp.example.com/acs".to_string()),
        relay_state: None,
        issue_instant: Some(now),
        force_authn: false,
        is_passive: false,
    };
    let checks = || {
        validator.validate_checks_at(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/acs",
            "https://uc.example.com/sso",
            now,
        )
    };
    checks().expect("checks pass before consent");
    checks().expect("checks remain side-effect free for resumed request");
    validator
        .validate_at(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/acs",
            "https://uc.example.com/sso",
            now,
        )
        .expect("first final validation succeeds");
    let error = validator
        .validate_at(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/acs",
            "https://uc.example.com/sso",
            now,
        )
        .expect_err("second final validation is replayed");
    assert_eq!(error.code(), "REPLAYED_REQUEST");
}

#[test]
fn generates_logout_request_and_response_messages() {
    let generator = SamlLogoutMessageGenerator::new();
    let now = Utc::now();
    let request = generator
        .generate_logout_request_at(
            "https://uc.example.com/connect/app-code/saml",
            Some("https://sp.example.com/slo"),
            "alice",
            SamlNameIdFormat::Unspecified.uri(),
            now,
        )
        .expect("logout request generated");
    assert!(request.contains("LogoutRequest"));
    assert!(request.contains("https://sp.example.com/slo"));
    assert!(request.contains(">alice<"));
    let document = Document::parse(&request).expect("valid XML");
    assert_eq!(document.root_element().attribute("Version"), Some("2.0"));
    assert!(
        document
            .root_element()
            .attribute("ID")
            .is_some_and(|id| id.starts_with('_'))
    );
    let response = generator
        .generate_logout_response_at(
            "https://uc.example.com/connect/app-code/saml",
            Some("https://sp.example.com/slo"),
            Some("_logout1"),
            now,
        )
        .expect("logout response generated");
    assert!(response.contains("LogoutResponse"));
    assert!(response.contains("InResponseTo=\"_logout1\""));
    assert!(response.contains("https://sp.example.com/slo"));
    let error = generator
        .generate_logout_response_at("idp", None, Some("_logout1"), now)
        .expect_err("missing slo url");
    assert_eq!(error.code(), "SLO_NOT_CONFIGURED");
    let error = generator
        .generate_logout_request_at(
            "idp",
            Some("https://sp.example.com/slo"),
            "  ",
            SamlNameIdFormat::Unspecified.uri(),
            now,
        )
        .expect_err("missing name id");
    assert_eq!(error.code(), "NAME_ID_VALUE_MISSING");
}

#[test]
fn decodes_signed_logout_request_and_response_and_rejects_replay() {
    let now = Utc::now();
    let request_xml = build_logout_request(
        "https://sp.example.com",
        "https://sp.example.com/slo",
        "_logout1",
        now,
        "alice",
        SamlNameIdFormat::Unspecified.uri(),
    );
    let redirect = SamlRedirectBinding::encode_signed_redirect(
        "https://uc.example.com/slo",
        "SAMLRequest",
        &request_xml,
        Some("relay-1"),
        &sp_credentials(),
    )
    .expect("redirect signed");
    let request = SamlHttpRequest::redirect(&query_of(&redirect));
    let decoder = SamlLogoutMessageDecoder::new(Arc::new(InMemorySamlReplayCache::new()));
    let logout_request = decoder
        .decode_logout_request_with_policy(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/slo",
            Some(&sp().certificate_pem),
            true,
        )
        .expect("logout request decoded");
    assert_eq!(logout_request.id, "_logout1");
    assert_eq!(logout_request.issuer, "https://sp.example.com");
    assert_eq!(logout_request.name_id.as_deref(), Some("alice"));
    assert_eq!(logout_request.relay_state.as_deref(), Some("relay-1"));
    let error = decoder
        .decode_logout_request_with_policy(
            &request,
            "app-id",
            "https://sp.example.com",
            "https://sp.example.com/slo",
            Some(&sp().certificate_pem),
            true,
        )
        .expect_err("replay rejected");
    assert_eq!(error.code(), "REPLAYED_REQUEST");

    let response_xml = build_logout_response(
        "https://sp.example.com",
        "https://sp.example.com/slo",
        "_response1",
        now,
        Some("_logout1"),
    );
    let redirect = SamlRedirectBinding::encode_signed_redirect(
        "https://uc.example.com/slo",
        "SAMLResponse",
        &response_xml,
        Some("relay-2"),
        &sp_credentials(),
    )
    .expect("redirect signed");
    let request = SamlHttpRequest::redirect(&query_of(&redirect));
    let logout_response = decoder
        .decode_logout_response_with_policy(
            &request,
            "https://sp.example.com",
            "https://sp.example.com/slo",
            Some(&sp().certificate_pem),
            false,
        )
        .expect("logout response decoded");
    assert_eq!(logout_response.id, "_response1");
    assert_eq!(logout_response.issuer, "https://sp.example.com");
    assert_eq!(logout_response.relay_state.as_deref(), Some("relay-2"));
}

#[test]
fn logout_response_destination_is_the_idp_slo_url() {
    let now = Utc::now();
    let config = SamlProtocolConfig {
        app_code: "app-one".to_string(),
        sp_entity_id: Some("https://sp.example.com".to_string()),
        slo_url: Some("https://sp.example.com/slo".to_string()),
        ..SamlProtocolConfig::default()
    };
    let urls = SamlEndpointUrls::new("https://uc.example.com");
    let decoder = SamlLogoutMessageDecoder::new(Arc::new(InMemorySamlReplayCache::new()));
    let expected = urls.slo_url(&config.app_code);
    let xml = build_logout_response(
        "https://sp.example.com",
        &expected,
        "_response_idp_destination",
        now,
        None,
    );
    let response = decoder
        .decode_logout_response(&post_saml("SAMLResponse", &xml), &config, &urls)
        .expect("idp destination accepted");
    assert_eq!(response.id, "_response_idp_destination");
    let wrong = build_logout_response(
        "https://sp.example.com",
        "https://sp.example.com/slo",
        "_response_sp_destination",
        now,
        None,
    );
    let error = decoder
        .decode_logout_response(&post_saml("SAMLResponse", &wrong), &config, &urls)
        .expect_err("sp destination rejected");
    assert_eq!(error.code(), "INVALID_DESTINATION");
}

#[test]
fn signed_logout_name_id_with_comment_keeps_all_text_nodes() {
    let now = Utc::now();
    let xml = build_logout_request(
        "https://sp.example.com",
        "https://uc.example.com/slo",
        "_logout_comment",
        now,
        "alice@example.com",
        SamlNameIdFormat::Email.uri(),
    );
    let signed = sign_enveloped(
        &xml,
        "_logout_comment",
        &idp().certificate_der,
        &idp().private_key,
    )
    .expect("signing succeeds");
    let split = signed.replacen(">alice@example.com<", ">alice<!--split-->@example.com<", 1);
    assert_ne!(split, signed);
    validate_xml_signature(&split, &idp().certificate_der)
        .expect("comment is excluded from canonicalization");
    let parsed = parse_logout_request(&split).expect("logout request parses");
    assert_eq!(parsed.name_id.as_deref(), Some("alice@example.com"));
}

#[test]
fn exclusive_c14n_sorts_attributes_and_emits_utilized_namespaces() {
    let xml =
        "<b:z xmlns:b=\"urn:b\" xmlns:a=\"urn:a\" b:y=\"2\" a:x=\"1\" y=\"0\">t&amp;&lt;&gt;</b:z>";
    let document = Document::parse(xml).expect("valid XML");
    let canonical = exclusive_c14n(document.root_element(), None).expect("canonicalizes");
    assert_eq!(
        canonical,
        "<b:z xmlns:a=\"urn:a\" xmlns:b=\"urn:b\" y=\"0\" a:x=\"1\" b:y=\"2\">t&amp;&lt;&gt;</b:z>"
    );
}

#[test]
fn exclusive_c14n_matches_libxml2_request_vector_with_distinct_prefixes() {
    let xml = r#"<saml2p:AuthnRequest xmlns:saml2p="urn:oasis:names:tc:SAML:2.0:protocol" xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion" xmlns:unused="urn:unused" ID="_req1" Version="2.0" IssueInstant="2026-01-01T00:00:00.000Z"><saml2:Issuer>https://sp.example.com</saml2:Issuer><saml2p:NameIDPolicy Format="urn:oasis:names:tc:SAML:2.0:nameid-format:transient"/></saml2p:AuthnRequest>"#;
    let document = Document::parse(xml).expect("valid XML");
    assert_eq!(
        exclusive_c14n(document.root_element(), None).expect("canonicalizes"),
        r#"<saml2p:AuthnRequest xmlns:saml2p="urn:oasis:names:tc:SAML:2.0:protocol" ID="_req1" IssueInstant="2026-01-01T00:00:00.000Z" Version="2.0"><saml2:Issuer xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion">https://sp.example.com</saml2:Issuer><saml2p:NameIDPolicy Format="urn:oasis:names:tc:SAML:2.0:nameid-format:transient"></saml2p:NameIDPolicy></saml2p:AuthnRequest>"#
    );
}

#[test]
fn exclusive_c14n_matches_libxml2_response_and_default_namespace_vectors() {
    let response = r#"<saml2p:Response xmlns:saml2p="urn:oasis:names:tc:SAML:2.0:protocol" xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion" xmlns:ds="http://www.w3.org/2000/09/xmldsig#" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" ID="_resp1" Version="2.0"><saml2:Issuer>https://idp.example.com</saml2:Issuer><ds:Signature xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><ds:SignedInfo/></ds:Signature><saml2p:Status><saml2p:StatusCode Value="urn:oasis:names:tc:SAML:2.0:status:Success"/></saml2p:Status></saml2p:Response>"#;
    let document = Document::parse(response).expect("valid XML");
    assert_eq!(
        exclusive_c14n(document.root_element(), None).expect("canonicalizes"),
        r#"<saml2p:Response xmlns:saml2p="urn:oasis:names:tc:SAML:2.0:protocol" ID="_resp1" Version="2.0"><saml2:Issuer xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion">https://idp.example.com</saml2:Issuer><ds:Signature xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><ds:SignedInfo></ds:SignedInfo></ds:Signature><saml2p:Status><saml2p:StatusCode Value="urn:oasis:names:tc:SAML:2.0:status:Success"></saml2p:StatusCode></saml2p:Status></saml2p:Response>"#
    );

    let default_namespace = r#"<AuthnRequest xmlns="urn:oasis:names:tc:SAML:2.0:protocol" xmlns:unused="urn:unused" ID="_req1"><Issuer xmlns="urn:oasis:names:tc:SAML:2.0:assertion">https://sp.example.com</Issuer></AuthnRequest>"#;
    let document = Document::parse(default_namespace).expect("valid XML");
    assert_eq!(
        exclusive_c14n(document.root_element(), None).expect("canonicalizes"),
        r#"<AuthnRequest xmlns="urn:oasis:names:tc:SAML:2.0:protocol" ID="_req1"><Issuer xmlns="urn:oasis:names:tc:SAML:2.0:assertion">https://sp.example.com</Issuer></AuthnRequest>"#
    );
}

#[test]
fn xml_signature_round_trip_detects_tampering() {
    let xml = authn_xml(None, None);
    let signed = sign_enveloped(&xml, "_req1", &idp().certificate_der, &idp().private_key)
        .expect("signing succeeds");
    validate_xml_signature(&signed, &idp().certificate_der).expect("signature valid");
    let document = Document::parse(&signed).expect("valid XML");
    let signature_value = document
        .descendants()
        .find(|node| node.tag_name().name() == "SignatureValue")
        .and_then(|node| node.text())
        .expect("signature value present");
    let signature_bytes = STANDARD
        .decode(signature_value)
        .expect("signature value is base64");
    assert_eq!(signature_bytes.len(), 256);
    assert_eq!(
        validate_xml_signature("<a></a>", &idp().certificate_der),
        Err(XmlSignatureError::Missing)
    );
    let tampered = signed.replace("https://sp.example.com", "https://evil.example.com");
    assert_eq!(
        validate_xml_signature(&tampered, &idp().certificate_der),
        Err(XmlSignatureError::SignatureInvalid)
    );
    assert_eq!(
        validate_xml_signature(&signed, &sp().certificate_der),
        Err(XmlSignatureError::SignatureInvalid)
    );
}

#[test]
fn xml_signature_rejects_signature_wrapping_reference_to_nested_element() {
    let xml = authn_xml(None, None);
    let signed = sign_enveloped(&xml, "_req1", &idp().certificate_der, &idp().private_key)
        .expect("signing succeeds");
    let signature_start = signed.find("<ds:Signature").expect("signature present");
    let signature_end = signed
        .find("</ds:Signature>")
        .expect("signature closing tag")
        + "</ds:Signature>".len();
    let signature = &signed[signature_start..signature_end];
    let wrapped = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_evil\" Version=\"2.0\" IssueInstant=\"{}\"><saml2:Issuer>https://evil.example.com</saml2:Issuer>{signature}{xml}</saml2p:AuthnRequest>",
        format_instant(Utc::now())
    );
    assert_eq!(
        validate_xml_signature(&wrapped, &idp().certificate_der),
        Err(XmlSignatureError::Malformed)
    );
}

#[test]
fn xml_signature_rejects_duplicate_referenced_ids() {
    let xml = authn_xml(None, None);
    let signed = sign_enveloped(&xml, "_req1", &idp().certificate_der, &idp().private_key)
        .expect("signing succeeds");
    let signature_start = signed.find("<ds:Signature").expect("signature present");
    let signature_end = signed
        .find("</ds:Signature>")
        .expect("signature closing tag")
        + "</ds:Signature>".len();
    let signature = &signed[signature_start..signature_end];
    let duplicated = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_req1\" Version=\"2.0\" IssueInstant=\"{}\"><saml2:Issuer>https://evil.example.com</saml2:Issuer>{signature}{xml}</saml2p:AuthnRequest>",
        format_instant(Utc::now())
    );
    assert_eq!(
        validate_xml_signature(&duplicated, &idp().certificate_der),
        Err(XmlSignatureError::Malformed)
    );
}

#[test]
fn xml_signature_rejects_unsupported_canonicalization_and_transforms() {
    let xml = authn_xml(None, None);
    let document = Document::parse(&xml).expect("valid XML");
    let digest = STANDARD.encode(crypto::sha256(
        exclusive_c14n(document.root_element(), None)
            .expect("canonicalizes")
            .as_bytes(),
    ));
    let cases = [
        (
            "http://www.w3.org/TR/2001/REC-xml-c14n-20010315",
            ENVELOPED_SIGNATURE_URI,
        ),
        (EXC_C14N_URI, "http://www.w3.org/2000/09/xmldsig#base64"),
    ];
    for (canonicalization, first_transform) in cases {
        let signed_info = format!(
            "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{canonicalization}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#_req1\"><ds:Transforms><ds:Transform Algorithm=\"{first_transform}\"></ds:Transform><ds:Transform Algorithm=\"{EXC_C14N_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>"
        );
        let signed_info_document = Document::parse(&signed_info).expect("valid SignedInfo XML");
        let canonical_signed_info =
            exclusive_c14n(signed_info_document.root_element(), None).expect("canonicalizes");
        let signature = sign_bytes_for(
            XmlSignatureAlgorithm::RsaSha256,
            &idp().private_key,
            canonical_signed_info.as_bytes(),
        )
        .expect("signing succeeds");
        let signed = format!(
            "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_req1\" Version=\"2.0\" IssueInstant=\"{}\"><saml2:Issuer>https://sp.example.com</saml2:Issuer><ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue></ds:Signature></saml2p:AuthnRequest>",
            format_instant(Utc::now()),
            STANDARD.encode(signature)
        );
        assert_eq!(
            validate_xml_signature(&signed, &idp().certificate_der),
            Err(XmlSignatureError::AlgorithmInvalid)
        );
    }
}

const ECDSA_P256_CERTIFICATE: &str = "MIIBFDCBvAIJAP37fZ/66zvoMAoGCCqGSM49BAMCMBMxETAPBgNVBAMMCGlkcC1wMjU2MB4XDTI2MTIyNDAzMTk1MloXDTM2MTIyMTAzMTk1MlowEzERMA8GA1UEAwwIaWRwLXAyNTYwWTATBgcqhkjOPQIBBggqhkjOPQMBBwNCAAS6L2ybFi5fuvD4a5TpWac+ksmq9kVo4ZTAjHxr+2jrSCleug3Q6DTZ8FXHkLBTQRkbAPsXuZmBQdH55p/V2THeMAoGCCqGSM49BAMCA0cAMEQCIFMkcWMvKB1xkU9/jAkunj4Qb8ai2GlixphoiRY/Nz0EAiBrPjQX5GVL1gJi8oFK1Vl/a1Iuu4Cx4ww9Lb59YQq/MQ==";
const ECDSA_P256_SIGNED_INFO: &str = r##"<ds:SignedInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><ds:CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha256"></ds:SignatureMethod><ds:Reference URI="#_req1"><ds:Transforms><ds:Transform Algorithm="http://www.w3.org/2000/09/xmldsig#enveloped-signature"></ds:Transform><ds:Transform Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256"></ds:DigestMethod><ds:DigestValue>jPIIA/fBAZpvSQsrW7hUh7MQIclYoRhuhYOHCjS/3no=</ds:DigestValue></ds:Reference></ds:SignedInfo>"##;
const ECDSA_P256_SIGNATURE: &str = "MEUCIQDQ0lE0U/OaYGp5VkGFEp5/NB0V/y86B0jpgKUxSxa9wwIgI9EpSz32haEdoI4tjeiNu9nbUIIE2scOS4DwChUJqOI=";
const ECDSA_P384_CERTIFICATE: &str = "MIIBUjCB2QIJAOT5Nct0YXaFMAoGCCqGSM49BAMDMBMxETAPBgNVBAMMCGlkcC1wMzg0MB4XDTI2MTIyNDAzMTk1MloXDTM2MTIyMTAzMTk1MlowEzERMA8GA1UEAwwIaWRwLXAzODQwdjAQBgcqhkjOPQIBBgUrgQQAIgNiAARs5drsYlDnh37ZOSfwOg3OQoXt55ibAnjF4H4Z2/uYrXY4Tgr/l1Q1frmhKT51Gezf91Cfaah51UYimGub5z6Xu4JMm3Z1mx3Mrh78LjzBGFizRnz5Dlxfgu8L1BiM++kwCgYIKoZIzj0EAwMDaAAwZQIwDBI3XsYY0YR1PSdpqFx1NP8kCx1nkXl1X0qnc9m0f7RNEyXJG2MbfLdzVI5l+NyyAjEA51FPu9ifPZTUE4eiE+qdvob+ScMySA7rceanGCTNo6Vk172YdF1s9KbpD31WQILh";
const ECDSA_P384_SIGNED_INFO: &str = r##"<ds:SignedInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><ds:CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha384"></ds:SignatureMethod><ds:Reference URI="#_req1"><ds:Transforms><ds:Transform Algorithm="http://www.w3.org/2000/09/xmldsig#enveloped-signature"></ds:Transform><ds:Transform Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#sha384"></ds:DigestMethod><ds:DigestValue>d0f/7hPSqlI65R1eknf760SawbGka8iiNXztGYqryUwWQs64r9cIOrvwQMZH3p8R</ds:DigestValue></ds:Reference></ds:SignedInfo>"##;
const ECDSA_P384_SIGNATURE: &str = "MGUCMGgvVwssXh3x+5aiM5HhjEEtGUkS/bLCeBd5khRcb5ybImQmaFf4oEk3X+dE4QZL6AIxAPu/p6mq7I5/IJer8TDdxAMCxdUGXWuyz0LylcumQhRbsHfdRzRH/qgqvs242xpvMA==";
const ECDSA_P521_CERTIFICATE: &str = "MIIBnTCB/wIJANDiyjLiRxzCMAoGCCqGSM49BAMEMBMxETAPBgNVBAMMCGlkcC1wNTIxMB4XDTI2MTIyNDAzMTk1MloXDTM2MTIyMTAzMTk1MlowEzERMA8GA1UEAwwIaWRwLXA1MjEwgZswEAYHKoZIzj0CAQYFK4EEACMDgYYABACTtoLlTdlqJaMzkjW12k8cetBxlZufvDDi6lwBNyQdGHInsPoRf7GH4oskAewarqLLJ39tgBZbkCnBDnsUJjBM4QBHuEYzcl0XESHf35mOGgJd8ijLWLFdISpNjTZsaLyF5jEcHUr+FNuTBYOBtcjFaXxIeKMuf1jsMfVTbDC6B9aHPTAKBggqhkjOPQQDBAOBjAAwgYgCQgGWYFiFa/us2gsLXvkgCMVuLYYBaYIvWzfrCC3NAjLpfOO+mEhlBvPYrg466KeSd5ndt9e0ahd2+tNV2O864l6xaAJCAXmlHtkAeHAao+AwnyiUt6upJRERcqdhx51yRklvnFLdpDfpVHJku3giF7BV3eHgFrWFgIJTuGMdUlEPpaKh3FXq";
const ECDSA_P521_SIGNED_INFO: &str = r##"<ds:SignedInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><ds:CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha512"></ds:SignatureMethod><ds:Reference URI="#_req1"><ds:Transforms><ds:Transform Algorithm="http://www.w3.org/2000/09/xmldsig#enveloped-signature"></ds:Transform><ds:Transform Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha512"></ds:DigestMethod><ds:DigestValue>Yv9tYhU2cYjcjwJrNyt3qrEoDYGpjuARZYC1O7/5hLvrb+cmPEyW5lv+vAsTcPzhEwf5viRcAp0erIYXd0NLxg==</ds:DigestValue></ds:Reference></ds:SignedInfo>"##;
const ECDSA_P521_SIGNATURE: &str = "MIGIAkIAz3t2LynzKzHdCMvTBKs1xUODa7Jnl0pv2Uhps6rlRgHY/n/x2D+4b864LbkYa+bghFDM7uhMtDsuokLW4XHYc78CQgDj+7YiHh49zfBGhkUqG5Z821mi7WXc61oc4w9hL1RIIcfM6rYAKChgpKCDG1iIaksqpZJ3Ajb6qo1TejZtFAFpIg==";

fn ecdsa_signed_authn_request(signed_info: &str, signature: &str, certificate: &str) -> String {
    format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_req1\" Version=\"2.0\" IssueInstant=\"2026-01-01T00:00:00Z\"><saml2:Issuer>https://sp.example.com</saml2:Issuer><ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{signature}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{certificate}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature></saml2p:AuthnRequest>"
    )
}

fn ecdsa_certificate_der(certificate: &str) -> Vec<u8> {
    STANDARD.decode(certificate).expect("certificate base64")
}

#[test]
fn xml_signature_accepts_ecdsa_sha256_signed_authn_request() {
    let signed = ecdsa_signed_authn_request(
        ECDSA_P256_SIGNED_INFO,
        ECDSA_P256_SIGNATURE,
        ECDSA_P256_CERTIFICATE,
    );
    validate_xml_signature(&signed, &ecdsa_certificate_der(ECDSA_P256_CERTIFICATE))
        .expect("ECDSA SHA-256 signature valid");
}

#[test]
fn xml_signature_accepts_ecdsa_sha384_signed_authn_request() {
    let signed = ecdsa_signed_authn_request(
        ECDSA_P384_SIGNED_INFO,
        ECDSA_P384_SIGNATURE,
        ECDSA_P384_CERTIFICATE,
    );
    validate_xml_signature(&signed, &ecdsa_certificate_der(ECDSA_P384_CERTIFICATE))
        .expect("ECDSA SHA-384 signature valid");
}

#[test]
fn xml_signature_accepts_ecdsa_sha512_signed_authn_request() {
    let signed = ecdsa_signed_authn_request(
        ECDSA_P521_SIGNED_INFO,
        ECDSA_P521_SIGNATURE,
        ECDSA_P521_CERTIFICATE,
    );
    validate_xml_signature(&signed, &ecdsa_certificate_der(ECDSA_P521_CERTIFICATE))
        .expect("ECDSA SHA-512 signature valid");
}

#[test]
fn xml_signature_rejects_tampered_ecdsa_signed_authn_request() {
    let signed = ecdsa_signed_authn_request(
        ECDSA_P256_SIGNED_INFO,
        ECDSA_P256_SIGNATURE,
        ECDSA_P256_CERTIFICATE,
    );
    let tampered = signed.replace("https://sp.example.com", "https://evil.example.com");
    assert_eq!(
        validate_xml_signature(&tampered, &ecdsa_certificate_der(ECDSA_P256_CERTIFICATE)),
        Err(XmlSignatureError::SignatureInvalid)
    );
}

#[test]
fn xml_signature_accepts_exc_c14n_with_comments_transform() {
    let xml = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" xmlns:saml2=\"{SAML_ASSERTION_NS}\" ID=\"_req1\" Version=\"2.0\" IssueInstant=\"2026-01-01T00:00:00Z\"><saml2:Issuer>https://sp.example.com</saml2:Issuer><!-- audit note --></saml2p:AuthnRequest>"
    );
    let document = Document::parse(&xml).expect("valid XML");
    let canonical = exclusive_c14n_with_prefixes(document.root_element(), None, &[], true)
        .expect("canonicalizes");
    let digest = STANDARD.encode(crypto::sha256(canonical.as_bytes()));
    let signed_info = format!(
        "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{EXC_C14N_URI}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#_req1\"><ds:Transforms><ds:Transform Algorithm=\"{ENVELOPED_SIGNATURE_URI}\"></ds:Transform><ds:Transform Algorithm=\"{EXC_C14N_WITH_COMMENTS_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>"
    );
    let signature = sign_bytes_for(
        XmlSignatureAlgorithm::RsaSha256,
        &idp().private_key,
        signed_info.as_bytes(),
    )
    .expect("signing succeeds");
    let signed = xml.replace(
        "</saml2p:AuthnRequest>",
        &format!(
            "<ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature></saml2p:AuthnRequest>",
            STANDARD.encode(signature),
            STANDARD.encode(&idp().certificate_der)
        ),
    );
    validate_xml_signature(&signed, &idp().certificate_der)
        .expect("exc-c14n WithComments signature valid");
}

#[test]
fn xml_signature_accepts_transform_list_in_java_compatible_order() {
    let xml = authn_xml(None, None);
    let document = Document::parse(&xml).expect("valid XML");
    let digest = STANDARD.encode(crypto::sha256(
        exclusive_c14n(document.root_element(), None)
            .expect("canonicalizes")
            .as_bytes(),
    ));
    let signed_info = format!(
        "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{EXC_C14N_URI}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#_req1\"><ds:Transforms><ds:Transform Algorithm=\"{EXC_C14N_URI}\"></ds:Transform><ds:Transform Algorithm=\"{ENVELOPED_SIGNATURE_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>"
    );
    let signature = sign_bytes_for(
        XmlSignatureAlgorithm::RsaSha256,
        &idp().private_key,
        exclusive_c14n(
            Document::parse(&signed_info)
                .expect("valid SignedInfo XML")
                .root_element(),
            None,
        )
        .expect("canonicalizes")
        .as_bytes(),
    )
    .expect("signing succeeds");
    let signed = xml.replace(
        "</saml2p:AuthnRequest>",
        &format!(
            "<ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature></saml2p:AuthnRequest>",
            STANDARD.encode(signature),
            STANDARD.encode(&idp().certificate_der)
        ),
    );
    validate_xml_signature(&signed, &idp().certificate_der)
        .expect("reordered transforms signature valid");
}

#[test]
fn xml_signature_accepts_exc_c14n_with_comments_canonicalization_method() {
    let xml = authn_xml(None, None);
    let document = Document::parse(&xml).expect("valid XML");
    let digest = STANDARD.encode(crypto::sha256(
        exclusive_c14n(document.root_element(), None)
            .expect("canonicalizes")
            .as_bytes(),
    ));
    let signed_info = format!(
        "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{EXC_C14N_WITH_COMMENTS_URI}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#_req1\"><ds:Transforms><ds:Transform Algorithm=\"{ENVELOPED_SIGNATURE_URI}\"></ds:Transform><ds:Transform Algorithm=\"{EXC_C14N_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>"
    );
    let signature = sign_bytes_for(
        XmlSignatureAlgorithm::RsaSha256,
        &idp().private_key,
        exclusive_c14n(
            Document::parse(&signed_info)
                .expect("valid SignedInfo XML")
                .root_element(),
            None,
        )
        .expect("canonicalizes")
        .as_bytes(),
    )
    .expect("signing succeeds");
    let signed = xml.replace(
        "</saml2p:AuthnRequest>",
        &format!(
            "<ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature></saml2p:AuthnRequest>",
            STANDARD.encode(signature),
            STANDARD.encode(&idp().certificate_der)
        ),
    );
    validate_xml_signature(&signed, &idp().certificate_der)
        .expect("WithComments canonicalization method signature valid");
}

#[test]
fn metadata_contains_entity_endpoints_certificate_and_name_formats() {
    let metadata = SamlMetadataGenerator
        .generate_with_values(
            "https://uc.example.com/connect/app-code/saml",
            "https://uc.example.com/connect/app-code/saml/sso",
            "https://uc.example.com/connect/app-code/saml/slo",
            Some(&idp().certificate_pem),
            true,
        )
        .expect("metadata generated");
    let document = Document::parse(&metadata).expect("valid XML");
    let root = document.root_element();
    assert_eq!(root.tag_name().namespace(), Some(SAML_METADATA_NS));
    assert_eq!(
        root.attribute("entityID"),
        Some("https://uc.example.com/connect/app-code/saml")
    );
    assert!(metadata.contains("<ds:X509Certificate>"));
    assert!(metadata.contains(REDIRECT_BINDING));
    assert!(metadata.contains(POST_BINDING));
    let certificate = document
        .descendants()
        .find(|node| node.tag_name().name() == "X509Certificate")
        .and_then(|node| node.text())
        .expect("certificate present");
    assert_eq!(certificate, STANDARD.encode(&idp().certificate_der));
    let name_formats: Vec<_> = document
        .descendants()
        .filter(|node| node.tag_name().name() == "NameIDFormat")
        .filter_map(|node| node.text())
        .collect();
    assert_eq!(name_formats.len(), 3);
    assert!(name_formats.contains(&SamlNameIdFormat::Unspecified.uri()));
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "SingleSignOnService")
            .count(),
        2
    );
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "SingleLogoutService")
            .count(),
        2
    );
    let idp_descriptor = document
        .descendants()
        .find(|node| node.tag_name().name() == "IDPSSODescriptor")
        .expect("IDP descriptor");
    assert_eq!(
        idp_descriptor.attribute("WantAuthnRequestsSigned"),
        Some("true")
    );
    let error = SamlMetadataGenerator
        .generate_with_values("entity", "sso", "slo", None, false)
        .expect_err("missing certificate");
    assert_eq!(error.code(), "SIGNING_CERTIFICATE_MISSING");
}

#[test]
fn signing_credentials_require_certificate_and_private_key() {
    let credentials =
        SamlSigningCredentials::create_from_pem(&idp().certificate_pem, &idp().private_key_pem)
            .expect("credentials load");
    assert_eq!(
        credentials.certificate_der(),
        idp().certificate_der.as_slice()
    );
    let error = SamlSigningCredentials::create_from_pem("", &idp().private_key_pem)
        .expect_err("missing certificate");
    assert_eq!(error.code(), "INVALID_CONFIG");
    assert_eq!(
        SamlSigningCredentials::create_from_pem("not a cert", &idp().private_key_pem)
            .expect_err("invalid certificate")
            .code(),
        "INVALID_CONFIG"
    );
}

#[test]
fn response_generator_signs_assertion_with_name_id_and_attributes() {
    let response = SamlResponseGenerator
        .generate_with_options(
            &response_options(true, false),
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            "https://uc.example.com/connect/app-code/saml",
            Utc::now(),
        )
        .expect("response generated");
    assert_eq!(response.acs_url, "https://sp.example.com/acs");
    assert_eq!(response.relay_state.as_deref(), Some("relay-1"));
    let xml = String::from_utf8(
        STANDARD
            .decode(&response.saml_response_base64)
            .expect("base64"),
    )
    .expect("UTF-8 XML");
    let document = Document::parse(&xml).expect("valid XML");
    let assertion = document
        .descendants()
        .find(|node| {
            node.tag_name().namespace() == Some(SAML_ASSERTION_NS)
                && node.tag_name().name() == "Assertion"
        })
        .expect("assertion present");
    let assertion_id = assertion.attribute("ID").expect("assertion id").to_string();
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "Signature")
            .count(),
        1
    );
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "X509Certificate")
            .count(),
        1
    );
    let name_id = document
        .descendants()
        .find(|node| node.tag_name().name() == "NameID")
        .and_then(|node| node.text())
        .expect("name id present");
    assert_eq!(name_id, "alice");
    let audience = document
        .descendants()
        .find(|node| node.tag_name().name() == "Audience")
        .and_then(|node| node.text())
        .expect("audience present");
    assert_eq!(audience, "https://sp.example.com");
    assert!(xml.contains("alice@example.com"));
    assert!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "Attribute")
            .count()
            >= 2
    );
    assert_eq!(
        document.root_element().attribute("InResponseTo"),
        Some("_req1")
    );
    validate_xml_signature_for_element(&xml, &assertion_id, &idp().certificate_der)
        .expect("assertion signature valid");
}

#[test]
fn response_generator_signs_response_and_supports_idp_initiated_sso() {
    let options = response_options(false, false);
    let request = SamlAuthnRequest {
        relay_state: Some("relay-2".to_string()),
        ..SamlAuthnRequest::default()
    };
    let response = SamlResponseGenerator
        .generate_with_options(
            &options,
            &sample_user(),
            &request,
            "",
            "https://uc.example.com/connect/app-code/saml",
            Utc::now(),
        )
        .expect("response generated");
    assert_eq!(response.relay_state.as_deref(), Some("relay-2"));
    let xml = String::from_utf8(
        STANDARD
            .decode(&response.saml_response_base64)
            .expect("base64"),
    )
    .expect("UTF-8 XML");
    let document = Document::parse(&xml).expect("valid XML");
    assert!(document.root_element().attribute("InResponseTo").is_none());
    validate_xml_signature(&xml, &idp().certificate_der).expect("response signature valid");
    let tampered = xml.replace("alice", "mallory");
    assert_eq!(
        validate_xml_signature(&tampered, &idp().certificate_der),
        Err(XmlSignatureError::SignatureInvalid)
    );
}

#[test]
fn response_generator_produces_signed_no_passive_response_for_acs() {
    let config = protocol_config();
    let urls = SamlEndpointUrls::new("https://uc.example.com");
    let request = SamlAuthnRequest {
        id: Some("_req-no-passive".to_string()),
        relay_state: Some("relay-np".to_string()),
        ..SamlAuthnRequest::default()
    };
    let response = SamlResponseGenerator::new()
        .generate_no_passive(&config, &request, &urls)
        .expect("no-passive response");
    assert_eq!(response.acs_url, "https://sp.example.com/acs");
    assert_eq!(response.relay_state.as_deref(), Some("relay-np"));
    let xml = String::from_utf8(
        STANDARD
            .decode(&response.saml_response_base64)
            .expect("base64"),
    )
    .expect("UTF-8 XML");
    let document = Document::parse(&xml).expect("valid XML");
    let root = document.root_element();
    assert_eq!(root.tag_name().name(), "Response");
    assert_eq!(
        root.attribute("Destination"),
        Some("https://sp.example.com/acs")
    );
    assert_eq!(root.attribute("InResponseTo"), Some("_req-no-passive"));
    let status_code = root
        .children()
        .find(|node| node.tag_name().name() == "Status")
        .and_then(|status| {
            status
                .children()
                .find(|node| node.tag_name().name() == "StatusCode")
        })
        .and_then(|code| code.attribute("Value"));
    assert_eq!(status_code, Some(STATUS_NO_PASSIVE));
    assert!(!xml.contains("Assertion"));
    validate_xml_signature(&xml, &idp().certificate_der).expect("response signature valid");

    let invalid = SamlProtocolConfig {
        acs_url: None,
        ..config
    };
    let error = SamlResponseGenerator::new()
        .generate_no_passive(&invalid, &request, &urls)
        .expect_err("missing ACS rejected");
    assert_eq!(error.code(), "INVALID_CONFIG");
}

fn decrypt_encrypted_assertion(xml: &str) -> String {
    let document = Document::parse(xml).expect("valid XML");
    let encrypted_data = document
        .descendants()
        .find(|node| node.tag_name().name() == "EncryptedData")
        .expect("encrypted data present");
    let encrypted_key = document
        .descendants()
        .find(|node| node.tag_name().name() == "EncryptedKey")
        .expect("encrypted key present");
    let key_value = encrypted_key
        .children()
        .find(|node| node.tag_name().name() == "CipherData")
        .and_then(|node| {
            node.children()
                .find(|child| child.tag_name().name() == "CipherValue")
        })
        .and_then(|node| node.text())
        .expect("encrypted key value");
    let data_value = encrypted_data
        .children()
        .find(|node| node.tag_name().name() == "CipherData")
        .and_then(|node| {
            node.children()
                .find(|child| child.tag_name().name() == "CipherValue")
        })
        .and_then(|node| node.text())
        .expect("encrypted data value");
    let key_bytes = STANDARD.decode(key_value).expect("key base64");
    let key = crypto::rsa_oaep_sha1_decrypt(&sp().private_key, &key_bytes).expect("OAEP decrypt");
    let payload = STANDARD.decode(data_value).expect("data base64");
    let (iv, ciphertext) = payload.split_at(16);
    let plaintext = crypto::aes256_cbc_pkcs7_decrypt(&key, iv, ciphertext).expect("AES decrypt");
    String::from_utf8(plaintext).expect("assertion UTF-8")
}

#[test]
fn response_generator_encrypts_signed_assertion_for_sp() {
    let response = SamlResponseGenerator
        .generate_with_options(
            &response_options(true, true),
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            "https://uc.example.com/connect/app-code/saml",
            Utc::now(),
        )
        .expect("response generated");
    let xml = String::from_utf8(
        STANDARD
            .decode(&response.saml_response_base64)
            .expect("base64"),
    )
    .expect("UTF-8 XML");
    let document = Document::parse(&xml).expect("valid XML");
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "Assertion")
            .count(),
        0
    );
    assert_eq!(
        document
            .descendants()
            .filter(|node| node.tag_name().name() == "EncryptedAssertion")
            .count(),
        1
    );
    let encryption_methods: Vec<_> = document
        .descendants()
        .filter(|node| node.tag_name().name() == "EncryptionMethod")
        .filter_map(|node| node.attribute("Algorithm"))
        .collect();
    assert_eq!(encryption_methods, vec![AES256_CBC_URI, RSA_OAEP_URI]);
    let cipher_values: Vec<_> = document
        .descendants()
        .filter(|node| node.tag_name().name() == "CipherValue")
        .filter_map(|node| node.text())
        .collect();
    assert_eq!(cipher_values.len(), 2);
    let encrypted_key = STANDARD
        .decode(cipher_values[0])
        .expect("encrypted key base64");
    assert_eq!(encrypted_key.len(), 256);
    let encrypted_payload = STANDARD
        .decode(cipher_values[1])
        .expect("encrypted payload base64");
    assert!(encrypted_payload.len() > 16);
    assert_eq!((encrypted_payload.len() - 16) % 16, 0);
    let assertion_xml = decrypt_encrypted_assertion(&xml);
    let assertion_doc = Document::parse(&assertion_xml).expect("valid assertion XML");
    let assertion_id = assertion_doc
        .root_element()
        .attribute("ID")
        .expect("assertion id")
        .to_string();
    let name_id = assertion_doc
        .descendants()
        .find(|node| node.tag_name().name() == "NameID")
        .and_then(|node| node.text())
        .expect("name id present");
    assert_eq!(name_id, "alice");
    validate_xml_signature_for_element(&assertion_xml, &assertion_id, &idp().certificate_der)
        .expect("assertion signature valid");
}

#[test]
fn response_generator_rejects_invalid_configuration_and_name_id() {
    let mut options = response_options(true, false);
    options.acs_url = "  ".to_string();
    let error = SamlResponseGenerator
        .generate_with_options(
            &options,
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            "idp",
            Utc::now(),
        )
        .expect_err("empty acs rejected");
    assert_eq!(error.code(), "INVALID_CONFIG");
    let mut options = response_options(true, false);
    options.assertion_time_to_live = Duration::zero();
    let error = SamlResponseGenerator
        .generate_with_options(
            &options,
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            "idp",
            Utc::now(),
        )
        .expect_err("zero ttl rejected");
    assert_eq!(error.code(), "INVALID_CONFIG");
    let mut options = response_options(true, false);
    options.encrypt_assertion = true;
    options.sp_encryption_certificate = None;
    let error = SamlResponseGenerator
        .generate_with_options(
            &options,
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            "idp",
            Utc::now(),
        )
        .expect_err("missing encryption certificate rejected");
    assert_eq!(error.code(), "INVALID_CONFIG");
    let mut options = response_options(true, false);
    options.name_id_value_type = SamlNameIdValueType::Email;
    let error = SamlResponseGenerator
        .generate_with_options(
            &options,
            &SamlUser::new("user-id", "alice"),
            &sample_authn_request(),
            "session-id",
            "idp",
            Utc::now(),
        )
        .expect_err("missing email rejected");
    assert_eq!(error.code(), "NAME_ID_VALUE_MISSING");
}

fn protocol_config() -> SamlProtocolConfig {
    SamlProtocolConfig {
        app_id: "app-id".to_string(),
        app_name: "App".to_string(),
        client_id: "client-id".to_string(),
        client_secret: "client-secret".to_string(),
        app_code: "app-code".to_string(),
        app_template: "SAML".to_string(),
        sp_entity_id: Some("https://sp.example.com".to_string()),
        acs_url: Some("https://sp.example.com/acs".to_string()),
        name_id_format: Some(SamlNameIdFormat::Unspecified),
        name_id_value_type: Some(SamlNameIdValueType::Username),
        assertion_time_to_live: Some(Duration::minutes(5)),
        sign_assertion: Some(true),
        slo_url: Some("https://sp.example.com/slo".to_string()),
        sp_signing_certificate: Some(sp().certificate_pem.clone()),
        require_signed_requests: Some(true),
        encrypt_assertion: Some(false),
        sp_encryption_certificate: Some(sp().certificate_pem.clone()),
        signing_private_key: Some(idp().private_key_pem.clone()),
        signing_certificate: Some(idp().certificate_pem.clone()),
        configured: Some(true),
    }
}

#[test]
fn protocol_config_drives_metadata_and_response_generation() {
    let config = protocol_config();
    let urls = SamlEndpointUrls::new("https://uc.example.com");
    assert_eq!(
        urls.entity_id("app-code"),
        "https://uc.example.com/connect/app-code/saml"
    );
    assert_eq!(
        urls.metadata_url("app-code"),
        "https://uc.example.com/connect/app-code/saml/metadata"
    );
    assert_eq!(
        urls.sso_url("app-code"),
        "https://uc.example.com/connect/app-code/saml/sso"
    );
    assert_eq!(
        urls.slo_url("app-code"),
        "https://uc.example.com/connect/app-code/saml/slo"
    );
    assert_eq!(
        urls.slo_init_url("app-code"),
        "https://uc.example.com/connect/app-code/saml/slo/init"
    );

    let metadata = SamlMetadataGenerator
        .generate(&config, &urls)
        .expect("metadata generated from config");
    assert!(metadata.contains(&urls.entity_id("app-code")));
    assert!(metadata.contains(&urls.sso_url("app-code")));
    assert!(metadata.contains(&urls.slo_url("app-code")));

    let response = SamlResponseGenerator
        .generate(
            &config,
            &sample_user(),
            &sample_authn_request(),
            "session-id",
            &urls,
        )
        .expect("response generated from config");
    let xml = String::from_utf8(
        STANDARD
            .decode(&response.saml_response_base64)
            .expect("base64"),
    )
    .expect("UTF-8 XML");
    let document = Document::parse(&xml).expect("valid XML");
    let assertion = document
        .descendants()
        .find(|node| node.tag_name().name() == "Assertion")
        .expect("assertion present");
    let assertion_id = assertion.attribute("ID").expect("assertion id").to_string();
    let issuer = document
        .descendants()
        .find(|node| node.tag_name().name() == "Issuer")
        .and_then(|node| node.text())
        .expect("issuer present");
    assert_eq!(issuer, urls.entity_id("app-code"));
    validate_xml_signature_for_element(&xml, &assertion_id, &idp().certificate_der)
        .expect("assertion signature valid");

    let logout_request = SamlLogoutMessageGenerator
        .generate_logout_request(&config, &sample_user(), &urls)
        .expect("logout request generated");
    assert!(logout_request.contains(&urls.entity_id("app-code")));
    assert!(logout_request.contains("https://sp.example.com/slo"));
    let logout_response = SamlLogoutMessageGenerator
        .generate_logout_response(&config, Some("_req1"), &urls)
        .expect("logout response generated");
    assert!(logout_response.contains("InResponseTo=\"_req1\""));
    let credentials = SamlSigningCredentials::create(&config).expect("credentials from config");
    assert_eq!(
        credentials.certificate_der(),
        idp().certificate_der.as_slice()
    );
}

#[test]
fn protocol_config_drives_request_validation_decoding_and_logout_decoding() {
    let config = protocol_config();
    let urls = SamlEndpointUrls::new("https://uc.example.com");
    let validator = SamlRequestValidator::new(Arc::new(InMemorySamlReplayCache::new()));
    let request = SamlAuthnRequest {
        id: Some("_config-req".to_string()),
        issuer: Some("https://sp.example.com".to_string()),
        destination: Some(urls.sso_url("app-code")),
        assertion_consumer_service_url: Some("https://sp.example.com/acs".to_string()),
        relay_state: None,
        issue_instant: Some(Utc::now()),
        force_authn: false,
        is_passive: false,
    };
    validator
        .validate(&request, &config, &urls)
        .expect("request validated with config");

    let xml = authn_xml(
        Some(&urls.sso_url("app-code")),
        Some("https://sp.example.com/acs"),
    );
    let redirect = SamlRedirectBinding::encode_signed_redirect(
        &urls.sso_url("app-code"),
        "SAMLRequest",
        &xml,
        Some("relay-config"),
        &sp_credentials(),
    )
    .expect("redirect signed");
    let decoded = SamlAuthnRequestDecoder::new()
        .decode(&SamlHttpRequest::redirect(&query_of(&redirect)), &config)
        .expect("authn request decoded with config");
    assert_eq!(decoded.id.as_deref(), Some("_req1"));
    assert_eq!(decoded.relay_state.as_deref(), Some("relay-config"));

    let logout_xml = build_logout_request(
        "https://sp.example.com",
        &urls.slo_url("app-code"),
        "_logout-config",
        Utc::now(),
        "alice",
        SamlNameIdFormat::Unspecified.uri(),
    );
    let redirect = SamlRedirectBinding::encode_signed_redirect(
        &urls.slo_url("app-code"),
        "SAMLRequest",
        &logout_xml,
        None,
        &sp_credentials(),
    )
    .expect("redirect signed");
    let decoder = SamlLogoutMessageDecoder::new(Arc::new(InMemorySamlReplayCache::new()));
    let logout_request = decoder
        .decode_logout_request(
            &SamlHttpRequest::redirect(&query_of(&redirect)),
            &config,
            &urls,
        )
        .expect("logout request decoded with config");
    assert_eq!(logout_request.id, "_logout-config");
}

#[test]
fn post_redirect_page_escapes_relay_state_and_omits_empty_relay_state() {
    let html = render_post_redirect_page(
        "https://sp.example.com/acs",
        "PHNhbWw+",
        Some("\"><script>alert(1)</script>"),
        "nonce-1",
    );
    assert!(html.contains("action=\"https://sp.example.com/acs\" method=\"post\""));
    assert!(html.contains("name=\"SAMLResponse\" value=\"PHNhbWw+\""));
    assert!(html.contains("name=\"RelayState\""));
    assert!(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    assert!(!html.contains("<script>alert(1)</script>"));
    assert!(html.contains("nonce=\"nonce-1\""));
    let without_relay =
        render_post_redirect_page("https://sp.example.com/acs", "PHNhbWw+", None, "n");
    assert!(!without_relay.contains("name=\"RelayState\""));
}

fn nested_authn_request_xml(depth: usize) -> String {
    let mut xml = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" ID=\"_deep\" Version=\"2.0\" IssueInstant=\"{}\">",
        format_instant(Utc::now())
    );
    for _ in 0..depth {
        xml.push_str("<a>");
    }
    for _ in 0..depth {
        xml.push_str("</a>");
    }
    xml.push_str("</saml2p:AuthnRequest>");
    xml
}

#[test]
fn deeply_nested_xml_is_rejected_before_canonicalization_without_recursion() {
    let xml = nested_authn_request_xml(20_000);
    assert!(matches!(
        parse_xml_bounded(&xml),
        Err(XmlSignatureError::Malformed)
    ));
    assert_eq!(
        validate_xml_signature(&xml, &idp().certificate_der),
        Err(XmlSignatureError::Malformed)
    );
    let parse_error = parse_authn_request(&xml, None).expect_err("deep XML must be rejected");
    assert_eq!(parse_error.code(), "REQUEST_DECODE_FAILED");
    assert!(!crate::xml_security::has_xml_signature(&xml));
    let decoder_error = SamlAuthnRequestDecoder::new()
        .decode_with_policy(&post_saml("SAMLRequest", &xml), None, false)
        .expect_err("decoder must reject deep XML");
    assert_eq!(decoder_error.code(), "REQUEST_DECODE_FAILED");
}

#[test]
fn xml_at_depth_limit_is_accepted_and_one_level_deeper_is_rejected() {
    let at_limit = nested_authn_request_xml(MAX_XML_DEPTH - 1);
    assert!(parse_authn_request(&at_limit, None).is_ok());
    let over_limit = nested_authn_request_xml(MAX_XML_DEPTH);
    assert!(parse_authn_request(&over_limit, None).is_err());
}

#[test]
fn exclusive_c14n_returns_error_instead_of_recursing_past_depth_limit() {
    let xml = nested_authn_request_xml(MAX_XML_DEPTH + 1);
    let document = Document::parse(&xml).expect("valid XML");
    assert_eq!(
        exclusive_c14n(document.root_element(), None),
        Err(XmlSignatureError::Malformed)
    );
}

#[test]
fn xml_with_more_than_nodes_limit_is_rejected() {
    let mut xml = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" ID=\"_wide\" Version=\"2.0\">"
    );
    for _ in 0..=MAX_XML_NODES {
        xml.push_str("<a/>");
    }
    xml.push_str("</saml2p:AuthnRequest>");
    assert!(matches!(
        parse_xml_bounded(&xml),
        Err(XmlSignatureError::Malformed)
    ));
    assert!(parse_authn_request(&xml, None).is_err());
    assert!(!crate::xml_security::has_xml_signature(&xml));
}

#[test]
fn xml_with_doctype_is_rejected() {
    let xml = format!(
        "<!DOCTYPE AuthnRequest [<!ENTITY x \"y\">]><saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" ID=\"_dtd\" Version=\"2.0\"><a/></saml2p:AuthnRequest>"
    );
    assert!(parse_authn_request(&xml, None).is_err());
    assert!(matches!(
        parse_xml_bounded(&xml),
        Err(XmlSignatureError::Malformed)
    ));
}

#[test]
fn redirect_message_limit_is_clamped_and_tied_to_request_size() {
    assert_eq!(redirect_message_limit(64), MIN_REDIRECT_MESSAGE_BYTES);
    assert_eq!(
        redirect_message_limit(1024 * 1024),
        MAX_REDIRECT_MESSAGE_BYTES
    );
    let middle = redirect_message_limit(16 * 1024);
    assert!(middle > MIN_REDIRECT_MESSAGE_BYTES && middle < MAX_REDIRECT_MESSAGE_BYTES);
}

#[test]
fn inflated_authn_request_exceeding_the_size_cap_is_rejected() {
    let expanded = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" ID=\"_bomb\" Version=\"2.0\">{}</saml2p:AuthnRequest>",
        "A".repeat(512 * 1024)
    );
    let encoded = deflate_and_base64(&expanded).expect("deflate XML");
    let query = format!("SAMLRequest={}", form_url_encode(&encoded));
    let request = SamlHttpRequest::redirect(&query);
    let error = SamlMessageDecoder::new()
        .decode(&request)
        .expect_err("oversized inflated message must be rejected");
    assert_eq!(error.code(), "REQUEST_DECODE_FAILED");
}

fn incompressible_ascii(len: usize) -> String {
    const ALPHABET: &[u8] = b"abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_";
    let mut state: u32 = 0x1234_5678;
    let mut output = String::with_capacity(len);
    for _ in 0..len {
        state = state.wrapping_mul(1_664_525).wrapping_add(1_013_904_223);
        output.push(ALPHABET[((state >> 16) as usize) % ALPHABET.len()] as char);
    }
    output
}

#[test]
fn eight_kilobyte_deflate_payload_expanding_past_the_cap_is_rejected() {
    let mut expanded = incompressible_ascii(12 * 1024);
    expanded.push_str(&"A".repeat(320 * 1024));
    let encoded = deflate_and_base64(&expanded).expect("deflate payload");
    assert!(
        encoded.len() >= 8 * 1024,
        "expected an ~8 KiB deflate payload, got {} encoded bytes",
        encoded.len()
    );
    let limit = redirect_message_limit(encoded.len());
    assert!(
        limit < expanded.len() as u64,
        "limit {} must stay below expanded size {}",
        limit,
        expanded.len()
    );
    let query = format!("SAMLRequest={}", form_url_encode(&encoded));
    let request = SamlHttpRequest::redirect(&query);
    let error = SamlMessageDecoder::new()
        .decode(&request)
        .expect_err("deflate expansion past the cap must be rejected");
    assert_eq!(error.code(), "REQUEST_DECODE_FAILED");
}

#[test]
fn post_body_exceeding_the_size_cap_is_rejected_before_parsing() {
    let expanded = format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{SAML_PROTOCOL_NS}\" ID=\"_post\" Version=\"2.0\">{}</saml2p:AuthnRequest>",
        "A".repeat(300 * 1024)
    );
    let encoded = STANDARD.encode(expanded.as_bytes());
    let request = post_saml("SAMLRequest", &expanded);
    let error = SamlMessageDecoder::new()
        .decode(&request)
        .expect_err("oversized POST message must be rejected");
    assert_eq!(error.code(), "REQUEST_DECODE_FAILED");
    assert!(encoded.len() > 256 * 1024);
}
