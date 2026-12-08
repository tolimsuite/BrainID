package cn.tolim.brainid.communal.crypto.totp;

import java.util.Objects;

public record TotpEnrollment(
        String keyId,
        String secretBase32,
        String algorithm,
        int digits,
        int periodSeconds) {

    public TotpEnrollment {
        Objects.requireNonNull(keyId, "keyId must not be null");
        Objects.requireNonNull(secretBase32, "secretBase32 must not be null");
        Objects.requireNonNull(algorithm, "algorithm must not be null");
    }

    @Override
    public String toString() {
        return "TotpEnrollment[keyId=" + keyId + ", algorithm=" + algorithm
                + ", digits=" + digits + ", periodSeconds=" + periodSeconds + "]";
    }
}