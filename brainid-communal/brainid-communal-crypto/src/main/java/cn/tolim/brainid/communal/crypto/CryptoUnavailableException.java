package cn.tolim.brainid.communal.crypto;

public final class CryptoUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CryptoUnavailableException(String message) {
        super(message);
    }

    public CryptoUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
