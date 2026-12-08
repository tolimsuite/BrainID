package cn.tolim.brainid.authentication.mfa.credential;

import java.util.Objects;

import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialRecord;

public record NewMfaCredential(
        long accountId,
        MfaCredentialType type,
        String name,
        String secretKeyId,
        String credentialId,
        WebAuthnCredentialRecord webauthn,
        long signCount) {

    public NewMfaCredential {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(name, "name must not be null");
    }
}