package cn.tolim.brainid.communal.data.identityverification;

public enum IdentityVerificationType {

    FACE("face"),
    IDV("idv");

    private final String code;

    IdentityVerificationType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static IdentityVerificationType fromCode(String code) {
        for (IdentityVerificationType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown identity verification type: " + code);
    }
}