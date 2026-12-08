package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.sso.password.PasswordResetService;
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
            VerificationCodeFlow verificationCodeFlow,
            LoginSessions loginSessions,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimitPolicy) {
        return new SessionService(
                authenticationService, verificationCodeFlow, loginSessions, rateLimiter, loginRateLimitPolicy);
    }

    @Bean
    public PasswordResetService passwordResetService(
            VerificationCodeFlow verificationCodeFlow,
            VerificationCodeService verificationCodeService,
            ExternalIdentityMapping externalIdentityMapping,
            AccountLifecycleService accountLifecycleService,
            LoginSessions loginSessions,
            AuditRecorder auditRecorder,
            CryptoFacade cryptoFacade) {
        return new PasswordResetService(
                verificationCodeFlow,
                verificationCodeService,
                externalIdentityMapping,
                accountLifecycleService,
                loginSessions,
                auditRecorder,
                cryptoFacade);
    }

    @Bean
    public SsoAuthenticationEntryPoint ssoAuthenticationEntryPoint(JsonMapper jsonMapper) {
        return new SsoAuthenticationEntryPoint(jsonMapper);
    }
}