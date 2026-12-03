package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

public final class StandardPasswordEncoder implements PasswordEncoder {

    private static final int DEFAULT_ITERATIONS = 1024;
    private static final int SALT_BYTES = 8;

    private final String algorithm;

    private final byte[] secret;

    public StandardPasswordEncoder() {
        this("");
    }

    public StandardPasswordEncoder(CharSequence secret) {
        this("SHA-256", secret);
    }

    public StandardPasswordEncoder(String algorithm, CharSequence secret) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Digest algorithm must not be blank");
        }
        if (secret == null) {
            throw new IllegalArgumentException("Secret must not be null");
        }
        this.algorithm = algorithm;
        this.secret = secret.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        byte[] salt = CryptoFacade.randomBytes(SALT_BYTES);
        byte[] digest = digest(rawPassword, salt);
        return HexUtils.bytes2HexString(digest);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        byte[] decoded = HexUtils.hex2Bytes(encodedPassword);
        if (decoded.length < SALT_BYTES) {
            throw new IllegalArgumentException("Encoded password is shorter than the salt");
        }
        byte[] salt = new byte[SALT_BYTES];
        System.arraycopy(decoded, 0, salt, 0, SALT_BYTES);
        byte[] expected = digest(rawPassword, salt);
        return CryptoFacade.constantTimeEquals(decoded, expected);
    }

    private byte[] digest(CharSequence rawPassword, byte[] salt) {
        byte[] password = rawPassword.toString().getBytes(StandardCharsets.UTF_8);
        byte[] input = new byte[salt.length + secret.length + password.length];
        System.arraycopy(salt, 0, input, 0, salt.length);
        System.arraycopy(secret, 0, input, salt.length, secret.length);
        System.arraycopy(password, 0, input, salt.length + secret.length, password.length);
        byte[] hashed = CryptoFacade.digest(algorithm, input, DEFAULT_ITERATIONS);
        byte[] result = new byte[salt.length + hashed.length];
        System.arraycopy(salt, 0, result, 0, salt.length);
        System.arraycopy(hashed, 0, result, salt.length, hashed.length);
        return result;
    }
}
