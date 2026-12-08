package cn.tolim.brainid.communal.crypto.random;

import java.util.Base64;
import java.util.HexFormat;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.api.CryptoService;

public final class RandomTokens {

    private final CryptoService cryptoService;

    public RandomTokens(CryptoService cryptoService) {
        this.cryptoService = cryptoService;
    }

    public byte[] bytes(int length) {
        if (length < 1) {
            throw new IllegalArgumentException("length must be at least 1");
        }
        try {
            return cryptoService.randomBytes(length);
        } catch (RuntimeException e) {
            throw new CryptoException("cannot generate random bytes", e);
        }
    }

    public String hex(int byteLength) {
        return HexFormat.of().formatHex(bytes(byteLength));
    }

    public String base64Url(int byteLength) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes(byteLength));
    }
}