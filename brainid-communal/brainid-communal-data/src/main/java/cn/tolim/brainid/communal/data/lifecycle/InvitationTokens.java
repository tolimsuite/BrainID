package cn.tolim.brainid.communal.data.lifecycle;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class InvitationTokens {

    private static final int TOKEN_BYTES = 32;

    private InvitationTokens() {
    }

    public static String generate() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    public static String sha256Hex(String value) {
        return CryptoFacade.digestHex("SHA-256", value.getBytes(StandardCharsets.UTF_8));
    }
}