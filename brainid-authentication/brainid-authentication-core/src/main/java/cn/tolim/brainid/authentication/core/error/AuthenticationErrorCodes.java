package cn.tolim.brainid.authentication.core.error;

public final class AuthenticationErrorCodes {

    public static final String AUTHENTICATION_FAILED = "AUTHENTICATION_FAILED";
    public static final String ACCOUNT_DISABLED = "ACCOUNT_DISABLED";
    public static final String UNKNOWN_AUTHENTICATION_PROVIDER = "UNKNOWN_AUTHENTICATION_PROVIDER";
    public static final String CAPTCHA_REJECTED = "CAPTCHA_REJECTED";
    public static final String VERIFICATION_CODE_THROTTLED = "VERIFICATION_CODE_THROTTLED";
    public static final String CODE_SUBJECT_NOT_BOUND = "CODE_SUBJECT_NOT_BOUND";

    private AuthenticationErrorCodes() {
    }
}