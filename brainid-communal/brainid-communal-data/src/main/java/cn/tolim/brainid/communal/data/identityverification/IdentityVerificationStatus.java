package cn.tolim.brainid.communal.data.identityverification;

public enum IdentityVerificationStatus {

    PENDING("pending"),
    VERIFIED("verified"),
    FAILED("failed");

    private final String code;

    IdentityVerificationStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static IdentityVerificationStatus fromCode(String code) {
        for (IdentityVerificationStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown identity verification status: " + code);
    }
}