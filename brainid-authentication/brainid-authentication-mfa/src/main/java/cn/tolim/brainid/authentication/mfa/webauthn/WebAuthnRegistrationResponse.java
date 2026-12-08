package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.List;

public record WebAuthnRegistrationResponse(
        String credentialId,
        String clientDataJson,
        String attestationObject,
        List<String> transports) {

    public WebAuthnRegistrationResponse {
        transports = transports == null ? List.of() : List.copyOf(transports);
    }
}