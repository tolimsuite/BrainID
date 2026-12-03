package cn.tolim.brainid.communal.crypto.keystore;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPrivateCrtKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RsaKeyMaterialLoader {

    private static final Pattern PEM = Pattern.compile(
            "-----BEGIN ([A-Z0-9 ]+)-----\\s*(.*?)\\s*-----END \\1-----", Pattern.DOTALL);
    private static final Pattern SSH_PUBLIC = Pattern.compile(
            "^ssh-rsa\\s+([A-Za-z0-9+/=]+)(?:\\s+.*)?$");
    private static final byte[] SSH_RSA_PREFIX = {
            0, 0, 0, 7, 's', 's', 'h', '-', 'r', 's', 'a'
    };
    private static final int MIN_RSA_BITS = 2048;

    private RsaKeyMaterialLoader() {
    }

    public static RsaPrivateKeyMaterial loadPrivate(String keyMaterial) {
        if (keyMaterial == null || keyMaterial.isBlank()) {
            throw new IllegalArgumentException("RSA private key material must not be blank");
        }
        String value = keyMaterial.trim();
        PemBlock block = pemBlock(value);
        if (block == null) {
            throw new IllegalArgumentException(
                    "RSA private key material must use PKCS#8 or PKCS#1 PEM/DER encoding");
        }
        if ("PUBLIC KEY".equals(block.type()) || "RSA PUBLIC KEY".equals(block.type())) {
            throw new IllegalArgumentException("Public key material cannot be used as a private key");
        }
        if ("ENCRYPTED PRIVATE KEY".equals(block.type())) {
            throw new IllegalArgumentException("Encrypted RSA private keys are not supported");
        }
        if ("PRIVATE KEY".equals(block.type())) {
            return parsePkcs8Private(block.der());
        }
        if ("RSA PRIVATE KEY".equals(block.type())) {
            return parsePkcs1Private(block.der());
        }
        throw new IllegalArgumentException(
                "Unsupported RSA private key PEM type: " + block.type());
    }

    public static RsaPrivateKeyMaterial loadPrivate(byte[] keyMaterial) {
        if (keyMaterial == null || keyMaterial.length == 0) {
            throw new IllegalArgumentException("RSA private key material must not be empty");
        }
        if (isPem(keyMaterial)) {
            return loadPrivate(new String(keyMaterial, StandardCharsets.UTF_8));
        }
        try {
            return parsePkcs8Private(keyMaterial);
        } catch (IllegalArgumentException ignored) {
            // DER can be either PKCS#8 or PKCS#1; the next parser reports the terminal error.
        }
        return parsePkcs1Private(keyMaterial);
    }

    public static RsaPublicKeyMaterial loadPublic(String keyMaterial) {
        if (keyMaterial == null || keyMaterial.isBlank()) {
            throw new IllegalArgumentException("RSA public key material must not be blank");
        }
        String value = keyMaterial.trim();
        Matcher ssh = SSH_PUBLIC.matcher(value);
        if (ssh.matches()) {
            return parseSshPublic(ssh.group(1));
        }
        PemBlock block = pemBlock(value);
        if (block == null) {
            if (value.startsWith("-----BEGIN")) {
                throw new IllegalArgumentException("Malformed RSA public key PEM");
            }
            return parseSshPublic(value);
        }
        return switch (block.type()) {
            case "PUBLIC KEY" -> parseSpkiPublic(block.der());
            case "RSA PUBLIC KEY" -> parsePkcs1Public(block.der());
            case "CERTIFICATE" -> publicFromCertificate(block.der());
            case "PRIVATE KEY", "RSA PRIVATE KEY" ->
                    throw new IllegalArgumentException(
                            "Private key material cannot be used as a public key");
            default -> throw new IllegalArgumentException(
                    "Unsupported RSA public key PEM type: " + block.type());
        };
    }

    public static RsaPublicKeyMaterial loadPublic(byte[] keyMaterial) {
        if (keyMaterial == null || keyMaterial.length == 0) {
            throw new IllegalArgumentException("RSA public key material must not be empty");
        }
        if (isPem(keyMaterial)) {
            return loadPublic(new String(keyMaterial, StandardCharsets.UTF_8));
        }
        if (isSshPublic(keyMaterial)) {
            return loadPublic(new String(keyMaterial, StandardCharsets.UTF_8));
        }
        try {
            return parseSpkiPublic(keyMaterial);
        } catch (IllegalArgumentException ignored) {
            // Continue through the supported DER public encodings.
        }
        try {
            return parsePkcs1Public(keyMaterial);
        } catch (IllegalArgumentException ignored) {
            // Continue with certificate DER.
        }
        return publicFromCertificate(keyMaterial);
    }

    private static RsaPrivateKeyMaterial parsePkcs8Private(byte[] der) {
        try {
            PrivateKey key = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(der));
            return privateMaterial(key);
        } catch (InvalidKeySpecException e) {
            throw new IllegalArgumentException("Invalid PKCS#8 RSA private key", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA KeyFactory is unavailable", e);
        }
    }

    private static RsaPrivateKeyMaterial parsePkcs1Private(byte[] der) {
        DerSequence sequence = DerSequence.parse(der, "RSA private key");
        if (sequence.values().size() != 9) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSA private key sequence");
        }
        for (DerValue value : sequence.values()) {
            value.requireInteger("RSA private key");
        }
        if (sequence.values().getFirst().integer().signum() != 0) {
            throw new IllegalArgumentException("Unsupported PKCS#1 RSA private key version");
        }
        BigInteger modulus = sequence.values().get(1).integer();
        BigInteger publicExponent = sequence.values().get(2).integer();
        BigInteger privateExponent = sequence.values().get(3).integer();
        BigInteger prime1 = sequence.values().get(4).integer();
        BigInteger prime2 = sequence.values().get(5).integer();
        BigInteger exponent1 = sequence.values().get(6).integer();
        BigInteger exponent2 = sequence.values().get(7).integer();
        BigInteger coefficient = sequence.values().get(8).integer();
        try {
            PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(
                    new RSAPrivateCrtKeySpec(modulus, publicExponent, privateExponent,
                            prime1, prime2, exponent1, exponent2, coefficient));
            return privateMaterial(key);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSA private key", e);
        }
    }

    private static RsaPrivateKeyMaterial privateMaterial(PrivateKey key) {
        if (!(key instanceof RSAPrivateKey rsaPrivateKey)) {
            throw new IllegalArgumentException("Key material is not an RSA private key");
        }
        requireMinimumBits(rsaPrivateKey.getModulus());
        PublicKey publicKey = publicKey(rsaPrivateKey, "RSA private key lacks a public exponent");
        return new RsaPrivateKeyMaterial(key.getEncoded(), publicKey.getEncoded());
    }

    private static PublicKey publicKey(RSAPrivateKey privateKey, String missingExponentMessage) {
        if (!(privateKey instanceof RSAPrivateCrtKey crtKey)) {
            throw new IllegalArgumentException(missingExponentMessage);
        }
        try {
            return KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(crtKey.getModulus(), crtKey.getPublicExponent()));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Unable to derive RSA public key", e);
        }
    }

    private static RsaPublicKeyMaterial parseSpkiPublic(byte[] der) {
        try {
            PublicKey key = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(der));
            return publicMaterial(key);
        } catch (InvalidKeySpecException e) {
            throw new IllegalArgumentException("Invalid X.509 RSA public key", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA KeyFactory is unavailable", e);
        }
    }

    private static RsaPublicKeyMaterial parsePkcs1Public(byte[] der) {
        DerSequence sequence = DerSequence.parse(der, "RSA public key");
        if (sequence.values().size() != 2) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSA public key sequence");
        }
        for (DerValue value : sequence.values()) {
            value.requireInteger("RSA public key");
        }
        BigInteger modulus = sequence.values().getFirst().integer();
        BigInteger exponent = sequence.values().get(1).integer();
        requireMinimumBits(modulus);
        try {
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(modulus, exponent));
            return new RsaPublicKeyMaterial(key.getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid PKCS#1 RSA public key", e);
        }
    }

    private static RsaPublicKeyMaterial parseSshPublic(String encoded) {
        byte[] blob;
        try {
            blob = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid SSH RSA public key Base64", e);
        }
        try (ByteArrayInputStream input = new ByteArrayInputStream(blob)) {
            byte[] prefix = input.readNBytes(SSH_RSA_PREFIX.length);
            if (!java.util.Arrays.equals(prefix, SSH_RSA_PREFIX)) {
                throw new IllegalArgumentException("SSH public key is not an ssh-rsa key");
            }
            BigInteger exponent = new BigInteger(readSshBytes(input, "public exponent"));
            BigInteger modulus = new BigInteger(readSshBytes(input, "modulus"));
            if (input.available() != 0) {
                throw new IllegalArgumentException("Unexpected trailing bytes in SSH RSA public key");
            }
            requireMinimumBits(modulus);
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(modulus, exponent));
            return new RsaPublicKeyMaterial(key.getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid SSH RSA public key", e);
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("Unable to read SSH RSA public key", e);
        }
    }

    private static byte[] readSshBytes(ByteArrayInputStream input, String field)
            throws java.io.IOException {
        byte[] lengthBytes = input.readNBytes(4);
        if (lengthBytes.length != 4) {
            throw new IllegalArgumentException("SSH RSA public key is missing " + field + " length");
        }
        int length = ((lengthBytes[0] & 0xFF) << 24)
                | ((lengthBytes[1] & 0xFF) << 16)
                | ((lengthBytes[2] & 0xFF) << 8)
                | (lengthBytes[3] & 0xFF);
        if (length <= 0) {
            throw new IllegalArgumentException("SSH RSA public key has invalid " + field + " length");
        }
        byte[] value = input.readNBytes(length);
        if (value.length != length) {
            throw new IllegalArgumentException("SSH RSA public key is truncated at " + field);
        }
        return value;
    }

    private static RsaPublicKeyMaterial publicFromCertificate(byte[] der) {
        try {
            X509Certificate certificate = (X509Certificate) CertificateFactory
                    .getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(der));
            PublicKey publicKey = certificate.getPublicKey();
            return publicMaterial(publicKey);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid X.509 certificate public key", e);
        }
    }

    private static RsaPublicKeyMaterial publicMaterial(PublicKey key) {
        if (!(key instanceof RSAPublicKey rsaPublicKey)) {
            throw new IllegalArgumentException("Key material is not an RSA public key");
        }
        requireMinimumBits(rsaPublicKey.getModulus());
        return new RsaPublicKeyMaterial(key.getEncoded());
    }

    private static void requireMinimumBits(BigInteger modulus) {
        int bits = modulus.bitLength();
        if (bits < MIN_RSA_BITS) {
            throw new IllegalArgumentException(
                    "RSA keys must be at least " + MIN_RSA_BITS + " bits; supplied " + bits);
        }
    }

    private static PemBlock pemBlock(String value) {
        Matcher matcher = PEM.matcher(value);
        if (!matcher.matches()) {
            return null;
        }
        String type = matcher.group(1).trim();
        byte[] der;
        try {
            der = Base64.getMimeDecoder().decode(
                    matcher.group(2).getBytes(StandardCharsets.US_ASCII));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Base64 in " + type + " PEM", e);
        }
        return new PemBlock(type, der);
    }

    private static boolean isPem(byte[] value) {
        return startsWith(value, "-----BEGIN".getBytes(StandardCharsets.US_ASCII));
    }

    private static boolean isSshPublic(byte[] value) {
        return startsWith(value, "ssh-rsa ".getBytes(StandardCharsets.US_ASCII));
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (value[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    public record RsaPrivateKeyMaterial(byte[] privateKey, byte[] publicKey) {

        public RsaPrivateKeyMaterial {
            privateKey = privateKey.clone();
            publicKey = publicKey.clone();
        }

        @Override
        public byte[] privateKey() {
            return privateKey.clone();
        }

        @Override
        public byte[] publicKey() {
            return publicKey.clone();
        }
    }

    public record RsaPublicKeyMaterial(byte[] publicKey) {

        public RsaPublicKeyMaterial {
            publicKey = publicKey.clone();
        }

        @Override
        public byte[] publicKey() {
            return publicKey.clone();
        }
    }

    private record PemBlock(String type, byte[] der) {
    }

    private record DerSequence(java.util.List<DerValue> values) {

        static DerSequence parse(byte[] der, String description) {
            DerReader reader = new DerReader(der);
            DerValue sequence = reader.readValue(description);
            if (sequence.tag() != 0x30) {
                throw new IllegalArgumentException(description + " must be an ASN.1 sequence");
            }
            if (reader.remaining() != 0) {
                throw new IllegalArgumentException(description + " has trailing DER data");
            }
            DerReader content = new DerReader(sequence.content());
            java.util.List<DerValue> values = new java.util.ArrayList<>();
            while (content.remaining() > 0) {
                values.add(content.readValue(description));
            }
            return new DerSequence(java.util.List.copyOf(values));
        }
    }

    private record DerValue(int tag, byte[] content) {

        void requireInteger(String description) {
            if (tag != 0x02) {
                throw new IllegalArgumentException(description + " contains a non-integer value");
            }
        }

        BigInteger integer() {
            return new BigInteger(content);
        }
    }

    private static final class DerReader {

        private final byte[] data;
        private int offset;

        private DerReader(byte[] data) {
            this.data = data;
        }

        int remaining() {
            return data.length - offset;
        }

        DerValue readValue(String description) {
            if (remaining() < 2) {
                throw new IllegalArgumentException(description + " DER is truncated");
            }
            int tag = data[offset++] & 0xFF;
            int lengthByte = data[offset++] & 0xFF;
            int length;
            if (lengthByte < 0x80) {
                length = lengthByte;
            } else {
                int octets = lengthByte & 0x7F;
                if (octets == 0 || octets > 4 || remaining() < octets) {
                    throw new IllegalArgumentException(description + " DER length is invalid");
                }
                length = 0;
                for (int i = 0; i < octets; i++) {
                    length = (length << 8) | (data[offset++] & 0xFF);
                }
            }
            if (length < 0 || remaining() < length) {
                throw new IllegalArgumentException(description + " DER value is truncated");
            }
            byte[] content = java.util.Arrays.copyOfRange(data, offset, offset + length);
            offset += length;
            return new DerValue(tag, content);
        }
    }
}
