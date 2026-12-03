package cn.tolim.brainid.communal.core.error;

public abstract class DomainException extends RuntimeException {

    private static final long serialVersionUID = -2147951391027006828L;

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    protected DomainException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
