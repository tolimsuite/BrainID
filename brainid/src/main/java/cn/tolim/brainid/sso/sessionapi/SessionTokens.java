package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class SessionTokens {

    private static final int TOKEN_BYTES = 32;

    private SessionTokens() {
    }

    static String generate() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    static String hash(String token) {
        return CryptoFacade.digestHex("SHA-256", token.getBytes(StandardCharsets.UTF_8));
    }
}