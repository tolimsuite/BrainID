package cn.tolim.brainid.authentication.mfa.credential;

import java.time.Instant;
import java.util.Objects;

import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialRecord;

public record MfaCredential(
        long id,
        long accountId,
        MfaCredentialType type,
        String name,
        String secretKeyId,
        String credentialId,
        WebAuthnCredentialRecord webauthn,
        long signCount,
        boolean disabled,
        Instant lastUsedAt,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public MfaCredential {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(name, "name must not be null");
        switch (type) {
            case TOTP -> {
                if (secretKeyId == null || secretKeyId.isBlank()) {
                    throw new IllegalArgumentException("a totp credential requires a managed key id");
                }
                if (credentialId != null || webauthn != null) {
                    throw new IllegalArgumentException("a totp credential cannot carry webauthn material");
                }
            }
            case WEBAUTHN -> {
                if (credentialId == null || credentialId.isBlank()) {
                    throw new IllegalArgumentException("a webauthn credential requires a credential id");
                }
                Objects.requireNonNull(webauthn, "a webauthn credential requires a stored credential record");
                if (secretKeyId != null) {
                    throw new IllegalArgumentException("a webauthn credential cannot carry a managed key id");
                }
            }
        }
    }
}