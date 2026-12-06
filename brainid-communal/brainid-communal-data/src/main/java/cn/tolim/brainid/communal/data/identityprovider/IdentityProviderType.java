package cn.tolim.brainid.communal.data.identityprovider;

public enum IdentityProviderType {

    FACE("face"),
    IDV("idv");

    private final String code;

    IdentityProviderType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static IdentityProviderType fromCode(String code) {
        for (IdentityProviderType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown identity provider type: " + code);
    }
}