package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.spissatus4j.contract.crypto.KdfParameters;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class Pbkdf2PasswordEncoder implements PasswordEncoder {

    private static final String PREFIX = "$pbkdf2$";
    private static final int SALT_BYTES = 16;
    private static final int OUTPUT_BYTES = 32;
    private static final int FIELD_COUNT = 6;

    private static byte[] derive(KdfParameters.Pbkdf2 parameters, CharSequence rawPassword,
                                 byte[] salt) {
        char[] password = rawPassword.toString().toCharArray();
        try {
            return CryptoFacade.deriveKey(parameters, password, salt);
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    private static String encodeBase64(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static byte[] decodeBase64(String value) {
        return Base64.getUrlDecoder().decode(value.getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        KdfParameters.Pbkdf2 parameters = KdfParameters.pbkdf2Default();
        byte[] salt = CryptoFacade.randomBytes(SALT_BYTES);
        byte[] derived = derive(parameters, rawPassword, salt);
        return PREFIX
                + parameters.iterations() + "$"
                + parameters.prf() + "$"
                + encodeBase64(salt) + "$"
                + encodeBase64(derived);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null
                || !encodedPassword.startsWith(PREFIX)) {
            return false;
        }
        String[] parts = encodedPassword.split("\\$", -1);
        if (parts.length != FIELD_COUNT || !"pbkdf2".equals(parts[1])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[2]);
            String prf = parts[3];
            byte[] salt = decodeBase64(parts[4]);
            byte[] expected = decodeBase64(parts[5]);
            if (salt.length != SALT_BYTES || expected.length != OUTPUT_BYTES) {
                return false;
            }
            KdfParameters.Pbkdf2 parameters = new KdfParameters.Pbkdf2(
                    iterations, expected.length, prf);
            byte[] actual = derive(parameters, rawPassword, salt);
            return CryptoFacade.constantTimeEquals(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
