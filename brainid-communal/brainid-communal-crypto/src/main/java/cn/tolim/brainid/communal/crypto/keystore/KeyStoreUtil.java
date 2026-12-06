package cn.tolim.brainid.communal.crypto.keystore;

import cn.tolim.brainid.communal.crypto.cert.CryptoException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;

public final class KeyStoreUtil {

    public static final String X509 = "X.509";

    private KeyStoreUtil() {
    }

    public static KeyStore createKeyStore(KeyStoreType keyStoreType)
            throws CryptoException {
        try {
            KeyStore keyStore = KeyStore.getInstance(keyStoreType.getJavaType());
            // An in-memory store must be loaded before entries can be added.
            keyStore.load(null, null);
            return keyStore;
        } catch (GeneralSecurityException | IOException e) {
            throw new CryptoException("Unable to create keystore type " + keyStoreType, e);
        }
    }

    public static boolean isAvailable(KeyStoreType keyStoreType) {
        try {
            KeyStore.getInstance(keyStoreType.getJavaType());
            return true;
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    public static KeyStoreType[] getAvailableTypes() {
        return new KeyStoreType[]{KeyStoreType.JKS, KeyStoreType.PKCS12};
    }

    public static KeyStore loadKeyStore(File file, char[] password, KeyStoreType keyStoreType)
            throws CryptoException, FileNotFoundException {
        try (InputStream input = new FileInputStream(file)) {
            return load(input, password, keyStoreType.getJavaType(), file.toString());
        } catch (IOException e) {
            throw new CryptoException("Unable to read keystore " + file
                    + " type " + keyStoreType, e);
        }
    }

    public static KeyStore loadKeyStore(Resource resource, char[] password,
                                       KeyStoreType keyStoreType) throws CryptoException {
        try (InputStream input = resource.getInputStream()) {
            return load(input, password, keyStoreType.getJavaType(), resource.toString());
        } catch (IOException e) {
            throw new CryptoException("Unable to read keystore " + resource
                    + " type " + keyStoreType, e);
        }
    }

    public static KeyStore loadKeyStore(String keyStoreB64Encoded, char[] password,
                                        KeyStoreType keyStoreType) throws CryptoException {
        byte[] encoded = Base64.getDecoder().decode(keyStoreB64Encoded);
        try (InputStream input = new ByteArrayInputStream(encoded)) {
            KeyStore store = KeyStore.getInstance(keyStoreType.getJavaType());
            store.load(input, password);
            return store;
        } catch (IOException | GeneralSecurityException e) {
            throw new CryptoException("Unable to load base64 keystore type " + keyStoreType, e);
        }
    }

    public static String keyStore2Base64(Object keyStore, String password) {
        return Base64.getEncoder().encodeToString(keyStore2Bytes(keyStore, password));
    }

    public static KeyStore base642KeyStore(String keyStoreBase64, String password) {
        return bytes2KeyStore(Base64.getDecoder().decode(keyStoreBase64), "JKS", password);
    }

    public static Certificate getCertificate(Object keyStore, String alias) {
        try {
            return requireStore(keyStore).getCertificate(alias);
        } catch (GeneralSecurityException e) {
            throw failure("Unable to read certificate alias " + alias, e);
        }
    }

    public static PrivateKey getPrivateKey(Object keyStore, String alias, String password)
            throws CryptoException {
        return getPrivateKey(keyStore, alias, password.toCharArray());
    }

    public static PrivateKey getPrivateKey(Object keyStore, String alias, char[] password)
            throws CryptoException {
        try {
            return (PrivateKey) requireStore(keyStore).getKey(alias, password);
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Unable to read private key alias " + alias, e);
        }
    }

    public static PublicKey getPublicKey(Certificate certificate) throws CryptoException {
        if (certificate == null) {
            throw new CryptoException("Certificate must not be null");
        }
        return certificate.getPublicKey();
    }

    public static Certificate loadCertificateFromFile(String certificatePath)
            throws CryptoException {
        try (InputStream input = new FileInputStream(certificatePath)) {
            return CertificateFactory.getInstance(X509).generateCertificate(input);
        } catch (IOException | GeneralSecurityException e) {
            throw new CryptoException("Unable to read certificate " + certificatePath, e);
        }
    }

    public static Certificate getCertificate(Object keyStore, String alias, String password)
            throws CryptoException {
        return getCertificate(keyStore, alias);
    }

    public static KeyStore importTrustCertificate(KeyStore keyStore, X509Certificate trustCert) {
        return importTrustCertificate(keyStore, trustCert,
                X509CertUtils.getCertificateAlias(trustCert));
    }

    public static KeyStore importTrustCertificate(KeyStore keyStore, X509Certificate trustCert,
                                                  String alias) {
        try {
            keyStore.setCertificateEntry(alias, trustCert);
            return keyStore;
        } catch (GeneralSecurityException e) {
            throw failure("Unable to import trust certificate alias " + alias, e);
        }
    }

    public static KeyStore saveKeyStore(KeyStore keyStore, File file, char[] password)
            throws CryptoException, IOException {
        try (var output = new java.io.FileOutputStream(file)) {
            keyStore.store(output, password);
            return keyStore;
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Unable to save keystore " + file, e);
        }
    }

    public static String findUnusedAlias(Object keyStore, String alias) throws CryptoException {
        KeyStore store = requireStore(keyStore);
        String candidate = alias;
        int index = 1;
        try {
            while (store.containsAlias(candidate)) {
                candidate = alias + "-" + index++;
            }
            return candidate;
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Unable to inspect keystore aliases", e);
        }
    }

    public static KeyStore clone(Object keyStore, String password) {
        return cloneKeyStore(requireStore(keyStore), password);
    }

    public static byte[] keyStore2Bytes(Object keyStore, String password) {
        return keyStore2Bytes(requireStore(keyStore), password.toCharArray());
    }

    public static KeyStore bytes2KeyStore(byte[] keyStoreByte, String keyStoreType,
                                          String password) {
        try (InputStream input = new ByteArrayInputStream(keyStoreByte)) {
            KeyStore store = KeyStore.getInstance(keyStoreType);
            store.load(input, password.toCharArray());
            return store;
        } catch (IOException | GeneralSecurityException e) {
            throw failure("Unable to load keystore bytes type " + keyStoreType, e);
        }
    }

    public static <T> T withKeyStore(byte[] keyStoreBytes, String keyStoreType,
                                     String password, KeyStoreAccess<T> access) {
        KeyStore store = bytes2KeyStore(keyStoreBytes, keyStoreType, password);
        try {
            return access.use(store);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw failure("Keystore operation failed", e);
        }
    }

    public static byte[] addTrustCertificateAndEncode(KeyStore source, String keyStoreType,
                                                      String storePassword, byte[] certificate,
                                                      String alias) {
        X509Certificate trustCert = X509CertUtils.loadCert(certificate);
        String certificateAlias = alias == null || alias.isBlank()
                ? X509CertUtils.getCertificateAlias(trustCert) : alias;
        KeyStore clone = cloneKeyStore(source, storePassword);
        importTrustCertificate(clone, trustCert, certificateAlias);
        return keyStore2Bytes(clone, storePassword.toCharArray());
    }

    public static byte[] addTrustCertificateAndEncode(KeyStore source, String keyStoreType,
                                                      String storePassword,
                                                      X509Certificate certificate,
                                                      String alias) {
        return addTrustCertificateAndEncode(source, keyStoreType, storePassword,
                encoded(certificate), alias);
    }

    private static KeyStore load(InputStream input, char[] password, String type, String source)
            throws CryptoException {
        try {
            KeyStore store = KeyStore.getInstance(type);
            store.load(input, password);
            return store;
        } catch (IOException | GeneralSecurityException e) {
            throw new CryptoException("Unable to load keystore " + source + " type " + type, e);
        }
    }

    private static KeyStore cloneKeyStore(KeyStore source, String password) {
        return bytes2KeyStore(keyStore2Bytes(source, password.toCharArray()),
                sourceType(source), password);
    }

    private static byte[] keyStore2Bytes(KeyStore keyStore, char[] password) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            keyStore.store(output, password);
            return output.toByteArray();
        } catch (IOException | GeneralSecurityException e) {
            throw failure("Unable to serialize keystore type " + sourceType(keyStore), e);
        }
    }

    private static String sourceType(KeyStore keyStore) {
        return keyStore.getType();
    }

    private static KeyStore requireStore(Object keyStore) {
        if (keyStore instanceof KeyStore store) {
            return store;
        }
        throw new IllegalArgumentException("Expected a java.security.KeyStore instance");
    }

    private static byte[] encoded(X509Certificate certificate) {
        try {
            return X509CertUtils.getCertEncodedDer(certificate);
        } catch (CryptoException e) {
            throw failure("Unable to encode certificate", e);
        }
    }

    private static KeyStoreLoadException failure(String message, Throwable cause) {
        return new KeyStoreLoadException(message, cause);
    }
}
