package cn.tolim.brainid.communal.crypto.digest;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.api.CryptoService;
import cn.tolim.spissatus4j.contract.crypto.DigestRequest;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class Digests {

    private final CryptoService cryptoService;
    private final CallerContext caller;

    public Digests(CryptoService cryptoService, CallerContext caller) {
        this.cryptoService = cryptoService;
        this.caller = caller;
    }

    public byte[] sha256(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        try {
            return cryptoService.digest(new DigestRequest(AlgorithmId.SHA_256, data, caller));
        } catch (RuntimeException e) {
            throw new CryptoException("cannot compute sha256 digest", e);
        }
    }

    public String sha256Hex(byte[] data) {
        return HexFormat.of().formatHex(sha256(data));
    }

    public String sha256Hex(String text) {
        Objects.requireNonNull(text, "text must not be null");
        return sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }
}