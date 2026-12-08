package cn.tolim.brainid.communal.core.error;

public class ValidationException extends DomainException {

    public ValidationException(String code, String message) {
        super(code, message);
    }

    public ValidationException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}