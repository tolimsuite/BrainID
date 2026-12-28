"""Protocol implementations and registry exports."""

from .base import LoginProtocol, ProtocolContext
from .cas import CasProtocol
from .form import FormProtocol
from .jwt import JwtProtocol
from .oidc import OidcProtocol, verify_oidc_id_token
from .registry import ProtocolRegistry, create_protocol
from .saml import SamlProtocol

__all__ = [
    "LoginProtocol",
    "ProtocolContext",
    "ProtocolRegistry",
    "create_protocol",
    "OidcProtocol",
    "CasProtocol",
    "SamlProtocol",
    "JwtProtocol",
    "FormProtocol",
    "verify_oidc_id_token",
]
