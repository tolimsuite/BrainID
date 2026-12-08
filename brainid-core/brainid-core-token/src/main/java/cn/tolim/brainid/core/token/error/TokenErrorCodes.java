package cn.tolim.brainid.core.token.error;

public final class TokenErrorCodes {

    public static final String TOKEN_INVALID = "TOKEN_INVALID";
    public static final String TOKEN_EXPIRED = "TOKEN_EXPIRED";
    public static final String TOKEN_REVOKED = "TOKEN_REVOKED";
    public static final String REFRESH_REUSE_DETECTED = "REFRESH_REUSE_DETECTED";
    public static final String TOKEN_DUPLICATE = "TOKEN_DUPLICATE";
    public static final String PAT_NOT_FOUND = "PAT_NOT_FOUND";
    public static final String PAT_INVALID = "PAT_INVALID";
    public static final String PAT_ACCOUNT_NOT_FOUND = "PAT_ACCOUNT_NOT_FOUND";

    private TokenErrorCodes() {
    }
}