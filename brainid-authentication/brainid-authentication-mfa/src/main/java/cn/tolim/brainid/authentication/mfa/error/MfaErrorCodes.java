package cn.tolim.brainid.authentication.mfa.error;

public final class MfaErrorCodes {

    public static final String MFA_CODE_INVALID = "MFA_CODE_INVALID";
    public static final String MFA_CODE_USED = "MFA_CODE_USED";
    public static final String MFA_ACCOUNT_NOT_FOUND = "MFA_ACCOUNT_NOT_FOUND";
    public static final String MFA_CREDENTIAL_NOT_FOUND = "MFA_CREDENTIAL_NOT_FOUND";
    public static final String MFA_CREDENTIAL_NAME_TAKEN = "MFA_CREDENTIAL_NAME_TAKEN";
    public static final String MFA_CREDENTIAL_NAME_INVALID = "MFA_CREDENTIAL_NAME_INVALID";
    public static final String MFA_CREDENTIAL_ALREADY_REGISTERED = "MFA_CREDENTIAL_ALREADY_REGISTERED";
    public static final String MFA_CREDENTIAL_FACTOR_MISMATCH = "MFA_CREDENTIAL_FACTOR_MISMATCH";
    public static final String MFA_ENROLLMENT_LIMIT_REACHED = "MFA_ENROLLMENT_LIMIT_REACHED";
    public static final String MFA_CHALLENGE_INVALID = "MFA_CHALLENGE_INVALID";
    public static final String MFA_WEBAUTHN_REQUEST_INVALID = "MFA_WEBAUTHN_REQUEST_INVALID";
    public static final String MFA_WEBAUTHN_REGISTRATION_INVALID = "MFA_WEBAUTHN_REGISTRATION_INVALID";
    public static final String MFA_ASSERTION_INVALID = "MFA_ASSERTION_INVALID";

    private MfaErrorCodes() {
    }
}