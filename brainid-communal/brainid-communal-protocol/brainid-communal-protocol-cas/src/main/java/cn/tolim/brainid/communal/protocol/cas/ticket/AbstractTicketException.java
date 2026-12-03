package cn.tolim.brainid.communal.protocol.cas.ticket;

public abstract class AbstractTicketException {
    String code;
    String msg;
    Throwable throwable;

    public AbstractTicketException(final String code, final Throwable throwable) {
        this.code = code;
        this.throwable = throwable;
    }

    public AbstractTicketException(final String code) {
        this.code = code;
    }

    public AbstractTicketException(final String code, final String msg) {
        this.code = code;
        this.msg = msg;
    }
}
