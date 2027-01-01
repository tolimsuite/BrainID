use std::collections::HashMap;
use std::io::Write;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use chrono::{DateTime, Utc};
use flate2::Compression;
use flate2::write::DeflateEncoder;
use reqwest::header::ACCEPT;
use roxmltree::{Document, Node};
use serde_json::{Map, Value};
use sha2::{Digest, Sha256};
use uuid::Uuid;

use crate::auth::{
    BrainIDAuth, new_pending_login, sanitize_redirect_after, verify_pending_state_cookie,
};
use crate::crypto::keys::{
    aes256_cbc_pkcs7_decrypt, decode_base64_loose, load_certificate_der, load_private_key_pem,
    rsa_oaep_sha1_decrypt, sign_rsa_sha256,
};
use crate::crypto::random_url_token;
use crate::crypto::xml_security::{
    DSIG_NS, parse_xml_document, validate_xml_signature, validate_xml_signature_for_element,
};
use crate::error::BrainIDError;
use crate::model::{CallbackResult, LoginStart};
use crate::protocol::save_protocol_session;

const PROTOCOL_NS: &str = "urn:oasis:names:tc:SAML:2.0:protocol";
const ASSERTION_NS: &str = "urn:oasis:names:tc:SAML:2.0:assertion";
const METADATA_NS: &str = "urn:oasis:names:tc:SAML:2.0:metadata";
const XENC_NS: &str = "http://www.w3.org/2001/04/xmlenc#";
const STATUS_SUCCESS: &str = "urn:oasis:names:tc:SAML:2.0:status:Success";
const REDIRECT_BINDING: &str = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect";
const RSA_SHA256_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
const AES256_CBC_URI: &str = "http://www.w3.org/2001/04/xmlenc#aes256-cbc";
const RSA_OAEP_URI: &str = "http://www.w3.org/2001/09/xmldsig#rsa-oaep-mgf1p";
const RSA_OAEP_URI_ALT: &str = "http://www.w3.org/2001/04/xmlenc#rsa-oaep-mgf1p";
const MAX_SAML_RESPONSE_BYTES: usize = 2 * 1024 * 1024;

fn escape_text_value(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => output.push_str("&amp;"),
            '<' => output.push_str("&lt;"),
            '>' => output.push_str("&gt;"),
            '\r' => output.push_str("&#xD;"),
            _ => output.push(character),
        }
    }
    output
}

fn escape_attribute_value(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => output.push_str("&amp;"),
            '<' => output.push_str("&lt;"),
            '"' => output.push_str("&quot;"),
            '\t' => output.push_str("&#x9;"),
            '\n' => output.push_str("&#xA;"),
            '\r' => output.push_str("&#xD;"),
            _ => output.push(character),
        }
    }
    output
}

fn form_url_encode(value: &str) -> String {
    url::form_urlencoded::byte_serialize(value.as_bytes()).collect()
}

fn deflate_and_base64(xml: &str) -> Result<String, String> {
    let mut encoder = DeflateEncoder::new(Vec::new(), Compression::default());
    encoder
        .write_all(xml.as_bytes())
        .map_err(|error| error.to_string())?;
    let compressed = encoder.finish().map_err(|error| error.to_string())?;
    Ok(STANDARD.encode(compressed))
}

fn format_saml_time(unix_seconds: u64) -> String {
    let seconds = i64::try_from(unix_seconds).unwrap_or(i64::MAX);
    DateTime::<Utc>::from_timestamp(seconds, 0)
        .map(|value| value.format("%Y-%m-%dT%H:%M:%SZ").to_string())
        .unwrap_or_else(|| "1970-01-01T00:00:00Z".to_string())
}

fn parse_saml_time(value: &str) -> Option<i64> {
    DateTime::parse_from_rfc3339(value.trim())
        .ok()
        .map(|parsed| parsed.timestamp())
}

fn build_authn_request_xml(
    auth: &BrainIDAuth,
    request_id: &str,
    now: u64,
) -> String {
    format!(
        "<saml2p:AuthnRequest xmlns:saml2p=\"{PROTOCOL_NS}\" xmlns:saml2=\"{ASSERTION_NS}\" ID=\"{id}\" Version=\"2.0\" IssueInstant=\"{instant}\" Destination=\"{destination}\" ProtocolBinding=\"{bindings}\" AssertionConsumerServiceURL=\"{acs}\"><saml2:Issuer>{issuer}</saml2:Issuer><saml2p:NameIDPolicy Format=\"{format}\" AllowCreate=\"true\"/></saml2p:AuthnRequest>",
        id = escape_attribute_value(request_id),
        instant = format_saml_time(now),
        destination = escape_attribute_value(&auth.config.saml_idp_sso_url()),
        bindings = REDIRECT_BINDING,
        acs = escape_attribute_value(&auth.config.saml_acs_url()),
        issuer = escape_text_value(&auth.config.saml_sp_entity_id()),
        format = escape_attribute_value(&auth.config.saml_name_id_format()),
    )
}

/// Build a SAML AuthnRequest redirect URL (raw DEFLATE + base64 + URL encoding + optional signature).
pub(crate) async fn start_login(
    auth: &BrainIDAuth,
    redirect_after: Option<&str>,
) -> Result<LoginStart, BrainIDError> {
    let request_id = format!("_{}", Uuid::new_v4());
    let state = random_url_token();
    let redirect_after = sanitize_redirect_after(redirect_after);
    let now = auth.now();
    let pending = new_pending_login(
        state.clone(),
        String::new(),
        String::new(),
        redirect_after,
        now,
        request_id.clone(),
    );
    auth.pending_login_store
        .save_pending_login(pending, auth.config.pending_login_ttl_seconds)
        .await?;
    let xml = build_authn_request_xml(auth, &request_id, now);
    let encoded = deflate_and_base64(&xml)
        .map_err(|_| BrainIDError::ServerError("failed to encode SAML AuthnRequest".to_string()))?;
    let mut signed_query = format!(
        "SAMLRequest={}&RelayState={}",
        form_url_encode(&encoded),
        form_url_encode(&state)
    );
    let signing_key_raw = auth.config.saml_sp_private_key.trim();
    let mut final_query = signed_query.clone();
    if !signing_key_raw.is_empty() {
        let key = load_private_key_pem(signing_key_raw).map_err(|error| {
            BrainIDError::ConfigError(format!("invalid saml_sp_private_key: {error}"))
        })?;
        let sig_alg = form_url_encode(RSA_SHA256_URI);
        signed_query.push_str("&SigAlg=");
        signed_query.push_str(&sig_alg);
        let signature = sign_rsa_sha256(&key, signed_query.as_bytes()).map_err(|_| {
            BrainIDError::ConfigError("failed to sign SAML AuthnRequest".to_string())
        })?;
        final_query = format!(
            "{}&Signature={}",
            signed_query,
            form_url_encode(&STANDARD.encode(signature))
        );
    }
    let url = format!(
        "{}/connect/{}/login?{}",
        auth.config.auth_base_url.trim_end_matches('/'),
        auth.config.app_code,
        final_query
    );
    Ok(LoginStart { url, state })
}

fn direct_children<'a, 'input>(
    parent: Node<'a, 'input>,
    namespace: &str,
    name: &str,
) -> Vec<Node<'a, 'input>> {
    parent
        .children()
        .filter(|child| {
            child.is_element()
                && child.tag_name().name() == name
                && child.tag_name().namespace() == Some(namespace)
        })
        .collect()
}

fn direct_child<'a, 'input>(
    parent: Node<'a, 'input>,
    namespace: &str,
    name: &str,
) -> Option<Node<'a, 'input>> {
    direct_children(parent, namespace, name).into_iter().next()
}

fn element_text(node: Node<'_, '_>) -> String {
    node.descendants()
        .filter(|child| child.is_text())
        .filter_map(|child| child.text())
        .collect::<String>()
}

fn element_text_trimmed(node: Node<'_, '_>) -> String {
    element_text(node).trim().to_string()
}

fn reject_duplicate_ids(document: &Document<'_>) -> Result<(), BrainIDError> {
    let mut seen: HashMap<String, ()> = HashMap::new();
    for node in document.descendants().filter(|node| node.is_element()) {
        if let Some(id) = node.attribute("ID") {
            if id.is_empty() {
                continue;
            }
            if seen.insert(id.to_string(), ()).is_some() {
                return Err(BrainIDError::InvalidToken(
                    "duplicate SAML ID attribute".to_string(),
                ));
            }
        }
    }
    Ok(())
}

fn signature_nodes<'a, 'input>(document: &'a Document<'input>) -> Vec<Node<'a, 'input>> {
    document
        .descendants()
        .filter(|node| {
            node.is_element()
                && node.tag_name().namespace() == Some(DSIG_NS)
                && node.tag_name().name() == "Signature"
        })
        .collect()
}

fn parse_metadata_certificate(
    xml: &str,
    expected_entity_id: &str,
) -> Result<Vec<u8>, BrainIDError> {
    let document = parse_xml_document(xml)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML metadata XML".to_string()))?;
    let descriptors: Vec<Node<'_, '_>> = document
        .descendants()
        .filter(|node| {
            node.is_element()
                && node.tag_name().name() == "EntityDescriptor"
                && node
                    .tag_name()
                    .namespace()
                    .map(|namespace| namespace == METADATA_NS)
                    .unwrap_or(true)
        })
        .collect();
    let entity = descriptors
        .iter()
        .find(|node| node.attribute("entityID") == Some(expected_entity_id))
        .or_else(|| {
            descriptors
                .iter()
                .find(|node| node.attribute("entityID").is_none())
        })
        .or_else(|| descriptors.first())
        .copied()
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML EntityDescriptor".to_string()))?;
    if let Some(entity_id) = entity.attribute("entityID") {
        if entity_id != expected_entity_id {
            return Err(BrainIDError::InvalidToken(
                "SAML metadata entityID mismatch".to_string(),
            ));
        }
    }
    let mut certificate_text: Option<String> = None;
    for key_descriptor in entity
        .descendants()
        .filter(|node| node.is_element() && node.tag_name().name() == "KeyDescriptor")
    {
        let usage = key_descriptor.attribute("use");
        if usage != Some("signing") && usage.is_some() {
            continue;
        }
        if let Some(certificate) = key_descriptor
            .descendants()
            .find(|node| {
                node.is_element()
                    && node.tag_name().name() == "X509Certificate"
                    && node.tag_name().namespace() == Some(DSIG_NS)
            })
            .map(element_text_trimmed)
            .filter(|value| !value.is_empty())
        {
            certificate_text = Some(certificate);
            break;
        }
    }
    if certificate_text.is_none() {
        certificate_text = entity
            .descendants()
            .find(|node| node.is_element() && node.tag_name().name() == "X509Certificate")
            .map(element_text_trimmed)
            .filter(|value| !value.is_empty());
    }
    let certificate_text = certificate_text
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML metadata certificate".to_string()))?;
    let der = decode_base64_loose(&certificate_text)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML metadata certificate".to_string()))?;
    load_certificate_der(&STANDARD.encode(&der))
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML metadata certificate".to_string()))
}

async fn resolve_idp_certificate(auth: &BrainIDAuth) -> Result<Vec<u8>, BrainIDError> {
    let raw_certificate = auth.config.saml_idp_certificate.trim();
    if !raw_certificate.is_empty() {
        return load_certificate_der(raw_certificate).map_err(|_| {
            BrainIDError::InvalidToken("invalid SAML IdP certificate".to_string())
        });
    }
    let metadata_url = auth.config.saml_idp_metadata_url();
    let now = auth.now();
    {
        let cache = auth.saml_metadata_cache.lock().map_err(|_| {
            BrainIDError::ServerError("SAML metadata cache lock poisoned".to_string())
        })?;
        if let Some((fetched_at, certificate)) = cache.get(&metadata_url) {
            let ttl = auth.config.jwks_cache_ttl_seconds;
            let fresh = now < fetched_at.saturating_add(ttl) || now < *fetched_at;
            if fresh {
                return Ok(certificate.clone());
            }
        }
    }
    let response = auth
        .http
        .get(&metadata_url)
        .header(ACCEPT, "application/xml")
        .send()
        .await
        .map_err(|error| {
            BrainIDError::ServerError(format!("SAML metadata fetch failed: {error}"))
        })?;
    let status = response.status();
    if !status.is_success() {
        return Err(BrainIDError::ServerError(format!(
            "SAML metadata endpoint returned HTTP {}",
            status.as_u16()
        )));
    }
    let text = response.text().await.map_err(|error| {
        BrainIDError::ServerError(format!("failed to read SAML metadata: {error}"))
    })?;
    let certificate = parse_metadata_certificate(&text, &auth.config.saml_idp_entity_id())?;
    let mut cache = auth.saml_metadata_cache.lock().map_err(|_| {
        BrainIDError::ServerError("SAML metadata cache lock poisoned".to_string())
    })?;
    cache.insert(metadata_url, (now, certificate.clone()));
    Ok(certificate)
}

struct AssertionData {
    subject: String,
    sid: Option<String>,
    claims: Map<String, Value>,
    in_response_to: Option<String>,
}

fn validate_response_basics(
    root: Node<'_, '_>,
    auth: &BrainIDAuth,
) -> Result<Option<String>, BrainIDError> {
    let status = direct_child(root, PROTOCOL_NS, "Status")
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML Status".to_string()))?;
    let status_code = direct_child(status, PROTOCOL_NS, "StatusCode")
        .and_then(|node| node.attribute("Value"))
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML StatusCode".to_string()))?;
    if status_code != STATUS_SUCCESS {
        return Err(BrainIDError::InvalidToken(
            "SAML authentication failed".to_string(),
        ));
    }
    let issuer = direct_child(root, ASSERTION_NS, "Issuer")
        .map(element_text_trimmed)
        .unwrap_or_default();
    if issuer != auth.config.saml_idp_entity_id() {
        return Err(BrainIDError::InvalidToken(
            "SAML response issuer mismatch".to_string(),
        ));
    }
    if let Some(destination) = root.attribute("Destination") {
        if destination != auth.config.saml_acs_url() {
            return Err(BrainIDError::InvalidToken(
                "SAML response destination mismatch".to_string(),
            ));
        }
    }
    let in_response_to = root
        .attribute("InResponseTo")
        .filter(|value| !value.trim().is_empty())
        .map(str::to_string);
    Ok(in_response_to)
}

fn extract_assertion_data(
    assertion: Node<'_, '_>,
    auth: &BrainIDAuth,
    now: u64,
    response_in_response_to: Option<&str>,
) -> Result<AssertionData, BrainIDError> {
    let config = &auth.config;
    let issuer = direct_child(assertion, ASSERTION_NS, "Issuer")
        .map(element_text_trimmed)
        .unwrap_or_default();
    if issuer != config.saml_idp_entity_id() {
        return Err(BrainIDError::InvalidToken(
            "SAML assertion issuer mismatch".to_string(),
        ));
    }

    let subject_node = direct_child(assertion, ASSERTION_NS, "Subject")
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML Subject".to_string()))?;
    let name_id = direct_child(subject_node, ASSERTION_NS, "NameID")
        .map(element_text_trimmed)
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML NameID".to_string()))?;

    let skew = config.clock_skew_seconds as i64;
    let now_i = i64::try_from(now).unwrap_or(i64::MAX);
    let mut in_response_to = response_in_response_to.map(str::to_string);
    for confirmation in direct_children(subject_node, ASSERTION_NS, "SubjectConfirmation") {
        for data in direct_children(confirmation, ASSERTION_NS, "SubjectConfirmationData") {
            let recipient = data.attribute("Recipient").ok_or_else(|| {
                BrainIDError::InvalidToken("missing SAML SubjectConfirmationData Recipient".to_string())
            })?;
            if recipient != config.saml_acs_url() {
                return Err(BrainIDError::InvalidToken(
                    "SAML SubjectConfirmationData recipient mismatch".to_string(),
                ));
            }
            if let Some(not_on_or_after) = data.attribute("NotOnOrAfter") {
                let timestamp = parse_saml_time(not_on_or_after).ok_or_else(|| {
                    BrainIDError::InvalidToken("invalid SAML confirmation time".to_string())
                })?;
                if now_i - skew >= timestamp {
                    return Err(BrainIDError::InvalidToken(
                        "SAML SubjectConfirmationData expired".to_string(),
                    ));
                }
            }
            if let Some(data_response_to) = data
                .attribute("InResponseTo")
                .filter(|value| !value.trim().is_empty())
            {
                if let Some(existing) = in_response_to.as_deref() {
                    if existing != data_response_to {
                        return Err(BrainIDError::InvalidToken(
                            "SAML SubjectConfirmationData InResponseTo mismatch".to_string(),
                        ));
                    }
                } else {
                    in_response_to = Some(data_response_to.to_string());
                }
            }
        }
    }

    let conditions = direct_child(assertion, ASSERTION_NS, "Conditions")
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML Conditions".to_string()))?;
    let not_on_or_after = conditions
        .attribute("NotOnOrAfter")
        .and_then(parse_saml_time)
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML Conditions NotOnOrAfter".to_string()))?;
    if now_i - skew >= not_on_or_after {
        return Err(BrainIDError::InvalidToken(
            "SAML assertion expired".to_string(),
        ));
    }
    if let Some(not_before) = conditions.attribute("NotBefore") {
        let timestamp = parse_saml_time(not_before)
            .ok_or_else(|| BrainIDError::InvalidToken("invalid SAML NotBefore".to_string()))?;
        if now_i + skew < timestamp {
            return Err(BrainIDError::InvalidToken(
                "SAML assertion not yet valid".to_string(),
            ));
        }
    }
    let mut audience_matched = false;
    for restriction in direct_children(conditions, ASSERTION_NS, "AudienceRestriction") {
        for audience in direct_children(restriction, ASSERTION_NS, "Audience") {
            if element_text_trimmed(audience) == config.saml_sp_entity_id() {
                audience_matched = true;
            }
        }
    }
    if !audience_matched {
        return Err(BrainIDError::InvalidToken(
            "SAML audience mismatch".to_string(),
        ));
    }

    let mut attributes: HashMap<String, String> = HashMap::new();
    for statement in direct_children(assertion, ASSERTION_NS, "AttributeStatement") {
        for attribute in direct_children(statement, ASSERTION_NS, "Attribute") {
            let Some(name) = attribute
                .attribute("Name")
                .map(str::trim)
                .filter(|name| !name.is_empty())
            else {
                continue;
            };
            let value = direct_children(attribute, ASSERTION_NS, "AttributeValue")
                .into_iter()
                .next()
                .map(element_text_trimmed)
                .unwrap_or_default();
            attributes.entry(name.to_string()).or_insert(value);
        }
    }

    let session_index = direct_children(assertion, ASSERTION_NS, "AuthnStatement")
        .into_iter()
        .filter_map(|statement| {
            statement
                .attribute("SessionIndex")
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string)
        })
        .next();

    let user_id = attributes
        .get("userId")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let username_attr = attributes
        .get("username")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .map(str::to_string);
    let subject = user_id
        .or_else(|| username_attr.clone())
        .unwrap_or_else(|| name_id.clone());
    let username = username_attr.unwrap_or_else(|| name_id.clone());

    let mut claims: Map<String, Value> = Map::new();
    for (key, value) in &attributes {
        claims.insert(key.clone(), Value::String(value.clone()));
    }
    claims.insert("sub".to_string(), Value::String(subject.clone()));
    claims.insert("username".to_string(), Value::String(username.clone()));
    claims.insert(
        "preferred_username".to_string(),
        Value::String(username),
    );
    claims.insert("name_id".to_string(), Value::String(name_id));
    if let Some(display_name) = attributes
        .get("displayName")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("name".to_string(), Value::String(display_name.to_string()));
    }
    if let Some(email) = attributes
        .get("email")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("email".to_string(), Value::String(email.to_string()));
    }
    if let Some(phone) = attributes
        .get("phone")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
    {
        claims.insert("phone".to_string(), Value::String(phone.to_string()));
    }
    if let Some(sid) = &session_index {
        claims.insert("sid".to_string(), Value::String(sid.clone()));
    }
    Ok(AssertionData {
        subject,
        sid: session_index,
        claims,
        in_response_to,
    })
}

fn decrypt_encrypted_assertion(
    auth: &BrainIDAuth,
    encrypted_assertion: Node<'_, '_>,
) -> Result<String, BrainIDError> {
    let private_key_raw = auth.config.saml_sp_encryption_private_key.trim();
    if private_key_raw.is_empty() {
        return Err(BrainIDError::InvalidToken(
            "missing SAML SP encryption private key".to_string(),
        ));
    }
    let private_key = load_private_key_pem(private_key_raw).map_err(|_| {
        BrainIDError::InvalidToken("invalid SAML SP encryption private key".to_string())
    })?;
    let encrypted_data = direct_child(encrypted_assertion, XENC_NS, "EncryptedData")
        .ok_or_else(|| BrainIDError::InvalidToken("invalid EncryptedAssertion".to_string()))?;
    if let Some(method) = direct_child(encrypted_data, XENC_NS, "EncryptionMethod") {
        if method.attribute("Algorithm") != Some(AES256_CBC_URI) {
            return Err(BrainIDError::InvalidToken(
                "unsupported SAML encryption algorithm".to_string(),
            ));
        }
    }
    let encrypted_key_node = encrypted_data
        .descendants()
        .find(|node| {
            node.is_element()
                && node.tag_name().namespace() == Some(XENC_NS)
                && node.tag_name().name() == "EncryptedKey"
        })
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML EncryptedKey".to_string()))?;
    if let Some(method) = direct_child(encrypted_key_node, XENC_NS, "EncryptionMethod") {
        let algorithm = method.attribute("Algorithm").unwrap_or_default();
        if algorithm != RSA_OAEP_URI && algorithm != RSA_OAEP_URI_ALT {
            return Err(BrainIDError::InvalidToken(
                "unsupported SAML key encryption algorithm".to_string(),
            ));
        }
    }
    let encrypted_key_value = direct_child(encrypted_key_node, XENC_NS, "CipherData")
        .and_then(|node| direct_child(node, XENC_NS, "CipherValue"))
        .map(element_text_trimmed)
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML EncryptedKey value".to_string()))?;
    let encrypted_key = decode_base64_loose(&encrypted_key_value)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML EncryptedKey".to_string()))?;
    let symmetric_key = rsa_oaep_sha1_decrypt(&private_key, &encrypted_key)
        .map_err(|_| BrainIDError::InvalidToken("failed to decrypt SAML key".to_string()))?;
    if symmetric_key.len() != 32 {
        return Err(BrainIDError::InvalidToken(
            "invalid SAML symmetric key length".to_string(),
        ));
    }
    let cipher_value = direct_child(encrypted_data, XENC_NS, "CipherData")
        .and_then(|node| direct_child(node, XENC_NS, "CipherValue"))
        .map(element_text_trimmed)
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidToken("missing SAML CipherValue".to_string()))?;
    let payload = decode_base64_loose(&cipher_value)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML CipherValue".to_string()))?;
    if payload.len() <= 16 {
        return Err(BrainIDError::InvalidToken(
            "invalid SAML encrypted payload".to_string(),
        ));
    }
    let (iv, ciphertext) = payload.split_at(16);
    let plaintext = aes256_cbc_pkcs7_decrypt(&symmetric_key, iv, ciphertext)
        .map_err(|_| BrainIDError::InvalidToken("failed to decrypt SAML assertion".to_string()))?;
    String::from_utf8(plaintext)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAML assertion encoding".to_string()))
}

fn validate_decrypted_assertion_signatures(
    assertion_xml: &str,
    cert_der: &[u8],
) -> Result<bool, BrainIDError> {
    let document = parse_xml_document(assertion_xml)
        .map_err(|_| BrainIDError::InvalidToken("invalid decrypted SAML assertion XML".to_string()))?;
    let root = document.root_element();
    if root.tag_name().name() != "Assertion"
        || root.tag_name().namespace() != Some(ASSERTION_NS)
    {
        return Err(BrainIDError::InvalidToken(
            "invalid decrypted SAML assertion".to_string(),
        ));
    }
    reject_duplicate_ids(&document)?;
    let signatures = signature_nodes(&document);
    if signatures.len() > 1 {
        return Err(BrainIDError::InvalidToken(
            "multiple SAML assertion signatures".to_string(),
        ));
    }
    if let Some(signature) = signatures.first() {
        if signature.parent() != Some(root) {
            return Err(BrainIDError::InvalidToken(
                "unexpected SAML assertion signature".to_string(),
            ));
        }
        validate_xml_signature(assertion_xml, cert_der)
            .map_err(|_| BrainIDError::InvalidToken("invalid SAML assertion signature".to_string()))?;
        Ok(true)
    } else {
        Ok(false)
    }
}

async fn check_and_mark_replay(
    auth: &BrainIDAuth,
    response_key: &str,
    assertion_id: Option<&str>,
) -> Result<(), BrainIDError> {
    let ttl = auth.config.revocation_ttl_seconds;
    if !auth.logout_store.mark_jti_seen(response_key, ttl).await? {
        return Err(BrainIDError::InvalidToken(
            "replayed SAML response".to_string(),
        ));
    }
    if let Some(assertion_id) = assertion_id.filter(|value| !value.is_empty()) {
        let key = format!("saml:assertion:{assertion_id}");
        if !auth.logout_store.mark_jti_seen(&key, ttl).await? {
            return Err(BrainIDError::InvalidToken(
                "replayed SAML assertion".to_string(),
            ));
        }
    }
    Ok(())
}

/// Validate a POST-binding SAMLResponse and establish a local session.
pub(crate) async fn handle_callback(
    auth: &BrainIDAuth,
    params: &HashMap<String, String>,
    login_state_cookie: Option<&str>,
) -> Result<CallbackResult, BrainIDError> {
    let response_b64 = params
        .get("SAMLResponse")
        .map(|value| value.trim())
        .filter(|value| !value.is_empty())
        .ok_or_else(|| BrainIDError::InvalidRequest("missing SAMLResponse".to_string()))?;
    if response_b64.len() > MAX_SAML_RESPONSE_BYTES * 2 {
        return Err(BrainIDError::InvalidToken(
            "SAMLResponse too large".to_string(),
        ));
    }
    let decoded = decode_base64_loose(response_b64)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAMLResponse encoding".to_string()))?;
    if decoded.len() > MAX_SAML_RESPONSE_BYTES {
        return Err(BrainIDError::InvalidToken(
            "SAMLResponse too large".to_string(),
        ));
    }
    let xml = String::from_utf8(decoded)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAMLResponse encoding".to_string()))?;
    let document = parse_xml_document(&xml)
        .map_err(|_| BrainIDError::InvalidToken("invalid SAMLResponse XML".to_string()))?;
    let root = document.root_element();
    if root.tag_name().name() != "Response"
        || root.tag_name().namespace() != Some(PROTOCOL_NS)
    {
        return Err(BrainIDError::InvalidToken(
            "invalid SAML Response element".to_string(),
        ));
    }
    reject_duplicate_ids(&document)?;
    let response_in_response_to = validate_response_basics(root, auth)?;

    let plain_assertions = direct_children(root, ASSERTION_NS, "Assertion");
    let encrypted_assertions = direct_children(root, ASSERTION_NS, "EncryptedAssertion");
    if !plain_assertions.is_empty() && !encrypted_assertions.is_empty() {
        return Err(BrainIDError::InvalidToken(
            "both Assertion and EncryptedAssertion present".to_string(),
        ));
    }
    if plain_assertions.len() > 1 || encrypted_assertions.len() > 1 {
        return Err(BrainIDError::InvalidToken(
            "multiple SAML assertions".to_string(),
        ));
    }
    let total_assertion_elements = document
        .descendants()
        .filter(|node| {
            node.is_element()
                && node.tag_name().namespace() == Some(ASSERTION_NS)
                && matches!(node.tag_name().name(), "Assertion" | "EncryptedAssertion")
        })
        .count();
    if total_assertion_elements != 1 {
        return Err(BrainIDError::InvalidToken(
            "multiple SAML assertions".to_string(),
        ));
    }
    // Reject signatures anywhere other than the Response root or the plain Assertion root.
    let root_signature_count = direct_children(root, DSIG_NS, "Signature").len();
    if root_signature_count > 1 {
        return Err(BrainIDError::InvalidToken(
            "multiple SAML response signatures".to_string(),
        ));
    }
    let plain_assertion_signature_count = plain_assertions
        .first()
        .map(|node| direct_children(*node, DSIG_NS, "Signature").len())
        .unwrap_or(0);
    if plain_assertion_signature_count > 1 {
        return Err(BrainIDError::InvalidToken(
            "multiple SAML assertion signatures".to_string(),
        ));
    }
    let allowed_signatures = root_signature_count + plain_assertion_signature_count;
    let all_signature_count = signature_nodes(&document).len();
    if all_signature_count != allowed_signatures {
        return Err(BrainIDError::InvalidToken(
            "unexpected SAML XML signature".to_string(),
        ));
    }

    let cert_der = resolve_idp_certificate(auth).await?;
    let mut verified_signature = false;
    if root_signature_count == 1 {
        validate_xml_signature(&xml, &cert_der)
            .map_err(|_| BrainIDError::InvalidToken("invalid SAML response signature".to_string()))?;
        verified_signature = true;
    }

    let now = auth.now();
    let (assertion_data, assertion_id) = if let Some(assertion) = plain_assertions.first() {
        let assertion_id = assertion.attribute("ID").map(str::to_string);
        if plain_assertion_signature_count == 1 {
            let id = assertion_id.as_deref().filter(|value| !value.is_empty()).ok_or_else(|| {
                BrainIDError::InvalidToken("SAML assertion missing ID".to_string())
            })?;
            validate_xml_signature_for_element(&xml, id, &cert_der).map_err(|_| {
                BrainIDError::InvalidToken("invalid SAML assertion signature".to_string())
            })?;
            verified_signature = true;
        }
        let data = extract_assertion_data(
            *assertion,
            auth,
            now,
            response_in_response_to.as_deref(),
        )?;
        (data, assertion_id)
    } else {
        let encrypted = encrypted_assertions[0];
        let assertion_xml = decrypt_encrypted_assertion(auth, encrypted)?;
        let assertion_document = parse_xml_document(&assertion_xml).map_err(|_| {
            BrainIDError::InvalidToken("invalid decrypted SAML assertion XML".to_string())
        })?;
        let assertion_root = assertion_document.root_element();
        let assertion_id = assertion_root.attribute("ID").map(str::to_string);
        if validate_decrypted_assertion_signatures(&assertion_xml, &cert_der)? {
            verified_signature = true;
        }
        let data = extract_assertion_data(
            assertion_root,
            auth,
            now,
            response_in_response_to.as_deref(),
        )?;
        (data, assertion_id)
    };

    if !verified_signature && auth.config.saml_require_signature() {
        return Err(BrainIDError::InvalidToken(
            "SAML signature required".to_string(),
        ));
    }

    let relay_state = params
        .get("RelayState")
        .filter(|value| !value.is_empty())
        .cloned();
    let redirect_after: String;
    if let Some(in_response_to) = assertion_data.in_response_to.as_deref() {
        let pending = if let Some(relay) = relay_state.as_deref() {
            let pending = auth
                .pending_login_store
                .consume_pending_login(relay)
                .await?
                .ok_or_else(|| {
                    BrainIDError::InvalidToken("invalid SAML RelayState".to_string())
                })?;
            if pending.request_id != in_response_to || pending.request_id.is_empty() {
                return Err(BrainIDError::InvalidToken(
                    "SAML InResponseTo mismatch".to_string(),
                ));
            }
            pending
        } else {
            auth.pending_login_store
                .consume_pending_login_by_request_id(in_response_to)
                .await?
                .ok_or_else(|| {
                    BrainIDError::InvalidToken("SAML InResponseTo mismatch".to_string())
                })?
        };
        verify_pending_state_cookie(&pending, login_state_cookie)?;
        redirect_after = if pending.redirect_after.is_empty() {
            "/".to_string()
        } else {
            pending.redirect_after
        };
    } else {
        // IdP-initiated (unsolicited) SAML responses are rejected unless explicitly enabled.
        if let Some(relay) = relay_state.as_deref() {
            if let Some(pending) = auth.pending_login_store.consume_pending_login(relay).await? {
                verify_pending_state_cookie(&pending, login_state_cookie)?;
                redirect_after = if pending.redirect_after.is_empty() {
                    "/".to_string()
                } else {
                    pending.redirect_after
                };
            } else if auth.config.saml_allow_unsolicited() {
                redirect_after = "/".to_string();
            } else {
                return Err(BrainIDError::InvalidToken(
                    "unsolicited SAML response not allowed".to_string(),
                ));
            }
        } else if auth.config.saml_allow_unsolicited() {
            redirect_after = "/".to_string();
        } else {
            return Err(BrainIDError::InvalidToken(
                "unsolicited SAML response not allowed".to_string(),
            ));
        }
    }

    let response_key = match root
        .attribute("ID")
        .filter(|value| !value.trim().is_empty())
    {
        Some(id) => format!("saml:response:{id}"),
        None => {
            let digest = Sha256::digest(xml.as_bytes());
            format!("saml:response:sha256:{}", crate::crypto::hex_lower(&digest))
        }
    };
    check_and_mark_replay(auth, &response_key, assertion_id.as_deref()).await?;

    save_protocol_session(
        auth,
        assertion_data.subject,
        assertion_data.sid,
        String::new(),
        String::new(),
        None,
        assertion_data.claims,
        redirect_after,
    )
    .await
}
