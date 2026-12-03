package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

public class SM3PasswordEncoder implements PasswordEncoder {

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        byte[] digest = SM3.encode(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
        return HexUtils.bytes2HexString(digest);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        byte[] expected = HexUtils.hex2Bytes(encodedPassword);
        return SM3.verify(rawPassword.toString().getBytes(StandardCharsets.UTF_8), expected);
    }
}
