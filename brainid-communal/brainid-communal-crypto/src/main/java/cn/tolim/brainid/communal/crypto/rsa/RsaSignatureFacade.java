package cn.tolim.brainid.communal.crypto.rsa;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.keystore.RsaKeyMaterialLoader;

import java.util.Locale;
import java.util.Objects;

public final class RsaSignatureFacade {

    public static final String RS256 = "RS256";
    public static final String RS384 = "RS384";
    public static final String RS512 = "RS512";

    private RsaSignatureFacade() {
    }

    public static RsaPrivateKey readPrivateKey(String keyMaterial) {
        RsaKeyMaterialLoader.RsaPrivateKeyMaterial material =
                RsaKeyMaterialLoader.loadPrivate(keyMaterial);
        return new RsaPrivateKey(material.privateKey());
    }

    public static RsaPrivateKey readPrivateKey(byte[] keyMaterial) {
        RsaKeyMaterialLoader.RsaPrivateKeyMaterial material =
                RsaKeyMaterialLoader.loadPrivate(keyMaterial);
        return new RsaPrivateKey(material.privateKey());
    }

    public static RsaPublicKey readPublicKey(String keyMaterial) {
        RsaKeyMaterialLoader.RsaPublicKeyMaterial material =
                RsaKeyMaterialLoader.loadPublic(keyMaterial);
        return new RsaPublicKey(material.publicKey());
    }

    public static RsaPublicKey readPublicKey(byte[] keyMaterial) {
        RsaKeyMaterialLoader.RsaPublicKeyMaterial material =
                RsaKeyMaterialLoader.loadPublic(keyMaterial);
        return new RsaPublicKey(material.publicKey());
    }

    public static RsaKeyPair readKeyPair(String privateKeyMaterial) {
        RsaKeyMaterialLoader.RsaPrivateKeyMaterial material =
                RsaKeyMaterialLoader.loadPrivate(privateKeyMaterial);
        return new RsaKeyPair(new RsaPrivateKey(material.privateKey()),
                new RsaPublicKey(material.publicKey()));
    }

    public static RsaKeyPair readKeyPair(byte[] privateKeyMaterial) {
        RsaKeyMaterialLoader.RsaPrivateKeyMaterial material =
                RsaKeyMaterialLoader.loadPrivate(privateKeyMaterial);
        return new RsaKeyPair(new RsaPrivateKey(material.privateKey()),
                new RsaPublicKey(material.publicKey()));
    }

    public static byte[] sign(RsaPrivateKey key, String algorithm, byte[] data) {
        Objects.requireNonNull(key, "RSA private key handle must not be null");
        return CryptoFacade.sign(canonicalAlgorithm(algorithm), key.encoded(), data);
    }

    public static boolean verify(RsaPublicKey key, String algorithm, byte[] data,
                                 byte[] signature) {
        Objects.requireNonNull(key, "RSA public key handle must not be null");
        return CryptoFacade.verifySignature(canonicalAlgorithm(algorithm), key.encoded(),
                data, signature);
    }

    public static String publicKeyPem(RsaPublicKey key) {
        Objects.requireNonNull(key, "RSA public key handle must not be null");
        return RSAUtils.getPublicKeyPEM(key.encoded());
    }

    public static String canonicalAlgorithm(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new CryptoUnavailableException("RSA signature algorithm must not be blank");
        }
        String normalized = algorithm.trim().toUpperCase(Locale.ROOT).replace("_", "-");
        return switch (normalized) {
            case "RS256", "SHA256WITHRSA", "SHA256WITHRSAENCRYPTION" -> RS256;
            case "RS384", "SHA384WITHRSA", "SHA384WITHRSAENCRYPTION" -> RS384;
            case "RS512", "SHA512WITHRSA", "SHA512WITHRSAENCRYPTION" -> RS512;
            case "SHA1WITHRSA", "SHA-1WITHRSA", "SHA1", "SHA-1" ->
                    throw new CryptoUnavailableException(
                            "SHA1withRSA is prohibited; use RS256, RS384 or RS512");
            case "MD5WITHRSA", "MD2WITHRSA", "MD5" ->
                    throw new CryptoUnavailableException(
                            "MD5withRSA is prohibited; use RS256, RS384 or RS512");
            default -> throw new CryptoUnavailableException(
                    "Unsupported RSA signature algorithm: " + algorithm);
        };
    }

    public static final class RsaPrivateKey {

        private final byte[] encoded;

        private RsaPrivateKey(byte[] encoded) {
            this.encoded = encoded.clone();
        }

        byte[] encoded() {
            return encoded.clone();
        }
    }

    public static final class RsaPublicKey {

        private final byte[] encoded;

        private RsaPublicKey(byte[] encoded) {
            this.encoded = encoded.clone();
        }

        byte[] encoded() {
            return encoded.clone();
        }
    }

    public record RsaKeyPair(RsaPrivateKey privateKey, RsaPublicKey publicKey) {

        public RsaKeyPair {
            Objects.requireNonNull(privateKey, "privateKey");
            Objects.requireNonNull(publicKey, "publicKey");
        }
    }
}
