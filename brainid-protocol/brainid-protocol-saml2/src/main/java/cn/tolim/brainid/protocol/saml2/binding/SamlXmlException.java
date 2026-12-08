package cn.tolim.brainid.protocol.saml2.binding;

public class SamlXmlException extends RuntimeException {

    public SamlXmlException(String message) {
        super(message);
    }

    public SamlXmlException(String message, Throwable cause) {
        super(message, cause);
    }
}