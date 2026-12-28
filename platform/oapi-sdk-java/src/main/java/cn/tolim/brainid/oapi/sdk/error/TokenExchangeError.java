package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when the authorization-code token exchange fails. */
public class TokenExchangeError extends BaseException {
    private final int httpStatus;
    private final String error;
    private final String errorDescription;

    public TokenExchangeError(int httpStatus, String error, String errorDescription) {
        super("token_exchange_error", buildMessage(httpStatus, error, errorDescription));
        this.httpStatus = httpStatus;
        this.error = error;
        this.errorDescription = errorDescription;
    }

    private static String buildMessage(int httpStatus, String error, String errorDescription) {
        StringBuilder builder = new StringBuilder("token exchange failed (HTTP ").append(httpStatus).append(')');
        if (error != null && !error.isEmpty()) {
            builder.append(": ").append(error);
        }
        if (errorDescription != null && !errorDescription.isEmpty()) {
            builder.append(" - ").append(errorDescription);
        }
        return builder.toString();
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getError() {
        return error;
    }

    public String getErrorDescription() {
        return errorDescription;
    }
}
