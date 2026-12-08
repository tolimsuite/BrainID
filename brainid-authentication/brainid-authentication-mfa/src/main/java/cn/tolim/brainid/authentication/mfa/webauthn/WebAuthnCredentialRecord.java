package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.List;

public record WebAuthnCredentialRecord(
        String attestationObject,
        String clientDataJson,
        List<String> transports,
        boolean userVerificationInitialized,
        boolean backupEligible,
        boolean backedUp) {

    public WebAuthnCredentialRecord {
        transports = transports == null ? List.of() : List.copyOf(transports);
    }
}