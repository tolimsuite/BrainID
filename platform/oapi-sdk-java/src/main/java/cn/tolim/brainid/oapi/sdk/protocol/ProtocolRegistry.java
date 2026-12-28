package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.ProtocolType;

/** Factory for the configured application protocol. */
public final class ProtocolRegistry {
    private ProtocolRegistry() {
    }

    public static Protocol create(ProtocolType type) {
        if (type == null) {
            return new OidcProtocol();
        }
        return switch (type) {
            case OIDC -> new OidcProtocol();
            case SAML -> new SamlProtocol();
            case CAS -> new CasProtocol();
            case JWT -> new JwtProtocol();
            case FORM -> new FormProtocol();
        };
    }
}
