package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.List;

public record WebAuthnAuthenticationOptions(
        String challenge,
        long timeout,
        String rpId,
        List<WebAuthnCredentialDescriptor> allowCredentials,
        String userVerification) {

    public WebAuthnAuthenticationOptions {
        allowCredentials = List.copyOf(allowCredentials);
    }
}