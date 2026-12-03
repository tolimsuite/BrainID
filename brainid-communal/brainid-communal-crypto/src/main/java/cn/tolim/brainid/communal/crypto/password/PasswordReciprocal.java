package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import cn.tolim.spissatus4j.contract.exception.CryptoException;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

public class PasswordReciprocal implements PasswordEncoder {

    static final String PREFIX_2A = "$2a";
    static final String PREFIX_2B = "$2b";
    static final String PREFIX_2Y = "$2y";
    static final int PREFFIX_LENGTH = 8;
    static final int SALT_LENGTH = PREFFIX_LENGTH + 8;

    private static final String ENCODED_PREFIX = "$brainid$v1$";
    private static final String PURPOSE = "password-reciprocal";
    private static final String AAD = "brainid:password-reciprocal:v1";
    public static PasswordReciprocal passwordReciprocal;
    private static volatile String reciprocalKey;

    private PasswordReciprocal() {
    }

    public static void setReciprocalKey(String reciprocalKey) {
        if (StringUtils.isBlank(reciprocalKey)) {
            throw new IllegalArgumentException("Reciprocal key must not be blank");
        }
        PasswordReciprocal.reciprocalKey = reciprocalKey;
    }

    public static void requireConfiguredKey(String reciprocalKey) {
        if (StringUtils.isBlank(reciprocalKey)) {
            throw new IllegalStateException(
                    "brainid.crypto.reciprocal is not configured; set BRAINID_RECIPROCAL");
        }
    }

    public static PasswordReciprocal getInstance() {
        PasswordReciprocal instance = passwordReciprocal;
        if (instance == null) {
            synchronized (PasswordReciprocal.class) {
                instance = passwordReciprocal;
                if (instance == null) {
                    instance = new PasswordReciprocal();
                    passwordReciprocal = instance;
                }
            }
        }
        return instance;
    }

    private static byte[] configuredKeyBytes() {
        String key = reciprocalKey;
        if (StringUtils.isBlank(key)) {
            throw new IllegalStateException(
                    "PasswordReciprocal key is not configured; call setReciprocalKey first");
        }
        return key.getBytes(StandardCharsets.UTF_8);
    }

    public String decoder(CharSequence encodedPassword) {
        if (StringUtils.isBlank(encodedPassword)) {
            return null;
        }
        String encoded = encodedPassword.toString();
        if (encoded.startsWith(ENCODED_PREFIX)) {
            byte[] payload = Base64Utils.base64UrlDecode(encoded.substring(ENCODED_PREFIX.length()));
            byte[] plaintext = CryptoFacade.decrypt(PURPOSE, configuredKeyBytes(), payload, AAD);
            return new String(plaintext, StandardCharsets.UTF_8);
        }
        if (encoded.startsWith(PREFIX_2A)) {
            return PasswordReciprocalV1.getInstance().decoder(encodedPassword);
        }
        if (encoded.startsWith(PREFIX_2B) || encoded.startsWith(PREFIX_2Y)) {
            throw new CryptoUnavailableException(
                    "Legacy bcrypt/3DES password values are not supported; "
                            + "re-encode them with PasswordReciprocal.encode");
        }
        throw new IllegalArgumentException("Unsupported password encoding format");
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (StringUtils.isBlank(encodedPassword) || StringUtils.isBlank(rawPassword)) {
            return false;
        }
        try {
            String plain = decoder(encodedPassword);
            return CryptoFacade.constantTimeEquals(rawPassword.toString(), plain);
        } catch (CryptoException | CryptoUnavailableException e) {
            return false;
        }
    }

    @Override
    public String encode(CharSequence plain) {
        if (plain == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        byte[] plaintext = plain.toString().getBytes(StandardCharsets.UTF_8);
        byte[] payload = CryptoFacade.encrypt(PURPOSE, configuredKeyBytes(), plaintext, AAD);
        return ENCODED_PREFIX + Base64Utils.base64UrlEncode(payload);
    }
}
