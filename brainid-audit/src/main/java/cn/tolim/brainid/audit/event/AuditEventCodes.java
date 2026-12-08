package cn.tolim.brainid.audit.event;

public final class AuditEventCodes {

    public static final String LOGIN_SUCCEEDED = "LOGIN_SUCCEEDED";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String TOKEN_ISSUED = "TOKEN_ISSUED";
    public static final String TOKEN_REVOKED = "TOKEN_REVOKED";
    public static final String ACCOUNT_DISABLED = "ACCOUNT_DISABLED";
    public static final String PERMISSION_CHANGED = "PERMISSION_CHANGED";
    public static final String IDENTITY_LINKED = "IDENTITY_LINKED";
    public static final String PASSWORD_RESET_SUCCEEDED = "PASSWORD_RESET_SUCCEEDED";
    public static final String PASSWORD_RESET_FAILED = "PASSWORD_RESET_FAILED";

    private AuditEventCodes() {
    }
}