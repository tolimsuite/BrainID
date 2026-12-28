"""Protocol registry mapping configured protocol names to implementations."""

from __future__ import annotations

from typing import Dict, Type

from ..config import ProtocolType
from ..errors import ConfigError
from .base import LoginProtocol, ProtocolContext
from .cas import CasProtocol
from .form import FormProtocol
from .jwt import JwtProtocol
from .oidc import OidcProtocol
from .saml import SamlProtocol


class ProtocolRegistry:
    _protocols: Dict[str, Type[LoginProtocol]] = {
        ProtocolType.OIDC.value: OidcProtocol,
        ProtocolType.CAS.value: CasProtocol,
        ProtocolType.SAML.value: SamlProtocol,
        ProtocolType.JWT.value: JwtProtocol,
        ProtocolType.FORM.value: FormProtocol,
    }

    @classmethod
    def register(cls, name: str, protocol_cls: Type[LoginProtocol]) -> None:
        cls._protocols[str(name).strip().lower()] = protocol_cls

    @classmethod
    def get(cls, name) -> Type[LoginProtocol]:
        key = name.value if isinstance(name, ProtocolType) else str(name).strip().lower()
        protocol_cls = cls._protocols.get(key)
        if protocol_cls is None:
            raise ConfigError(f"unsupported protocol: {key}")
        return protocol_cls

    @classmethod
    def create(cls, name, context: ProtocolContext) -> LoginProtocol:
        return cls.get(name)(context)

    @classmethod
    def names(cls):
        return tuple(sorted(cls._protocols.keys()))


def create_protocol(name, context: ProtocolContext) -> LoginProtocol:
    return ProtocolRegistry.create(name, context)
