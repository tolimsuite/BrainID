package cn.tolim.brainid.oapi.sdk.error;

/**
 * Base exception for all BrainID OAPI SDK failures.
 *
 * <p>Messages and response bodies must never contain client secrets, raw tokens or cookie values.</p>
 */
public class BaseException extends RuntimeException {
    private final String errorCode;

    public BaseException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public BaseException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
