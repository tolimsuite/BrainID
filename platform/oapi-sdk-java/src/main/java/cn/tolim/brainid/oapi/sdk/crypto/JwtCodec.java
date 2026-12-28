package cn.tolim.brainid.oapi.sdk.crypto;

import cn.tolim.brainid.oapi.sdk.error.InvalidToken;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/** JWT compact serialization decoding. */
public final class JwtCodec {
    private JwtCodec() {
    }

    public static final class DecodedJwt {
        private final String headerPart;
        private final String payloadPart;
        private final Map<String, Object> header;
        private final Map<String, Object> payload;
        private final byte[] signature;

        DecodedJwt(String headerPart, String payloadPart, Map<String, Object> header,
                   Map<String, Object> payload, byte[] signature) {
            this.headerPart = headerPart;
            this.payloadPart = payloadPart;
            this.header = header;
            this.payload = payload;
            this.signature = signature;
        }

        public String headerPart() {
            return headerPart;
        }

        public String payloadPart() {
            return payloadPart;
        }

        public Map<String, Object> header() {
            return header;
        }

        public Map<String, Object> payload() {
            return payload;
        }

        public byte[] signature() {
            return signature;
        }

        public byte[] signingInput() {
            return (headerPart + "." + payloadPart).getBytes(StandardCharsets.US_ASCII);
        }

        public String headerString(String name) {
            Object value = header.get(name);
            return value instanceof String string ? string : null;
        }
    }

    public static DecodedJwt decode(String token) {
        if (token == null || token.isEmpty()) {
            throw new InvalidToken("missing jwt");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new InvalidToken("jwt must have three segments");
        }
        if (parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
            throw new InvalidToken("jwt segment is empty");
        }
        byte[] headerBytes;
        byte[] payloadBytes;
        byte[] signatureBytes;
        try {
            headerBytes = Crypto.base64UrlDecode(parts[0]);
            payloadBytes = Crypto.base64UrlDecode(parts[1]);
            signatureBytes = Crypto.base64UrlDecode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new InvalidToken("invalid base64url in jwt");
        }
        Object headerValue;
        Object payloadValue;
        try {
            headerValue = Json.parse(new String(headerBytes, StandardCharsets.UTF_8));
            payloadValue = Json.parse(new String(payloadBytes, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid json in jwt");
        }
        Map<String, Object> header = Json.asObject(headerValue);
        Map<String, Object> payload = Json.asObject(payloadValue);
        if (header == null || payload == null) {
            throw new InvalidToken("jwt header and payload must be json objects");
        }
        return new DecodedJwt(parts[0], parts[1], header, payload, signatureBytes);
    }
}
