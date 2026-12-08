package cn.tolim.brainid.authentication.web.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.authentication.web.PasswordResetController;
import cn.tolim.brainid.authentication.web.SessionController;
import cn.tolim.brainid.authentication.web.password.PasswordResetService;
import cn.tolim.brainid.authentication.web.session.SessionService;
import cn.tolim.brainid.authentication.web.tenant.TenantDirectoryController;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthenticationWebProperties.class)
@Import({SessionController.class, PasswordResetController.class, TenantDirectoryController.class})
public class AuthenticationWebConfiguration {

    public static final String WEB_PACKAGE = "cn.tolim.brainid.authentication.web";

    @Bean
    public RateLimitPolicy loginRateLimitPolicy(AuthenticationWebProperties properties) {
        return new RateLimitPolicy(properties.loginRateLimit().limit(), properties.loginRateLimit().window());
    }

    @Bean
    public SessionService sessionService(
            AuthenticationService authenticationService,
            VerificationCodeFlow verificationCodeFlow,
            LoginSessions loginSessions,
            LocalAccountDirectory accounts,
            TenantRepository tenants,
            TenantMemberRepository tenantMembers,
            RateLimiter rateLimiter,
            RateLimitPolicy loginRateLimitPolicy) {
        return new SessionService(
                authenticationService,
                verificationCodeFlow,
                loginSessions,
                accounts,
                tenants,
                tenantMembers,
                rateLimiter,
                loginRateLimitPolicy);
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
}