package cn.tolim.brainid.platform.sdk.client;

public final class BrainIdOidcException extends RuntimeException {

    private final int statusCode;
    private final String error;
    private final String description;

    private BrainIdOidcException(
            int statusCode,
            String error,
            String description,
            String message,
            Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.error = error;
        this.description = description;
    }

    public static BrainIdOidcException oauth(
            int statusCode, String error, String description) {
        String code = error == null || error.isBlank()
                ? "HTTP_" + statusCode
                : error;
        String text = description == null || description.isBlank()
                ? "BrainID OIDC returned " + code
                : "BrainID OIDC returned " + code + ": " + description;
        return new BrainIdOidcException(statusCode, code, description, text, null);
    }

    static BrainIdOidcException http(
            int statusCode, OidcErrorResponse response) {
        String code = response == null ? "HTTP_" + statusCode
                : response.resolvedError(statusCode);
        String description = response == null ? null : response.resolvedDescription();
        return oauth(statusCode, code, description);
    }

    static BrainIdOidcException http(
            int statusCode, OidcErrorResponse response, Throwable cause) {
        String code = response == null ? "HTTP_" + statusCode
                : response.resolvedError(statusCode);
        String description = response == null ? null : response.resolvedDescription();
        String text = description == null || description.isBlank()
                ? "BrainID OIDC returned " + code
                : "BrainID OIDC returned " + code + ": " + description;
        return new BrainIdOidcException(statusCode, code, description, text, cause);
    }

    public static BrainIdOidcException transport(String message, Throwable cause) {
        return new BrainIdOidcException(0, "TRANSPORT_ERROR", null, message, cause);
    }

    public static BrainIdOidcException protocol(String message, Throwable cause) {
        return new BrainIdOidcException(0, "PROTOCOL_ERROR", null, message, cause);
    }

    public int statusCode() {
        return statusCode;
    }

    public String error() {
        return error;
    }

    public String description() {
        return description;
    }

    public boolean isOAuthError() {
        return statusCode > 0
                && !"PROTOCOL_ERROR".equals(error)
                && !"TRANSPORT_ERROR".equals(error);
    }

    public boolean isTransportFailure() {
        return "TRANSPORT_ERROR".equals(error);
    }

    public boolean isProtocolFailure() {
        return "PROTOCOL_ERROR".equals(error);
    }

    public boolean isUnauthorized() {
        return statusCode == 401;
    }

    public boolean isInvalidGrant() {
        return "invalid_grant".equals(error);
    }

    public boolean isInvalidClient() {
        return "invalid_client".equals(error);
    }
}
