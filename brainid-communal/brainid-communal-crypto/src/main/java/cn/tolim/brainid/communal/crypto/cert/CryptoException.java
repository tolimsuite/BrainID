package cn.tolim.brainid.communal.crypto.cert;

public class CryptoException extends Exception {
    private static final long serialVersionUID = -1879905141025077248L;

    public CryptoException() {
        super();
    }

    public CryptoException(String sMessage) {
        super(sMessage);
    }

    public CryptoException(String sMessage, Throwable causeThrowable) {
        super(sMessage, causeThrowable);
    }

    public CryptoException(Throwable causeThrowable) {
        super(causeThrowable);
    }
}
