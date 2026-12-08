package cn.tolim.brainid.communal.crypto.cipher;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.crypto.EncryptRequest;
import cn.tolim.spissatus4j.contract.envelope.BinaryEncoding;
import cn.tolim.spissatus4j.contract.envelope.Envelope;
import cn.tolim.spissatus4j.contract.envelope.EnvelopeFormat;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class DataCipher {

    private final Spissatus spissatus;
    private final CallerContext caller;

    public DataCipher(Spissatus spissatus, CallerContext caller) {
        this.spissatus = spissatus;
        this.caller = caller;
    }

    public String seal(String keyId, String plaintext) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be blank");
        }
        Objects.requireNonNull(plaintext, "plaintext must not be null");
        KeyId id = KeyId.of(keyId);
        try {
            EncryptRequest request = EncryptRequest.builder(
                            AlgorithmId.AES_GCM,
                            id,
                            plaintext.getBytes(StandardCharsets.UTF_8),
                            caller)
                    .build();
            Envelope envelope = spissatus.encryptToEnvelope(request, EnvelopeFormat.JSON, BinaryEncoding.BASE64);
            byte[] encoded = spissatus.envelopeService().encode(envelope, EnvelopeFormat.JSON);
            return Base64.getEncoder().withoutPadding().encodeToString(encoded);
        } catch (RuntimeException e) {
            throw new CryptoException("cannot seal data with key " + keyId, e);
        }
    }

    public String open(String sealedText) {
        if (sealedText == null || sealedText.isBlank()) {
            throw new IllegalArgumentException("sealedText must not be blank");
        }
        try {
            byte[] encoded = Base64.getDecoder().decode(sealedText);
            byte[] plaintext = spissatus.decryptEnvelope(encoded, caller);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            throw new CryptoException("cannot open sealed data", e);
        }
    }
}