package cn.tolim.brainid.communal.data.identityverification;

import java.time.Instant;

public record IdentityVerification(
        String id,
        String instId,
        String userId,
        IdentityVerificationType type,
        String provider,
        IdentityVerificationStatus status,
        Double score,
        String reference,
        String detail,
        String createdBy,
        Instant createdDate) {

    public static final int DETAIL_MAX_LENGTH = 512;

    public IdentityVerification {
        if (detail != null && detail.length() > DETAIL_MAX_LENGTH) {
            detail = detail.substring(0, DETAIL_MAX_LENGTH);
        }
    }
}