package cn.tolim.brainid.oapi.sdk.crypto;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPrivateCrtKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/** Pure JDK PEM / DER / JWK key and certificate parsing helpers. */
public final class PemSupport {
    private PemSupport() {
    }

    public static X509Certificate parseCertificate(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("empty certificate");
        }
        String base64 = value.contains("BEGIN")
                ? stripPem(value)
                : value.replaceAll("\\s", "");
        byte[] der = decodeStandardBase64(base64);
        try {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate certificate = (X509Certificate) factory.generateCertificate(
                    new ByteArrayInputStream(der));
            if (certificate == null) {
                throw new IllegalArgumentException("invalid certificate");
            }
            return certificate;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid certificate");
        }
    }

    public static RSAPublicKey parseRsaPublicKey(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("empty public key");
        }
        String trimmed = value.trim();
        try {
            if (trimmed.startsWith("{")) {
                Map<String, Object> json = Json.asObject(Json.parse(trimmed));
                if (json == null) {
                    throw new IllegalArgumentException("invalid JWK");
                }
                Map<String, Object> jwk = json;
                if (json.get("keys") instanceof List<?> keys) {
                    jwk = null;
                    for (Object item : keys) {
                        Map<String, Object> candidate = Json.asObject(item);
                        if (candidate != null && "RSA".equals(candidate.get("kty"))) {
                            jwk = candidate;
                            break;
                        }
                    }
                }
                if (jwk == null || !"RSA".equals(jwk.get("kty"))) {
                    throw new IllegalArgumentException("invalid RSA JWK");
                }
                String n = Json.asString(jwk.get("n"));
                String e = Json.asString(jwk.get("e"));
                if (n == null || e == null) {
                    throw new IllegalArgumentException("invalid RSA JWK");
                }
                BigInteger modulus = new BigInteger(1, Crypto.base64UrlDecode(n));
                BigInteger exponent = new BigInteger(1, Crypto.base64UrlDecode(e));
                PublicKey key = KeyFactory.getInstance("RSA")
                        .generatePublic(new RSAPublicKeySpec(modulus, exponent));
                return (RSAPublicKey) key;
            }
            if (trimmed.contains("BEGIN CERTIFICATE")) {
                PublicKey key = parseCertificate(trimmed).getPublicKey();
                if (key instanceof RSAPublicKey rsa) {
                    return rsa;
                }
                throw new IllegalArgumentException("certificate key is not RSA");
            }
            if (trimmed.contains("BEGIN RSA PUBLIC KEY")) {
                DerSequence sequence = DerSequence.parse(decodeStandardBase64(stripPem(trimmed)));
                BigInteger modulus = sequence.readInteger();
                BigInteger exponent = sequence.readInteger();
                PublicKey key = KeyFactory.getInstance("RSA")
                        .generatePublic(new RSAPublicKeySpec(modulus, exponent));
                return (RSAPublicKey) key;
            }
            if (trimmed.contains("BEGIN PUBLIC KEY")) {
                byte[] der = decodeStandardBase64(stripPem(trimmed));
                PublicKey key = KeyFactory.getInstance("RSA")
                        .generatePublic(new X509EncodedKeySpec(der));
                return (RSAPublicKey) key;
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid RSA public key");
        }
        throw new IllegalArgumentException("invalid RSA public key");
    }

    public static RSAPrivateKey parseRsaPrivateKey(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("empty private key");
        }
        String trimmed = value.trim();
        try {
            if (trimmed.contains("BEGIN ENCRYPTED PRIVATE KEY")) {
                throw new IllegalArgumentException("encrypted private keys are not supported");
            }
            if (trimmed.contains("BEGIN PRIVATE KEY")) {
                byte[] der = decodeStandardBase64(stripPem(trimmed));
                PrivateKey key = KeyFactory.getInstance("RSA")
                        .generatePrivate(new PKCS8EncodedKeySpec(der));
                if (key instanceof RSAPrivateKey rsa) {
                    return rsa;
                }
            }
            if (trimmed.contains("BEGIN RSA PRIVATE KEY")) {
                byte[] der = decodeStandardBase64(stripPem(trimmed));
                return parsePkcs1PrivateKey(der);
            }
            // Be permissive for bare base64 DER private keys: try PKCS#8 then PKCS#1.
            if (!trimmed.contains("-----BEGIN")) {
                byte[] der = decodeStandardBase64(trimmed.replaceAll("\\s", ""));
                try {
                    PrivateKey key = KeyFactory.getInstance("RSA")
                            .generatePrivate(new PKCS8EncodedKeySpec(der));
                    if (key instanceof RSAPrivateKey rsa) {
                        return rsa;
                    }
                } catch (Exception ignored) {
                    return parsePkcs1PrivateKey(der);
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid RSA private key");
        }
        throw new IllegalArgumentException("invalid RSA private key");
    }

    private static RSAPrivateKey parsePkcs1PrivateKey(byte[] der) throws Exception {
        DerSequence sequence = DerSequence.parse(der);
        sequence.readInteger(); // version
        BigInteger modulus = sequence.readInteger();
        BigInteger publicExponent = sequence.readInteger();
        BigInteger privateExponent = sequence.readInteger();
        BigInteger primeP = sequence.readInteger();
        BigInteger primeQ = sequence.readInteger();
        BigInteger primeExponentP = sequence.readInteger();
        BigInteger primeExponentQ = sequence.readInteger();
        BigInteger crtCoefficient = sequence.readInteger();
        PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new RSAPrivateCrtKeySpec(
                modulus,
                publicExponent,
                privateExponent,
                primeP,
                primeQ,
                primeExponentP,
                primeExponentQ,
                crtCoefficient));
        if (!(key instanceof RSAPrivateCrtKey) || !(key instanceof RSAPrivateKey rsa)) {
            throw new IllegalArgumentException("invalid RSA private key");
        }
        return rsa;
    }

    private static String stripPem(String value) {
        String withoutHeaders = value
                .replaceAll("-----BEGIN [^-]+-----", "")
                .replaceAll("-----END [^-]+-----", "");
        return withoutHeaders.replaceAll("\\s", "");
    }

    private static byte[] decodeStandardBase64(String value) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid base64");
        }
    }

    /** Minimal ASN.1 DER sequence reader for PKCS#1 RSA keys. */
    private static final class DerSequence {
        private final byte[] data;
        private int position;

        private DerSequence(byte[] data) {
            this.data = data;
        }

        static DerSequence parse(byte[] der) {
            if (der == null || der.length < 2) {
                throw new IllegalArgumentException("invalid DER");
            }
            int offset = 0;
            if ((der[offset++] & 0xff) != 0x30) {
                throw new IllegalArgumentException("expected DER sequence");
            }
            int[] lengthInfo = readLength(der, offset);
            int length = lengthInfo[0];
            int contentStart = lengthInfo[1];
            if (contentStart + length > der.length) {
                throw new IllegalArgumentException("truncated DER");
            }
            byte[] content = new byte[length];
            System.arraycopy(der, contentStart, content, 0, length);
            return new DerSequence(content);
        }

        private static int[] readLength(byte[] der, int offset) {
            if (offset >= der.length) {
                throw new IllegalArgumentException("truncated DER length");
            }
            int first = der[offset++] & 0xff;
            if (first < 0x80) {
                return new int[]{first, offset};
            }
            int count = first & 0x7f;
            if (count == 0 || count > 4 || offset + count > der.length) {
                throw new IllegalArgumentException("invalid DER length");
            }
            int length = 0;
            for (int i = 0; i < count; i++) {
                length = (length << 8) | (der[offset++] & 0xff);
            }
            if (length < 0) {
                throw new IllegalArgumentException("invalid DER length");
            }
            return new int[]{length, offset};
        }

        BigInteger readInteger() {
            if (position >= data.length) {
                throw new IllegalArgumentException("truncated DER integer");
            }
            if ((data[position++] & 0xff) != 0x02) {
                throw new IllegalArgumentException("expected DER integer");
            }
            int[] lengthInfo = readLength(data, position);
            int length = lengthInfo[0];
            int start = lengthInfo[1];
            if (length <= 0 || start + length > data.length) {
                throw new IllegalArgumentException("invalid DER integer");
            }
            byte[] bytes = new byte[length];
            System.arraycopy(data, start, bytes, 0, length);
            position = start + length;
            return new BigInteger(bytes);
        }
    }
}
