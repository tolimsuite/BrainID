package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

import java.nio.charset.StandardCharsets;

public final class RadiusChap {

    static final int CHAP_PASSWORD_LENGTH = 17;

    private RadiusChap() {
    }

    // RFC 2865 section 2.2: CHAP-Password is one identifier octet followed by MD5(id + password + challenge).
    public static boolean matches(RadiusDigest digest, byte[] chapPassword, byte[] challenge,
                                  String clearPassword) {
        if (chapPassword.length != CHAP_PASSWORD_LENGTH) {
            return false;
        }
        byte[] password = clearPassword.getBytes(StandardCharsets.UTF_8);
        byte[] digestInput = new byte[1 + password.length + challenge.length];
        digestInput[0] = chapPassword[0];
        System.arraycopy(password, 0, digestInput, 1, password.length);
        System.arraycopy(challenge, 0, digestInput, 1 + password.length, challenge.length);
        byte[] expected = digest.md5(digestInput);
        byte[] received = new byte[CHAP_PASSWORD_LENGTH - 1];
        System.arraycopy(chapPassword, 1, received, 0, received.length);
        return CryptoFacade.constantTimeEquals(expected, received);
    }
}