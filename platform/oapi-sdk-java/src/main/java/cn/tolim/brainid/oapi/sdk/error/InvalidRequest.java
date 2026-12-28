package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when an incoming protocol request is malformed or cannot be processed. */
public class InvalidRequest extends BaseException {
    public InvalidRequest(String message) {
        super("invalid_request", message);
    }

    public InvalidRequest(String message, Throwable cause) {
        super("invalid_request", message, cause);
    }
}
