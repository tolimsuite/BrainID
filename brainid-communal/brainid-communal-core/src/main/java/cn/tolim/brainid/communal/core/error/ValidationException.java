package cn.tolim.brainid.communal.core.error;

public class ValidationException extends DomainException {

    private static final long serialVersionUID = -6136973260287626011L;

    public ValidationException(String code, String message) {
        super(code, message);
    }

    public ValidationException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
