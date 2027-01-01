"""SAML 2.0 protocol implementation (HTTP-Redirect AuthnRequest + POST response validation)."""

from __future__ import annotations

import base64
import hashlib
import threading
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zlib
from typing import Any, Dict, List, Optional, Tuple
from xml.dom import Node

from ..core.aes import aes256_cbc_decrypt
from ..core.crypto import generate_state
from ..core.http import parse_query_dict, sanitize_redirect_after
from ..core.rsa import (
    DerError,
    parse_certificate_der_from_text,
    parse_rsa_private_key,
    rsa_oaep_sha1_decrypt,
    rsa_sign_pkcs1v15,
)
from ..core.utils import format_utc_instant, parse_iso8601_utc
from ..core.xml_security import (
    DSIG_NS,
    RSA_SHA256_URI,
    XENC_NS,
    XmlSignatureError,
    direct_child,
    direct_children,
    element_text,
    escape_attribute_value,
    escape_text_value,
    parse_xml,
    validate_xml_signature,
    validate_xml_signature_for_element,
)
from ..errors import ConfigError, InvalidRequest, InvalidToken, ServerError
from .base import LoginProtocol, ProtocolContext, verify_pending_state_cookie

SAML_PROTOCOL_NS = "urn:oasis:names:tc:SAML:2.0:protocol"
SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion"
SAML_METADATA_NS = "urn:oasis:names:tc:SAML:2.0:metadata"
STATUS_SUCCESS = "urn:oasis:names:tc:SAML:2.0:status:Success"
REDIRECT_BINDING = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect"
AES256_CBC_URI = "http://www.w3.org/2001/04/xmlenc#aes256-cbc"
RSA_OAEP_URI = "http://www.w3.org/2001/09/xmldsig#rsa-oaep-mgf1p"
ENCRYPTED_ELEMENT_TYPE = "http://www.w3.org/2001/04/xmlenc#Element"
MAX_SAML_RESPONSE_BYTES = 2 * 1024 * 1024


def _local_name(node: Any) -> str:
    local = getattr(node, "localName", None)
    if local:
        return local
    tag = getattr(node, "tagName", "") or ""
    return tag.split(":", 1)[-1]


def _namespace(node: Any) -> str:
    return getattr(node, "namespaceURI", None) or ""


def _attr(node: Any, name: str) -> Optional[str]:
    for attr in node.attributes.values():
        if attr.name == name:
            return attr.value
    return None


def _find_descendant_ns(node: Any, namespace: str, local_name: str) -> Optional[Any]:
    for child in node.childNodes:
        if child.nodeType != Node.ELEMENT_NODE:
            continue
        if _namespace(child) == namespace and _local_name(child) == local_name:
            return child
        found = _find_descendant_ns(child, namespace, local_name)
        if found is not None:
            return found
    return None


def _raw_deflate(data: bytes) -> bytes:
    compressor = zlib.compressobj(level=zlib.Z_DEFAULT_COMPRESSION, method=zlib.DEFLATED, wbits=-15)
    return compressor.compress(data) + compressor.flush()


def _attribute_lookup(attributes: Dict[str, str], name: str) -> Optional[str]:
    if name in attributes:
        return attributes[name]
    lower = name.lower()
    for key, value in attributes.items():
        if key.lower() == lower:
            return value
    return None


class SamlProtocol(LoginProtocol):
    name = "saml"

    def __init__(self, context: ProtocolContext) -> None:
        super().__init__(context)
        self._metadata_lock = threading.RLock()
        self._metadata_cache: Dict[str, Tuple[float, bytes]] = {}
        self._sp_signing_key = None
        self._sp_encryption_key = None

    # ------------------------------------------------------------------
    # AuthnRequest generation (HTTP-Redirect binding)
    # ------------------------------------------------------------------
    def _get_sp_signing_key(self):
        if self._sp_signing_key is None:
            try:
                self._sp_signing_key = parse_rsa_private_key(self.config.saml_sp_private_key)
            except (DerError, ValueError):
                raise ConfigError("invalid saml_sp_private_key") from None
        return self._sp_signing_key

    def _get_sp_encryption_key(self):
        if self._sp_encryption_key is None:
            try:
                self._sp_encryption_key = parse_rsa_private_key(
                    self.config.saml_sp_encryption_private_key
                )
            except (DerError, ValueError):
                raise InvalidToken("invalid encryption key") from None
        return self._sp_encryption_key

    def _build_authn_request_xml(self, request_id: str, current: float) -> str:
        config = self.config
        issue_instant = format_utc_instant(current)
        return (
            '<?xml version="1.0" encoding="UTF-8"?>'
            f'<saml2p:AuthnRequest xmlns:saml2p="{SAML_PROTOCOL_NS}" '
            f'xmlns:saml2="{SAML_ASSERTION_NS}" '
            f'ID="{escape_attribute_value(request_id)}" '
            'Version="2.0" '
            f'IssueInstant="{issue_instant}" '
            f'Destination="{escape_attribute_value(config.saml_idp_sso_url)}" '
            f'ProtocolBinding="{REDIRECT_BINDING}" '
            f'AssertionConsumerServiceURL="{escape_attribute_value(config.saml_acs_url)}">'
            f"<saml2:Issuer>{escape_text_value(config.saml_sp_entity_id)}</saml2:Issuer>"
            '<saml2p:NameIDPolicy '
            f'Format="{escape_attribute_value(config.saml_name_id_format)}" '
            'AllowCreate="true"></saml2p:NameIDPolicy>'
            "</saml2p:AuthnRequest>"
        )

    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        config = self.config
        current = self.context.resolve_now(now)
        request_id = "_" + str(uuid.uuid4())
        state = generate_state()
        safe_redirect = sanitize_redirect_after(redirect_after)
        self._save_pending(
            state=state,
            redirect_after=safe_redirect,
            current=current,
            request_id=request_id,
        )

        xml = self._build_authn_request_xml(request_id, current)
        compressed = _raw_deflate(xml.encode("utf-8"))
        encoded_request = base64.b64encode(compressed).decode("ascii")
        encoded_xml = urllib.parse.quote_plus(encoded_request, safe="")
        encoded_relay = urllib.parse.quote_plus(state, safe="")
        signed_query = f"SAMLRequest={encoded_xml}&RelayState={encoded_relay}"
        if config.saml_sp_private_key.strip() != "":
            private_key = self._get_sp_signing_key()
            encoded_sig_alg = urllib.parse.quote_plus(RSA_SHA256_URI, safe="")
            signed_query = f"{signed_query}&SigAlg={encoded_sig_alg}"
            signature = rsa_sign_pkcs1v15(
                private_key, "sha256", signed_query.encode("ascii")
            )
            encoded_signature = urllib.parse.quote_plus(
                base64.b64encode(signature).decode("ascii"), safe=""
            )
            query = f"{signed_query}&Signature={encoded_signature}"
        else:
            query = signed_query
        url = f"{config.unified_login_endpoint}?{query}"
        return {"url": url, "state": state}

    # ------------------------------------------------------------------
    # SAMLResponse callback handling
    # ------------------------------------------------------------------
    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        params_map = parse_query_dict(params)
        saml_response_raw = params_map.get("SAMLResponse")
        if not isinstance(saml_response_raw, str) or saml_response_raw.strip() == "":
            raise InvalidRequest("missing SAMLResponse")
        relay_state_raw = params_map.get("RelayState")
        relay_state = (
            relay_state_raw
            if isinstance(relay_state_raw, str) and relay_state_raw != ""
            else None
        )
        current = self.context.resolve_now(now)

        try:
            from ..core.crypto import base64_standard_decode

            decoded_bytes = base64_standard_decode(saml_response_raw)
        except ValueError:
            raise InvalidToken("invalid SAMLResponse") from None
        if not decoded_bytes:
            raise InvalidToken("invalid SAMLResponse")
        if len(decoded_bytes) > MAX_SAML_RESPONSE_BYTES:
            raise InvalidToken("SAMLResponse too large")
        try:
            response_xml = decoded_bytes.decode("utf-8")
        except UnicodeDecodeError:
            raise InvalidToken("invalid SAMLResponse") from None

        try:
            response_document = parse_xml(response_xml)
        except XmlSignatureError:
            raise InvalidToken("invalid SAMLResponse") from None
        response_root = response_document.documentElement
        if (
            response_root is None
            or _local_name(response_root) != "Response"
            or _namespace(response_root) != SAML_PROTOCOL_NS
        ):
            raise InvalidToken("invalid SAMLResponse")

        version = _attr(response_root, "Version")
        if version is not None and version != "2.0":
            raise InvalidToken("invalid SAMLResponse")

        plain_assertions = direct_children(response_root, SAML_ASSERTION_NS, "Assertion")
        encrypted_assertions = direct_children(
            response_root, SAML_ASSERTION_NS, "EncryptedAssertion"
        )
        if len(plain_assertions) > 1 or len(encrypted_assertions) > 1:
            raise InvalidToken("invalid SAMLResponse")
        if plain_assertions and encrypted_assertions:
            raise InvalidToken("invalid SAMLResponse")
        if not plain_assertions and not encrypted_assertions:
            raise InvalidToken("missing assertion")

        assertion_xml: Optional[str] = None
        if encrypted_assertions:
            assertion_xml, assertion_document, assertion_root = (
                self._decrypt_encrypted_assertion(encrypted_assertions[0])
            )
        else:
            assertion_root = plain_assertions[0]
            assertion_document = response_document

        if (
            _local_name(assertion_root) != "Assertion"
            or _namespace(assertion_root) != SAML_ASSERTION_NS
        ):
            raise InvalidToken("invalid assertion")
        assertion_version = _attr(assertion_root, "Version")
        if assertion_version is not None and assertion_version != "2.0":
            raise InvalidToken("invalid assertion")

        # Determine signatures present on Response and Assertion.
        response_signatures = direct_children(response_root, DSIG_NS, "Signature")
        assertion_signatures = direct_children(assertion_root, DSIG_NS, "Signature")
        if len(response_signatures) > 1 or len(assertion_signatures) > 1:
            raise InvalidToken("invalid signature")
        if not response_signatures and not assertion_signatures:
            if self.config.saml_require_signature:
                raise InvalidToken("missing signature")
        else:
            certificate_der = self._load_idp_certificate_der(current)
            if response_signatures:
                try:
                    validate_xml_signature(response_xml, certificate_der)
                except XmlSignatureError:
                    raise InvalidToken("invalid signature") from None
            if assertion_signatures:
                assertion_id = _attr(assertion_root, "ID")
                if not isinstance(assertion_id, str) or assertion_id == "":
                    raise InvalidToken("invalid signature")
                try:
                    if assertion_xml is not None:
                        validate_xml_signature(assertion_xml, certificate_der)
                    else:
                        validate_xml_signature_for_element(
                            response_xml, assertion_id, certificate_der
                        )
                except XmlSignatureError:
                    raise InvalidToken("invalid signature") from None

        # --- Response / Assertion claims validation ---
        status_node = direct_child(response_root, SAML_PROTOCOL_NS, "Status")
        status_code_node = (
            direct_child(status_node, SAML_PROTOCOL_NS, "StatusCode")
            if status_node is not None
            else None
        )
        status_value = (
            _attr(status_code_node, "Value") if status_code_node is not None else None
        )
        if status_value != STATUS_SUCCESS:
            raise InvalidToken("unsuccessful status")

        response_issuer_node = direct_child(
            response_root, SAML_ASSERTION_NS, "Issuer"
        )
        if response_issuer_node is None:
            raise InvalidToken("invalid issuer")
        if element_text(response_issuer_node).strip() != self.config.saml_idp_entity_id:
            raise InvalidToken("invalid issuer")
        assertion_issuer_node = direct_child(
            assertion_root, SAML_ASSERTION_NS, "Issuer"
        )
        if assertion_issuer_node is None:
            raise InvalidToken("invalid issuer")
        if element_text(assertion_issuer_node).strip() != self.config.saml_idp_entity_id:
            raise InvalidToken("invalid issuer")

        destination = _attr(response_root, "Destination")
        if destination is not None and destination != self.config.saml_acs_url:
            raise InvalidToken("invalid destination")

        skew = self.config.clock_skew_seconds
        conditions = direct_child(assertion_root, SAML_ASSERTION_NS, "Conditions")
        if conditions is None:
            raise InvalidToken("missing conditions")
        not_on_or_after_raw = _attr(conditions, "NotOnOrAfter")
        if not_on_or_after_raw is None or not_on_or_after_raw.strip() == "":
            raise InvalidToken("missing conditions")
        try:
            not_on_or_after = parse_iso8601_utc(not_on_or_after_raw)
        except ValueError:
            raise InvalidToken("invalid conditions") from None
        if not (current - skew < not_on_or_after):
            raise InvalidToken("assertion expired")
        not_before_raw = _attr(conditions, "NotBefore")
        if not_before_raw is not None:
            try:
                not_before = parse_iso8601_utc(not_before_raw)
            except ValueError:
                raise InvalidToken("invalid conditions") from None
            if not (current + skew >= not_before):
                raise InvalidToken("assertion not yet valid")

        audience_restrictions = direct_children(
            conditions, SAML_ASSERTION_NS, "AudienceRestriction"
        )
        audiences: List[str] = []
        for restriction in audience_restrictions:
            for audience_node in direct_children(
                restriction, SAML_ASSERTION_NS, "Audience"
            ):
                audiences.append(element_text(audience_node).strip())
        if not any(audience == self.config.saml_sp_entity_id for audience in audiences):
            raise InvalidToken("invalid audience")

        subject = direct_child(assertion_root, SAML_ASSERTION_NS, "Subject")
        if subject is None:
            raise InvalidToken("missing subject")
        name_id_node = direct_child(subject, SAML_ASSERTION_NS, "NameID")
        if name_id_node is None:
            raise InvalidToken("missing name id")
        name_id = element_text(name_id_node).strip()
        if name_id == "":
            raise InvalidToken("missing name id")

        in_response_to_values: List[Optional[str]] = []
        response_in_response_to = _attr(response_root, "InResponseTo")
        if response_in_response_to is not None:
            in_response_to_values.append(response_in_response_to)
        confirmation_nodes = direct_children(
            subject, SAML_ASSERTION_NS, "SubjectConfirmation"
        )
        for confirmation in confirmation_nodes:
            for data_node in direct_children(
                confirmation, SAML_ASSERTION_NS, "SubjectConfirmationData"
            ):
                recipient = _attr(data_node, "Recipient")
                if recipient != self.config.saml_acs_url:
                    raise InvalidToken("invalid recipient")
                data_expiry_raw = _attr(data_node, "NotOnOrAfter")
                if data_expiry_raw is not None:
                    try:
                        data_expiry = parse_iso8601_utc(data_expiry_raw)
                    except ValueError:
                        raise InvalidToken("invalid subject confirmation") from None
                    if not (current - skew < data_expiry):
                        raise InvalidToken("assertion expired")
                data_in_response_to = _attr(data_node, "InResponseTo")
                if data_in_response_to is not None:
                    in_response_to_values.append(data_in_response_to)

        in_response_to: Optional[str] = None
        if in_response_to_values:
            first_value = in_response_to_values[0]
            if any(value != first_value for value in in_response_to_values):
                raise InvalidToken("invalid InResponseTo")
            if not isinstance(first_value, str) or first_value == "":
                raise InvalidToken("invalid InResponseTo")
            in_response_to = first_value

        pending_store = self.context.pending_login_store
        redirect_after = "/"
        if in_response_to is not None:
            pending = pending_store.consume_by_request_id(in_response_to, now=current)
            if pending is None and relay_state is not None:
                candidate = pending_store.consume(relay_state, now=current)
                if candidate is not None and candidate.request_id == in_response_to:
                    pending = candidate
            if pending is None:
                raise InvalidToken("unknown InResponseTo")
            if relay_state is not None and relay_state != pending.state:
                raise InvalidToken("invalid RelayState")
            verify_pending_state_cookie(pending, login_state_cookie)
            redirect_after = pending.redirect_after or "/"
        else:
            # IdP-initiated (unsolicited) responses are rejected unless explicitly enabled.
            if relay_state is not None:
                pending = pending_store.consume(relay_state, now=current)
                if pending is not None:
                    verify_pending_state_cookie(pending, login_state_cookie)
                    redirect_after = pending.redirect_after or "/"
                elif getattr(self.config, "saml_allow_unsolicited", False):
                    redirect_after = "/"
                else:
                    raise InvalidToken("unsolicited SAML response not allowed")
            elif getattr(self.config, "saml_allow_unsolicited", False):
                redirect_after = "/"
            else:
                raise InvalidToken("unsolicited SAML response not allowed")

        # --- Attribute parsing ---
        attributes: Dict[str, str] = {}
        for statement in direct_children(
            assertion_root, SAML_ASSERTION_NS, "AttributeStatement"
        ):
            for attribute_node in direct_children(
                statement, SAML_ASSERTION_NS, "Attribute"
            ):
                name = _attr(attribute_node, "Name")
                if not isinstance(name, str) or name == "":
                    continue
                value_node = direct_child(
                    attribute_node, SAML_ASSERTION_NS, "AttributeValue"
                )
                value = element_text(value_node).strip() if value_node is not None else ""
                if name not in attributes:
                    attributes[name] = value

        user_id_attr = _attribute_lookup(attributes, "userId")
        username_attr = _attribute_lookup(attributes, "username")
        if isinstance(user_id_attr, str) and user_id_attr.strip() != "":
            subject_value = user_id_attr
        elif isinstance(username_attr, str) and username_attr.strip() != "":
            subject_value = username_attr
        else:
            subject_value = name_id
        username_value = (
            username_attr
            if isinstance(username_attr, str) and username_attr.strip() != ""
            else name_id
        )
        claims: Dict[str, Any] = dict(attributes)
        claims["sub"] = subject_value
        claims["username"] = username_value
        claims["preferred_username"] = username_value
        claims["name_id"] = name_id
        display_name = _attribute_lookup(attributes, "displayName")
        if display_name is not None:
            claims["name"] = display_name
        email_value = _attribute_lookup(attributes, "email")
        if email_value is not None:
            claims["email"] = email_value
        phone_value = _attribute_lookup(attributes, "phone")
        if phone_value is not None:
            claims["phone"] = phone_value

        session_index: Optional[str] = None
        for statement in direct_children(
            assertion_root, SAML_ASSERTION_NS, "AuthnStatement"
        ):
            candidate = _attr(statement, "SessionIndex")
            if isinstance(candidate, str) and candidate.strip() != "":
                session_index = candidate
                break
        if session_index is not None:
            claims["sid"] = session_index

        # Replay protection by Response/Assertion IDs, or response digest when Response lacks ID.
        response_id = _attr(response_root, "ID")
        assertion_id_attr = _attr(assertion_root, "ID")
        revocation_store = self.context.revocation_store
        replay_ttl = self.config.revocation_ttl_seconds
        if isinstance(response_id, str) and response_id.strip() != "":
            response_replay_key = f"saml:response:{response_id}"
        else:
            digest = hashlib.sha256(decoded_bytes).hexdigest()
            response_replay_key = f"saml:response:sha256:{digest}"
        if not revocation_store.mark_jti_seen(
            response_replay_key, replay_ttl, now=current
        ):
            raise InvalidToken("replayed response")
        if isinstance(assertion_id_attr, str) and assertion_id_attr.strip() != "":
            if not revocation_store.mark_jti_seen(
                f"saml:assertion:{assertion_id_attr}", replay_ttl, now=current
            ):
                raise InvalidToken("replayed assertion")

        return self.create_session(
            subject=subject_value,
            sid=session_index,
            id_token="",
            access_token="",
            refresh_token=None,
            claims=claims,
            now=current,
            redirect_after=redirect_after,
        )

    # ------------------------------------------------------------------
    # EncryptedAssertion decryption
    # ------------------------------------------------------------------
    def _cipher_value(self, node: Any) -> bytes:
        cipher_data = direct_child(node, XENC_NS, "CipherData")
        if cipher_data is None:
            raise InvalidToken("invalid encrypted assertion")
        cipher_value = direct_child(cipher_data, XENC_NS, "CipherValue")
        if cipher_value is None:
            raise InvalidToken("invalid encrypted assertion")
        raw = element_text(cipher_value).strip()
        if raw == "":
            raise InvalidToken("invalid encrypted assertion")
        try:
            from ..core.crypto import base64_standard_decode

            return base64_standard_decode(raw)
        except ValueError:
            raise InvalidToken("invalid encrypted assertion") from None

    def _decrypt_encrypted_assertion(
        self, encrypted_assertion: Any
    ) -> Tuple[str, Any, Any]:
        config = self.config
        if config.saml_sp_encryption_private_key.strip() == "":
            raise InvalidToken("missing encryption key")
        private_key = self._get_sp_encryption_key()

        encrypted_data = direct_child(encrypted_assertion, XENC_NS, "EncryptedData")
        if encrypted_data is None:
            raise InvalidToken("invalid encrypted assertion")
        data_type = _attr(encrypted_data, "Type")
        if data_type is not None and data_type != ENCRYPTED_ELEMENT_TYPE:
            raise InvalidToken("invalid encrypted assertion")
        encryption_method = direct_child(encrypted_data, XENC_NS, "EncryptionMethod")
        if encryption_method is None:
            raise InvalidToken("invalid encrypted assertion")
        if _attr(encryption_method, "Algorithm") != AES256_CBC_URI:
            raise InvalidToken("invalid encrypted assertion")

        key_info = direct_child(encrypted_data, DSIG_NS, "KeyInfo")
        if key_info is None:
            raise InvalidToken("invalid encrypted assertion")
        encrypted_key = _find_descendant_ns(key_info, XENC_NS, "EncryptedKey")
        if encrypted_key is None:
            raise InvalidToken("invalid encrypted assertion")
        key_method = direct_child(encrypted_key, XENC_NS, "EncryptionMethod")
        if key_method is not None and _attr(key_method, "Algorithm") != RSA_OAEP_URI:
            raise InvalidToken("invalid encrypted assertion")

        encrypted_key_bytes = self._cipher_value(encrypted_key)
        encrypted_payload = self._cipher_value(encrypted_data)
        try:
            aes_key = rsa_oaep_sha1_decrypt(private_key, encrypted_key_bytes)
        except Exception:
            raise InvalidToken("invalid encrypted assertion") from None
        if len(aes_key) != 32:
            raise InvalidToken("invalid encrypted assertion")
        if len(encrypted_payload) < 32 or (len(encrypted_payload) - 16) % 16 != 0:
            raise InvalidToken("invalid encrypted assertion")
        iv = encrypted_payload[:16]
        ciphertext = encrypted_payload[16:]
        try:
            plaintext = aes256_cbc_decrypt(aes_key, iv, ciphertext)
            assertion_xml = plaintext.decode("utf-8")
        except Exception:
            raise InvalidToken("invalid encrypted assertion") from None
        try:
            assertion_document = parse_xml(assertion_xml)
        except XmlSignatureError:
            raise InvalidToken("invalid encrypted assertion") from None
        assertion_root = assertion_document.documentElement
        if (
            assertion_root is None
            or _local_name(assertion_root) != "Assertion"
            or _namespace(assertion_root) != SAML_ASSERTION_NS
        ):
            raise InvalidToken("invalid encrypted assertion")
        return assertion_xml, assertion_document, assertion_root

    # ------------------------------------------------------------------
    # IdP certificate resolution (explicit config or metadata fetch + cache)
    # ------------------------------------------------------------------
    def _load_idp_certificate_der(self, current: float) -> bytes:
        configured = self.config.saml_idp_certificate
        if configured.strip() != "":
            try:
                der, _key = parse_certificate_der_from_text(configured)
            except (DerError, ValueError):
                raise InvalidToken("invalid idp certificate") from None
            return der
        return self._fetch_metadata_certificate(current)

    def _fetch_metadata_certificate(self, current: float) -> bytes:
        config = self.config
        url = config.saml_idp_metadata_url
        with self._metadata_lock:
            cached = self._metadata_cache.get(url)
            if cached is not None and current < cached[0]:
                return cached[1]
            request = urllib.request.Request(
                url,
                headers={"Accept": "application/xml"},
                method="GET",
            )
            try:
                with urllib.request.urlopen(
                    request, timeout=config.http_timeout_seconds
                ) as response:
                    status = getattr(response, "status", None)
                    if status is None:
                        status = response.getcode()
                    if status is not None and not (200 <= int(status) < 300):
                        raise ServerError(
                            f"metadata request failed with HTTP {status}"
                        )
                    raw = response.read()
            except ServerError:
                raise
            except urllib.error.HTTPError as exc:
                raise ServerError(
                    f"metadata request failed with HTTP {exc.code}"
                ) from None
            except (urllib.error.URLError, TimeoutError, OSError, ValueError):
                raise ServerError("metadata request failed") from None

            try:
                text = raw.decode("utf-8")
                document = parse_xml(text)
            except (UnicodeDecodeError, XmlSignatureError):
                raise ServerError("invalid metadata response") from None
            descriptor = None
            for element in document.getElementsByTagName("*"):
                if (
                    _namespace(element) == SAML_METADATA_NS
                    and _local_name(element) == "EntityDescriptor"
                ):
                    descriptor = element
                    break
            if descriptor is None:
                raise ServerError("invalid metadata response")
            entity_id = _attr(descriptor, "entityID")
            if (
                entity_id is not None
                and entity_id.strip() != ""
                and entity_id != config.saml_idp_entity_id
            ):
                raise InvalidToken("metadata entityID mismatch")
            certificate_node = _find_descendant_ns(descriptor, DSIG_NS, "X509Certificate")
            if certificate_node is None:
                raise InvalidToken("missing idp certificate")
            cert_b64 = element_text(certificate_node).strip()
            if cert_b64 == "":
                raise InvalidToken("missing idp certificate")
            try:
                der, _key = parse_certificate_der_from_text(cert_b64)
            except (DerError, ValueError):
                raise InvalidToken("invalid idp certificate") from None
            self._metadata_cache[url] = (
                current + config.jwks_cache_ttl_seconds,
                der,
            )
            return der
