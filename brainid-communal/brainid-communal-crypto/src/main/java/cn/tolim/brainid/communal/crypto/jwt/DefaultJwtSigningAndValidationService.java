package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jca.JCAContext;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.SignedJWT;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.*;

public class DefaultJwtSigningAndValidationService implements JwtSigningAndValidationService {

    private final Map<String, JWK> keys;
    private final Set<JWSAlgorithm> allSigningAlgsSupported;
    private String defaultSignerKeyId;
    private JWSAlgorithm defaultSigningAlgorithm;

    public DefaultJwtSigningAndValidationService(Map<String, JWK> keys)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        if (keys == null || keys.isEmpty()) {
            throw new IllegalArgumentException("At least one JWK is required");
        }
        this.keys = Map.copyOf(keys);
        this.allSigningAlgsSupported = supportedAlgorithms(this.keys);
        initializeDefaults();
    }

    public DefaultJwtSigningAndValidationService(JWKSetKeyStore keyStore)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        this.keys = JwtKeySets.index(keyStore.getKeys(), null);
        this.allSigningAlgsSupported = supportedAlgorithms(this.keys);
        initializeDefaults();
    }

    public DefaultJwtSigningAndValidationService(String jwkSetString, String defaultSignerKeyId,
                                                 String defaultAlgorithm)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        this.keys = JwtKeySets.parse(jwkSetString, defaultSignerKeyId);
        this.allSigningAlgsSupported = supportedAlgorithms(this.keys);
        this.defaultSignerKeyId = defaultSignerKeyId;
        initializeDefaults();
        if (defaultAlgorithm != null && !defaultAlgorithm.isBlank()) {
            setDefaultSigningAlgorithmName(defaultAlgorithm);
        }
    }

    private static Set<JWSAlgorithm> supportedAlgorithms(Map<String, JWK> keys) {
        Set<JWSAlgorithm> algorithms = new LinkedHashSet<>();
        for (JWK key : keys.values()) {
            if (key instanceof OctetSequenceKey) {
                algorithms.add(JWSAlgorithm.HS256);
                algorithms.add(JWSAlgorithm.HS384);
                algorithms.add(JWSAlgorithm.HS512);
            } else if (key instanceof RSAKey) {
                algorithms.add(JWSAlgorithm.RS256);
                algorithms.add(JWSAlgorithm.PS256);
            }
        }
        if (algorithms.isEmpty()) {
            throw new IllegalArgumentException("No supported signing keys were configured");
        }
        return Set.copyOf(algorithms);
    }

    private static boolean canSign(JWK key) {
        return key instanceof OctetSequenceKey || (key instanceof RSAKey rsa && rsa.isPrivate());
    }

    private static JWSAlgorithm defaultAlgorithmForKey(JWK key) {
        if (key instanceof RSAKey) {
            return JWSAlgorithm.RS256;
        }
        if (key instanceof OctetSequenceKey) {
            return JWSAlgorithm.HS512;
        }
        throw new IllegalArgumentException("Unsupported JWK type: " + key.getKeyType());
    }

    private static boolean algorithmSupportedByKey(JWK key, JWSAlgorithm algorithm) {
        if (key instanceof OctetSequenceKey) {
            return JWSAlgorithm.HS256.equals(algorithm)
                    || JWSAlgorithm.HS384.equals(algorithm)
                    || JWSAlgorithm.HS512.equals(algorithm);
        }
        if (key instanceof RSAKey) {
            return JWSAlgorithm.RS256.equals(algorithm) || JWSAlgorithm.PS256.equals(algorithm);
        }
        return false;
    }

    private static JWSSigner signer(JWK key, JWSAlgorithm algorithm) throws JOSEException {
        if (key instanceof OctetSequenceKey octetKey) {
            return new HmacSigner(algorithm, octetKey.toByteArray());
        }
        if (key instanceof RSAKey rsaKey) {
            return new RsaSigner(algorithm, rsaKey);
        }
        throw new JOSEException("Unsupported signing key type: " + key.getKeyType());
    }

    private static JWSVerifier verifier(JWK key, JWSAlgorithm algorithm) throws JOSEException {
        if (key instanceof OctetSequenceKey octetKey) {
            return new HmacVerifier(algorithm, octetKey.toByteArray());
        }
        if (key instanceof RSAKey rsaKey) {
            return new RsaVerifier(algorithm, rsaKey);
        }
        throw new JOSEException("Unsupported verification key type: " + key.getKeyType());
    }

    private static String hmacAlgorithm(JWSAlgorithm algorithm) {
        if (JWSAlgorithm.HS256.equals(algorithm)) {
            return "HmacSHA256";
        }
        if (JWSAlgorithm.HS384.equals(algorithm)) {
            return "HmacSHA384";
        }
        if (JWSAlgorithm.HS512.equals(algorithm)) {
            return "HmacSHA512";
        }
        throw new IllegalArgumentException("Unsupported HMAC algorithm: " + algorithm);
    }

    private static String rsaAlgorithm(JWSAlgorithm algorithm) {
        if (JWSAlgorithm.RS256.equals(algorithm)) {
            return "RS256";
        }
        if (JWSAlgorithm.PS256.equals(algorithm)) {
            return "RSA-PSS";
        }
        throw new IllegalArgumentException("Unsupported RSA algorithm: " + algorithm);
    }

    @Override
    public String getDefaultSignerKeyId() {
        return defaultSignerKeyId;
    }

    public void setDefaultSignerKeyId(String defaultSignerId) {
        if (defaultSignerId == null || defaultSignerId.isBlank()) {
            throw new IllegalArgumentException("Default signer key id must not be blank");
        }
        if (!keys.containsKey(defaultSignerId) && keys.size() != 1) {
            throw new IllegalArgumentException("Unknown default signer key id: " + defaultSignerId);
        }
        this.defaultSignerKeyId = defaultSignerId;
    }

    @Override
    public JWSAlgorithm getDefaultSigningAlgorithm() {
        return defaultSigningAlgorithm;
    }

    public String getDefaultSigningAlgorithmName() {
        return defaultSigningAlgorithm == null ? null : defaultSigningAlgorithm.getName();
    }

    public void setDefaultSigningAlgorithmName(String algName) {
        if (algName == null || algName.isBlank()) {
            throw new IllegalArgumentException("Default signing algorithm must not be blank");
        }
        JWSAlgorithm algorithm = JWSAlgorithm.parse(algName);
        if (!allSigningAlgsSupported.contains(algorithm)) {
            throw new IllegalArgumentException(
                    "Signing algorithm is not supported by the configured keys: " + algName);
        }
        this.defaultSigningAlgorithm = algorithm;
    }

    @Override
    public void signJwt(SignedJWT jwt) {
        if (defaultSigningAlgorithm == null) {
            throw new IllegalStateException("Default signing algorithm is not configured");
        }
        signJwt(jwt, defaultSigningAlgorithm);
    }

    @Override
    public void signJwt(SignedJWT jwt, JWSAlgorithm alg) {
        if (jwt == null) {
            throw new IllegalArgumentException("JWT must not be null");
        }
        if (!allSigningAlgsSupported.contains(alg)) {
            throw new IllegalArgumentException("Signing algorithm is not supported: " + alg);
        }
        JWK key = signingKey(jwt.getHeader().getKeyID(), alg);
        try {
            jwt.sign(signer(key, alg));
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT signing failed", e);
        }
    }

    @Override
    public boolean validateSignature(SignedJWT jwt) {
        if (jwt == null) {
            return false;
        }
        JWSAlgorithm algorithm = jwt.getHeader().getAlgorithm();
        if (algorithm == null || !allSigningAlgsSupported.contains(algorithm)) {
            return false;
        }
        String keyId = jwt.getHeader().getKeyID();
        if (keyId != null && keys.containsKey(keyId)) {
            return verify(jwt, keys.get(keyId), algorithm);
        }
        for (JWK key : keys.values()) {
            if (algorithmSupportedByKey(key, algorithm) && verify(jwt, key, algorithm)) {
                return true;
            }
        }
        return false;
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
    public Collection<JWSAlgorithm> getAllSigningAlgsSupported() {
        return Set.copyOf(allSigningAlgsSupported);
    }

    private boolean verify(SignedJWT jwt, JWK key, JWSAlgorithm algorithm) {
        if (!algorithmSupportedByKey(key, algorithm)) {
            return false;
        }
        try {
            return jwt.verify(verifier(key, algorithm));
        } catch (JOSEException e) {
            return false;
        }
    }

    private JWK signingKey(String requestedKeyId, JWSAlgorithm algorithm) {
        String keyId = requestedKeyId;
        if (keyId == null || keyId.isBlank()) {
            keyId = defaultSignerKeyId;
        }
        JWK key = keyId == null ? null : keys.get(keyId);
        if (key == null && keys.size() == 1) {
            key = keys.values().iterator().next();
        }
        if (key == null) {
            throw new IllegalArgumentException("Signing key is not configured: " + keyId);
        }
        if (!algorithmSupportedByKey(key, algorithm)) {
            throw new IllegalArgumentException(
                    "Key " + key.getKeyID() + " does not support algorithm " + algorithm);
        }
        return key;
    }

    private void initializeDefaults() {
        if (defaultSignerKeyId == null || defaultSignerKeyId.isBlank()) {
            defaultSignerKeyId = firstSigningKeyId();
        }
        if (defaultSigningAlgorithm == null) {
            JWK key = keys.get(defaultSignerKeyId);
            defaultSigningAlgorithm = key == null ? null : defaultAlgorithmForKey(key);
        }
    }

    private String firstSigningKeyId() {
        for (Map.Entry<String, JWK> entry : keys.entrySet()) {
            if (canSign(entry.getValue())) {
                return entry.getKey();
            }
        }
        return keys.keySet().iterator().next();
    }

    private static final class HmacSigner implements JWSSigner {

        private final JWSAlgorithm algorithm;
        private final byte[] secret;

        private HmacSigner(JWSAlgorithm algorithm, byte[] secret) {
            this.algorithm = algorithm;
            this.secret = secret;
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) {
            return Base64URL.encode(CryptoFacade.hmac(
                    hmacAlgorithm(algorithm), secret, signingInput));
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }

    private static final class HmacVerifier implements JWSVerifier {

        private final JWSAlgorithm algorithm;
        private final byte[] secret;

        private HmacVerifier(JWSAlgorithm algorithm, byte[] secret) {
            this.algorithm = algorithm;
            this.secret = secret;
        }

        @Override
        public boolean verify(JWSHeader header, byte[] signingInput, Base64URL signature) {
            return CryptoFacade.verifyHmac(hmacAlgorithm(algorithm), secret, signingInput,
                    signature.decode());
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }

    private static final class RsaSigner implements JWSSigner {

        private final JWSAlgorithm algorithm;
        private final RSAKey key;

        private RsaSigner(JWSAlgorithm algorithm, RSAKey key) {
            this.algorithm = algorithm;
            this.key = key;
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) throws JOSEException {
            byte[] privateKey = key.toPrivateKey().getEncoded();
            return Base64URL.encode(CryptoFacade.sign(
                    rsaAlgorithm(algorithm), privateKey, signingInput));
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }

    private static final class RsaVerifier implements JWSVerifier {

        private final JWSAlgorithm algorithm;
        private final RSAKey key;

        private RsaVerifier(JWSAlgorithm algorithm, RSAKey key) {
            this.algorithm = algorithm;
            this.key = key;
        }

        @Override
        public boolean verify(JWSHeader header, byte[] signingInput, Base64URL signature)
                throws JOSEException {
            return CryptoFacade.verifySignature(rsaAlgorithm(algorithm), key.toPublicKey(),
                    signingInput, signature.decode());
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(algorithm);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }
}
