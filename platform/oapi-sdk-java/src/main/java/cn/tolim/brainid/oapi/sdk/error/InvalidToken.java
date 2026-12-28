package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when a JWT fails parsing, signature verification or claim validation. */
public class InvalidToken extends BaseException {
    public InvalidToken(String message) {
        super("invalid_token", message);
    }

    public InvalidToken(String message, Throwable cause) {
        super("invalid_token", message, cause);
    }
}
