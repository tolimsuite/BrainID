package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.Base64;

final class Base64Url {

    private Base64Url() {
    }

    static String encode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    static byte[] decode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }
}