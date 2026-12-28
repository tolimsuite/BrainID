package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when the BrainID Open API returns a non-success response or is unreachable. */
public class OpenApiError extends BaseException {
    private final int httpStatus;
    private final String code;
    private final String msg;
    private final String responseBody;

    public OpenApiError(int httpStatus, String code, String msg, String responseBody) {
        super("open_api_error", buildMessage(httpStatus, code, msg, responseBody));
        this.httpStatus = httpStatus;
        this.code = code;
        this.msg = msg;
        this.responseBody = responseBody;
    }

    public OpenApiError(int httpStatus, String code, String msg, String responseBody, Throwable cause) {
        super("open_api_error", buildMessage(httpStatus, code, msg, responseBody), cause);
        this.httpStatus = httpStatus;
        this.code = code;
        this.msg = msg;
        this.responseBody = responseBody;
    }

    private static String buildMessage(int httpStatus, String code, String msg, String responseBody) {
        StringBuilder builder = new StringBuilder("Open API request failed");
        if (httpStatus > 0) {
            builder.append(" (HTTP ").append(httpStatus).append(')');
        }
        if (code != null && !code.isEmpty()) {
            builder.append(" code=").append(code);
        }
        if (msg != null && !msg.isEmpty()) {
            builder.append(": ").append(msg);
        } else if (responseBody != null && !responseBody.isEmpty()) {
            String snippet = responseBody.length() > 300 ? responseBody.substring(0, 300) + "..." : responseBody;
            builder.append(": ").append(snippet);
        }
        return builder.toString();
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }

    public String getResponseBody() {
        return responseBody;
    }
}
