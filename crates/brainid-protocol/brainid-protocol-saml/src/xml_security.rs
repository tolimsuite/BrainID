use std::collections::BTreeMap;
use std::ops::Range;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use roxmltree::{Document, Node, ParsingOptions};

use brainid_support::crypto::{self, RsaPrivateKey, RsaPublicKey};

use crate::constant::{
    DSIG_NS, ECDSA_SHA256_URI, ECDSA_SHA384_URI, ECDSA_SHA512_URI, ENVELOPED_SIGNATURE_URI,
    EXC_C14N_URI, EXC_C14N_WITH_COMMENTS_URI, MAX_XML_DEPTH, MAX_XML_NODES, RSA_SHA256_URI,
    RSA_SHA384_URI, RSA_SHA512_URI, SHA256_DIGEST_URI, SHA384_DIGEST_URI, SHA512_DIGEST_URI,
};

const XML_NS: &str = "http://www.w3.org/XML/1998/namespace";

pub fn bounded_parsing_options<'a>() -> ParsingOptions<'a> {
    ParsingOptions {
        allow_dtd: false,
        nodes_limit: MAX_XML_NODES,
        entity_resolver: None,
    }
}

/// Parses SAML XML with DTDs disabled, a bounded node count and an iterative element-depth check
/// before any recursive canonicalization can run.
pub fn parse_xml_bounded(xml: &str) -> Result<Document<'_>, XmlSignatureError> {
    let document = Document::parse_with_options(xml, bounded_parsing_options())
        .map_err(|_| XmlSignatureError::Malformed)?;
    ensure_max_element_depth(&document)?;
    Ok(document)
}

pub fn ensure_max_element_depth(document: &Document<'_>) -> Result<(), XmlSignatureError> {
    let Some(root) = document.root().children().find(Node::is_element) else {
        return Err(XmlSignatureError::Malformed);
    };
    let mut stack = vec![(root, 1usize)];
    while let Some((node, depth)) = stack.pop() {
        if depth > MAX_XML_DEPTH {
            return Err(XmlSignatureError::Malformed);
        }
        for child in node.children() {
            if child.is_element() {
                stack.push((child, depth + 1));
            }
        }
    }
    Ok(())
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum XmlSignatureAlgorithm {
    RsaSha256,
    RsaSha384,
    RsaSha512,
    EcdsaSha256,
    EcdsaSha384,
    EcdsaSha512,
}

impl XmlSignatureAlgorithm {
    pub fn from_uri(uri: &str) -> Option<Self> {
        match uri {
            RSA_SHA256_URI => Some(Self::RsaSha256),
            RSA_SHA384_URI => Some(Self::RsaSha384),
            RSA_SHA512_URI => Some(Self::RsaSha512),
            ECDSA_SHA256_URI => Some(Self::EcdsaSha256),
            ECDSA_SHA384_URI => Some(Self::EcdsaSha384),
            ECDSA_SHA512_URI => Some(Self::EcdsaSha512),
            _ => None,
        }
    }

    pub fn uri(self) -> &'static str {
        match self {
            Self::RsaSha256 => RSA_SHA256_URI,
            Self::RsaSha384 => RSA_SHA384_URI,
            Self::RsaSha512 => RSA_SHA512_URI,
            Self::EcdsaSha256 => ECDSA_SHA256_URI,
            Self::EcdsaSha384 => ECDSA_SHA384_URI,
            Self::EcdsaSha512 => ECDSA_SHA512_URI,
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
            Self::Sha256 => crypto::sha256(data).to_vec(),
            Self::Sha384 => crypto::sha384(data).to_vec(),
            Self::Sha512 => crypto::sha512(data).to_vec(),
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
    crypto::rsa_public_key_from_certificate(certificate_der).map_err(|error| error.to_string())
}

fn sign_bytes(
    algorithm: XmlSignatureAlgorithm,
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, String> {
    match signature_digest(algorithm) {
        SignatureDigest::Rsa(digest) => {
            crypto::rsa_sign(digest, private_key, data).map_err(|error| error.to_string())
        }
        SignatureDigest::Ecdsa(_) => Err("ECDSA signing requires an ECDSA private key".to_string()),
    }
}

pub(crate) fn sign_bytes_for(
    algorithm: XmlSignatureAlgorithm,
    private_key: &RsaPrivateKey,
    data: &[u8],
) -> Result<Vec<u8>, String> {
    sign_bytes(algorithm, private_key, data)
}

fn verify_bytes(
    algorithm: XmlSignatureAlgorithm,
    certificate_der: &[u8],
    data: &[u8],
    signature: &[u8],
) -> Result<bool, String> {
    match signature_digest(algorithm) {
        SignatureDigest::Rsa(digest) => {
            let public_key = certificate_public_key(certificate_der)?;
            crypto::rsa_verify(digest, &public_key, data, signature)
                .map_err(|error| error.to_string())
        }
        SignatureDigest::Ecdsa(digest) => {
            crypto::ecdsa_verify_certificate(digest, certificate_der, data, signature)
                .map_err(|error| error.to_string())
        }
    }
}

enum SignatureDigest {
    Rsa(crypto::RsaSignatureDigest),
    Ecdsa(crypto::EcdsaSignatureDigest),
}

fn signature_digest(algorithm: XmlSignatureAlgorithm) -> SignatureDigest {
    match algorithm {
        XmlSignatureAlgorithm::RsaSha256 => {
            SignatureDigest::Rsa(crypto::RsaSignatureDigest::Sha256)
        }
        XmlSignatureAlgorithm::RsaSha384 => {
            SignatureDigest::Rsa(crypto::RsaSignatureDigest::Sha384)
        }
        XmlSignatureAlgorithm::RsaSha512 => {
            SignatureDigest::Rsa(crypto::RsaSignatureDigest::Sha512)
        }
        XmlSignatureAlgorithm::EcdsaSha256 => {
            SignatureDigest::Ecdsa(crypto::EcdsaSignatureDigest::Sha256)
        }
        XmlSignatureAlgorithm::EcdsaSha384 => {
            SignatureDigest::Ecdsa(crypto::EcdsaSignatureDigest::Sha384)
        }
        XmlSignatureAlgorithm::EcdsaSha512 => {
            SignatureDigest::Ecdsa(crypto::EcdsaSignatureDigest::Sha512)
        }
    }
}

pub(crate) fn verify_signature_bytes(
    algorithm: XmlSignatureAlgorithm,
    certificate_der: &[u8],
    data: &[u8],
    signature: &[u8],
) -> Result<bool, String> {
    verify_bytes(algorithm, certificate_der, data, signature)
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

fn element_prefix(node: Node<'_, '_>) -> String {
    let source = &node.document().input_text()[node.range().start..];
    let source = source.strip_prefix('<').unwrap_or(source);
    let end = source
        .find(|character: char| character.is_whitespace() || character == '>' || character == '/')
        .unwrap_or(source.len());
    source[..end]
        .split_once(':')
        .map(|(prefix, _)| prefix.to_string())
        .unwrap_or_default()
}

fn qualified_name(node: Node<'_, '_>) -> String {
    let tag = node.tag_name();
    let prefix = element_prefix(node);
    if prefix.is_empty() {
        return tag.name().to_string();
    }
    format!("{prefix}:{}", tag.name())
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
    inclusive_prefixes: &[String],
    with_comments: bool,
    depth: usize,
    output: &mut String,
) -> Result<(), XmlSignatureError> {
    if depth > MAX_XML_DEPTH {
        return Err(XmlSignatureError::Malformed);
    }
    if let Some(range) = skip
        && node.range() == *range
    {
        return Ok(());
    }
    if !node.is_element() {
        return Ok(());
    }
    let source = node.document().input_text();
    let mut rendered = rendered.clone();
    let mut utilized: BTreeMap<String, String> = BTreeMap::new();
    let name = qualified_name(node);
    let namespace = node.tag_name().namespace().unwrap_or("");
    utilized.insert(element_prefix(node), namespace.to_string());
    let mut attributes: Vec<AttributeValue> = node
        .attributes()
        .map(|attribute| {
            let namespace = attribute.namespace().unwrap_or("");
            let rendered_name = source[attribute.range_qname()].to_string();
            if !namespace.is_empty() && namespace != XML_NS {
                let prefix = rendered_name
                    .split_once(':')
                    .map(|(prefix, _)| prefix.to_string())
                    .unwrap_or_default();
                utilized.insert(prefix, namespace.to_string());
            }
            AttributeValue {
                namespace: namespace.to_string(),
                local_name: attribute.name().to_string(),
                rendered_name,
                value: attribute.value().to_string(),
            }
        })
        .collect();
    for prefix in inclusive_prefixes {
        if prefix == "xml" {
            continue;
        }
        let lookup = if prefix == "#default" {
            None
        } else {
            Some(prefix.as_str())
        };
        if let Some(uri) = node.lookup_namespace_uri(lookup) {
            let key = if prefix == "#default" {
                String::new()
            } else {
                prefix.clone()
            };
            utilized.insert(key, uri.to_string());
        }
    }
    output.push('<');
    output.push_str(&name);
    for (prefix, uri) in &utilized {
        let already_rendered = rendered.get(prefix).map(String::as_str);
        if already_rendered == Some(uri.as_str()) {
            continue;
        }
        if prefix.is_empty() && uri.is_empty() && already_rendered.is_none() {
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
            write_canonical(
                child,
                &rendered,
                skip,
                inclusive_prefixes,
                with_comments,
                depth + 1,
                output,
            )?;
        } else if child.is_text() {
            escape_text(child.text().unwrap_or_default(), output);
        } else if child.is_comment() {
            if with_comments {
                output.push_str("<!--");
                output.push_str(child.text().unwrap_or_default());
                output.push_str("-->");
            }
        } else if let Some(pi) = child.pi() {
            output.push_str("<?");
            output.push_str(pi.target);
            if let Some(value) = pi.value.filter(|value| !value.is_empty()) {
                output.push(' ');
                output.push_str(value);
            }
            output.push_str("?>");
        }
    }
    output.push_str("</");
    output.push_str(&name);
    output.push('>');
    Ok(())
}

pub fn exclusive_c14n(
    node: Node<'_, '_>,
    skip: Option<&Range<usize>>,
) -> Result<String, XmlSignatureError> {
    exclusive_c14n_with_prefixes(node, skip, &[], false)
}

pub(crate) fn exclusive_c14n_with_prefixes(
    node: Node<'_, '_>,
    skip: Option<&Range<usize>>,
    inclusive_prefixes: &[String],
    with_comments: bool,
) -> Result<String, XmlSignatureError> {
    let mut output = String::new();
    write_canonical(
        node,
        &BTreeMap::new(),
        skip,
        inclusive_prefixes,
        with_comments,
        1,
        &mut output,
    )?;
    Ok(output)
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
    let Ok(document) = parse_xml_bounded(xml) else {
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
    let document = parse_xml_bounded(xml).map_err(|_| "invalid XML document".to_string())?;
    let root = document.root_element();
    let canonical = exclusive_c14n(root, None).map_err(|_| "invalid XML depth".to_string())?;
    let digest = STANDARD.encode(crypto::sha256(canonical.as_bytes()));
    let signed_info = format!(
        "<ds:SignedInfo xmlns:ds=\"{DSIG_NS}\"><ds:CanonicalizationMethod Algorithm=\"{EXC_C14N_URI}\"></ds:CanonicalizationMethod><ds:SignatureMethod Algorithm=\"{RSA_SHA256_URI}\"></ds:SignatureMethod><ds:Reference URI=\"#{id}\"><ds:Transforms><ds:Transform Algorithm=\"{ENVELOPED_SIGNATURE_URI}\"></ds:Transform><ds:Transform Algorithm=\"{EXC_C14N_URI}\"></ds:Transform></ds:Transforms><ds:DigestMethod Algorithm=\"{SHA256_DIGEST_URI}\"></ds:DigestMethod><ds:DigestValue>{digest}</ds:DigestValue></ds:Reference></ds:SignedInfo>",
        id = escape_attribute_value(id),
    );
    let signature = sign_bytes(
        XmlSignatureAlgorithm::RsaSha256,
        private_key,
        signed_info.as_bytes(),
    )?;
    let signature_xml = format!(
        "<ds:Signature xmlns:ds=\"{DSIG_NS}\">{signed_info}<ds:SignatureValue>{}</ds:SignatureValue><ds:KeyInfo><ds:X509Data><ds:X509Certificate>{}</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature>",
        STANDARD.encode(signature),
        STANDARD.encode(certificate_der),
    );
    Ok(insert_after_opening_or_issuer(xml, root, &signature_xml))
}

pub fn validate_xml_signature(xml: &str, certificate_der: &[u8]) -> Result<(), XmlSignatureError> {
    let document = parse_xml_bounded(xml)?;
    let root = document.root_element();
    let signature = direct_child(root, DSIG_NS, "Signature").ok_or(XmlSignatureError::Missing)?;
    validate_signature_node(&document, signature, certificate_der)
}

pub fn validate_xml_signature_for_element(
    xml: &str,
    element_id: &str,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let document = parse_xml_bounded(xml)?;
    let element = find_element_by_id(&document, element_id).ok_or(XmlSignatureError::Malformed)?;
    let signature =
        direct_child(element, DSIG_NS, "Signature").ok_or(XmlSignatureError::Missing)?;
    validate_signature_node(&document, signature, certificate_der)
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum ExclusiveCanonicalization {
    WithoutComments,
    WithComments,
}

impl ExclusiveCanonicalization {
    fn from_uri(uri: &str) -> Option<Self> {
        match uri {
            EXC_C14N_URI => Some(Self::WithoutComments),
            EXC_C14N_WITH_COMMENTS_URI => Some(Self::WithComments),
            _ => None,
        }
    }

    fn includes_comments(self) -> bool {
        self == Self::WithComments
    }
}

fn validate_signature_node(
    document: &Document<'_>,
    signature: Node<'_, '_>,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let signed_info =
        direct_child(signature, DSIG_NS, "SignedInfo").ok_or(XmlSignatureError::Malformed)?;
    let canonicalization_method = direct_child(signed_info, DSIG_NS, "CanonicalizationMethod")
        .ok_or(XmlSignatureError::Malformed)?;
    let signed_info_canonicalization = canonicalization_method
        .attribute("Algorithm")
        .and_then(ExclusiveCanonicalization::from_uri)
        .ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let signed_info_prefixes = inclusive_namespace_prefixes(canonicalization_method);
    let signature_method = direct_child(signed_info, DSIG_NS, "SignatureMethod")
        .and_then(|node| node.attribute("Algorithm"))
        .ok_or(XmlSignatureError::Malformed)?;
    let algorithm = XmlSignatureAlgorithm::from_uri(signature_method)
        .ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let canonical_signed_info = exclusive_c14n_with_prefixes(
        signed_info,
        None,
        &signed_info_prefixes,
        signed_info_canonicalization.includes_comments(),
    )
    .map_err(|_| XmlSignatureError::Malformed)?;
    let signature_value = direct_child(signature, DSIG_NS, "SignatureValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let signature_bytes = STANDARD
        .decode(signature_value.trim())
        .map_err(|_| XmlSignatureError::Malformed)?;
    let valid = verify_bytes(
        algorithm,
        certificate_der,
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
    let mut matching_ids = document
        .descendants()
        .filter(|node| node.is_element() && node.attribute("ID") == Some(uri));
    let referenced = matching_ids.next().ok_or(XmlSignatureError::Malformed)?;
    if matching_ids.next().is_some() {
        return Err(XmlSignatureError::Malformed);
    }
    let signed_element = signature
        .parent()
        .filter(|node| node.is_element())
        .ok_or(XmlSignatureError::Malformed)?;
    if referenced != signed_element {
        return Err(XmlSignatureError::Malformed);
    }
    let transforms =
        direct_child(reference, DSIG_NS, "Transforms").ok_or(XmlSignatureError::Malformed)?;
    let transform_nodes: Vec<_> = transforms
        .children()
        .filter(|node| node.is_element())
        .collect();
    if transform_nodes.is_empty() || transform_nodes.len() > 2 {
        return Err(XmlSignatureError::AlgorithmInvalid);
    }
    let mut enveloped = false;
    let mut reference_canonicalization = None;
    for transform in transform_nodes {
        if transform.tag_name().namespace() != Some(DSIG_NS)
            || transform.tag_name().name() != "Transform"
        {
            return Err(XmlSignatureError::AlgorithmInvalid);
        }
        let algorithm = transform
            .attribute("Algorithm")
            .ok_or(XmlSignatureError::AlgorithmInvalid)?;
        if algorithm == ENVELOPED_SIGNATURE_URI {
            if enveloped {
                return Err(XmlSignatureError::AlgorithmInvalid);
            }
            enveloped = true;
            continue;
        }
        let canonicalization = ExclusiveCanonicalization::from_uri(algorithm)
            .ok_or(XmlSignatureError::AlgorithmInvalid)?;
        if reference_canonicalization.is_some() {
            return Err(XmlSignatureError::AlgorithmInvalid);
        }
        reference_canonicalization = Some((canonicalization, transform));
    }
    if !enveloped {
        return Err(XmlSignatureError::AlgorithmInvalid);
    }
    let (reference_canonicalization, transform) =
        reference_canonicalization.ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let reference_prefixes = inclusive_namespace_prefixes(transform);
    let digest_method = direct_child(reference, DSIG_NS, "DigestMethod")
        .and_then(|node| node.attribute("Algorithm"))
        .ok_or(XmlSignatureError::Malformed)?;
    let digest_algorithm =
        DigestAlgorithm::from_uri(digest_method).ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let signature_range = signature.range();
    let canonical_referenced = exclusive_c14n_with_prefixes(
        referenced,
        Some(&signature_range),
        &reference_prefixes,
        reference_canonicalization.includes_comments(),
    )
    .map_err(|_| XmlSignatureError::Malformed)?;
    let computed = digest_algorithm.digest(canonical_referenced.as_bytes());
    let digest_value = direct_child(reference, DSIG_NS, "DigestValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let declared = STANDARD
        .decode(digest_value.trim())
        .map_err(|_| XmlSignatureError::Malformed)?;
    if !crypto::constant_time_equals(&computed, &declared) {
        return Err(XmlSignatureError::SignatureInvalid);
    }
    Ok(())
}

fn inclusive_namespace_prefixes(node: Node<'_, '_>) -> Vec<String> {
    node.children()
        .find(|child| {
            child.is_element()
                && child.tag_name().namespace() == Some(EXC_C14N_URI)
                && child.tag_name().name() == "InclusiveNamespaces"
        })
        .and_then(|child| child.attribute("PrefixList"))
        .map(|list| list.split_whitespace().map(str::to_string).collect())
        .unwrap_or_default()
}
