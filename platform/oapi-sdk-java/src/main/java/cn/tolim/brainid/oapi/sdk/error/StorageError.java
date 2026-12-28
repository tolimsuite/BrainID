package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when a session, pending login or revocation store operation fails. */
public class StorageError extends BaseException {
    public StorageError(String message) {
        super("storage_error", message);
    }

    public StorageError(String message, Throwable cause) {
        super("storage_error", message, cause);
    }
}
