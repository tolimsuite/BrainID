package cn.tolim.brainid.protocol.saml2.binding;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;

public final class RedirectBinding {

    public static final int MAX_XML_BYTES = 262_144;

    private static final String SIGNATURE_PARAMETER = "Signature=";

    public static byte[] decode(String value) {
        if (value == null || value.isBlank()) {
            throw SamlRequestException.invalid("SAMLRequest is required");
        }
        return inflate(decodeBase64(value));
    }

    public static String encode(byte[] xml) {
        try (ByteArrayOutputStream compressed = new ByteArrayOutputStream();
             DeflaterOutputStream deflater = new DeflaterOutputStream(
                     compressed, new Deflater(Deflater.DEFAULT_COMPRESSION, true))) {
            deflater.write(xml);
            deflater.finish();
            return Base64.getEncoder().encodeToString(compressed.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("cannot compress a SAML redirect binding message", e);
        }
    }

    public static String signedContent(String rawQuery) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            throw new IllegalArgumentException("rawQuery must not be empty");
        }
        List<String> kept = new ArrayList<>();
        for (String parameter : rawQuery.split("&", -1)) {
            if (!parameter.startsWith(SIGNATURE_PARAMETER)) {
                kept.add(parameter);
            }
        }
        return String.join("&", kept);
    }

    private static byte[] decodeBase64(String value) {
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == ' ') {
                normalized.append('+');
            } else if (!Character.isWhitespace(character)) {
                normalized.append(character);
            }
        }
        try {
            return Base64.getDecoder().decode(normalized.toString());
        } catch (IllegalArgumentException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLRequest is not valid base64", e);
        }
    }

    private static byte[] inflate(byte[] compressed) {
        if (compressed.length > MAX_XML_BYTES) {
            throw SamlRequestException.invalid("SAMLRequest exceeds the maximum decoded size");
        }
        try (InflaterInputStream inflater = new InflaterInputStream(
                new ByteArrayInputStream(compressed), new Inflater(true));
             ByteArrayOutputStream xml = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = inflater.read(buffer)) != -1) {
                xml.write(buffer, 0, read);
                if (xml.size() > MAX_XML_BYTES) {
                    throw SamlRequestException.invalid("SAMLRequest exceeds the maximum decoded size");
                }
            }
            return xml.toByteArray();
        } catch (IOException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLRequest is not valid deflate data", e);
        }
    }

    private RedirectBinding() {
    }
}