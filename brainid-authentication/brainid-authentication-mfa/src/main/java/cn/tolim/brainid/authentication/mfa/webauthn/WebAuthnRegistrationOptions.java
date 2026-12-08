package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.List;

public record WebAuthnRegistrationOptions(
        RelyingParty rp,
        User user,
        String challenge,
        List<PublicKeyCredentialParameter> pubKeyCredParams,
        long timeout,
        List<WebAuthnCredentialDescriptor> excludeCredentials,
        AuthenticatorSelection authenticatorSelection,
        String attestation) {

    public WebAuthnRegistrationOptions {
        pubKeyCredParams = List.copyOf(pubKeyCredParams);
        excludeCredentials = List.copyOf(excludeCredentials);
    }

    public record RelyingParty(String id, String name) {
    }

    public record User(String id, String name, String displayName) {
    }

    public record PublicKeyCredentialParameter(String type, int alg) {
    }

    public record AuthenticatorSelection(String residentKey, String userVerification) {
    }
}