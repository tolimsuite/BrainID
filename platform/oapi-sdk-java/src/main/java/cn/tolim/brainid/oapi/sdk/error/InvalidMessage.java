package cn.tolim.brainid.oapi.sdk.error;

/** Permanent error raised when a logout notification message is malformed. */
public class InvalidMessage extends BaseException {
    public InvalidMessage(String message) {
        super("invalid_message", message);
    }

    public InvalidMessage(String message, Throwable cause) {
        super("invalid_message", message, cause);
    }
}
