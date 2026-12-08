package cn.tolim.brainid.authentication.mfa.credential;

public enum MfaCredentialType {

    TOTP("totp"),
    WEBAUTHN("webauthn");

    private final String databaseValue;

    MfaCredentialType(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static MfaCredentialType fromDatabase(String value) {
        for (MfaCredentialType type : values()) {
            if (type.databaseValue.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown mfa credential type: " + value);
    }
}