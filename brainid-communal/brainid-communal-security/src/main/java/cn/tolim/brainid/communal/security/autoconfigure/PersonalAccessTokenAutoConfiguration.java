package cn.tolim.brainid.communal.security.autoconfigure;

import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnClass(PersonalAccessTokenService.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class PersonalAccessTokenAutoConfiguration {

    @Bean
    public PersonalAccessTokenAuthenticationFilter personalAccessTokenAuthenticationFilter(
            PersonalAccessTokenService tokenService,
            UserInfoService userInfoService,
            LoginService loginService) {
        return new PersonalAccessTokenAuthenticationFilter(tokenService, userInfoService,
                loginService);
    }
}