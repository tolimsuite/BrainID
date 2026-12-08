package cn.tolim.brainid.communal.web.error;

import java.net.URI;
import java.util.Objects;

import org.springframework.http.HttpStatus;

public record ApiError(URI type, String title, int status, String detail, String code, String traceId) {

    private static final URI DEFAULT_TYPE = URI.create("about:blank");

    public ApiError {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(code, "code must not be null");
    }

    public static ApiError of(HttpStatus status, String code, String detail, String traceId) {
        Objects.requireNonNull(status, "status must not be null");
        return new ApiError(DEFAULT_TYPE, status.getReasonPhrase(), status.value(), detail, code, traceId);
    }
}