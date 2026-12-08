package cn.tolim.brainid.protocol.saml2.error;

public class SamlException extends RuntimeException {

    private final String code;
    private final String statusCode;

    protected SamlException(String code, String statusCode, String message) {
        super(message);
        this.code = code;
        this.statusCode = statusCode;
    }

    protected SamlException(String code, String statusCode, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.statusCode = statusCode;
    }

    public String code() {
        return code;
    }

    public String statusCode() {
        return statusCode;
    }
}