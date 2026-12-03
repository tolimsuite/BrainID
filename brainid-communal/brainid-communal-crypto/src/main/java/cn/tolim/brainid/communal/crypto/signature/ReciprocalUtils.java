package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;

public final class ReciprocalUtils {

    private static final String PURPOSE = "reciprocal-aes";
    private static final String AAD = "brainid:reciprocal:aes-gcm:v1";

    public static byte[] encode(String simple, String secretKey, String algorithm) {
        requireAes(algorithm);
        if (simple == null) {
            throw new IllegalArgumentException("Plaintext must not be null");
        }
        return CryptoFacade.encrypt(PURPOSE, keyBytes(secretKey),
                simple.getBytes(StandardCharsets.UTF_8), AAD);
    }

    public static String decoder(byte[] ciphersBytes, String secretKey, String algorithm) {
        requireAes(algorithm);
        if (ciphersBytes == null || ciphersBytes.length == 0) {
            throw new IllegalArgumentException("Ciphertext must not be empty");
        }
        byte[] plaintext = CryptoFacade.decrypt(PURPOSE, keyBytes(secretKey), ciphersBytes, AAD);
        return new String(plaintext, StandardCharsets.UTF_8);
    }

    public static String generatorDefaultKey(String secretKey, String algorithm) {
        throw new CryptoUnavailableException(
                "Ad hoc key truncation is not supported; configure complete key material");
    }

    public static String encode2Hex(String simple, String secretKey, String algorithm) {
        return HexUtils.bytes2HexString(encode(simple, secretKey, algorithm));
    }

    public static String decoderHex(String ciphers, String secretKey, String algorithm) {
        if (StringUtils.isBlank(ciphers)) {
            return "";
        }
        return decoder(HexUtils.hex2Bytes(ciphers), secretKey, algorithm);
    }

    public static String encode2Hex(String simple, String secretKey) {
        return encode2Hex(simple, secretKey, Algorithm.AES);
    }

    public static String decoderHex(String ciphers, String secretKey) {
        return decoderHex(ciphers, secretKey, Algorithm.AES);
    }

    public static String aesEncode(String simple, String secretKey) {
        return encode2Hex(simple, secretKey, Algorithm.AES);
    }

    public static String aesDecoder(String ciphers, String secretKey) {
        return decoderHex(ciphers, secretKey, Algorithm.AES);
    }

    private static void requireAes(String algorithm) {
        if (!Algorithm.AES.equals(algorithm)) {
            throw new CryptoUnavailableException(
                    "Only AES-256-GCM is supported; algorithm " + algorithm + " is prohibited");
        }
    }

    private static byte[] keyBytes(String secretKey) {
        if (StringUtils.isBlank(secretKey)) {
            throw new IllegalArgumentException("Secret key must not be blank");
        }
        return secretKey.getBytes(StandardCharsets.UTF_8);
    }

    public final class Algorithm {
        public static final String DES = "DES";
        public static final String DESede = "DESede";
        public static final String Blowfish = "Blowfish";
        public static final String AES = "AES";
    }
}
