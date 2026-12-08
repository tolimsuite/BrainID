package cn.tolim.brainid.protocol.saml2.binding;

import java.util.Base64;

import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;

public final class PostBinding {

    public static final int MAX_XML_BYTES = 262_144;

    private static final int MAX_ENCODED_LENGTH = MAX_XML_BYTES / 3 * 4 + 4;

    public static byte[] decode(String value) {
        if (value == null || value.isBlank()) {
            throw SamlRequestException.invalid("SAMLRequest is required");
        }
        if (value.length() > MAX_ENCODED_LENGTH) {
            throw SamlRequestException.invalid("SAMLRequest exceeds the maximum decoded size");
        }
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!Character.isWhitespace(character)) {
                normalized.append(character);
            }
        }
        byte[] xml;
        try {
            xml = Base64.getDecoder().decode(normalized.toString());
        } catch (IllegalArgumentException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLRequest is not valid base64", e);
        }
        if (xml.length > MAX_XML_BYTES) {
            throw SamlRequestException.invalid("SAMLRequest exceeds the maximum decoded size");
        }
        return xml;
    }

    public static String encode(byte[] xml) {
        if (xml.length > MAX_XML_BYTES) {
            throw new IllegalArgumentException("SAML XML exceeds the maximum size but was " + xml.length + " bytes");
        }
        return Base64.getEncoder().encodeToString(xml);
    }

    private PostBinding() {
    }
}