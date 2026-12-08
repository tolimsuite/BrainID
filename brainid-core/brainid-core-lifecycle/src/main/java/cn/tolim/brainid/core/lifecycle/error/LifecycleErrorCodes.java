package cn.tolim.brainid.core.lifecycle.error;

public final class LifecycleErrorCodes {

    public static final String INVITATION_TOKEN_INVALID = "INVITATION_TOKEN_INVALID";
    public static final String INVITATION_TOKEN_EXPIRED = "INVITATION_TOKEN_EXPIRED";
    public static final String INVITATION_TOKEN_USED = "INVITATION_TOKEN_USED";
    public static final String TOKEN_INVALID = "TOKEN_INVALID";
    public static final String TOKEN_EXPIRED = "TOKEN_EXPIRED";
    public static final String TOKEN_USED = "TOKEN_USED";
    public static final String PASSWORD_REUSED = "PASSWORD_REUSED";
    public static final String CURRENT_PASSWORD_INCORRECT = "CURRENT_PASSWORD_INCORRECT";
    public static final String PASSWORD_CREDENTIAL_NOT_FOUND = "PASSWORD_CREDENTIAL_NOT_FOUND";

    private LifecycleErrorCodes() {
    }
}