package cn.tolim.brainid.authentication.mfa.totp;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.communal.crypto.totp.TotpEnrollment;

public final class TotpProvisioningUri {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private TotpProvisioningUri() {
    }

    public static String create(String issuer, String accountName, TotpEnrollment enrollment) {
        return "otpauth://totp/" + encode(issuer) + ":" + encode(accountName)
                + "?secret=" + encode(enrollment.secretBase32())
                + "&issuer=" + encode(issuer)
                + "&algorithm=" + enrollment.algorithm()
                + "&digits=" + enrollment.digits()
                + "&period=" + enrollment.periodSeconds();
    }

    // unreserved characters plus the address sign stay readable in labels and query values
    private static String encode(String value) {
        StringBuilder encoded = new StringBuilder(value.length());
        for (byte current : value.getBytes(StandardCharsets.UTF_8)) {
            int character = current & 0xFF;
            if (isUnreserved(character) || character == '@') {
                encoded.append((char) character);
            } else {
                encoded.append('%').append(HEX[character >>> 4]).append(HEX[character & 0x0F]);
            }
        }
        return encoded.toString();
    }

    private static boolean isUnreserved(int character) {
        return (character >= 'A' && character <= 'Z')
                || (character >= 'a' && character <= 'z')
                || (character >= '0' && character <= '9')
                || character == '-'
                || character == '.'
                || character == '_'
                || character == '~';
    }
}