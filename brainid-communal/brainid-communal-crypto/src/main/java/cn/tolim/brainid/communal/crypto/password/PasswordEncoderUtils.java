package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

public class PasswordEncoderUtils {

    private PasswordEncoderUtils() {
    }

    static boolean equals(String expected, String actual) {
        return CryptoFacade.constantTimeEquals(expected, actual);
    }
}
