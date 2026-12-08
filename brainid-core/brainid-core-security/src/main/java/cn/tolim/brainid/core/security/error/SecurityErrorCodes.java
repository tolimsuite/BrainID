package cn.tolim.brainid.core.security.error;

public final class SecurityErrorCodes {

    public static final String PERMISSION_DENIED = "PERMISSION_DENIED";
    public static final String ROLE_DENIED = "ROLE_DENIED";
    public static final String ROLE_CODE_TAKEN = "ROLE_CODE_TAKEN";
    public static final String PERMISSION_CODE_TAKEN = "PERMISSION_CODE_TAKEN";
    public static final String ROLE_NOT_FOUND = "ROLE_NOT_FOUND";
    public static final String PERMISSION_NOT_FOUND = "PERMISSION_NOT_FOUND";
    public static final String ACCOUNT_NOT_FOUND = "ACCOUNT_NOT_FOUND";
    public static final String ROLE_ALREADY_ASSIGNED = "ROLE_ALREADY_ASSIGNED";
    public static final String PERMISSION_ALREADY_GRANTED = "PERMISSION_ALREADY_GRANTED";

    private SecurityErrorCodes() {
    }
}