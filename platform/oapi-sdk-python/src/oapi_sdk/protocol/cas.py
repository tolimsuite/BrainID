"""CAS protocol (p3/serviceValidate) implementation."""

from __future__ import annotations

import urllib.error
import urllib.parse
import urllib.request
from typing import Any, Dict, Optional
from xml.dom import Node

from ..core.crypto import generate_state
from ..core.http import parse_query_dict
from ..core.xml_security import XmlSignatureError, parse_xml
from ..errors import InvalidRequest, InvalidToken, ServerError
from .base import LoginProtocol, pending_cookie_hash

CAS_NS = "http://www.yale.edu/tp/cas"


def _local_name(node: Any) -> str:
    local = getattr(node, "localName", None)
    if local:
        return local
    tag = getattr(node, "tagName", "") or ""
    return tag.split(":", 1)[-1]


def _text(node: Any) -> str:
    parts = []

    def collect(current: Any) -> None:
        for child in current.childNodes:
            if child.nodeType in (Node.TEXT_NODE, Node.CDATA_SECTION_NODE):
                parts.append(child.data or "")
            elif child.nodeType == Node.ELEMENT_NODE:
                collect(child)

    collect(node)
    return "".join(parts).strip()


def _find_descendant(node: Any, local_name: str) -> Optional[Any]:
    for child in node.childNodes:
        if child.nodeType != Node.ELEMENT_NODE:
            continue
        if _local_name(child) == local_name:
            return child
        found = _find_descendant(child, local_name)
        if found is not None:
            return found
    return None


def _direct_child(node: Any, local_name: str) -> Optional[Any]:
    for child in node.childNodes:
        if child.nodeType == Node.ELEMENT_NODE and _local_name(child) == local_name:
            return child
    return None


def _attribute_lookup(attributes: Dict[str, str], name: str) -> Optional[str]:
    if name in attributes:
        return attributes[name]
    lower = name.lower()
    for key, value in attributes.items():
        if key.lower() == lower:
            return value
    return None


class CasProtocol(LoginProtocol):
    name = "cas"

    def start_login(
        self, redirect_after: Optional[str] = None, now: Optional[float] = None
    ) -> Dict[str, str]:
        state = generate_state()
        current = self.context.resolve_now(now)
        self._save_pending(state=state, redirect_after="/", current=current)
        service = self.config.cas_service_url
        query = urllib.parse.urlencode([("service", service)])
        return {"url": f"{self.config.cas_login_endpoint}?{query}", "state": state}

    def handle_callback(
        self,
        params: Dict[str, Any],
        now: Optional[float] = None,
        *,
        login_state_cookie: Optional[str] = None,
    ) -> Dict[str, Any]:
        params_map = parse_query_dict(params)
        ticket_raw = params_map.get("ticket")
        if not isinstance(ticket_raw, str) or ticket_raw.strip() == "":
            raise InvalidRequest("missing ticket")
        ticket = ticket_raw
        current = self.context.resolve_now(now)
        cookie_hash = pending_cookie_hash(login_state_cookie)
        if cookie_hash is None:
            raise InvalidRequest("missing login state cookie")
        pending = self.context.pending_login_store.consume_by_state_cookie_hash(
            cookie_hash, now=current
        )
        if pending is None:
            raise InvalidRequest("missing or expired login state")
        redirect_after = pending.redirect_after or "/"
        service = self.config.cas_service_url
        query = urllib.parse.urlencode([("service", service), ("ticket", ticket)])
        url = f"{self.config.cas_validate_endpoint}?{query}"
        request = urllib.request.Request(
            url,
            headers={"Accept": "application/xml"},
            method="GET",
        )
        try:
            with urllib.request.urlopen(
                request, timeout=self.config.http_timeout_seconds
            ) as response:
                status = getattr(response, "status", None)
                if status is None:
                    status = response.getcode()
                if status is not None and not (200 <= int(status) < 300):
                    raise ServerError(f"cas validation failed with HTTP {status}")
                raw = response.read()
        except ServerError:
            raise
        except urllib.error.HTTPError as exc:
            raise ServerError(
                f"cas validation failed with HTTP {exc.code}"
            ) from None
        except (urllib.error.URLError, TimeoutError, OSError, ValueError):
            raise ServerError("cas validation request failed") from None

        try:
            text = raw.decode("utf-8")
        except UnicodeDecodeError:
            raise InvalidToken("invalid cas response") from None
        try:
            document = parse_xml(text)
        except XmlSignatureError:
            raise InvalidToken("invalid cas response") from None
        root = document.documentElement
        if root is None or _local_name(root) != "serviceResponse":
            raise InvalidToken("invalid cas response")

        failure = _find_descendant(root, "authenticationFailure")
        success = _find_descendant(root, "authenticationSuccess")
        if failure is not None:
            raise InvalidToken("cas authentication failed")
        if success is None:
            raise InvalidToken("cas authentication failed")

        user_node = _find_descendant(success, "user")
        cas_user = _text(user_node) if user_node is not None else ""
        attributes: Dict[str, str] = {}
        attributes_node = _direct_child(success, "attributes")
        if attributes_node is not None:
            for child in attributes_node.childNodes:
                if child.nodeType != Node.ELEMENT_NODE:
                    continue
                attributes[_local_name(child)] = _text(child)

        user_id = _attribute_lookup(attributes, "userId")
        username_attr = _attribute_lookup(attributes, "username")
        sub = (
            user_id.strip()
            if isinstance(user_id, str) and user_id.strip() != ""
            else cas_user
        )
        if not sub:
            raise InvalidToken("cas authentication failed")
        username = (
            username_attr
            if isinstance(username_attr, str) and username_attr.strip() != ""
            else cas_user
        )
        claims: Dict[str, Any] = dict(attributes)
        claims["sub"] = sub
        claims["username"] = username
        claims["preferred_username"] = username
        claims["cas_user"] = cas_user
        display_name = _attribute_lookup(attributes, "displayName")
        if display_name is not None:
            claims["name"] = display_name
        email = _attribute_lookup(attributes, "email")
        if email is not None:
            claims["email"] = email
        phone = _attribute_lookup(attributes, "phone")
        if phone is not None:
            claims["phone"] = phone

        return self.create_session(
            subject=sub,
            sid=None,
            id_token="",
            access_token="",
            refresh_token=None,
            claims=claims,
            now=current,
            redirect_after=redirect_after,
        )
