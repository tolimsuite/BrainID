package cn.tolim.brainid.communal.crypto.signature;

import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.CryptoService;
import cn.tolim.spissatus4j.contract.crypto.MacRequest;
import cn.tolim.spissatus4j.contract.crypto.MacVerifyRequest;
import cn.tolim.spissatus4j.contract.key.KeyDescriptor;
import cn.tolim.spissatus4j.contract.key.KeyGenerationRequest;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.key.KeyManager;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class HmacSignatures {

    private static final int KEY_BITS = 256;

    private final CryptoService cryptoService;
    private final KeyManager keyManager;
    private final CallerContext caller;

    public HmacSignatures(CryptoService cryptoService, KeyManager keyManager, CallerContext caller) {
        this.cryptoService = cryptoService;
        this.keyManager = keyManager;
        this.caller = caller;
    }

    public String createKey() {
        try {
            KeyDescriptor descriptor = keyManager.generate(KeyGenerationRequest.builder(
                            KeyType.HMAC, AlgorithmId.HMAC_SHA256, Set.of(KeyUsage.MAC))
                    .keyBits(KEY_BITS)
                    .build(), caller);
            return descriptor.keyId().value();
        } catch (RuntimeException e) {
            throw new CryptoException("cannot create hmac key", e);
        }
    }

    public byte[] sign(String keyId, byte[] data) {
        KeyId id = requireKeyId(keyId);
        Objects.requireNonNull(data, "data must not be null");
        try {
            return cryptoService.mac(new MacRequest(AlgorithmId.HMAC_SHA256, id, null, data, caller));
        } catch (RuntimeException e) {
            throw new CryptoException("cannot compute hmac signature with key " + keyId, e);
        }
    }

    public boolean verify(String keyId, byte[] data, byte[] signature) {
        KeyId id = requireKeyId(keyId);
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(signature, "signature must not be null");
        try {
            return cryptoService.verifyMac(new MacVerifyRequest(AlgorithmId.HMAC_SHA256, id, null, data, signature, caller));
        } catch (RuntimeException e) {
            throw new CryptoException("cannot verify hmac signature with key " + keyId, e);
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