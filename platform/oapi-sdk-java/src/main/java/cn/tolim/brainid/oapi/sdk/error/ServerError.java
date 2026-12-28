package cn.tolim.brainid.oapi.sdk.error;

/** Retryable server-side or transport failure (for example JWKS fetch failure). */
public class ServerError extends BaseException {
    public ServerError(String message) {
        super("server_error", message);
    }

    public ServerError(String message, Throwable cause) {
        super("server_error", message, cause);
    }
}
