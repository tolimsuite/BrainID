package cn.tolim.brainid.sso.sessionapi;

public enum SessionFactor {

    PASSWORD("password"),
    TOTP("totp"),
    EMAIL_OTP("email_otp"),
    SMS_OTP("sms_otp");

    private final String wire;

    SessionFactor(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    static SessionFactor fromWire(String wire) {
        for (SessionFactor factor : values()) {
            if (factor.wire.equals(wire)) {
                return factor;
            }
        }
        throw new IllegalArgumentException("Unsupported session factor: " + wire);
    }
}