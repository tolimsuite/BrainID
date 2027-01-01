"""Configuration model, protocol enum and derived endpoint URLs."""

from __future__ import annotations

import json
import re
from enum import Enum
from typing import Any, Iterable, Mapping, Optional
from urllib.parse import urlsplit

from ..core.rsa import DerError, parse_rsa_public_key
from ..errors import ConfigError

_DEFAULT_SCOPES = ("openid", "profile", "email", "phone")
_SCHEME_RE = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*$")
_DEFAULT_SAML_NAME_ID_FORMAT = "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified"


class ProtocolType(str, Enum):
    OIDC = "oidc"
    SAML = "saml"
    CAS = "cas"
    JWT = "jwt"
    FORM = "form"

    def __str__(self) -> str:
        return self.value


def _require_str(value: Any, field: str) -> str:
    if not isinstance(value, str) or value.strip() == "":
        raise ConfigError(f"missing required config: {field}")
    return value


def _normalize_base_url(value: Any, field: str, *, required: bool = True) -> str:
    if value is None or (isinstance(value, str) and value.strip() == ""):
        if required:
            raise ConfigError(f"missing required config: {field}")
        return ""
    if not isinstance(value, str):
        raise ConfigError(f"invalid URL for {field}")
    candidate = value.strip()
    if any(ch.isspace() or ord(ch) < 0x20 for ch in candidate):
        raise ConfigError(f"invalid URL for {field}")
    candidate = candidate.rstrip("/")
    if candidate == "":
        raise ConfigError(f"invalid URL for {field}")
    parts = urlsplit(candidate)
    if parts.scheme not in ("http", "https") or not parts.netloc:
        raise ConfigError(f"invalid URL for {field}: must be an absolute http/https URL")
    if parts.query or parts.fragment:
        raise ConfigError(f"invalid URL for {field}: query and fragment are not allowed")
    return candidate


def _normalize_redirect_uri(value: Any, field: str) -> str:
    if not isinstance(value, str) or value.strip() == "":
        raise ConfigError(f"missing required config: {field}")
    candidate = value.strip()
    if any(ch.isspace() or ord(ch) < 0x20 for ch in candidate):
        raise ConfigError(f"invalid URL for {field}")
    parts = urlsplit(candidate)
    if not parts.scheme or not _SCHEME_RE.match(parts.scheme) or not parts.netloc:
        raise ConfigError(f"invalid URL for {field}: must be an absolute URL")
    return candidate


def _normalize_path(value: Any, field: str, default: Optional[str] = None) -> str:
    if value is None or (isinstance(value, str) and value.strip() == ""):
        if default is None:
            raise ConfigError(f"missing required config: {field}")
        value = default
    if not isinstance(value, str):
        raise ConfigError(f"invalid path for {field}")
    candidate = value.strip()
    if not candidate.startswith("/"):
        candidate = "/" + candidate
    return candidate


def _require_int(
    value: Any,
    field: str,
    *,
    default: Optional[int] = None,
    minimum: int = 0,
    strictly_positive: bool = False,
) -> int:
    if value is None:
        if default is None:
            raise ConfigError(f"missing required config: {field}")
        value = default
    if isinstance(value, bool) or not isinstance(value, int):
        raise ConfigError(f"invalid integer for {field}")
    if strictly_positive:
        if value <= 0:
            raise ConfigError(f"{field} must be greater than 0")
    elif value < minimum:
        raise ConfigError(f"{field} must be >= {minimum}")
    return value


def _require_bool(value: Any, field: str, *, default: Optional[bool] = None) -> bool:
    if value is None:
        if default is None:
            raise ConfigError(f"missing required config: {field}")
        return default
    if not isinstance(value, bool):
        raise ConfigError(f"{field} must be a boolean")
    return value


def _normalize_scopes(value: Any) -> list:
    if value is None:
        return list(_DEFAULT_SCOPES)
    if isinstance(value, str):
        scopes = [part for part in value.split() if part]
        if not scopes:
            raise ConfigError("scopes must not be empty")
        return scopes
    if isinstance(value, (list, tuple)):
        scopes = []
        for item in value:
            if not isinstance(item, str) or item.strip() == "":
                raise ConfigError("invalid scope value")
            scopes.append(item.strip())
        return scopes
    raise ConfigError("scopes must be a list of strings")


def _normalize_protocol(value: Any) -> ProtocolType:
    if value is None:
        return ProtocolType.OIDC
    if isinstance(value, ProtocolType):
        return value
    if not isinstance(value, str):
        raise ConfigError("invalid protocol")
    candidate = value.strip().lower()
    try:
        return ProtocolType(candidate)
    except ValueError:
        raise ConfigError(
            "invalid protocol: must be one of oidc, saml, cas, jwt, form"
        ) from None


class BrainIDConfig:
    """Validated configuration for login, logout, five protocols and Open API access."""

    def __init__(
        self,
        auth_base_url: Optional[str] = None,
        auth_internal_base_url: Optional[str] = None,
        app_code: Optional[str] = None,
        client_id: Optional[str] = None,
        client_secret: Optional[str] = None,
        redirect_uri: Optional[str] = None,
        post_logout_redirect_uri: Optional[str] = None,
        scopes: Optional[Iterable[str]] = None,
        app_id: Optional[str] = None,
        protocol: Optional[str] = None,
        cas_service_url: Optional[str] = None,
        saml_sp_entity_id: Optional[str] = None,
        saml_acs_url: Optional[str] = None,
        saml_idp_entity_id: Optional[str] = None,
        saml_idp_sso_url: Optional[str] = None,
        saml_idp_metadata_url: Optional[str] = None,
        saml_idp_certificate: Optional[str] = None,
        saml_sp_private_key: Optional[str] = None,
        saml_sp_encryption_private_key: Optional[str] = None,
        saml_name_id_format: Optional[str] = None,
        saml_require_signature: Optional[bool] = None,
        saml_allow_unsolicited: Optional[bool] = None,
        jwt_public_key: Optional[str] = None,
        jwt_allow_unsolicited: Optional[bool] = None,
        form_username_field: Optional[str] = None,
        form_password_field: Optional[str] = None,
        form_subject_field: Optional[str] = None,
        login_path: Optional[str] = None,
        callback_path: Optional[str] = None,
        logout_path: Optional[str] = None,
        logout_notification_path: Optional[str] = None,
        session_check_path: Optional[str] = None,
        session_cookie_name: Optional[str] = None,
        login_state_cookie_name: Optional[str] = None,
        session_ttl_seconds: Optional[int] = None,
        pending_login_ttl_seconds: Optional[int] = None,
        clock_skew_seconds: Optional[int] = None,
        jwks_cache_ttl_seconds: Optional[int] = None,
        revocation_ttl_seconds: Optional[int] = None,
        http_timeout_seconds: Optional[int] = None,
        cookie_secure: Optional[bool] = None,
        introspection_enabled: Optional[bool] = None,
        logout_jwks_uri: Optional[str] = None,
        openapi_base_url: Optional[str] = None,
        rabbitmq_url: Optional[str] = None,
        rabbitmq_exchange: Optional[str] = None,
        rabbitmq_routing_key: Optional[str] = None,
        rabbitmq_queue: Optional[str] = None,
    ) -> None:
        self.auth_base_url = _normalize_base_url(auth_base_url, "auth_base_url")

        internal = _normalize_base_url(auth_internal_base_url, "auth_internal_base_url", required=False)
        self.auth_internal_base_url = internal or self.auth_base_url

        self.app_code = _require_str(app_code, "app_code").strip()
        self.client_id = _require_str(client_id, "client_id")
        self.client_secret = _require_str(client_secret, "client_secret")
        self.redirect_uri = _normalize_redirect_uri(redirect_uri, "redirect_uri")
        self.post_logout_redirect_uri = _normalize_redirect_uri(
            post_logout_redirect_uri, "post_logout_redirect_uri"
        )
        self.scopes = _normalize_scopes(scopes)
        self.app_id = "" if app_id is None else str(app_id)
        self.protocol = _normalize_protocol(protocol)

        default_service = self.redirect_uri
        if cas_service_url is None or (isinstance(cas_service_url, str) and cas_service_url.strip() == ""):
            self.cas_service_url = default_service
        else:
            self.cas_service_url = _normalize_redirect_uri(cas_service_url, "cas_service_url")

        if saml_sp_entity_id is None or (isinstance(saml_sp_entity_id, str) and saml_sp_entity_id.strip() == ""):
            self.saml_sp_entity_id = self.redirect_uri
        else:
            self.saml_sp_entity_id = _require_str(saml_sp_entity_id, "saml_sp_entity_id").strip()

        if saml_acs_url is None or (isinstance(saml_acs_url, str) and saml_acs_url.strip() == ""):
            self.saml_acs_url = self.redirect_uri
        else:
            self.saml_acs_url = _normalize_redirect_uri(saml_acs_url, "saml_acs_url")

        if saml_idp_entity_id is None or (isinstance(saml_idp_entity_id, str) and saml_idp_entity_id.strip() == ""):
            self.saml_idp_entity_id = f"{self.auth_base_url}/connect/{self.app_code}/saml"
        else:
            self.saml_idp_entity_id = _require_str(saml_idp_entity_id, "saml_idp_entity_id").strip()

        if saml_idp_sso_url is None or (isinstance(saml_idp_sso_url, str) and saml_idp_sso_url.strip() == ""):
            self.saml_idp_sso_url = f"{self.auth_base_url}/connect/{self.app_code}/saml/sso"
        else:
            self.saml_idp_sso_url = _normalize_base_url(saml_idp_sso_url, "saml_idp_sso_url")

        if saml_idp_metadata_url is None or (
            isinstance(saml_idp_metadata_url, str) and saml_idp_metadata_url.strip() == ""
        ):
            self.saml_idp_metadata_url = (
                f"{self.auth_internal_base_url}/connect/{self.app_code}/saml/metadata"
            )
        else:
            self.saml_idp_metadata_url = _normalize_base_url(
                saml_idp_metadata_url, "saml_idp_metadata_url"
            )

        self.saml_idp_certificate = self._optional_str(saml_idp_certificate, "saml_idp_certificate")
        self.saml_sp_private_key = self._optional_str(
            saml_sp_private_key, "saml_sp_private_key"
        )
        self.saml_sp_encryption_private_key = self._optional_str(
            saml_sp_encryption_private_key, "saml_sp_encryption_private_key"
        )
        if saml_name_id_format is None or (
            isinstance(saml_name_id_format, str) and saml_name_id_format.strip() == ""
        ):
            self.saml_name_id_format = _DEFAULT_SAML_NAME_ID_FORMAT
        else:
            self.saml_name_id_format = _require_str(
                saml_name_id_format, "saml_name_id_format"
            ).strip()
        self.saml_require_signature = _require_bool(
            saml_require_signature, "saml_require_signature", default=True
        )
        self.saml_allow_unsolicited = _require_bool(
            saml_allow_unsolicited, "saml_allow_unsolicited", default=False
        )

        self._jwt_public_key = ""
        if jwt_public_key is not None:
            if isinstance(jwt_public_key, dict):
                raw_key = json.dumps(jwt_public_key, separators=(",", ":"))
            elif isinstance(jwt_public_key, str):
                raw_key = jwt_public_key
            else:
                raise ConfigError("invalid jwt_public_key")
            if raw_key.strip() != "":
                try:
                    parse_rsa_public_key(raw_key)
                except (DerError, ValueError):
                    raise ConfigError("invalid jwt_public_key") from None
                self._jwt_public_key = raw_key
        if self.protocol == ProtocolType.JWT and self._jwt_public_key.strip() == "":
            raise ConfigError("missing required config: jwt_public_key")
        self.jwt_allow_unsolicited = _require_bool(
            jwt_allow_unsolicited, "jwt_allow_unsolicited", default=False
        )

        self.form_username_field = _require_str(
            form_username_field if form_username_field is not None else "username",
            "form_username_field",
        )
        self.form_password_field = _require_str(
            form_password_field if form_password_field is not None else "password",
            "form_password_field",
        )
        if form_subject_field is None:
            self.form_subject_field = ""
        elif not isinstance(form_subject_field, str):
            raise ConfigError("form_subject_field must be a string")
        else:
            self.form_subject_field = form_subject_field.strip()

        self.login_path = _normalize_path(login_path, "login_path", "/auth/login")
        self.callback_path = _normalize_path(callback_path, "callback_path", "/auth/callback")
        self.logout_path = _normalize_path(logout_path, "logout_path", "/logout")
        self.logout_notification_path = _normalize_path(
            logout_notification_path,
            "logout_notification_path",
            f"/logout/connect/back-channel/{self.app_code}",
        )
        self.session_check_path = _normalize_path(session_check_path, "session_check_path", "/auth/session-check")
        self.session_cookie_name = _require_str(session_cookie_name or "brainid_session", "session_cookie_name")
        self.login_state_cookie_name = _require_str(
            login_state_cookie_name or "brainid_login_state", "login_state_cookie_name"
        )

        self.session_ttl_seconds = _require_int(
            session_ttl_seconds, "session_ttl_seconds", default=18000
        )
        self.pending_login_ttl_seconds = _require_int(
            pending_login_ttl_seconds, "pending_login_ttl_seconds", default=600
        )
        self.clock_skew_seconds = _require_int(
            clock_skew_seconds, "clock_skew_seconds", default=60
        )
        self.jwks_cache_ttl_seconds = _require_int(
            jwks_cache_ttl_seconds, "jwks_cache_ttl_seconds", default=300
        )
        self.revocation_ttl_seconds = _require_int(
            revocation_ttl_seconds, "revocation_ttl_seconds", default=86400
        )
        self.http_timeout_seconds = _require_int(
            http_timeout_seconds,
            "http_timeout_seconds",
            default=10,
            strictly_positive=True,
        )

        if cookie_secure is None:
            self.cookie_secure = self.auth_base_url.startswith("https://")
        else:
            self.cookie_secure = _require_bool(cookie_secure, "cookie_secure")
        self.introspection_enabled = _require_bool(
            introspection_enabled, "introspection_enabled", default=False
        )

        explicit_logout_jwks = _normalize_base_url(
            logout_jwks_uri, "logout_jwks_uri", required=False
        )
        self._logout_jwks_uri_explicit = explicit_logout_jwks or None
        self.logout_jwks_uri_explicit = self._logout_jwks_uri_explicit is not None

        openapi = _normalize_base_url(openapi_base_url, "openapi_base_url", required=False)
        self.openapi_base_url = openapi or f"{self.auth_base_url}/apis/brainid.tolim.cn/v1"

        if rabbitmq_url is not None and str(rabbitmq_url).strip() != "":
            if not isinstance(rabbitmq_url, str):
                raise ConfigError("invalid rabbitmq_url")
            candidate = rabbitmq_url.strip()
            parts = urlsplit(candidate)
            if parts.scheme not in ("amqp", "amqps") or not parts.netloc:
                raise ConfigError("invalid rabbitmq_url: must be an amqp/amqps URL")
            self.rabbitmq_url = candidate
        else:
            self.rabbitmq_url = ""

        self.rabbitmq_exchange = (
            str(rabbitmq_exchange).strip() if rabbitmq_exchange else "brainid.events"
        )
        self.rabbitmq_routing_key = (
            str(rabbitmq_routing_key).strip()
            if rabbitmq_routing_key
            else "brainid.logout.notification"
        )
        self.rabbitmq_queue = (
            str(rabbitmq_queue).strip() if rabbitmq_queue else f"brainid.logout.{self.app_code}"
        )

    @staticmethod
    def _optional_str(value: Any, field: str) -> str:
        if value is None:
            return ""
        if not isinstance(value, str):
            raise ConfigError(f"{field} must be a string")
        return value.strip()

    @property
    def jwt_public_key(self) -> str:
        return self._jwt_public_key

    @classmethod
    def from_mapping(cls, values: Mapping[str, Any]) -> "BrainIDConfig":
        """Build a config from a mapping, passing through known field names."""
        known = {
            "auth_base_url",
            "auth_internal_base_url",
            "app_code",
            "client_id",
            "client_secret",
            "redirect_uri",
            "post_logout_redirect_uri",
            "scopes",
            "app_id",
            "protocol",
            "cas_service_url",
            "saml_sp_entity_id",
            "saml_acs_url",
            "saml_idp_entity_id",
            "saml_idp_sso_url",
            "saml_idp_metadata_url",
            "saml_idp_certificate",
            "saml_sp_private_key",
            "saml_sp_encryption_private_key",
            "saml_name_id_format",
            "saml_require_signature",
            "saml_allow_unsolicited",
            "jwt_public_key",
            "jwt_allow_unsolicited",
            "form_username_field",
            "form_password_field",
            "form_subject_field",
            "login_path",
            "callback_path",
            "logout_path",
            "logout_notification_path",
            "session_check_path",
            "session_cookie_name",
            "login_state_cookie_name",
            "session_ttl_seconds",
            "pending_login_ttl_seconds",
            "clock_skew_seconds",
            "jwks_cache_ttl_seconds",
            "revocation_ttl_seconds",
            "http_timeout_seconds",
            "cookie_secure",
            "introspection_enabled",
            "logout_jwks_uri",
            "openapi_base_url",
            "rabbitmq_url",
            "rabbitmq_exchange",
            "rabbitmq_routing_key",
            "rabbitmq_queue",
        }
        kwargs = {key: value for key, value in values.items() if key in known}
        return cls(**kwargs)

    @property
    def issuer(self) -> str:
        return f"{self.auth_base_url}/connect/{self.app_code}"

    @property
    def authorization_endpoint(self) -> str:
        return f"{self.auth_base_url}/connect/{self.app_code}/authorize"

    @property
    def token_endpoint(self) -> str:
        return f"{self.auth_internal_base_url}/connect/{self.app_code}/token"

    @property
    def app_jwks_uri(self) -> str:
        return f"{self.auth_internal_base_url}/connect/{self.app_code}/jwks"

    @property
    def userinfo_endpoint(self) -> str:
        return f"{self.auth_internal_base_url}/connect/{self.app_code}/userinfo"

    @property
    def introspection_endpoint(self) -> str:
        return f"{self.auth_internal_base_url}/connect/{self.app_code}/introspect"

    @property
    def revocation_endpoint(self) -> str:
        return f"{self.auth_internal_base_url}/connect/{self.app_code}/revoke"

    @property
    def end_session_endpoint(self) -> str:
        return f"{self.auth_base_url}/connect/logout"

    @property
    def logout_jwks_uri(self) -> str:
        if self._logout_jwks_uri_explicit:
            return self._logout_jwks_uri_explicit
        return f"{self.auth_internal_base_url}/connect/jwks"

    @property
    def cas_validate_endpoint(self) -> str:
        return (
            f"{self.auth_internal_base_url}/connect/{self.app_code}/cas/p3/serviceValidate"
        )

    @property
    def cas_login_endpoint(self) -> str:
        return f"{self.auth_base_url}/connect/{self.app_code}/login"

    @property
    def saml_metadata_url(self) -> str:
        return self.saml_idp_metadata_url

    @property
    def jwt_issuer(self) -> str:
        return f"{self.auth_base_url}/connect/{self.app_code}/jwt/sso"

    @property
    def unified_login_endpoint(self) -> str:
        return f"{self.auth_base_url}/connect/{self.app_code}/login"
