package cn.tolim.brainid.communal.data.idm.service.impl;

import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class UserInfoServiceImplTest {

    @Test
    void passwordEncodingDoesNotStoreReciprocalPasswordByDefault() {
        UserInfoServiceImpl service = new UserInfoServiceImpl(false);
        PasswordEncoder encoder = new PasswordEncoder() {
            @Override
            public String encode(CharSequence rawPassword) {
                return "{hash}" + rawPassword;
            }

            @Override
            public boolean matches(CharSequence rawPassword, String encodedPassword) {
                return encodedPassword.equals("{hash}" + rawPassword);
            }
        };
        ReflectionTestUtils.setField(service, "passwordEncoder", encoder);
        ChangePassword changePassword = new ChangePassword();
        changePassword.setPassword("Secret#123");

        service.passwordEncoder(changePassword);

        assertThat(changePassword.getPassword()).isEqualTo("{hash}Secret#123");
        assertThat(changePassword.getDecipherable()).isNull();
    }
}
