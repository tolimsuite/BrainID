package cn.tolim.brainid.protocol.oauth2.audit;

public final class ProtocolAuditCodes {

    public static final String TOKEN_ISSUED = "TOKEN_ISSUED";
    public static final String TOKEN_REVOKED = "TOKEN_REVOKED";
    public static final String TOKEN_INTROSPECTED = "TOKEN_INTROSPECTED";
    public static final String TOKEN_REQUEST_REJECTED = "TOKEN_REQUEST_REJECTED";
    public static final String CLIENT_AUTHENTICATION_REJECTED = "CLIENT_AUTHENTICATION_REJECTED";
    public static final String SESSION_LOGGED_OUT = "SESSION_LOGGED_OUT";
    public static final String SESSION_LOGOUT_REJECTED = "SESSION_LOGOUT_REJECTED";

    private ProtocolAuditCodes() {
    }
}