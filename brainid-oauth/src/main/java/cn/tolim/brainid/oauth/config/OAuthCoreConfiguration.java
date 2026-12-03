package cn.tolim.brainid.oauth.config;

import cn.tolim.brainid.communal.authentication.core.realm.jdbc.JdbcAuthenticationRealm;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class OAuthCoreConfiguration {

    @Bean
    HttpResponseAdapter httpResponseAdapter() {
        return new HttpResponseAdapter();
    }

    @Bean
    HttpRequestAdapter httpRequestAdapter() {
        return new HttpRequestAdapter();
    }

    @Bean
    JdbcAuthenticationRealm authenticationRealm(
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
            PasswordPolicyValidatorService passwordPolicyValidatorService,
            LoginService loginService,
            HistoryLoginService historyLoginService,
            UserInfoService userInfoService,
            IpLocationParser ipLocationParser,
            JdbcTemplate jdbcTemplate) {
        return new JdbcAuthenticationRealm(
                passwordEncoder,
                passwordPolicyValidatorService,
                loginService,
                historyLoginService,
                userInfoService,
                ipLocationParser,
                jdbcTemplate);
    }

    @Bean
    @ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
    HealthIndicator samlKeyStoreHealthIndicator(KeyStoreLoader keyStoreLoader) {
        return () -> Health.up()
                .withDetail("alias", keyStoreLoader.getAlias())
                .withDetail("type", keyStoreLoader.getKeystoreType())
                .build();
    }
}
