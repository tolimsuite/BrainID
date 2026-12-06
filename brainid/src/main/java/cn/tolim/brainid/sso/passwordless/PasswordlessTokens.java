package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class PasswordlessTokens {

    private static final int TOKEN_BYTES = 32;

    private PasswordlessTokens() {
    }

    static String generate() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    static String sha256Hex(String value) {
        return CryptoFacade.digestHex("SHA-256", value.getBytes(StandardCharsets.UTF_8));
    }
}