package cn.tolim.brainid.communal.authentication.social.oauth.exception;

import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthSource;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;

import java.io.Serial;

public class AuthException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = -8844734613557245722L;

    private final int errorCode;
    private final String errorMsg;

    public AuthException(String errorMsg) {
        this(AuthResponseStatus.FAILURE.getCode(), errorMsg);
    }

    public AuthException(String errorMsg, AuthSource source) {
        this(AuthResponseStatus.FAILURE.getCode(), errorMsg, source);
    }

    public AuthException(int errorCode, String errorMsg) {
        super(errorMsg);
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
    }

    public AuthException(AuthResponseStatus status) {
        this(status.getCode(), status.getMsg());
    }

    public AuthException(int errorCode, String errorMsg, AuthSource source) {
        this(errorCode, String.format("%s [%s]", errorMsg, source.getName()));
    }

    public AuthException(AuthResponseStatus status, AuthSource source) {
        this(status.getCode(), status.getMsg(), source);
    }

    public AuthException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = AuthResponseStatus.FAILURE.getCode();
        this.errorMsg = message;
    }

    public AuthException(Throwable cause) {
        super(cause);
        this.errorCode = AuthResponseStatus.FAILURE.getCode();
        this.errorMsg = getMessage();
    }

    public int getErrorCode() {
        return errorCode;
    }

    public String getErrorMsg() {
        return errorMsg;
    }
}
