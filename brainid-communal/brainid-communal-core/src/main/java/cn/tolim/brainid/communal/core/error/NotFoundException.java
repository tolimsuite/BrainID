package cn.tolim.brainid.communal.core.error;

public class NotFoundException extends DomainException {

    private static final long serialVersionUID = 8050264787311735845L;

    public NotFoundException(String code, String message) {
        super(code, message);
    }

    public NotFoundException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
