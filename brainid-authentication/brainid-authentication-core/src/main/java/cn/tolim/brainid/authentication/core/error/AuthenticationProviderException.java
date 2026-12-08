package cn.tolim.brainid.authentication.core.error;

public final class AuthenticationProviderException extends RuntimeException {

    public AuthenticationProviderException(String provider, Throwable cause) {
        super("authentication provider failed: " + provider, cause);
    }

    public AuthenticationProviderException(String provider, String message, Throwable cause) {
        super("authentication provider " + provider + " failed: " + message, cause);
    }
}