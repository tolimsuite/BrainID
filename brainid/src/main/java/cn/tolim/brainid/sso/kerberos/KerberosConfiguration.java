package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "brainid.kerberos", name = "enabled", havingValue = "true")
public class KerberosConfiguration {

    @Bean(destroyMethod = "close")
    GssKerberosTokenValidator kerberosTokenValidator(KerberosProperties properties) {
        return new GssKerberosTokenValidator(properties);
    }

    @Bean
    KerberosUserDirectory kerberosUserDirectory(UserInfoService userInfoService) {
        return new UserInfoKerberosDirectory(userInfoService);
    }

    @Bean
    KerberosLoginService kerberosLoginService(
            KerberosProperties properties,
            GssKerberosTokenValidator kerberosTokenValidator,
            KerberosUserDirectory kerberosUserDirectory,
            NormalAuthenticationProvider normalAuthenticationProvider,
            LoginCompletionService loginCompletionService) {
        return new KerberosLoginService(properties, kerberosTokenValidator,
                kerberosUserDirectory, normalAuthenticationProvider, loginCompletionService);
    }

    @Bean
    FilterRegistrationBean<KerberosSpnegoFilter> kerberosSpnegoFilter(
            KerberosProperties properties, KerberosLoginService kerberosLoginService,
            AuthTokenService authTokenService, ApplicationConfig applicationConfig) {
        FilterRegistrationBean<KerberosSpnegoFilter> registration =
                new FilterRegistrationBean<>(
                        new KerberosSpnegoFilter(properties, kerberosLoginService,
                                authTokenService, applicationConfig));
        registration.addUrlPatterns("/*");
        registration.setName("kerberosSpnegoFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 30);
        return registration;
    }
}