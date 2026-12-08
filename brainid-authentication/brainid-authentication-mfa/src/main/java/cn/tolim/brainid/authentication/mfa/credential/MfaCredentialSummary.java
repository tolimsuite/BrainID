package cn.tolim.brainid.authentication.mfa.credential;

import java.time.Instant;

public record MfaCredentialSummary(
        long id,
        MfaCredentialType type,
        String name,
        boolean disabled,
        Instant lastUsedAt,
        Instant createdAt) {

    public static MfaCredentialSummary of(MfaCredential credential) {
        return new MfaCredentialSummary(
                credential.id(),
                credential.type(),
                credential.name(),
                credential.disabled(),
                credential.lastUsedAt(),
                credential.createdAt());
    }
}