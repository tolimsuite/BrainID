package cn.tolim.brainid.communal.core.error;

import java.util.regex.Pattern;

public abstract class DomainException extends RuntimeException {

    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*");

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = requireValidCode(code);
    }

    protected DomainException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = requireValidCode(code);
    }

    public String getCode() {
        return code;
    }

    private static String requireValidCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("code must be UPPER_SNAKE_CASE: " + code);
        }
        return code;
    }
}