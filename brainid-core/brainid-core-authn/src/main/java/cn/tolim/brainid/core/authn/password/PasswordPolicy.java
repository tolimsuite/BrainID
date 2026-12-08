package cn.tolim.brainid.core.authn.password;

import java.util.Objects;

import cn.tolim.brainid.core.authn.error.AuthnErrorCodes;
import cn.tolim.brainid.communal.core.error.ValidationException;

public final class PasswordPolicy {

    public static final int DEFAULT_MIN_LENGTH = 12;
    public static final int DEFAULT_MAX_LENGTH = 128;

    private final int minLength;
    private final int maxLength;

    public PasswordPolicy(int minLength, int maxLength) {
        if (minLength < 1) {
            throw new IllegalArgumentException("minLength must be at least 1: " + minLength);
        }
        if (maxLength < minLength) {
            throw new IllegalArgumentException("maxLength must be at least minLength: " + maxLength);
        }
        this.minLength = minLength;
        this.maxLength = maxLength;
    }

    public void validate(String password) {
        Objects.requireNonNull(password, "password must not be null");
        int length = password.codePointCount(0, password.length());
        if (length < minLength) {
            throw new ValidationException(
                    AuthnErrorCodes.PASSWORD_TOO_SHORT,
                    "password must be at least " + minLength + " characters");
        }
        if (length > maxLength) {
            throw new ValidationException(
                    AuthnErrorCodes.PASSWORD_TOO_LONG,
                    "password must be at most " + maxLength + " characters");
        }
    }

    public int minLength() {
        return minLength;
    }

    public int maxLength() {
        return maxLength;
    }
}