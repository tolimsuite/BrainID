use std::collections::BTreeMap;
use std::ops::Range;

use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use roxmltree::{Document, Node, ParsingOptions};
use sha2::{Digest, Sha256, Sha384, Sha512};

use crate::crypto::constant_time_equals;
use crate::crypto::keys::{RsaDigest, certificate_public_key, verify_rsa_signature};

pub(crate) const MAX_XML_DEPTH: usize = 64;
pub(crate) const MAX_XML_NODES: u32 = 20_000;

pub(crate) const DSIG_NS: &str = "http://www.w3.org/2000/09/xmldsig#";
const XML_NS: &str = "http://www.w3.org/XML/1998/namespace";
const RSA_SHA256_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
const RSA_SHA384_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha384";
const RSA_SHA512_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha512";
const SHA256_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmlenc#sha256";
const SHA384_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmldsig-more#sha384";
const SHA512_DIGEST_URI: &str = "http://www.w3.org/2001/04/xmlenc#sha512";
const EXC_C14N_URI: &str = "http://www.w3.org/2001/10/xml-exc-c14n#";
const EXC_C14N_WITH_COMMENTS_URI: &str = "http://www.w3.org/2001/10/xml-exc-c14n#WithComments";
const ENVELOPED_SIGNATURE_URI: &str = "http://www.w3.org/2000/09/xmldsig#enveloped-signature";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum XmlSignatureError {
    Missing,
    Malformed,
    AlgorithmInvalid,
    SignatureInvalid,
    TooComplex,
}

/// Parse untrusted XML with DTD disabled, a node limit and an iterative depth limit.
pub(crate) fn parse_xml_document(xml: &str) -> Result<Document<'_>, XmlSignatureError> {
    let options = ParsingOptions {
        allow_dtd: false,
        nodes_limit: MAX_XML_NODES,
        ..Default::default()
    };
    let document =
        Document::parse_with_options(xml, options).map_err(|_| XmlSignatureError::Malformed)?;
    ensure_xml_depth(&document)?;
    Ok(document)
}

fn ensure_xml_depth(document: &Document<'_>) -> Result<(), XmlSignatureError> {
    let mut stack: Vec<(Node<'_, '_>, usize)> = vec![(document.root(), 0)];
    while let Some((node, depth)) = stack.pop() {
        if depth > MAX_XML_DEPTH {
            return Err(XmlSignatureError::TooComplex);
        }
        for child in node.children().filter(|child| child.is_element()) {
            stack.push((child, depth + 1));
        }
    }
    Ok(())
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

fn algorithm_from_uri(uri: &str) -> Option<RsaDigest> {
    match uri {
        RSA_SHA256_URI => Some(RsaDigest::Sha256),
        RSA_SHA384_URI => Some(RsaDigest::Sha384),
        RSA_SHA512_URI => Some(RsaDigest::Sha512),
        _ => None,
    }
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
        return Err(XmlSignatureError::TooComplex);
    }
    if let Some(range) = skip {
        if node.range() == *range {
            return Ok(());
        }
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

fn exclusive_c14n_with_prefixes(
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
        0,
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

fn ensure_unique_ids(document: &Document<'_>) -> Result<(), XmlSignatureError> {
    let mut seen: BTreeMap<&str, ()> = BTreeMap::new();
    for node in document.descendants().filter(|node| node.is_element()) {
        if let Some(id) = node.attribute("ID") {
            if id.is_empty() {
                continue;
            }
            if seen.insert(id, ()).is_some() {
                return Err(XmlSignatureError::Malformed);
            }
        }
    }
    Ok(())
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

/// Validate a signature that is a direct child of the document root element and signs that root.
pub(crate) fn validate_xml_signature(
    xml: &str,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let document = parse_xml_document(xml)?;
    validate_document_signature(&document, None, certificate_der)
}

/// Validate a signature that is a direct child of the element with the given ID
/// (or of the document root when `element_id` is `None`), signing that element.
pub(crate) fn validate_xml_signature_for_element(
    xml: &str,
    element_id: &str,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    let document = parse_xml_document(xml)?;
    validate_document_signature(&document, Some(element_id), certificate_der)
}

fn validate_document_signature(
    document: &Document<'_>,
    element_id: Option<&str>,
    certificate_der: &[u8],
) -> Result<(), XmlSignatureError> {
    ensure_unique_ids(document)?;
    let target = match element_id {
        Some(id) => {
            let mut matches = document
                .descendants()
                .filter(|node| node.is_element() && node.attribute("ID") == Some(id));
            let found = matches.next().ok_or(XmlSignatureError::Malformed)?;
            if matches.next().is_some() {
                return Err(XmlSignatureError::Malformed);
            }
            found
        }
        None => document.root_element(),
    };
    let signatures: Vec<_> = target
        .children()
        .filter(|child| {
            child.is_element()
                && child.tag_name().namespace() == Some(DSIG_NS)
                && child.tag_name().name() == "Signature"
        })
        .collect();
    match signatures.len() {
        0 => Err(XmlSignatureError::Missing),
        1 => validate_signature_node(document, signatures[0], target, certificate_der),
        _ => Err(XmlSignatureError::Malformed),
    }
}

fn validate_signature_node(
    document: &Document<'_>,
    signature: Node<'_, '_>,
    signed_element: Node<'_, '_>,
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
    let algorithm =
        algorithm_from_uri(signature_method).ok_or(XmlSignatureError::AlgorithmInvalid)?;
    let canonical_signed_info = exclusive_c14n_with_prefixes(
        signed_info,
        None,
        &signed_info_prefixes,
        signed_info_canonicalization.includes_comments(),
    )?;
    let signature_value = direct_child(signature, DSIG_NS, "SignatureValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let signature_bytes = STANDARD
        .decode(signature_value.split_whitespace().collect::<String>())
        .map_err(|_| XmlSignatureError::Malformed)?;
    let public_key =
        certificate_public_key(certificate_der).map_err(|_| XmlSignatureError::SignatureInvalid)?;
    let valid = verify_rsa_signature(
        algorithm,
        &public_key,
        canonical_signed_info.as_bytes(),
        &signature_bytes,
    );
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
        .ok_or(XmlSignatureError::Malformed)?;
    let referenced = if uri.is_empty() {
        signed_element
    } else if let Some(id) = uri.strip_prefix('#') {
        let mut matches = document
            .descendants()
            .filter(|node| node.is_element() && node.attribute("ID") == Some(id));
        let found = matches.next().ok_or(XmlSignatureError::Malformed)?;
        if matches.next().is_some() {
            return Err(XmlSignatureError::Malformed);
        }
        if found != signed_element {
            return Err(XmlSignatureError::Malformed);
        }
        found
    } else {
        return Err(XmlSignatureError::Malformed);
    };
    if signed_element.children().filter(|child| {
        child.is_element()
            && child.tag_name().namespace() == Some(DSIG_NS)
            && child.tag_name().name() == "Signature"
    }).count() != 1
    {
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
    )?;
    let computed = digest_algorithm.digest(canonical_referenced.as_bytes());
    let digest_value = direct_child(reference, DSIG_NS, "DigestValue")
        .and_then(|node| node.text())
        .ok_or(XmlSignatureError::Malformed)?;
    let declared = STANDARD
        .decode(digest_value.split_whitespace().collect::<String>())
        .map_err(|_| XmlSignatureError::Malformed)?;
    if !constant_time_equals(&computed, &declared) {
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
