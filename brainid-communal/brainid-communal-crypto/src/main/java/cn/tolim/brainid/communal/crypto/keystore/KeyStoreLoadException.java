package cn.tolim.brainid.communal.crypto.keystore;

public class KeyStoreLoadException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public KeyStoreLoadException(String message) {
        super(message);
    }

    public KeyStoreLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
