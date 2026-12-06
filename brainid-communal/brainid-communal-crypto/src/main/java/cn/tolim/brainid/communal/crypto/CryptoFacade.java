package cn.tolim.brainid.communal.crypto;

import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.crypto.rsa.RSAUtils;
import cn.tolim.brainid.communal.crypto.rsa.RsaPkcs1ShaProvider;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.CryptoService;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.crypto.*;
import cn.tolim.spissatus4j.contract.key.*;
import cn.tolim.spissatus4j.contract.policy.CallerContext;
import cn.tolim.spissatus4j.contract.runtime.ConstantTimeComparator;
import cn.tolim.spissatus4j.core.builder.SpissatusBuilders;
import cn.tolim.spissatus4j.core.runtime.DefaultConstantTimeComparator;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CryptoFacade {

    private static final CallerContext CALLER = CallerContext.system();
    private static final ConstantTimeComparator CONSTANT_TIME = new DefaultConstantTimeComparator();
    private static final Object KEY_LOCK = new Object();
    private static final Set<String> MANAGED_KEYS = ConcurrentHashMap.newKeySet();
    private static final byte ENVELOPE_VERSION = 1;
    private static final String HKDF_DIGEST = "HmacSHA256";
    private static final int SYMMETRIC_KEY_BYTES = 32;
    private static final int SIGNING_RSA_KEY_BITS = 2048;

    private CryptoFacade() {
    }

    public static byte[] randomBytes(int length) {
        return crypto().randomBytes(length);
    }

    public static int randomInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Random bound must be positive");
        }
        int limit = Integer.MAX_VALUE - (Integer.MAX_VALUE % bound);
        while (true) {
            byte[] bytes = crypto().randomBytes(4);
            int value = ((bytes[0] & 0xFF) << 24)
                    | ((bytes[1] & 0xFF) << 16)
                    | ((bytes[2] & 0xFF) << 8)
                    | (bytes[3] & 0xFF);
            value &= Integer.MAX_VALUE;
            if (value < limit) {
                return value % bound;
            }
        }
    }

    public static byte[] digest(String algorithm, byte[] data) {
        return digest(algorithm, data, 1);
    }

    public static byte[] digest(String algorithm, byte[] data, int iterations) {
        if (iterations < 1) {
            throw new IllegalArgumentException("Digest iterations must be at least one");
        }
        AlgorithmId algorithmId = digestAlgorithm(algorithm);
        byte[] value = data.clone();
        for (int i = 0; i < iterations; i++) {
            value = crypto().digest(new DigestRequest(algorithmId, value, CALLER));
        }
        return value;
    }

    public static String digestHex(String algorithm, byte[] data) {
        return HexUtils.bytes2HexString(digest(algorithm, data));
    }

    public static byte[] hmac(String algorithm, byte[] key, byte[] data) {
        AlgorithmId algorithmId = macAlgorithm(algorithm);
        KeyId keyId = manageHmacKey(algorithmId, key);
        return crypto().mac(new MacRequest(algorithmId, keyId, null, data, CALLER));
    }

    public static boolean verifyHmac(String algorithm, byte[] key, byte[] data, byte[] tag) {
        AlgorithmId algorithmId = macAlgorithm(algorithm);
        KeyId keyId = manageHmacKey(algorithmId, key);
        return crypto().verifyMac(new MacVerifyRequest(algorithmId, keyId, null, data, tag, CALLER));
    }

    public static byte[] deriveKey(KdfParameters parameters, char[] password, byte[] salt) {
        DerivedKey derived = crypto().deriveKey(KdfRequest.builder(parameters, CALLER)
                .password(password)
                .salt(Salt.of(salt))
                .build());
        return derived.key();
    }

    public static byte[] sign(String algorithm, byte[] privateKey, byte[] message) {
        AlgorithmId algorithmId = signatureAlgorithm(algorithm);
        KeyId keyId = managePrivateKey(keyManagementAlgorithm(algorithmId), privateKey);
        return crypto().sign(SignRequest.builder(algorithmId, keyId, message, CALLER).build());
    }

    public static boolean verifySignature(String algorithm, PublicKey publicKey,
                                          byte[] message, byte[] signature) {
        AlgorithmId algorithmId = signatureAlgorithm(algorithm);
        return crypto().verify(VerifyRequest.builder(algorithmId, message, signature, CALLER)
                .publicKey(publicKey)
                .build());
    }

    public static boolean verifySignature(String algorithm, byte[] publicKey,
                                          byte[] message, byte[] signature) {
        AlgorithmId algorithmId = signatureAlgorithm(algorithm);
        KeyId keyId = manageVerificationKey(keyManagementAlgorithm(algorithmId), publicKey);
        return crypto().verify(VerifyRequest.builder(algorithmId, message, signature, CALLER)
                .keyId(keyId)
                .build());
    }

    public static GeneratedKeyPair generateSigningKeyPair(String algorithm) {
        String canonical = signingKeyAlgorithm(algorithm);
        boolean ecKey = "ES256".equals(canonical);
        KeyGenerationRequest request = KeyGenerationRequest.builder(
                        ecKey ? KeyType.EC : KeyType.RSA,
                        ecKey ? AlgorithmId.ECDSA_P256 : AlgorithmId.RSA_PKCS1_SIGNATURE,
                        Set.of(KeyUsage.SIGN, KeyUsage.VERIFY))
                .keyBits(ecKey ? 0 : SIGNING_RSA_KEY_BITS)
                .build();
        KeyDescriptor descriptor = keyManager().generate(request, CALLER);
        try {
            byte[] privateKey = keyManager().privateKey(descriptor.keyId(), descriptor.version(),
                    KeyUsage.SIGN, CALLER).getEncoded();
            byte[] publicKey = keyManager().exportPublicKey(descriptor.keyId(),
                    descriptor.version(), CALLER);
            return new GeneratedKeyPair(privateKeyPem(privateKey),
                    RSAUtils.getPublicKeyPEM(publicKey));
        } finally {
            keyManager().destroy(descriptor.keyId(), descriptor.version(), CALLER);
        }
    }

    public static byte[] rsaOaepEncrypt(byte[] publicKey, byte[] plaintext) {
        KeyId keyId = managePublicKey(AlgorithmId.RSA_OAEP, publicKey);
        EncryptedData encrypted = crypto().encrypt(EncryptRequest.builder(
                AlgorithmId.RSA_OAEP, keyId, plaintext, CALLER).build());
        return encrypted.ciphertext();
    }

    public static byte[] rsaOaepDecrypt(byte[] privateKey, byte[] ciphertext) {
        KeyId keyId = managePrivateKey(AlgorithmId.RSA_OAEP, privateKey);
        return crypto().decrypt(DecryptRequest.builder(
                AlgorithmId.RSA_OAEP, keyId, ciphertext, CALLER).build());
    }

    public static AeadPayload aesGcmEncrypt(byte[] key, byte[] plaintext, byte[] aad) {
        KeyId keyId = manageSymmetricKey("jwe-content", key, KeyType.AES, AlgorithmId.AES_GCM,
                Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT));
        EncryptedData encrypted = crypto().encrypt(EncryptRequest.builder(
                        AlgorithmId.AES_GCM, keyId, plaintext, CALLER)
                .aad(AAD.of(aad))
                .build());
        return new AeadPayload(encrypted.nonce().asBytes(), encrypted.ciphertext(),
                encrypted.tag());
    }

    public static byte[] aesGcmDecrypt(byte[] key, byte[] nonce, byte[] ciphertext, byte[] tag,
                                       byte[] aad) {
        KeyId keyId = manageSymmetricKey("jwe-content", key, KeyType.AES, AlgorithmId.AES_GCM,
                Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT));
        return crypto().decrypt(DecryptRequest.builder(
                        AlgorithmId.AES_GCM, keyId, ciphertext, CALLER)
                .nonce(Nonce.of(nonce))
                .tag(tag)
                .aad(AAD.of(aad))
                .build());
    }

    public static boolean constantTimeEquals(byte[] left, byte[] right) {
        return CONSTANT_TIME.equals(left, right);
    }

    public static boolean constantTimeEquals(String left, String right) {
        return CONSTANT_TIME.equals(left, right);
    }

    public static byte[] encrypt(String purpose, byte[] keyMaterial, byte[] plaintext, String aad) {
        byte[] derived = deriveSymmetricKey(purpose, keyMaterial);
        try {
            KeyId keyId = manageSymmetricKey(purpose, derived, KeyType.AES,
                    AlgorithmId.AES_GCM, Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT));
            EncryptedData encrypted = crypto().encrypt(EncryptRequest.builder(AlgorithmId.AES_GCM,
                            keyId, plaintext, CALLER)
                    .aad(AAD.ofUtf8(aad))
                    .build());
            return pack(encrypted);
        } finally {
            Arrays.fill(derived, (byte) 0);
        }
    }

    public static byte[] decrypt(String purpose, byte[] keyMaterial, byte[] payload, String aad) {
        Unpacked unpacked = unpack(payload);
        byte[] derived = deriveSymmetricKey(purpose, keyMaterial);
        try {
            KeyId keyId = manageSymmetricKey(purpose, derived, KeyType.AES,
                    AlgorithmId.AES_GCM, Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT));
            DecryptRequest request = DecryptRequest.builder(AlgorithmId.AES_GCM, keyId,
                            unpacked.ciphertext(), CALLER)
                    .nonce(unpacked.nonce())
                    .tag(unpacked.tag())
                    .keyVersion(cn.tolim.spissatus4j.contract.key.KeyVersion.of(
                            unpacked.keyVersion()))
                    .aad(AAD.ofUtf8(aad))
                    .build();
            return crypto().decrypt(request);
        } finally {
            Arrays.fill(derived, (byte) 0);
        }
    }

    private static AlgorithmId digestAlgorithm(String algorithm) {
        String normalized = normalize(algorithm);
        return switch (normalized) {
            case "MD4" -> throw new CryptoUnavailableException(
                    "MD4 is prohibited; use SHA-256, SHA-384, SHA-512 or SM3");
            case "MD5" -> throw new CryptoUnavailableException(
                    "MD5 is prohibited; use SHA-256, SHA-384, SHA-512 or SM3");
            case "SHA", "SHA1", "SHA-1" -> throw new CryptoUnavailableException(
                    "SHA-1 is prohibited; use SHA-256, SHA-384, SHA-512 or SM3");
            case "SHA-256", "SHA256" -> AlgorithmId.SHA_256;
            case "SHA-384", "SHA384" -> AlgorithmId.SHA_384;
            case "SHA-512", "SHA512" -> AlgorithmId.SHA_512;
            case "SHA3-256", "SHA3256" -> AlgorithmId.SHA3_256;
            case "SHA3-512", "SHA3512" -> AlgorithmId.SHA3_512;
            case "SM3" -> AlgorithmId.SM3;
            default -> AlgorithmId.of(algorithm);
        };
    }

    private static AlgorithmId macAlgorithm(String algorithm) {
        String normalized = normalize(algorithm);
        return switch (normalized) {
            case "HMAC-SHA256", "HMACSHA256" -> AlgorithmId.HMAC_SHA256;
            case "HMAC-SHA384", "HMACSHA384" -> AlgorithmId.HMAC_SHA384;
            case "HMAC-SHA512", "HMACSHA512" -> AlgorithmId.HMAC_SHA512;
            case "HMAC-SM3", "HMACSM3" -> AlgorithmId.HMAC_SM3;
            case "MD4", "HMACMD4", "HMAC-MD4" ->
                    throw new CryptoUnavailableException("HMAC-MD4 is prohibited");
            case "MD5", "HMACMD5", "HMAC-MD5" ->
                    throw new CryptoUnavailableException("HMAC-MD5 is prohibited");
            case "SHA", "SHA1", "SHA-1", "HMACSHA1", "HMAC-SHA1", "HMAC-SHA-1" ->
                    throw new CryptoUnavailableException("HMAC-SHA-1 is prohibited");
            default -> throw new IllegalArgumentException("Unsupported MAC algorithm: " + algorithm);
        };
    }

    private static AlgorithmId signatureAlgorithm(String algorithm) {
        String normalized = normalize(algorithm);
        return switch (normalized) {
            case "RS256", "RSA-PKCS1-V1.5-SIGNATURE", "SHA256WITHRSA",
                    "SHA256WITHRSAENCRYPTION", "RSA-SHA256" -> AlgorithmId.RSA_PKCS1_SIGNATURE;
            case "RS384", "SHA384WITHRSA", "SHA384WITHRSAENCRYPTION" ->
                    RsaPkcs1ShaProvider.RSA_PKCS1_SHA384;
            case "RS512", "SHA512WITHRSA", "SHA512WITHRSAENCRYPTION" ->
                    RsaPkcs1ShaProvider.RSA_PKCS1_SHA512;
            case "PS256", "RSA-PSS" -> AlgorithmId.RSA_PSS;
            default -> throw new CryptoUnavailableException(
                    "Unsupported signature algorithm: " + algorithm);
        };
    }

    private static String signingKeyAlgorithm(String algorithm) {
        String normalized = normalize(algorithm);
        return switch (normalized) {
            case "RS256", "RS384", "RS512", "ES256" -> normalized;
            default -> throw new CryptoUnavailableException(
                    "Unsupported signing key algorithm: " + algorithm);
        };
    }

    private static String privateKeyPem(byte[] pkcs8) {
        return "-----BEGIN PRIVATE KEY-----" + RSAUtils.LINE_SEPARATOR
                + RSAUtils.getBase64PEM(pkcs8) + RSAUtils.LINE_SEPARATOR
                + "-----END PRIVATE KEY-----" + RSAUtils.LINE_SEPARATOR;
    }

    private static String normalize(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Algorithm name must not be blank");
        }
        return algorithm.trim().toUpperCase(java.util.Locale.ROOT).replace("_", "-");
    }

    private static AlgorithmId keyManagementAlgorithm(AlgorithmId signatureAlgorithm) {
        if (signatureAlgorithm.equals(RsaPkcs1ShaProvider.RSA_PKCS1_SHA384)
                || signatureAlgorithm.equals(RsaPkcs1ShaProvider.RSA_PKCS1_SHA512)) {
            return AlgorithmId.RSA_PKCS1_SIGNATURE;
        }
        return signatureAlgorithm;
    }

    private static KeyId manageHmacKey(AlgorithmId algorithm, byte[] key) {
        byte[] derived = deriveSymmetricKey("hmac", key);
        try {
            return manageSymmetricKey("hmac-" + algorithm.id().toLowerCase(java.util.Locale.ROOT),
                    derived, KeyType.HMAC, algorithm, Set.of(KeyUsage.MAC));
        } finally {
            Arrays.fill(derived, (byte) 0);
        }
    }

    private static KeyId manageSymmetricKey(String purpose, byte[] derivedKey, KeyType type,
                                            AlgorithmId algorithm,
                                            Set<KeyUsage> usages) {
        String keyIdValue = derivedKeyId(purpose, derivedKey);
        KeyId keyId = KeyId.of(keyIdValue);
        synchronized (KEY_LOCK) {
            if (MANAGED_KEYS.contains(keyId.value())) {
                return keyId;
            }
            if (keyManager().describe(keyId, null, CALLER).isPresent()) {
                MANAGED_KEYS.add(keyId.value());
                return keyId;
            }
            KeyDescriptor descriptor = keyManager().importKey(KeyImportRequest.builder(keyId,
                            ImportFormat.RAW, derivedKey, type, algorithm, usages)
                    .build(), CALLER);
            keyManager().activate(keyId, descriptor.version(), CALLER);
            MANAGED_KEYS.add(keyId.value());
            return keyId;
        }
    }

    private static KeyId managePrivateKey(AlgorithmId algorithm, byte[] privateKey) {
        return manageImportedKey("private-key", privateKey, KeyType.RSA, algorithm,
                Set.of(KeyUsage.SIGN, KeyUsage.DECRYPT), ImportFormat.PKCS8);
    }

    private static KeyId managePublicKey(AlgorithmId algorithm, byte[] publicKey) {
        return manageImportedKey("public-key", publicKey, KeyType.RSA, algorithm,
                Set.of(KeyUsage.ENCRYPT), ImportFormat.X509);
    }

    private static KeyId manageVerificationKey(AlgorithmId algorithm, byte[] publicKey) {
        return manageImportedKey("verification-key", publicKey, KeyType.RSA, algorithm,
                Set.of(KeyUsage.VERIFY), ImportFormat.X509);
    }

    private static KeyId manageImportedKey(String purpose, byte[] material, KeyType type,
                                           AlgorithmId algorithm, Set<KeyUsage> usages,
                                           ImportFormat format) {
        String keyIdValue = derivedKeyId(purpose + "-" + algorithm.id(), material);
        KeyId keyId = KeyId.of(keyIdValue);
        synchronized (KEY_LOCK) {
            if (MANAGED_KEYS.contains(keyId.value())) {
                return keyId;
            }
            if (keyManager().describe(keyId, null, CALLER).isPresent()) {
                MANAGED_KEYS.add(keyId.value());
                return keyId;
            }
            KeyDescriptor descriptor = keyManager().importKey(KeyImportRequest.builder(keyId,
                            format, material, type, algorithm, usages)
                    .build(), CALLER);
            if (type == KeyType.RSA && descriptor.keyBits() > 0 && descriptor.keyBits() < 2048) {
                throw new CryptoUnavailableException(
                        "RSA keys must be at least 2048 bits; supplied " + descriptor.keyBits());
            }
            keyManager().activate(keyId, descriptor.version(), CALLER);
            MANAGED_KEYS.add(keyId.value());
            return keyId;
        }
    }

    private static String derivedKeyId(String purpose, byte[] derivedKey) {
        byte[] purposeBytes = purpose.getBytes(StandardCharsets.UTF_8);
        byte[] material = new byte[purposeBytes.length + 1 + derivedKey.length];
        System.arraycopy(purposeBytes, 0, material, 0, purposeBytes.length);
        material[purposeBytes.length] = 0;
        System.arraycopy(derivedKey, 0, material, purposeBytes.length + 1, derivedKey.length);
        try {
            String hex = HexUtils.bytes2HexString(digest(AlgorithmId.SHA_256.id(), material));
            return "brainid-" + purpose + "-" + hex.substring(0, 32);
        } finally {
            Arrays.fill(material, (byte) 0);
        }
    }

    private static byte[] deriveSymmetricKey(String purpose, byte[] keyMaterial) {
        if (keyMaterial == null || keyMaterial.length == 0) {
            throw new IllegalArgumentException("Key material must not be empty");
        }
        KdfParameters parameters = new KdfParameters.Hkdf(SYMMETRIC_KEY_BYTES,
                purpose.getBytes(StandardCharsets.UTF_8), HKDF_DIGEST);
        DerivedKey derived = crypto().deriveKey(KdfRequest.builder(parameters, CALLER)
                .inputKeyMaterial(keyMaterial)
                .build());
        return derived.key();
    }

    private static byte[] pack(EncryptedData encrypted) {
        byte[] nonce = encrypted.nonce().asBytes();
        byte[] tag = encrypted.tag();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            out.writeByte(ENVELOPE_VERSION);
            out.writeByte(nonce.length);
            out.write(nonce);
            out.writeByte(tag.length);
            out.write(tag);
            out.writeLong(encrypted.keyVersion().value());
            out.write(encrypted.ciphertext());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to encode encrypted payload", e);
        }
        return buffer.toByteArray();
    }

    private static Unpacked unpack(byte[] payload) {
        if (payload == null || payload.length < 3) {
            throw new IllegalArgumentException("Encrypted payload is too short");
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload))) {
            int version = in.readUnsignedByte();
            if (version != ENVELOPE_VERSION) {
                throw new IllegalArgumentException("Unsupported encrypted payload version: " + version);
            }
            int nonceLength = in.readUnsignedByte();
            if (nonceLength == 0 || nonceLength > 64) {
                throw new IllegalArgumentException("Encrypted payload has an invalid nonce length");
            }
            byte[] nonce = new byte[nonceLength];
            in.readFully(nonce);
            int tagLength = in.readUnsignedByte();
            if (tagLength == 0) {
                throw new IllegalArgumentException("Encrypted payload has an invalid tag length");
            }
            byte[] tag = new byte[tagLength];
            in.readFully(tag);
            long keyVersion = in.readLong();
            if (keyVersion < 1) {
                throw new IllegalArgumentException("Encrypted payload has an invalid key version");
            }
            byte[] ciphertext = in.readAllBytes();
            return new Unpacked(Nonce.of(nonce), tag, keyVersion, ciphertext);
        } catch (IOException e) {
            throw new IllegalArgumentException("Encrypted payload is truncated", e);
        }
    }

    private static Spissatus spissatus() {
        return SpissatusHolder.INSTANCE;
    }

    private static CryptoService crypto() {
        return spissatus().crypto();
    }

    private static cn.tolim.spissatus4j.contract.key.KeyManager keyManager() {
        return spissatus().keyManager();
    }

    private record Unpacked(Nonce nonce, byte[] tag, long keyVersion, byte[] ciphertext) {
    }

    public record GeneratedKeyPair(String privateKeyPem, String publicKeyPem) {
    }

    public record AeadPayload(byte[] nonce, byte[] ciphertext, byte[] tag) {

        public AeadPayload {
            nonce = nonce.clone();
            ciphertext = ciphertext.clone();
            tag = tag.clone();
        }

        @Override
        public byte[] nonce() {
            return nonce.clone();
        }

        @Override
        public byte[] ciphertext() {
            return ciphertext.clone();
        }

        @Override
        public byte[] tag() {
            return tag.clone();
        }
    }

    private static final class SpissatusHolder {
        private static final Spissatus INSTANCE = SpissatusBuilders.builder()
                .setting("spissatus.key.provider", "memory")
                .setting("spissatus.key.retain.versions", "1000")
                .algorithmProvider(new RsaPkcs1ShaProvider())
                .build();
    }
}
