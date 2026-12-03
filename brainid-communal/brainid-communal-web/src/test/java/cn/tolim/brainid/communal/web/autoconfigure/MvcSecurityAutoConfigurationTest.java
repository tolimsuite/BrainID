package cn.tolim.brainid.communal.web.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class MvcSecurityAutoConfigurationTest {

    @Test
    void doesNotCreateDefaultManagementCredentials() {
        MvcSecurityAutoConfiguration configuration =
                new MvcSecurityAutoConfiguration();
        UserDetailsService userDetailsService =
                configuration.securityUserDetailsService(
                        mock(PasswordEncoder.class), "", "");

        assertThatThrownBy(() -> userDetailsService
                .loadUserByUsername("brainid"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void protectsSwaggerAndApiDocsByDefault() {
        assertThat(MvcSecurityAutoConfiguration.protectedUrls)
                .contains("/swagger-ui/**", "/v3/api-docs/**");
    }
}
