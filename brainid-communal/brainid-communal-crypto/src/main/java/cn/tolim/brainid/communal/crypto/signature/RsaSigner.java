package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.crypto.rsa.KeyPairType;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;

public final class RsaSigner implements ISigner {

    public static final KeyPairType KEY_ALGORTHM = KeyPairType.RSA;
    public static final String SIGNATURE_ALGORITHM = "SHA256withRSA";

    public byte[] sign(byte[] dataBytes, byte[] privateKeyBytes, String algorithm)
            throws Exception {
        return CryptoFacade.sign(requireSupported(algorithm), privateKeyBytes, dataBytes);
    }

    @Override
    public byte[] sign(byte[] dataBytes, byte[] privateKeyBytes) throws Exception {
        return CryptoFacade.sign(SIGNATURE_ALGORITHM, privateKeyBytes, dataBytes);
    }

    @Override
    public String signB64(String data, String privateKey) throws Exception {
        byte[] signature = sign(data.getBytes(StandardCharsets.UTF_8), decodeKey(privateKey));
        return Base64.getEncoder().encodeToString(signature);
    }

    public boolean verify(byte[] dataBytes, byte[] publicKeyBytes, byte[] signBytes,
                          String algorithm) throws Exception {
        return CryptoFacade.verifySignature(requireSupported(algorithm),
                publicKeyBytes, dataBytes, signBytes);
    }

    @Override
    public boolean verify(byte[] dataBytes, byte[] publicKeyBytes, byte[] signBytes)
            throws Exception {
        return CryptoFacade.verifySignature(SIGNATURE_ALGORITHM,
                publicKeyBytes, dataBytes, signBytes);
    }

    @Override
    public boolean verifyB64(String data, String publicKey, String sign) throws Exception {
        return verify(data.getBytes(StandardCharsets.UTF_8), decodeKey(publicKey),
                decodeSignature(sign));
    }

    private static String requireSupported(String algorithm) {
        String normalized = algorithm == null
                ? "" : algorithm.trim().toUpperCase(Locale.ROOT).replace("_", "-");
        return switch (normalized) {
            case "SHA256WITHRSA", "SHA256WITHRSAENCRYPTION", "RS256" -> SIGNATURE_ALGORITHM;
            case "MD5WITHRSA", "MD2WITHRSA" -> throw new CryptoUnavailableException(
                    "MD5withRSA signing is prohibited");
            case "SHA1WITHRSA", "SHA-1WITHRSA" -> throw new CryptoUnavailableException(
                    "SHA1withRSA signing is prohibited");
            default -> throw new CryptoUnavailableException(
                    "Unsupported RSA signature algorithm: " + algorithm);
        };
    }

    private static byte[] decodeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Key must not be blank");
        }
        String value = key.trim();
        if (value.length() % 2 == 0 && value.matches("[0-9a-fA-F]+")) {
            return HexUtils.hex2Bytes(value);
        }
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            return Base64.getUrlDecoder().decode(value);
        }
    }

    private static byte[] decodeSignature(String sign) {
        if (sign == null || sign.isBlank()) {
            throw new IllegalArgumentException("Signature must not be blank");
        }
        String value = sign.trim();
        if (value.length() % 2 == 0 && value.matches("[0-9a-fA-F]+")) {
            return HexUtils.hex2Bytes(value);
        }
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            return Base64.getUrlDecoder().decode(value);
        }
    }

    public final class RsaAlgorithm {
        public static final String SHA256withRSA = "SHA256withRSA";
    }
}
