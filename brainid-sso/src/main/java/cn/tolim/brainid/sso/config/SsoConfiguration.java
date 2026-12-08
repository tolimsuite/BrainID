package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.sso.session.SessionService;
import cn.tolim.brainid.sso.web.SsoAuthenticationEntryPoint;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SsoProperties.class)
public class SsoConfiguration {

    @Bean
    public RateLimitPolicy loginRateLimitPolicy(SsoProperties properties) {
        return new RateLimitPolicy(properties.loginRateLimit().limit(), properties.loginRateLimit().window());
    }

    @Bean
    public SessionService sessionService(
            AuthenticationService authenticationService,
            LoginSessions loginSessions,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimitPolicy) {
        return new SessionService(authenticationService, loginSessions, rateLimiter, loginRateLimitPolicy);
    }

    @Bean
    public SsoAuthenticationEntryPoint ssoAuthenticationEntryPoint(JsonMapper jsonMapper) {
        return new SsoAuthenticationEntryPoint(jsonMapper);
    }
}