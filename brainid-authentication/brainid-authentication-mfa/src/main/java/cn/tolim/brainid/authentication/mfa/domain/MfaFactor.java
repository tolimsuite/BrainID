package cn.tolim.brainid.authentication.mfa.domain;

public enum MfaFactor {

    RECOVERY_CODE(true),
    EMAIL_CODE(true),
    SMS_CODE(true),
    TOTP(true),
    WEBAUTHN(true);

    private final boolean supported;

    MfaFactor(boolean supported) {
        this.supported = supported;
    }

    public boolean supported() {
        return supported;
    }
}