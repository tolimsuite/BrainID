package cn.tolim.brainid.communal.protocol.oauth20.jwt;

import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.SignatureVerifier;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.Signer;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.CharBuffer;

import static cn.tolim.brainid.communal.protocol.oauth20.jwt.JwtAlgorithms.sigAlg;
import static cn.tolim.brainid.communal.protocol.oauth20.jwt.codec.Codecs.*;

public class JwtHelper {
    static byte[] PERIOD = utf8Encode(".");

    public static Jwt decode(String token) {
        int firstPeriod = token.indexOf('.');
        int lastPeriod = token.lastIndexOf('.');

        if (firstPeriod <= 0 || lastPeriod <= firstPeriod) {
            throw new IllegalArgumentException("JWT must have 3 tokens");
        }
        CharBuffer buffer = CharBuffer.wrap(token, 0, firstPeriod);
        JwtHeader header = JwtHeaderHelper.create(buffer.toString());

        buffer.limit(lastPeriod).position(firstPeriod + 1);
        byte[] claims = b64UrlDecode(buffer);
        boolean emptyCrypto = lastPeriod == token.length() - 1;

        byte[] crypto;

        if (emptyCrypto) {
            if (!"none".equals(header.parameters.alg)) {
                throw new IllegalArgumentException("Signed or encrypted token must have non-empty crypto segment");
            }
            crypto = new byte[0];
        } else {
            buffer.limit(token.length()).position(lastPeriod + 1);
            crypto = b64UrlDecode(buffer);
        }
        return new JwtImpl(header, claims, crypto);
    }

    public static Jwt decodeAndVerify(String token, SignatureVerifier verifier) {
        Jwt jwt = decode(token);
        jwt.verifySignature(verifier);

        return jwt;
    }

    public static Jwt encode(CharSequence content, Signer signer) {
        JwtHeader header = JwtHeaderHelper.create(signer);
        byte[] claims = utf8Encode(content);
        byte[] crypto = signer.sign(concat(b64UrlEncode(header.bytes()), PERIOD, b64UrlEncode(claims)));
        return new JwtImpl(header, claims, crypto);
    }
}

class JwtHeaderHelper {
    private static final JsonFactory f = new JsonFactory();

    static JwtHeader create(String header) {
        byte[] bytes = b64UrlDecode(header);
        return new JwtHeader(bytes, parseParams(bytes));
    }

    static JwtHeader create(Signer signer) {
        HeaderParameters p = new HeaderParameters(sigAlg(signer.algorithm()), null, null);
        return new JwtHeader(serializeParams(p), p);
    }

    static JwtHeader create(String alg, String enc, byte[] iv) {
        HeaderParameters p = new HeaderParameters(alg, enc, utf8Decode(b64UrlEncode(iv)));
        return new JwtHeader(serializeParams(p), p);
    }

    static HeaderParameters parseParams(byte[] header) {
        JsonParser jp = null;
        try {
            jp = f.createParser(header);
            String alg = null, enc = null, iv = null;
            jp.nextToken();
            while (jp.nextToken() != JsonToken.END_OBJECT) {
                String fieldname = jp.currentName();
                jp.nextToken();
                if (!JsonToken.VALUE_STRING.equals(jp.getCurrentToken())) {
                    throw new IllegalArgumentException("Header fields must be strings");
                }
                String value = jp.getText();
                if ("alg".equals(fieldname)) {
                    if (alg != null) {
                        throw new IllegalArgumentException("Duplicate 'alg' field");
                    }
                    alg = value;
                } else if ("enc".equals(fieldname)) {
                    if (enc != null) {
                        throw new IllegalArgumentException("Duplicate 'enc' field");
                    }
                    enc = value;
                }
                if ("iv".equals(fieldname)) {
                    if (iv != null) {
                        throw new IllegalArgumentException("Duplicate 'iv' field");
                    }
                    iv = jp.nextToken().asString();
                } else if ("typ".equals(fieldname)) {
                    if (!"JWT".equalsIgnoreCase(value)) {
                        throw new IllegalArgumentException("typ is not \"JWT\"");
                    }
                }
            }

            return new HeaderParameters(alg, enc, iv);
        } catch (IOException io) {
            throw new RuntimeException(io);
        } finally {
            if (jp != null) {
                try {
                    jp.close();
                } catch (IOException ignore) {
                }
            }
        }
    }

    private static byte[] serializeParams(HeaderParameters params) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        JsonGenerator g = null;

        try {
            g = f.createGenerator(baos);
            g.writeStartObject();
            g.writeStringField("alg", params.alg);
            if (params.enc != null) {
                g.writeStringField("enc", params.enc);
            }
            if (params.iv != null) {
                g.writeStringField("iv", params.iv);
            }
            g.writeEndObject();
            g.flush();

            return baos.toByteArray();
        } catch (IOException io) {
            throw new RuntimeException(io);
        } finally {
            if (g != null) {
                try {
                    g.close();
                } catch (IOException ignore) {
                }
            }
        }

    }
}

class JwtHeader implements BinaryFormat {
    final HeaderParameters parameters;
    private final byte[] bytes;

    JwtHeader(byte[] bytes, HeaderParameters parameters) {
        this.bytes = bytes;
        this.parameters = parameters;
    }

    @Override
    public byte[] bytes() {
        return bytes;
    }

    @Override
    public String toString() {
        return utf8Decode(bytes);
    }
}

class HeaderParameters {
    final String alg;
    final String enc;
    final String iv;

    HeaderParameters(String alg) {
        this(alg, null, null);
    }

    HeaderParameters(String alg, String enc, String iv) {
        if (alg == null) {
            throw new IllegalArgumentException("alg is required");
        }
        this.alg = alg;
        this.enc = enc;
        this.iv = iv;
    }

}

class JwtImpl implements Jwt {
    private final JwtHeader header;
    private final byte[] content;
    private final byte[] crypto;
    private String claims;

    JwtImpl(JwtHeader header, byte[] content, byte[] crypto) {
        this.header = header;
        this.content = content;
        this.crypto = crypto;
        claims = utf8Decode(content);
    }

    @Override
    public void verifySignature(SignatureVerifier verifier) {
        verifier.verify(signingInput(), crypto);
    }

    private byte[] signingInput() {
        return concat(b64UrlEncode(header.bytes()), JwtHelper.PERIOD, b64UrlEncode(content));
    }

    @Override
    public byte[] bytes() {
        return concat(b64UrlEncode(header.bytes()), JwtHelper.PERIOD, b64UrlEncode(content), JwtHelper.PERIOD, b64UrlEncode(crypto));
    }

    @Override
    public String getClaims() {
        return utf8Decode(content);
    }

    @Override
    public String getEncoded() {
        return utf8Decode(bytes());
    }

    @Override
    public String toString() {
        return header + " " + claims + " [" + crypto.length + " crypto bytes]";
    }
}
