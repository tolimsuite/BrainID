package cn.tolim.brainid.communal.crypto.signature;

import java.math.BigInteger;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.CryptoService;
import cn.tolim.spissatus4j.contract.crypto.SignRequest;
import cn.tolim.spissatus4j.contract.crypto.VerifyRequest;
import cn.tolim.spissatus4j.contract.key.ImportFormat;
import cn.tolim.spissatus4j.contract.key.KeyDescriptor;
import cn.tolim.spissatus4j.contract.key.KeyGenerationRequest;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.key.KeyImportRequest;
import cn.tolim.spissatus4j.contract.key.KeyManager;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.key.KeyVersion;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class Signatures {

    private static final AlgorithmId ALGORITHM = AlgorithmId.RSA_PKCS1_SIGNATURE;
    private static final int MIN_KEY_BITS = 2048;

    private final CryptoService cryptoService;
    private final KeyManager keyManager;
    private final CallerContext caller;

    public Signatures(CryptoService cryptoService, KeyManager keyManager, CallerContext caller) {
        this.cryptoService = cryptoService;
        this.keyManager = keyManager;
        this.caller = caller;
    }

    public String createRsaKey(int keyBits) {
        requireKeyBits(keyBits);
        try {
            KeyDescriptor descriptor = keyManager.generate(KeyGenerationRequest.builder(
                            KeyType.RSA, ALGORITHM, Set.of(KeyUsage.SIGN, KeyUsage.VERIFY))
                    .keyBits(keyBits)
                    .build(), caller);
            return descriptor.keyId().value();
        } catch (RuntimeException e) {
            throw new CryptoException("cannot create rsa signing key", e);
        }
    }

    public String ensureRsaKey(String keyId, int keyBits) {
        KeyId id = requireKeyId(keyId);
        requireKeyBits(keyBits);
        try {
            List<KeyDescriptor> versions = keyManager.versions(id, caller);
            if (versions.isEmpty()) {
                KeyDescriptor descriptor = keyManager.generate(KeyGenerationRequest.builder(
                                KeyType.RSA, ALGORITHM, Set.of(KeyUsage.SIGN, KeyUsage.VERIFY))
                        .keyId(id)
                        .keyBits(keyBits)
                        .build(), caller);
                return descriptor.keyId().value();
            }
            boolean active = versions.stream()
                    .anyMatch(version -> version.isActive()
                            && version.supportsUsage(KeyUsage.SIGN)
                            && version.supportsUsage(KeyUsage.VERIFY));
            if (!active) {
                throw new CryptoException("rsa signing key " + keyId + " has no active version");
            }
            return keyId;
        } catch (CryptoException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new CryptoException("cannot ensure rsa signing key " + keyId, e);
        }
    }

    public String ensureRsaPublicKey(String keyId, byte[] subjectPublicKeyInfoDer) {
        KeyId id = requireKeyId(keyId);
        Objects.requireNonNull(subjectPublicKeyInfoDer, "subjectPublicKeyInfoDer must not be null");
        try {
            if (!keyManager.versions(id, caller).isEmpty()) {
                return keyId;
            }
            keyManager.importKey(KeyImportRequest.builder(
                            id,
                            ImportFormat.X509,
                            subjectPublicKeyInfoDer.clone(),
                            KeyType.RSA,
                            ALGORITHM,
                            Set.of(KeyUsage.VERIFY))
                    .build(), caller);
            keyManager.activate(id, KeyVersion.first(), caller);
            return keyId;
        } catch (RuntimeException e) {
            throw new CryptoException("cannot import rsa public key " + keyId, e);
        }
    }

    public RsaPublicKeyJwk publicKeyJwk(String keyId) {
        KeyId id = requireKeyId(keyId);
        try {
            KeyDescriptor descriptor = keyManager.peekForUse(id, null, KeyUsage.VERIFY, caller);
            PublicKey publicKey = keyManager.publicKey(id, descriptor.version(), KeyUsage.VERIFY, caller);
            if (!(publicKey instanceof RSAPublicKey rsaPublicKey)) {
                throw new CryptoException("key " + keyId + " is not an rsa key");
            }
            return new RsaPublicKeyJwk(
                    keyId,
                    base64Url(unsignedBytes(rsaPublicKey.getModulus())),
                    base64Url(unsignedBytes(rsaPublicKey.getPublicExponent())));
        } catch (CryptoException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new CryptoException("cannot read rsa public key " + keyId, e);
        }
    }

    private static void requireKeyBits(int keyBits) {
        if (keyBits < MIN_KEY_BITS) {
            throw new IllegalArgumentException("keyBits must be at least " + MIN_KEY_BITS);
        }
    }

    private static byte[] unsignedBytes(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] unsigned = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, unsigned, 0, unsigned.length);
            return unsigned;
        }
        return bytes;
    }

    private static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    public byte[] sign(String keyId, byte[] data) {
        KeyId id = requireKeyId(keyId);
        Objects.requireNonNull(data, "data must not be null");
        try {
            return cryptoService.sign(SignRequest.builder(ALGORITHM, id, data, caller).build());
        } catch (RuntimeException e) {
            throw new CryptoException("cannot sign data with key " + keyId, e);
        }
    }

    public boolean verify(String keyId, byte[] data, byte[] signature) {
        KeyId id = requireKeyId(keyId);
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(signature, "signature must not be null");
        try {
            return cryptoService.verify(VerifyRequest.builder(ALGORITHM, data, signature, caller)
                    .keyId(id)
                    .build());
        } catch (RuntimeException e) {
            throw new CryptoException("cannot verify signature with key " + keyId, e);
        }
    }

    public String signHex(String keyId, byte[] data) {
        return HexFormat.of().formatHex(sign(keyId, data));
    }

    public boolean verifyHex(String keyId, byte[] data, String signatureHex) {
        Objects.requireNonNull(signatureHex, "signatureHex must not be null");
        return verify(keyId, data, HexFormat.of().parseHex(signatureHex));
    }

    private static KeyId requireKeyId(String keyId) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be blank");
        }
        return KeyId.of(keyId);
    }
}