package cn.tolim.brainid.protocol.scim.error;

import cn.tolim.brainid.communal.core.error.DomainException;

public final class ScimException extends DomainException {

    private final ScimErrorType type;

    private ScimException(ScimErrorType type, String code, String detail) {
        super(code, detail);
        this.type = type;
    }

    public static ScimException invalidFilter(String detail) {
        return new ScimException(ScimErrorType.INVALID_FILTER, ScimErrorCodes.INVALID_FILTER, detail);
    }

    public static ScimException invalidPath(String detail) {
        return new ScimException(ScimErrorType.INVALID_PATH, ScimErrorCodes.INVALID_PATH, detail);
    }

    public static ScimException invalidValue(String detail) {
        return new ScimException(ScimErrorType.INVALID_VALUE, ScimErrorCodes.INVALID_VALUE, detail);
    }

    public static ScimException tenantRequired(String detail) {
        return new ScimException(ScimErrorType.INVALID_VALUE, ScimErrorCodes.TENANT_REQUIRED, detail);
    }

    public static ScimException invalidSyntax(String detail) {
        return new ScimException(ScimErrorType.INVALID_SYNTAX, ScimErrorCodes.INVALID_SYNTAX, detail);
    }

    public static ScimException mutability(String detail) {
        return new ScimException(ScimErrorType.MUTABILITY, ScimErrorCodes.MUTABILITY, detail);
    }

    public static ScimException uniqueness(String detail) {
        return new ScimException(ScimErrorType.UNIQUENESS, ScimErrorCodes.UNIQUENESS, detail);
    }

    public static ScimException tooMany(String detail) {
        return new ScimException(ScimErrorType.TOO_MANY, ScimErrorCodes.TOO_MANY, detail);
    }

    public static ScimException preconditionFailed(String detail) {
        return new ScimException(
                ScimErrorType.PRECONDITION_FAILED, ScimErrorCodes.PRECONDITION_FAILED, detail);
    }

    public static ScimException unsupportedMediaType(String detail) {
        return new ScimException(
                ScimErrorType.UNSUPPORTED_MEDIA_TYPE, ScimErrorCodes.UNSUPPORTED_MEDIA_TYPE, detail);
    }

    public ScimErrorType type() {
        return type;
    }
}