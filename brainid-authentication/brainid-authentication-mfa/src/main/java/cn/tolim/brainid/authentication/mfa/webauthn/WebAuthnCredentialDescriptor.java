package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.List;

public record WebAuthnCredentialDescriptor(String type, String id, List<String> transports) {

    public WebAuthnCredentialDescriptor {
        transports = transports == null ? List.of() : List.copyOf(transports);
    }
}