package cn.tolim.brainid.protocol.saml2.error;

public final class SamlResponderException extends SamlException {

    public SamlResponderException(String code, String message) {
        super(code, SamlStatus.RESPONDER, message);
    }

    public SamlResponderException(String code, String message, Throwable cause) {
        super(code, SamlStatus.RESPONDER, message, cause);
    }
}