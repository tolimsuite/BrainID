package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jca.JWEJCAContext;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.*;

public class DefaultJwtEncryptionAndDecryptionService
        implements JwtEncryptionAndDecryptionService {

    private final Map<String, JWK> keys;
    private final Set<JWEAlgorithm> allEncryptionAlgsSupported;
    private final Set<EncryptionMethod> allEncryptionEncsSupported =
            Set.of(EncryptionMethod.A128GCM, EncryptionMethod.A192GCM, EncryptionMethod.A256GCM);
    private String defaultEncryptionKeyId;
    private String defaultDecryptionKeyId;
    private JWEAlgorithm defaultAlgorithm;

    public DefaultJwtEncryptionAndDecryptionService(Map<String, JWK> keys)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        if (keys == null || keys.isEmpty()) {
            throw new IllegalArgumentException("At least one JWK is required");
        }
        this.keys = Map.copyOf(keys);
        this.allEncryptionAlgsSupported = supportedAlgorithms(this.keys);
        initializeDefaults();
    }

    public DefaultJwtEncryptionAndDecryptionService(JWKSetKeyStore keyStore)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        this.keys = JwtKeySets.index(keyStore.getKeys(), null);
        this.allEncryptionAlgsSupported = supportedAlgorithms(this.keys);
        initializeDefaults();
    }

    public DefaultJwtEncryptionAndDecryptionService(String jwkSetString,
                                                    String defaultEncryptionKeyId,
                                                    String defaultAlgorithm)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        this.keys = JwtKeySets.parse(jwkSetString, defaultEncryptionKeyId);
        this.allEncryptionAlgsSupported = supportedAlgorithms(this.keys);
        this.defaultEncryptionKeyId = defaultEncryptionKeyId;
        this.defaultDecryptionKeyId = defaultEncryptionKeyId;
        initializeDefaults();
        if (defaultAlgorithm != null && !defaultAlgorithm.isBlank()) {
            setDefaultAlgorithm(defaultAlgorithm);
        }
    }

    private static boolean canDecrypt(JWK key) {
        return key instanceof OctetSequenceKey || (key instanceof RSAKey rsa && rsa.isPrivate());
    }

    private static Set<JWEAlgorithm> supportedAlgorithms(Map<String, JWK> keys) {
        Set<JWEAlgorithm> algorithms = new LinkedHashSet<>();
        for (JWK key : keys.values()) {
            if (key instanceof RSAKey) {
                algorithms.add(JWEAlgorithm.RSA_OAEP_256);
            } else if (key instanceof OctetSequenceKey) {
                algorithms.add(JWEAlgorithm.DIR);
            }
        }
        if (algorithms.isEmpty()) {
            throw new IllegalArgumentException("No supported JWE keys were configured");
        }
        return Set.copyOf(algorithms);
    }

    private static JWEAlgorithm defaultAlgorithmForKey(JWK key) {
        if (key instanceof RSAKey) {
            return JWEAlgorithm.RSA_OAEP_256;
        }
        if (key instanceof OctetSequenceKey) {
            return JWEAlgorithm.DIR;
        }
        throw new IllegalArgumentException("Unsupported JWE key type: " + key.getKeyType());
    }

    public void afterPropertiesSet() {
        initializeDefaults();
    }

    public String getDefaultEncryptionKeyId() {
        return defaultEncryptionKeyId;
    }

    public void setDefaultEncryptionKeyId(String defaultEncryptionKeyId) {
        this.defaultEncryptionKeyId = requireKeyId(defaultEncryptionKeyId);
    }

    public String getDefaultDecryptionKeyId() {
        return defaultDecryptionKeyId;
    }

    public void setDefaultDecryptionKeyId(String defaultDecryptionKeyId) {
        this.defaultDecryptionKeyId = requireKeyId(defaultDecryptionKeyId);
    }

    public JWEAlgorithm getDefaultAlgorithm() {
        return defaultAlgorithm;
    }

    public void setDefaultAlgorithm(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Encryption algorithm must not be blank");
        }
        setDefaultAlgorithm(JWEAlgorithm.parse(algorithm));
    }

    public void setDefaultAlgorithm(JWEAlgorithm defaultAlgorithm) {
        if (defaultAlgorithm == null) {
            throw new IllegalArgumentException("Encryption algorithm must not be null");
        }
        if (!allEncryptionAlgsSupported.contains(defaultAlgorithm)) {
            throw new IllegalArgumentException(
                    "Encryption algorithm is not supported by the configured keys: "
                            + defaultAlgorithm.getName());
        }
        this.defaultAlgorithm = defaultAlgorithm;
    }

    public JWEAlgorithm getDefaultAlgorithm(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            return defaultAlgorithm;
        }
        return JWEAlgorithm.parse(algorithm);
    }

    @Override
    public void encryptJwt(JWEObject jwt) {
        if (jwt == null) {
            throw new IllegalArgumentException("JWE object must not be null");
        }
        String keyId = jwt.getHeader().getKeyID();
        JWK key = requireKey(keyId == null || keyId.isBlank() ? defaultEncryptionKeyId : keyId);
        try {
            jwt.encrypt(new SpissatusJweEncrypter(key, jwt.getHeader().getAlgorithm()));
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT encryption failed", e);
        }
    }

    @Override
    public void decryptJwt(JWEObject jwt) {
        if (jwt == null) {
            throw new IllegalArgumentException("JWE object must not be null");
        }
        String keyId = jwt.getHeader().getKeyID();
        JWK key = requireKey(keyId == null || keyId.isBlank() ? defaultDecryptionKeyId : keyId);
        try {
            jwt.decrypt(new SpissatusJweDecrypter(key, jwt.getHeader().getAlgorithm()));
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT decryption failed", e);
        }
    }

    @Override
    public Map<String, JWK> getAllPublicKeys() {
        Map<String, JWK> publicKeys = new LinkedHashMap<>();
        keys.forEach((keyId, key) -> {
            if (!(key instanceof OctetSequenceKey)) {
                publicKeys.put(keyId, key.toPublicJWK());
            }
        });
        return Map.copyOf(publicKeys);
    }

    @Override
    public Collection<JWEAlgorithm> getAllEncryptionAlgsSupported() {
        return Set.copyOf(allEncryptionAlgsSupported);
    }

    @Override
    public Collection<EncryptionMethod> getAllEncryptionEncsSupported() {
        return Set.copyOf(allEncryptionEncsSupported);
    }

    public EncryptionMethod parseEncryptionMethod(String encryptionMethodName) {
        EncryptionMethod method = encryptionMethodName == null || encryptionMethodName.isBlank()
                ? EncryptionMethod.A256GCM
                : EncryptionMethod.parse(encryptionMethodName);
        if (!allEncryptionEncsSupported.contains(method)) {
            throw new IllegalArgumentException(
                    "Encryption method is not supported: " + encryptionMethodName);
        }
        return method;
    }

    private void initializeDefaults() {
        if (defaultEncryptionKeyId == null || defaultEncryptionKeyId.isBlank()) {
            defaultEncryptionKeyId = firstEncryptionKeyId();
        }
        if (defaultDecryptionKeyId == null || defaultDecryptionKeyId.isBlank()) {
            defaultDecryptionKeyId = firstDecryptionKeyId();
        }
        if (defaultAlgorithm == null) {
            defaultAlgorithm = defaultAlgorithmForKey(keys.get(defaultEncryptionKeyId));
        }
    }

    private String requireKeyId(String keyId) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("Key id must not be blank");
        }
        if (!keys.containsKey(keyId) && keys.size() != 1) {
            throw new IllegalArgumentException("Unknown JWE key id: " + keyId);
        }
        return keyId;
    }

    private JWK requireKey(String keyId) {
        JWK key = keyId == null ? null : keys.get(keyId);
        if (key == null && keys.size() == 1) {
            key = keys.values().iterator().next();
        }
        if (key == null) {
            throw new IllegalArgumentException("JWE key is not configured: " + keyId);
        }
        return key;
    }

    private String firstEncryptionKeyId() {
        for (Map.Entry<String, JWK> entry : keys.entrySet()) {
            if (entry.getValue() instanceof RSAKey || entry.getValue() instanceof OctetSequenceKey) {
                return entry.getKey();
            }
        }
        return keys.keySet().iterator().next();
    }

    private String firstDecryptionKeyId() {
        for (Map.Entry<String, JWK> entry : keys.entrySet()) {
            if (canDecrypt(entry.getValue())) {
                return entry.getKey();
            }
        }
        return firstEncryptionKeyId();
    }

    private final class SpissatusJweEncrypter implements JWEEncrypter {

        private final JWK key;
        private final JWEAlgorithm algorithm;

        private SpissatusJweEncrypter(JWK key, JWEAlgorithm algorithm) {
            this.key = key;
            this.algorithm = algorithm;
        }

        @Override
        public JWECryptoParts encrypt(JWEHeader header, byte[] clearText, byte[] aad)
                throws JOSEException {
            EncryptionMethod method = header.getEncryptionMethod();
            if (method == null || !allEncryptionEncsSupported.contains(method)) {
                throw new JOSEException("Unsupported JWE encryption method: " + method);
            }
            int cekBytes = method.cekBitLength() / 8;
            byte[] contentEncryptionKey;
            byte[] encryptedKey;
            if (key instanceof RSAKey rsaKey) {
                if (!JWEAlgorithm.RSA_OAEP_256.equals(algorithm)) {
                    throw new JOSEException("Unsupported RSA key management algorithm: " + algorithm);
                }
                contentEncryptionKey = CryptoFacade.randomBytes(cekBytes);
                encryptedKey = CryptoFacade.rsaOaepEncrypt(
                        rsaKey.toPublicKey().getEncoded(), contentEncryptionKey);
            } else if (key instanceof OctetSequenceKey octetKey) {
                if (!JWEAlgorithm.DIR.equals(algorithm)) {
                    throw new JOSEException(
                            "Unsupported symmetric key management algorithm: " + algorithm);
                }
                contentEncryptionKey = octetKey.toByteArray();
                if (contentEncryptionKey.length != cekBytes) {
                    throw new JOSEException("Direct JWE key length does not match the method");
                }
                encryptedKey = new byte[0];
            } else {
                throw new JOSEException("Unsupported JWE key type");
            }
            try {
                CryptoFacade.AeadPayload payload = CryptoFacade.aesGcmEncrypt(
                        contentEncryptionKey, clearText, aad);
                return new JWECryptoParts(header,
                        Base64URL.encode(encryptedKey),
                        Base64URL.encode(payload.nonce()),
                        Base64URL.encode(payload.ciphertext()),
                        Base64URL.encode(payload.tag()));
            } finally {
                Arrays.fill(contentEncryptionKey, (byte) 0);
            }
        }

        @Override
        public Set<JWEAlgorithm> supportedJWEAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public Set<EncryptionMethod> supportedEncryptionMethods() {
            return Set.copyOf(allEncryptionEncsSupported);
        }

        @Override
        public JWEJCAContext getJCAContext() {
            return new JWEJCAContext();
        }
    }

    private final class SpissatusJweDecrypter implements JWEDecrypter {

        private final JWK key;
        private final JWEAlgorithm algorithm;

        private SpissatusJweDecrypter(JWK key, JWEAlgorithm algorithm) {
            this.key = key;
            this.algorithm = algorithm;
        }

        @Override
        public byte[] decrypt(JWEHeader header, Base64URL encryptedKey, Base64URL iv,
                              Base64URL cipherText, Base64URL authTag, byte[] aad)
                throws JOSEException {
            EncryptionMethod method = header.getEncryptionMethod();
            if (method == null || !allEncryptionEncsSupported.contains(method)) {
                throw new JOSEException("Unsupported JWE encryption method: " + method);
            }
            if (iv == null || cipherText == null || authTag == null) {
                throw new JOSEException("JWE is missing required encryption parts");
            }
            byte[] contentEncryptionKey;
            if (key instanceof RSAKey rsaKey) {
                if (!JWEAlgorithm.RSA_OAEP_256.equals(algorithm) || encryptedKey == null) {
                    throw new JOSEException("Unsupported RSA key management algorithm: " + algorithm);
                }
                contentEncryptionKey = CryptoFacade.rsaOaepDecrypt(
                        rsaKey.toPrivateKey().getEncoded(), encryptedKey.decode());
            } else if (key instanceof OctetSequenceKey octetKey) {
                if (!JWEAlgorithm.DIR.equals(algorithm)) {
                    throw new JOSEException(
                            "Unsupported symmetric key management algorithm: " + algorithm);
                }
                contentEncryptionKey = octetKey.toByteArray();
            } else {
                throw new JOSEException("Unsupported JWE key type");
            }
            try {
                return CryptoFacade.aesGcmDecrypt(contentEncryptionKey, iv.decode(),
                        cipherText.decode(), authTag.decode(), aad);
            } finally {
                Arrays.fill(contentEncryptionKey, (byte) 0);
            }
        }

        @Override
        public Set<JWEAlgorithm> supportedJWEAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public Set<EncryptionMethod> supportedEncryptionMethods() {
            return Set.copyOf(allEncryptionEncsSupported);
        }

        @Override
        public JWEJCAContext getJCAContext() {
            return new JWEJCAContext();
        }
    }
}
