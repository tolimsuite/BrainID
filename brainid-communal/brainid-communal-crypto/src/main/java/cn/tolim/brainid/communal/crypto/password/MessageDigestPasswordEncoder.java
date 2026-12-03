package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;

public class MessageDigestPasswordEncoder implements PasswordEncoder {

    private static final String PREFIX = "{";
    private static final String SUFFIX = "}";
    private static final int SALT_BYTES = 8;
    private static final Set<String> PROHIBITED_ALGORITHMS =
            Set.of("MD4", "MD5", "SHA", "SHA1", "SHA-1");

    private final String algorithm;

    private boolean encodeHashAsBase64;

    private int iterations = 1;

    public MessageDigestPasswordEncoder(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Digest algorithm must not be blank");
        }
        String normalized = algorithm.trim().toUpperCase(Locale.ROOT).replace("_", "-");
        if (PROHIBITED_ALGORITHMS.contains(normalized)) {
            throw new CryptoUnavailableException(
                    "MD4, MD5 and SHA-1 password digests are prohibited; use PBKDF2");
        }
        this.algorithm = algorithm;
    }

    public void setEncodeHashAsBase64(boolean encodeHashAsBase64) {
        this.encodeHashAsBase64 = encodeHashAsBase64;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        String salt = PREFIX + Base64.getEncoder()
                .encodeToString(CryptoFacade.randomBytes(SALT_BYTES)) + SUFFIX;
        return digest(salt, rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        String salt = extractSalt(encodedPassword);
        String expected = digest(salt, rawPassword);
        return CryptoFacade.constantTimeEquals(expected, encodedPassword);
    }

    public void setIterations(int iterations) {
        if (iterations <= 0) {
            throw new IllegalArgumentException("Iterations value must be greater than zero");
        }
        this.iterations = iterations;
    }

    private String digest(String salt, CharSequence rawPassword) {
        byte[] input = (rawPassword + salt).getBytes(StandardCharsets.UTF_8);
        byte[] digest = CryptoFacade.digest(algorithm, input, iterations);
        String encoded = encodeHashAsBase64
                ? Base64.getEncoder().encodeToString(digest)
                : HexUtils.bytes2HexString(digest);
        return salt + encoded;
    }

    private String extractSalt(String prefixEncodedPassword) {
        int start = prefixEncodedPassword.indexOf(PREFIX);
        if (start != 0) {
            throw new IllegalArgumentException("Encoded password does not start with a salt");
        }
        int end = prefixEncodedPassword.indexOf(SUFFIX, start);
        if (end < 0) {
            throw new IllegalArgumentException("Encoded password has an unterminated salt");
        }
        return prefixEncodedPassword.substring(start, end + 1);
    }
}
