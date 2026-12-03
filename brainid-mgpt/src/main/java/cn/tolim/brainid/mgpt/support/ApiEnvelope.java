package cn.tolim.brainid.mgpt.support;

public record ApiEnvelope<T>(int code, String message, T data) {

    public static final int SUCCESS = 0;
    public static final int FAIL = 2;

    public static <T> ApiEnvelope<T> success(T data) {
        return new ApiEnvelope<>(SUCCESS, null, data);
    }

    public static <T> ApiEnvelope<T> success() {
        return new ApiEnvelope<>(SUCCESS, null, null);
    }

    public static <T> ApiEnvelope<T> failure(String message) {
        return new ApiEnvelope<>(FAIL, message, null);
    }
}
