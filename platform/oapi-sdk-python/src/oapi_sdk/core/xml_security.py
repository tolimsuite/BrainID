"""Exclusive XML canonicalization and enveloped XML DSig verification (stdlib only)."""

from __future__ import annotations

import base64
import hashlib
import hmac
from typing import Any, Dict, List, Optional, Sequence, Tuple
from xml.dom import Node, minidom

from .rsa import (
    DerError,
    RsaPrivateKey,
    parse_x509_certificate_der,
    rsa_sign_pkcs1v15,
    rsa_verify_pkcs1v15,
)

DSIG_NS = "http://www.w3.org/2000/09/xmldsig#"
XENC_NS = "http://www.w3.org/2001/04/xmlenc#"
XML_NS = "http://www.w3.org/XML/1998/namespace"
XMLNS_NS = "http://www.w3.org/2000/xmlns/"

EXC_C14N_URI = "http://www.w3.org/2001/10/xml-exc-c14n#"
EXC_C14N_WITH_COMMENTS_URI = "http://www.w3.org/2001/10/xml-exc-c14n#WithComments"
ENVELOPED_SIGNATURE_URI = "http://www.w3.org/2000/09/xmldsig#enveloped-signature"

RSA_SHA256_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"
RSA_SHA384_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha384"
RSA_SHA512_URI = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha512"

SHA256_DIGEST_URI = "http://www.w3.org/2001/04/xmlenc#sha256"
SHA384_DIGEST_URI = "http://www.w3.org/2001/04/xmldsig-more#sha384"
SHA512_DIGEST_URI = "http://www.w3.org/2001/04/xmlenc#sha512"

_SIGNATURE_HASHES = {
    RSA_SHA256_URI: "sha256",
    RSA_SHA384_URI: "sha384",
    RSA_SHA512_URI: "sha512",
}
_DIGEST_HASHES = {
    SHA256_DIGEST_URI: "sha256",
    SHA384_DIGEST_URI: "sha384",
    SHA512_DIGEST_URI: "sha512",
}


class XmlSignatureError(Exception):
    """XML signature validation failure with a machine-readable kind."""

    MISSING = "missing"
    MALFORMED = "malformed"
    ALGORITHM_INVALID = "algorithm_invalid"
    SIGNATURE_INVALID = "signature_invalid"

    def __init__(self, kind: str) -> None:
        self.kind = kind
        super().__init__(kind)


def escape_text(value: str, output: List[str]) -> None:
    for character in value:
        if character == "&":
            output.append("&amp;")
        elif character == "<":
            output.append("&lt;")
        elif character == ">":
            output.append("&gt;")
        elif character == "\r":
            output.append("&#xD;")
        else:
            output.append(character)


def escape_attribute(value: str, output: List[str]) -> None:
    for character in value:
        if character == "&":
            output.append("&amp;")
        elif character == "<":
            output.append("&lt;")
        elif character == '"':
            output.append("&quot;")
        elif character == "\t":
            output.append("&#x9;")
        elif character == "\n":
            output.append("&#xA;")
        elif character == "\r":
            output.append("&#xD;")
        else:
            output.append(character)


def escape_text_value(value: str) -> str:
    out: List[str] = []
    escape_text(value, out)
    return "".join(out)


def escape_attribute_value(value: str) -> str:
    out: List[str] = []
    escape_attribute(value, out)
    return "".join(out)


def _local_name(node: Any) -> str:
    local = getattr(node, "localName", None)
    if local:
        return local
    tag = getattr(node, "tagName", "") or ""
    return tag.split(":", 1)[-1]


def _namespace(node: Any) -> str:
    return getattr(node, "namespaceURI", None) or ""


def _element_prefix(node: Any) -> str:
    prefix = getattr(node, "prefix", None)
    if prefix:
        return prefix
    tag = getattr(node, "tagName", "") or ""
    if ":" in tag:
        return tag.split(":", 1)[0]
    return ""


def _is_element(node: Any) -> bool:
    return node is not None and node.nodeType == Node.ELEMENT_NODE


def child_elements(node: Any) -> List[Any]:
    return [child for child in node.childNodes if child.nodeType == Node.ELEMENT_NODE]


def direct_child(node: Any, namespace: str, local_name: str) -> Optional[Any]:
    for child in node.childNodes:
        if (
            child.nodeType == Node.ELEMENT_NODE
            and _local_name(child) == local_name
            and _namespace(child) == namespace
        ):
            return child
    return None


def direct_children(node: Any, namespace: str, local_name: str) -> List[Any]:
    return [
        child
        for child in node.childNodes
        if child.nodeType == Node.ELEMENT_NODE
        and _local_name(child) == local_name
        and _namespace(child) == namespace
    ]


def element_text(node: Any) -> str:
    """Concatenate direct text/CDATA children of an element (no trimming)."""
    parts: List[str] = []
    for child in node.childNodes:
        if child.nodeType in (Node.TEXT_NODE, Node.CDATA_SECTION_NODE):
            parts.append(child.data or "")
    return "".join(parts)


def _get_attribute(node: Any, name: str) -> Optional[str]:
    for attr in node.attributes.values():
        if attr.name == name:
            return attr.value
    return None


def _is_namespace_declaration(attr: Any) -> bool:
    if getattr(attr, "namespaceURI", None) == XMLNS_NS:
        return True
    return attr.name == "xmlns" or attr.name.startswith("xmlns:")


def _lookup_namespace(node: Any, prefix: Optional[str]) -> Optional[str]:
    current = node
    target = "xmlns" if not prefix else f"xmlns:{prefix}"
    while current is not None and current.nodeType == Node.ELEMENT_NODE:
        for attr in current.attributes.values():
            if attr.name == target:
                return attr.value
        current = current.parentNode
    return None


MAX_XML_DEPTH = 64
MAX_XML_NODES = 20000


def _contains_unsafe_xml_declaration(data: bytes) -> bool:
    """Reject DOCTYPE/ENTITY declarations before handing input to expat."""
    candidates = [data]
    if data.startswith(b"\xff\xfe") or data.startswith(b"\xfe\xff"):
        try:
            candidates.append(data.decode("utf-16").encode("ascii", "ignore"))
        except (UnicodeDecodeError, UnicodeError):
            return True
    elif data.startswith(b"\xef\xbb\xbf"):
        candidates.append(data[3:])
    for candidate in candidates:
        lowered = candidate.lower()
        if b"<!doctype" in lowered or b"<!entity" in lowered:
            return True
    return False


def _check_xml_limits(document: Any) -> None:
    root = document.documentElement
    if root is None or root.nodeType != Node.ELEMENT_NODE:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    count = 0
    stack = [(root, 1)]
    while stack:
        node, depth = stack.pop()
        if depth > MAX_XML_DEPTH:
            raise XmlSignatureError(XmlSignatureError.MALFORMED)
        count += 1
        if count > MAX_XML_NODES:
            raise XmlSignatureError(XmlSignatureError.MALFORMED)
        for child in node.childNodes:
            if child.nodeType == Node.ELEMENT_NODE:
                stack.append((child, depth + 1))


def parse_xml(xml: str) -> Any:
    if isinstance(xml, bytes):
        data = xml
    elif isinstance(xml, str):
        data = xml.encode("utf-8")
    else:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    if _contains_unsafe_xml_declaration(data):
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    try:
        document = minidom.parseString(data)
    except Exception:
        raise XmlSignatureError(XmlSignatureError.MALFORMED) from None
    _check_xml_limits(document)
    return document


def _write_canonical(
    node: Any,
    rendered: Dict[str, str],
    skip_node: Optional[Any],
    inclusive_prefixes: Sequence[str],
    with_comments: bool,
    output: List[str],
    depth: int = 0,
) -> None:
    if depth > MAX_XML_DEPTH:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    if skip_node is not None and node is skip_node:
        return
    if node.nodeType != Node.ELEMENT_NODE:
        return
    source_name = node.tagName
    prefix = _element_prefix(node)
    namespace = _namespace(node)
    rendered = dict(rendered)
    utilized: Dict[str, str] = {prefix: namespace}

    attributes = []
    for attr in node.attributes.values():
        if _is_namespace_declaration(attr):
            continue
        attr_namespace = attr.namespaceURI or ""
        rendered_name = attr.name
        if attr_namespace and attr_namespace != XML_NS:
            if getattr(attr, "prefix", None):
                attr_prefix = attr.prefix
            elif ":" in rendered_name:
                attr_prefix = rendered_name.split(":", 1)[0]
            else:
                attr_prefix = ""
            utilized[attr_prefix] = attr_namespace
        local_name = getattr(attr, "localName", None) or (
            rendered_name.split(":", 1)[-1] if ":" in rendered_name else rendered_name
        )
        attributes.append(
            (attr_namespace, local_name, rendered_name, attr.value or "")
        )

    for inclusive_prefix in inclusive_prefixes:
        if inclusive_prefix == "xml":
            continue
        lookup = None if inclusive_prefix == "#default" else inclusive_prefix
        uri = _lookup_namespace(node, lookup)
        if uri is not None:
            key = "" if inclusive_prefix == "#default" else inclusive_prefix
            utilized[key] = uri

    output.append("<")
    output.append(source_name)
    for ns_prefix, uri in sorted(utilized.items(), key=lambda item: item[0]):
        already_rendered = rendered.get(ns_prefix)
        if already_rendered == uri:
            continue
        if ns_prefix == "" and uri == "" and already_rendered is None:
            continue
        if ns_prefix == "":
            output.append(' xmlns="')
        else:
            output.append(" xmlns:")
            output.append(ns_prefix)
            output.append('="')
        escape_attribute(uri, output)
        output.append('"')
        rendered[ns_prefix] = uri

    attributes.sort(key=lambda item: (item[0], item[1]))
    for _ns, _local, rendered_name, value in attributes:
        output.append(" ")
        output.append(rendered_name)
        output.append('="')
        escape_attribute(value, output)
        output.append('"')
    output.append(">")

    for child in node.childNodes:
        if child.nodeType == Node.ELEMENT_NODE:
            _write_canonical(
                child,
                rendered,
                skip_node,
                inclusive_prefixes,
                with_comments,
                output,
                depth + 1,
            )
        elif child.nodeType in (Node.TEXT_NODE, Node.CDATA_SECTION_NODE):
            escape_text(child.data or "", output)
        elif child.nodeType == Node.COMMENT_NODE:
            if with_comments:
                output.append("<!--")
                output.append(child.data or "")
                output.append("-->")
        elif child.nodeType == Node.PROCESSING_INSTRUCTION_NODE:
            output.append("<?")
            output.append(child.target or "")
            data = getattr(child, "data", None)
            if data:
                output.append(" ")
                output.append(data)
            output.append("?>")
    output.append("</")
    output.append(source_name)
    output.append(">")


def exclusive_c14n(
    node: Any,
    skip_node: Optional[Any] = None,
    inclusive_prefixes: Sequence[str] = (),
    with_comments: bool = False,
) -> str:
    output: List[str] = []
    _write_canonical(
        node,
        {},
        skip_node,
        inclusive_prefixes,
        with_comments,
        output,
    )
    return "".join(output)


def _inclusive_namespace_prefixes(node: Any) -> List[str]:
    for child in node.childNodes:
        if (
            child.nodeType == Node.ELEMENT_NODE
            and _namespace(child) == EXC_C14N_URI
            and _local_name(child) == "InclusiveNamespaces"
        ):
            prefix_list = _get_attribute(child, "PrefixList")
            if prefix_list:
                return prefix_list.split()
            return []
    return []


def _find_elements_by_id(document: Any, element_id: str) -> List[Any]:
    matches = []
    for node in document.getElementsByTagName("*"):
        if _get_attribute(node, "ID") == element_id:
            matches.append(node)
    return matches


def has_xml_signature(xml: str) -> bool:
    try:
        document = parse_xml(xml)
    except XmlSignatureError:
        return False
    root = document.documentElement
    return direct_child(root, DSIG_NS, "Signature") is not None


def _validate_signature_node(document: Any, signature: Any, certificate_der: bytes) -> None:
    signed_info = direct_child(signature, DSIG_NS, "SignedInfo")
    if signed_info is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    canonicalization_method = direct_child(signed_info, DSIG_NS, "CanonicalizationMethod")
    if canonicalization_method is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    c14n_alg = _get_attribute(canonicalization_method, "Algorithm")
    if c14n_alg == EXC_C14N_URI:
        signed_info_with_comments = False
    elif c14n_alg == EXC_C14N_WITH_COMMENTS_URI:
        signed_info_with_comments = True
    else:
        raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
    signed_info_prefixes = _inclusive_namespace_prefixes(canonicalization_method)

    signature_method = direct_child(signed_info, DSIG_NS, "SignatureMethod")
    if signature_method is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    signature_alg = _get_attribute(signature_method, "Algorithm")
    signature_hash = _SIGNATURE_HASHES.get(signature_alg or "")
    if signature_hash is None:
        raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)

    canonical_signed_info = exclusive_c14n(
        signed_info,
        skip_node=None,
        inclusive_prefixes=signed_info_prefixes,
        with_comments=signed_info_with_comments,
    )
    signature_value_node = direct_child(signature, DSIG_NS, "SignatureValue")
    if signature_value_node is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    signature_text = element_text(signature_value_node).strip()
    try:
        signature_bytes = base64.b64decode(
            "".join(signature_text.split()).encode("ascii"), validate=True
        )
    except Exception:
        raise XmlSignatureError(XmlSignatureError.MALFORMED) from None

    try:
        public_key = parse_x509_certificate_der(certificate_der)
    except (DerError, ValueError):
        raise XmlSignatureError(XmlSignatureError.SIGNATURE_INVALID) from None
    if not rsa_verify_pkcs1v15(
        public_key,
        signature_hash,
        canonical_signed_info.encode("utf-8"),
        signature_bytes,
    ):
        raise XmlSignatureError(XmlSignatureError.SIGNATURE_INVALID)

    references = direct_children(signed_info, DSIG_NS, "Reference")
    if len(references) != 1:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    reference = references[0]
    uri = _get_attribute(reference, "URI")
    if uri is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    signature_parent = signature.parentNode
    if not _is_element(signature_parent):
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    if uri == "":
        referenced = signature_parent
    elif uri.startswith("#"):
        referenced_id = uri[1:]
        matches = _find_elements_by_id(document, referenced_id)
        if not matches:
            raise XmlSignatureError(XmlSignatureError.MALFORMED)
        if len(matches) != 1:
            raise XmlSignatureError(XmlSignatureError.MALFORMED)
        referenced = matches[0]
        if referenced is not signature_parent:
            raise XmlSignatureError(XmlSignatureError.MALFORMED)
    else:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)

    transforms = direct_child(reference, DSIG_NS, "Transforms")
    if transforms is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    transform_nodes = child_elements(transforms)
    if not transform_nodes or len(transform_nodes) > 2:
        raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
    enveloped = False
    reference_c14n = None
    reference_transform = None
    for transform in transform_nodes:
        if _namespace(transform) != DSIG_NS or _local_name(transform) != "Transform":
            raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
        algorithm = _get_attribute(transform, "Algorithm")
        if algorithm == ENVELOPED_SIGNATURE_URI:
            if enveloped:
                raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
            enveloped = True
            continue
        if algorithm == EXC_C14N_URI:
            mode = False
        elif algorithm == EXC_C14N_WITH_COMMENTS_URI:
            mode = True
        else:
            raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
        if reference_c14n is not None:
            raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
        reference_c14n = mode
        reference_transform = transform
    if not enveloped or reference_c14n is None or reference_transform is None:
        raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
    reference_prefixes = _inclusive_namespace_prefixes(reference_transform)

    digest_method = direct_child(reference, DSIG_NS, "DigestMethod")
    if digest_method is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    digest_alg = _get_attribute(digest_method, "Algorithm")
    digest_hash = _DIGEST_HASHES.get(digest_alg or "")
    if digest_hash is None:
        raise XmlSignatureError(XmlSignatureError.ALGORITHM_INVALID)
    digest_value_node = direct_child(reference, DSIG_NS, "DigestValue")
    if digest_value_node is None:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    digest_text = element_text(digest_value_node).strip()
    try:
        declared_digest = base64.b64decode(
            "".join(digest_text.split()).encode("ascii"), validate=True
        )
    except Exception:
        raise XmlSignatureError(XmlSignatureError.MALFORMED) from None

    canonical_referenced = exclusive_c14n(
        referenced,
        skip_node=signature,
        inclusive_prefixes=reference_prefixes,
        with_comments=reference_c14n,
    )
    computed_digest = hashlib.new(
        digest_hash, canonical_referenced.encode("utf-8")
    ).digest()
    if not hmac.compare_digest(computed_digest, declared_digest):
        raise XmlSignatureError(XmlSignatureError.SIGNATURE_INVALID)


def validate_xml_signature(xml: str, certificate_der: bytes) -> None:
    """Validate a signature that is a direct child of the XML root element."""
    document = parse_xml(xml)
    root = document.documentElement
    signatures = direct_children(root, DSIG_NS, "Signature")
    if not signatures:
        raise XmlSignatureError(XmlSignatureError.MISSING)
    if len(signatures) > 1:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    if not isinstance(certificate_der, (bytes, bytearray)):
        raise XmlSignatureError(XmlSignatureError.SIGNATURE_INVALID)
    _validate_signature_node(document, signatures[0], bytes(certificate_der))


def validate_xml_signature_for_element(
    xml: str, element_id: str, certificate_der: bytes
) -> None:
    """Validate a signature that is a direct child of the element carrying element_id."""
    document = parse_xml(xml)
    matches = _find_elements_by_id(document, element_id)
    if len(matches) != 1:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    element = matches[0]
    signatures = direct_children(element, DSIG_NS, "Signature")
    if not signatures:
        raise XmlSignatureError(XmlSignatureError.MISSING)
    if len(signatures) > 1:
        raise XmlSignatureError(XmlSignatureError.MALFORMED)
    if not isinstance(certificate_der, (bytes, bytearray)):
        raise XmlSignatureError(XmlSignatureError.SIGNATURE_INVALID)
    _validate_signature_node(document, signatures[0], bytes(certificate_der))


def validate_signature_element(document: Any, signature: Any, certificate_der: bytes) -> None:
    """Validate a known Signature element within an already parsed document."""
    _validate_signature_node(document, signature, bytes(certificate_der))


def sign_enveloped(
    xml: str,
    element_id: str,
    certificate_der: bytes,
    private_key: RsaPrivateKey,
    *,
    algorithm: str = "sha256",
) -> str:
    """Sign the root element with an enveloped signature (used by tests and helpers)."""
    document = parse_xml(xml)
    root = document.documentElement
    canonical = exclusive_c14n(root, skip_node=None)
    digest = base64.b64encode(hashlib.new(algorithm, canonical.encode("utf-8")).digest()).decode(
        "ascii"
    )
    hash_uri = {
        "sha256": SHA256_DIGEST_URI,
        "sha384": SHA384_DIGEST_URI,
        "sha512": SHA512_DIGEST_URI,
    }.get(algorithm)
    sig_uri = {
        "sha256": RSA_SHA256_URI,
        "sha384": RSA_SHA384_URI,
        "sha512": RSA_SHA512_URI,
    }.get(algorithm)
    if hash_uri is None or sig_uri is None:
        raise ValueError("unsupported signature algorithm")
    signed_info = (
        f'<ds:SignedInfo xmlns:ds="{DSIG_NS}">'
        f'<ds:CanonicalizationMethod Algorithm="{EXC_C14N_URI}"></ds:CanonicalizationMethod>'
        f'<ds:SignatureMethod Algorithm="{sig_uri}"></ds:SignatureMethod>'
        f'<ds:Reference URI="#{escape_attribute_value(element_id)}">'
        f"<ds:Transforms>"
        f'<ds:Transform Algorithm="{ENVELOPED_SIGNATURE_URI}"></ds:Transform>'
        f'<ds:Transform Algorithm="{EXC_C14N_URI}"></ds:Transform>'
        f"</ds:Transforms>"
        f'<ds:DigestMethod Algorithm="{hash_uri}"></ds:DigestMethod>'
        f"<ds:DigestValue>{digest}</ds:DigestValue>"
        f"</ds:Reference></ds:SignedInfo>"
    )
    signature = rsa_sign_pkcs1v15(private_key, algorithm, signed_info.encode("utf-8"))
    signature_b64 = base64.b64encode(signature).decode("ascii")
    cert_b64 = base64.b64encode(certificate_der).decode("ascii")
    signature_xml = (
        f'<ds:Signature xmlns:ds="{DSIG_NS}">{signed_info}'
        f"<ds:SignatureValue>{signature_b64}</ds:SignatureValue>"
        f"<ds:KeyInfo><ds:X509Data><ds:X509Certificate>{cert_b64}</ds:X509Certificate>"
        f"</ds:X509Data></ds:KeyInfo></ds:Signature>"
    )
    # Insert immediately after the opening tag of the root element.
    start = _find_root_start(xml)
    insert_at = _opening_tag_end(xml, start)
    return xml[:insert_at] + signature_xml + xml[insert_at:]


def _find_root_start(xml: str) -> int:
    index = xml.find("?>")
    if index != -1:
        index = xml.find("<", index + 2)
    else:
        index = xml.find("<")
    return index if index >= 0 else 0


def _opening_tag_end(xml: str, start: int) -> int:
    quote = None
    for offset in range(start, len(xml)):
        char = xml[offset]
        if quote is not None:
            if char == quote:
                quote = None
        elif char in ("'", '"'):
            quote = char
        elif char == ">":
            return offset + 1
    return start


def _find_issuer_end(xml: str, start: int) -> Optional[int]:
    # Simple search for the first closing tag after root opening; callers use
    # formats produced by BrainID where Issuer immediately follows the root start.
    opening_end = _opening_tag_end(xml, start)
    issuer_start = xml.find("<saml2:Issuer", opening_end)
    if issuer_start == -1:
        issuer_start = xml.find("<Issuer", opening_end)
    if issuer_start == -1:
        return None
    issuer_open_end = xml.find(">", issuer_start)
    if issuer_open_end == -1:
        return None
    issuer_close = xml.find("</", issuer_open_end)
    issuer_close_end = xml.find(">", issuer_close) if issuer_close != -1 else -1
    if issuer_close_end == -1:
        return None
    return issuer_close_end + 1
