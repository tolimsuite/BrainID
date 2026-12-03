package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;

public final class PasswordReciprocalV1 {

    static final String PREFIX = "$2a";
    static final int PREFFIX_LENGTH = 7;
    static final int SALT_LENGTH = 29;

    private static volatile PasswordReciprocalV1 instance;

    private PasswordReciprocalV1() {
    }

    public static PasswordReciprocalV1 getInstance() {
        PasswordReciprocalV1 current = instance;
        if (current == null) {
            synchronized (PasswordReciprocalV1.class) {
                current = instance;
                if (current == null) {
                    current = new PasswordReciprocalV1();
                    instance = current;
                }
            }
        }
        return current;
    }

    public String decoder(CharSequence encodedPassword) {
        throw new CryptoUnavailableException(
                "Legacy $2a DESede password values are read-only and cannot be decoded; "
                        + "reset the password or migrate it to PasswordReciprocal AES-GCM");
    }
}
