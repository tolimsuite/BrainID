package cn.tolim.brainid.communal.crypto.cert;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.Locale;

public class CertSigner {

    private static final String RSA_SIGNATURE_ALGORITHM = "SHA256withRSA";
    private static final byte[] KEY_PAIR_CHALLENGE =
            "brainid-certificate-key-pair-check".getBytes(StandardCharsets.UTF_8);

    public static <K> byte[] sign(byte[] data, K keyStore, String alias, String password)
            throws Exception {
        PrivateKey privateKey = KeyStoreUtil.getPrivateKey(keyStore, alias, password);
        byte[] encoded = privateKey.getEncoded();
        if (encoded == null) {
            throw new CryptoUnavailableException(
                    "Private key does not expose a PKCS#8 encoding; alias=" + alias);
        }
        try {
            return CryptoFacade.sign(signatureAlgorithm(privateKey), encoded, data);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    public static boolean verifySign(byte[] data, String sign, X509Certificate certificate)
            throws Exception {
        return CryptoFacade.verifySignature(signatureAlgorithm(certificate.getPublicKey()),
                certificate.getPublicKey(), data, decodeSignature(sign));
    }

    public static <K> String sign2Hex(byte[] data, K keyStore, String alias, String password)
            throws Exception {
        return HexUtils.bytes2HexString(sign(data, keyStore, alias, password));
    }

    public static boolean verifyHexSign(String hexString, String sign,
                                        X509Certificate certificate) throws Exception {
        return verifySign(HexUtils.hex2Bytes(hexString), sign, certificate);
    }

    public static <K> String signFile2HexWithEncrypt(String filePath, K keyStore, String alias,
                                                     String password) throws Exception {
        return sign2Hex(Files.readAllBytes(Path.of(filePath)), keyStore, alias, password);
    }

    public static boolean verifyHexSignWithDecrypt(String hexString, String sign,
                                                   X509Certificate certificate) throws Exception {
        return verifyHexSign(hexString, sign, certificate);
    }

    public static boolean verifyCertificate(Certificate certificate) {
        return verifyCertificate(new Date(), certificate);
    }

    public static boolean verifyCertificate(Date date, Certificate certificate) {
        if (!(certificate instanceof X509Certificate x509Certificate)) {
            return false;
        }
        try {
            x509Certificate.checkValidity(date);
            return true;
        } catch (CertificateExpiredException | CertificateNotYetValidException e) {
            return false;
        }
    }

    public static <K> boolean verifyCertificate(Date date, K keyStore, String alias,
                                                String password) {
        Certificate certificate = KeyStoreUtil.getCertificate(keyStore, alias);
        if (!verifyCertificate(date, certificate)) {
            return false;
        }
        PrivateKey privateKey;
        try {
            privateKey = KeyStoreUtil.getPrivateKey(keyStore, alias, password.toCharArray());
        } catch (CryptoException e) {
            return false;
        }
        byte[] encoded = privateKey.getEncoded();
        if (encoded == null) {
            throw new CryptoUnavailableException(
                    "Private key does not expose a PKCS#8 encoding; alias=" + alias);
        }
        try {
            String algorithm = signatureAlgorithm(privateKey);
            byte[] signature = CryptoFacade.sign(algorithm, encoded, KEY_PAIR_CHALLENGE);
            return CryptoFacade.verifySignature(algorithm,
                    ((X509Certificate) certificate).getPublicKey(), KEY_PAIR_CHALLENGE, signature);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    public static <K> boolean verifyCertificate(K keyStore, String alias, String password) {
        return verifyCertificate(new Date(), keyStore, alias, password);
    }

    private static String signatureAlgorithm(PrivateKey privateKey) {
        return signatureAlgorithm(privateKey.getAlgorithm());
    }

    private static String signatureAlgorithm(PublicKey publicKey) {
        return signatureAlgorithm(publicKey.getAlgorithm());
    }

    private static String signatureAlgorithm(String keyAlgorithm) {
        String normalized = keyAlgorithm == null
                ? "" : keyAlgorithm.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "RSA" -> RSA_SIGNATURE_ALGORITHM;
            case "DSA" -> throw new CryptoUnavailableException(
                    "DSA certificate signing is prohibited");
            case "EC", "ECDSA" -> throw new CryptoUnavailableException(
                    "ECDSA certificate signing is not available through spissatus4j");
            default -> throw new CryptoUnavailableException(
                    "Unsupported certificate key algorithm: " + keyAlgorithm);
        };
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
}
