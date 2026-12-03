package cn.tolim.brainid.communal.core.error;

public class ConflictException extends DomainException {

    private static final long serialVersionUID = -2419511634240100133L;

    public ConflictException(String code, String message) {
        super(code, message);
    }

    public ConflictException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
