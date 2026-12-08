package cn.tolim.brainid.authentication.mfa.totp;

public record TotpSettings(String issuer, int window, int enrollmentLimit) {

    public static final int MAX_WINDOW = 2;
    public static final int MAX_ENROLLMENT_LIMIT = 20;

    public TotpSettings {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer must not be blank");
        }
        issuer = issuer.strip();
        if (window < 0 || window > MAX_WINDOW) {
            throw new IllegalArgumentException("window must be between 0 and " + MAX_WINDOW + " but was " + window);
        }
        if (enrollmentLimit < 1 || enrollmentLimit > MAX_ENROLLMENT_LIMIT) {
            throw new IllegalArgumentException("enrollmentLimit must be between 1 and "
                    + MAX_ENROLLMENT_LIMIT + " but was " + enrollmentLimit);
        }
    }
}