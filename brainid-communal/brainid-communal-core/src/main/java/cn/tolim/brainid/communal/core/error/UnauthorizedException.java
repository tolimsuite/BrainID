package cn.tolim.brainid.communal.core.error;

public class UnauthorizedException extends DomainException {

    private static final long serialVersionUID = 3117097834106231567L;

    public UnauthorizedException(String code, String message) {
        super(code, message);
    }
}