package cn.tolim.brainid.protocol.saml2.error;

public final class SamlRequestException extends SamlException {

    public SamlRequestException(String code, String statusCode, String message) {
        super(code, statusCode, message);
    }

    public SamlRequestException(String code, String statusCode, String message, Throwable cause) {
        super(code, statusCode, message, cause);
    }

    public static SamlRequestException invalid(String message) {
        return new SamlRequestException(SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, message);
    }
}