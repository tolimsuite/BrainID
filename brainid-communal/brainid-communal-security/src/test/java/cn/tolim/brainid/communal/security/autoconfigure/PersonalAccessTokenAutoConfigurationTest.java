package cn.tolim.brainid.communal.security.autoconfigure;

import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PersonalAccessTokenAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(PersonalAccessTokenAutoConfiguration.class))
            .withBean(PersonalAccessTokenService.class,
                    () -> mock(PersonalAccessTokenService.class))
            .withBean(UserInfoService.class, () -> mock(UserInfoService.class))
            .withBean(LoginService.class, () -> mock(LoginService.class));

    @Test
    void registersThePersonalAccessTokenFilterOnce() {
        runner.run(context -> assertThat(context)
                .hasSingleBean(PersonalAccessTokenAuthenticationFilter.class));
    }
}