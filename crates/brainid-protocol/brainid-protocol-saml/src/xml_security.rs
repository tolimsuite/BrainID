use std::collections::BTreeMap;
use std::ops::Range;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use roxmltree::{Document, Node};
use rsa::pkcs1v15::{Signature as RsaSignature, SigningKey, VerifyingKey};
use rsa::pkcs8::DecodePublicKey;
use rsa::signature::{SignatureEncoding, Signer, Verifier};
use rsa::{RsaPrivateKey, RsaPublicKey};
use sha2::{Digest, Sha256, Sha384, Sha512};

use brainid_support::crypto::constant_time_equals;

use crate::constant::{
    DSIG_NS, ENVELOPED_SIGNATURE_URI, EXC_C14N_URI, RSA_SHA256_URI, RSA_SHA384_URI, RSA_SHA512_URI,
    SHA256_DIGEST_URI, SHA384_DIGEST_URI, SHA512_DIGEST_URI,
};

const XML_NS: &str = "http://www.w3.org/XML/1998/namespace";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum XmlSignatureAlgorithm {
    RsaSha256,
    RsaSha384,
    RsaSha512,
}

impl XmlSignatureAlgorithm {
    pub fn from_uri(uri: &str) -> Option<Self> {
        match uri {
            RSA_SHA256_URI => Some(Self::RsaSha256),
            RSA_SHA384_URI => Some(Self::RsaSha384),
            RSA_SHA512_URI => Some(Self::RsaSha512),
            _ => None,
        }
    }

    pub fn uri(self) -> &'static str {
        match self {
            Self::RsaSha256 => RSA_SHA256_URI,
            Self::RsaSha384 => RSA_SHA384_URI,
            Self::RsaSha512 => RSA_SHA512_URI,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum DigestAlgorithm {
    Sha256,
    Sha384,
    Sha512,
}

impl DigestAlgorithm {
    fn from_uri(uri: &str) -> Option<Self> {
        match uri {
            SHA256_DIGEST_URI => Some(Self::Sha256),
            SHA384_DIGEST_URI => Some(Self::Sha384),
            SHA512_DIGEST_URI => Some(Self::Sha512),
            _ => None,
        }
    }

    fn digest(self, data: &[u8]) -> Vec<u8> {
        match self {
            Self::Sha256 => Sha256::digest(data).to_vec(),
            Self::Sha384 => Sha384::digest(data).to_vec(),
            Self::Sha512 => Sha512::digest(data).to_vec(),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum XmlSignatureError {
    Missing,
    Malformed,
    AlgorithmInvalid,
    SignatureInvalid,
}

pub fn certificate_public_key(certificate_der: &[u8]) -> Result<RsaPublicKey, String> {
    let certificate =
        brainid_support::crypto::parse_x509(certificate_der).map_err(|error| error.to_string())?;
    RsaPublicKey::from_public_key_der(certificate.public_key().raw)
        .map_err(|error| error.to_string())
}

fn sign_bytes(
    algorithm: XmlSignatureAlgorithm,
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Vec<u8> {
    match algorithm {
        XmlSignatureAlgorithm::RsaSha256 => SigningKey::<Sha256>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
        XmlSignatureAlgorithm::RsaSha384 => SigningKey::<Sha384>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
        XmlSignatureAlgorithm::RsaSha512 => SigningKey::<Sha512>::new(private_key.clone())
            .sign(data)
            .to_bytes()
            .to_vec(),
    }
}

pub(crate) fn sign_bytes_for(
    algorithm: XmlSignatureAlgorithm,
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, String> {
    Ok(sign_bytes(algorithm, private_key, data))
}

fn verify_bytes(
    algorithm: XmlSignatureAlgorithm,
    public_key: &RsaPublicKey,
    data: &[u8],
    signature: &[u8],
) -> Result<bool, String> {
    let signature = RsaSignature::try_from(signature).map_err(|error| error.to_string())?;
    let result = match algorithm {
        XmlSignatureAlgorithm::RsaSha256 => {
            VerifyingKey::<Sha256>::new(public_key.clone()).verify(data, &signature)
        }
        XmlSignatureAlgorithm::RsaSha384 => {
            VerifyingKey::<Sha384>::new(public_key.clone()).verify(data, &signature)
        }
        XmlSignatureAlgorithm::RsaSha512 => {
            VerifyingKey::<Sha512>::new(public_key.clone()).verify(data, &signature)
        }
    };
    match result {
        Ok(()) => Ok(true),
        Err(_) => Ok(false),
    }
}

pub(crate) fn verify_signature_bytes(
    algorithm: XmlSignatureAlgorithm,
    public_key: &RsaPublicKey,
    data: &[u8],
    signature: &[u8],
) -> Result<bool, String> {
    verify_bytes(algorithm, public_key, data, signature)
}

fn escape_text(value: &str, output: &mut String) {
    for character in value.chars() {
        match character {
            '&' => output.push_str("&amp;"),
            '<' => output.push_str("&lt;"),
            '>' => output.push_str("&gt;"),
            '\r' => output.push_str("&#xD;"),
            _ => output.push(character),
        }
    }
}

fn escape_attribute(value: &str, output: &mut String) {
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
}

pub fn escape_text_value(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    escape_text(value, &mut output);
    output
}

pub fn escape_attribute_value(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    escape_attribute(value, &mut output);
    output
}

fn find_prefix(node: Node<'_, '_>, uri: &str) -> Option<String> {
    node.namespaces()
        .find(|namespace| namespace.uri() == uri && namespace.name().is_some())
        .and_then(|namespace| namespace.name().map(str::to_string))
}

fn qualified_name(node: Node<'_, '_>) -> String {
    let tag = node.tag_name();
    let namespace = tag.namespace().unwrap_or("");
    if namespace.is_empty() {
        return tag.name().to_string();
    }
    match find_prefix(node, namespace) {
        Some(prefix) => format!("{prefix}:{}", tag.name()),
        None => tag.name().to_string(),
    }
}

fn collect_utilized(
    node: Node<'_, '_>,
    skip: Option<&Range<usize>>,
    utilized: &mut BTreeMap<String, String>,
) {
    if let Some(range) = skip
        && node.range() == *range
    {
        return;
    }
    if !node.is_element() {
        return;
    }
    if let Some(namespace) = node.tag_name().namespace()
        && !namespace.is_empty()
    {
        let prefix = find_prefix(node, namespace).unwrap_or_default();
        utilized.insert(prefix, namespace.to_string());
    }
    for attribute in node.attributes() {
        if let Some(namespace) = attribute.namespace()
            && !namespace.is_empty()
            && namespace != XML_NS
        {
            let prefix = find_prefix(node, namespace).unwrap_or_default();
            utilized.insert(prefix, namespace.to_string());
        }
    }
    for child in node.children() {
        collect_utilized(child, skip, utilized);
    }
}

struct AttributeValue {
    namespace: String,
    local_name: String,
    rendered_name: String,
    value: String,
}

fn write_canonical(
    node: Node<'_, '_>,
    rendered: &BTreeMap<String, String>,
    skip: Option<&Range<usize>>,
    output: &mut String,
) {
    if let Some(range) = skip
        && node.range() == *range
    {
        return;
    }
    if !node.is_element() {
        return;
    }
    let mut rendered = rendered.clone();
    let mut utilized = BTreeMap::new();
    collect_utilized(node, skip, &mut utilized);
    let name = qualified_name(node);
    let namespace = node.tag_name().namespace().unwrap_or("");
    output.push('<');
    output.push_str(&name);
    for (prefix, uri) in &utilized {
        if rendered.get(prefix) == Some(uri) {
            continue;
        }
        if prefix.is_empty() {
            output.push_str(" xmlns=\"");
        } else {
            output.push_str(" xmlns:");
            output.push_str(prefix);
            output.push_str("=\"");
        }
        escape_attribute(uri, output);
        output.push('"');
        rendered.insert(prefix.clone(), uri.clone());
    }
    if !name.contains(':') {
        let current = rendered.get("").map(String::as_str).unwrap_or("");
        if current != namespace {
            output.push_str(" xmlns=\"");
            escape_attribute(namespace, output);
            output.push('"');
            rendered.insert(String::new(), namespace.to_string());
        }
    }
    let mut attributes: Vec<AttributeValue> = node
        .attributes()
        .map(|attribute| {
            let namespace = attribute.namespace().unwrap_or("").to_string();
            let local_name = attribute.name().to_string();
            let rendered_name = if namespace.is_empty() {
                local_name.clone()
            } else {
                let prefix = find_prefix(node, &namespace).unwrap_or_default();
                if prefix.is_empty() {
                    local_name.clone()
                } else {
                    format!("{prefix}:{local_name}")
                }
            };
            AttributeValue {
                namespace,
                local_name,
                rendered_name,
                value: attribute.value().to_string(),
            }
        })
        .collect();
    attributes.sort_by(|left, right| {
        left.namespace
            .cmp(&right.namespace)
            .then_with(|| left.local_name.cmp(&right.local_name))
    });
    for attribute in attributes {
        output.push(' ');
        output.push_str(&attribute.rendered_name);
        output.push_str("=\"");
        escape_attribute(&attribute.value, output);
        output.push('"');
    }
    output.push('>');
    for child in node.children() {
        if child.is_element() {
            write_canonical(child, &rendered, skip, output);
        } else if let Some(text) = child.text() {
            escape_text(text, output);
        }
    }
    output.push_str("</");
    output.push_str(&name);
    output.push('>');
}

pub fn exclusive_c14n(node: Node<'_, '_>, skip: Option<&Range<usize>>) -> String {
    let mut output = String::new();
    write_canonical(node, &BTreeMap::new(), skip, &mut output);
    output
}

fn direct_child<'a, 'input>(
    parent: Node<'a, 'input>,
    namespace: &str,
    name: &str,
) -> Option<Node<'a, 'input>> {
    parent.children().find(|child| {
        child.is_element()
            && child.tag_name().name() == name
            && child.tag_name().namespace() == Some(namespace)
    })
}

fn find_element_by_id<'a, 'input>(
    document: &'a Document<'input>,
    id: &str,
) -> Option<Node<'a, 'input>> {
    document
        .descendants()
        .find(|node| node.is_element() && node.attribute("ID") == Some(id))
}

fn insert_after_opening_or_issuer(xml: &str, root: Node<'_, '_>, signature: &str) -> String {
    let insert_at = root
        .children()
        .find(|child| child.is_element() && child.tag_name().name() == "Issuer")
        .map(|issuer| issuer.range().end)
        .unwrap_or_else(|| opening_tag_end(xml, root.range().start));
    let mut result = String::with_capacity(xml.len() + signature.len());
    result.push_str(&xml[..insert_at]);
    result.push_str(signature);
    result.push_str(&xml[insert_at..]);
    result
}

fn opening_tag_end(xml: &str, start: usize) -> usize {
    let mut quote: Option<u8> = None;
    for (offset, byte) in xml.as_bytes()[start..].iter().enumerate() {
        match quote {
            Some(current) if *byte == current => quote = None,
            Some(_) => {}
            None if *byte == b'\'' || *byte == b'"' => quote = Some(*byte),
            None if *byte == b'>' => return start + offset + 1,
            None => {}
        }
    }
    start
}

pub fn has_xml_signature(xml: &str) -> bool {
    let Ok(document) = Document::parse(xml) else {
        return false;
    };
    direct_child(document.root_element(), DSIG_NS, "Signature").is_some()
}

pub fn sign_enveloped(
    xml: &str,
    id: &str,
    certificate_der: &[u8],
    private_key: &RsaPrivateKey,
) -> Result<String, String> {
    let document = Document::parse(xml).map_err(|error| error.to_string())?;
    let root = document.root_element();
    let canonical = exclusive_c14n(root, None);
    let digest = STANDARD.encode(Sha256::digest(canonical.as_bytes()));
    let signed_info = format!(
        "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{EXC_C14N_URI}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#{id}\"><ds:Transforms><ds:Transform Algorithm=\"{ENVELOPED_SIGNATURE_URI}\"></ds:Transform><ds:Transform Algorithm=\"{EXC_C14N_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>",
        id = escape_attribute_value(id),
    );
    let signature = sign_bytes(
        XmlSignatureAlgorithm::RsaSha256,
        private_key,
        signed_info.as_bytes(),
    );
    let signature_xml = format!(
        "<ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature>",
        STANDARD.encode(signature),
        STANDARD.encode(certificate_der),
    );
    Ok(insert_after_opening_or_issuer(xml, root, &signature_xml))
}

pub fn validate_xml_signature(xml: &str, certificate_der: &[u8]) -> Result<(), XmlSignatureError> {
    let document = Document::parse(xml).map_err(|_| XmlSignatureError::Malformed)?;
    let root = document.root_element();
    let signature = direct_child(root, DSIG_NS, "Signature").ok_or(XmlSignatureError::Missing)?;
    validate_signature_node(&document, signature, certificate_der)
}

pub fn validate_xml_signature_for_element(
    xml: &str,
    element_id: &str,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let document = Document::parse(xml).map_err(|_| XmlSignatureError::Malformed)?;
    let element = find_element_by_id(&document, element_id).ok_or(XmlSignatureError::Malformed)?;
    let signature =
        direct_child(element, DSIG_NS, "Signature").ok_or(XmlSignatureError::Missing)?;
    validate_signature_node(&document, signature, certificate_der)
}

fn validate_signature_node(
    document: &Document<'_>,
    signature: Node<'_, '_>,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let signed_info =
        direct_child(signature, DSIG_NS, "SignedInfo").ok_or(XmlSignatureError::Malformed)?;
    let signature_method = direct_child(signed_info, DSIG_NS, "SignatureMethod")
        .and_then(|node| node.attribute("Algorithm"))
        .ok_or(XmlSignatureError::Malformed)?;
    let algorithm = XmlSignatureAlgorithm::from_uri(signature_method)
        .ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let public_key =
        certificate_public_key(certificate_der).map_err(|_| XmlSignatureError::SignatureInvalid)?;
    let canonical_signed_info = exclusive_c14n(signed_info, None);
    let signature_value = direct_child(signature, DSIG_NS, "SignatureValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let signature_bytes = STANDARD
        .decode(signature_value.trim())
        .map_err(|_| XmlSignatureError::Malformed)?;
    let valid = verify_bytes(
        algorithm,
        &public_key,
        canonical_signed_info.as_bytes(),
        &signature_bytes,
    )
    .map_err(|_| XmlSignatureError::SignatureInvalid)?;
    if !valid {
        return Err(XmlSignatureError::SignatureInvalid);
    }
    let references: Vec<_> = signed_info
        .children()
        .filter(|node| {
            node.is_element()
                && node.tag_name().namespace() == Some(DSIG_NS)
                && node.tag_name().name() == "Reference"
        })
        .collect();
    if references.len() != 1 {
        return Err(XmlSignatureError::Malformed);
    }
    let reference = references[0];
    let uri = reference
        .attribute("URI")
        .and_then(|value| value.strip_prefix('#'))
        .ok_or(XmlSignatureError::Malformed)?;
    let referenced = find_element_by_id(document, uri).ok_or(XmlSignatureError::Malformed)?;
    let digest_method = direct_child(reference, DSIG_NS, "DigestMethod")
        .and_then(|node| node.attribute("Algorithm"))
        .ok_or(XmlSignatureError::Malformed)?;
    let digest_algorithm =
        DigestAlgorithm::from_uri(digest_method).ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let signature_range = signature.range();
    let canonical_referenced = exclusive_c14n(referenced, Some(&signature_range));
    let computed = digest_algorithm.digest(canonical_referenced.as_bytes());
    let digest_value = direct_child(reference, DSIG_NS, "DigestValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let declared = STANDARD
        .decode(digest_value.trim())
        .map_err(|_| XmlSignatureError::Malformed)?;
    if !constant_time_equals(&computed, &declared) {
        return Err(XmlSignatureError::SignatureInvalid);
    }
    Ok(())
}
