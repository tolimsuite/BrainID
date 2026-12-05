package cn.tolim.brainid.platform.sdk.core;

public final class BrainIdCoreException extends RuntimeException {

    private final int statusCode;
    private final String errorCode;
    private final String detail;

    public BrainIdCoreException(int statusCode, String errorCode, String detail) {
        this(statusCode, errorCode, detail, null);
    }

    public BrainIdCoreException(
            int statusCode, String errorCode, String detail, Throwable cause) {
        super(message(statusCode, errorCode, detail), cause);
        this.statusCode = statusCode;
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public int statusCode() {
        return statusCode;
    }

    public String errorCode() {
        return errorCode;
    }

    public String detail() {
        return detail;
    }

    private static String message(int statusCode, String errorCode, String detail) {
        StringBuilder message = new StringBuilder("BrainID admin API");
        if (statusCode > 0) {
            message.append(" returned HTTP ").append(statusCode);
        }
        if (errorCode != null && !errorCode.isBlank()) {
            message.append(' ').append(errorCode);
        }
        if (detail != null && !detail.isBlank()) {
            message.append(statusCode > 0 ? ": " : " ").append(detail);
        }
        return message.toString();
    }
}