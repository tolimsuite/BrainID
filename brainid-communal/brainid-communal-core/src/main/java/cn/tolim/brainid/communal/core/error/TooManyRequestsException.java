package cn.tolim.brainid.communal.core.error;

public class TooManyRequestsException extends DomainException {

    public TooManyRequestsException(String code, String message) {
        super(code, message);
    }

    public TooManyRequestsException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}