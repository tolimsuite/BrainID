package cn.tolim.brainid.authentication.core.config;

import java.time.Clock;
import java.util.List;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProviders;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.authentication.core.service.CodeAuthentication;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeProperties;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeRequestLimiter;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.captcha.service.CaptchaService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.core.authn.password.PasswordAuthenticator;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VerificationCodeProperties.class)
public class AuthenticationConfiguration {

    @Bean
    public ExternalIdentityMapping externalIdentityMapping(LocalAccountDirectory directory) {
        return new ExternalIdentityMapping(directory);
    }

    @Bean
    public VerificationCodeService verificationCodeService(
            Cache cache,
            CryptoFacade cryptoFacade,
            Clock clock,
            VerificationCodePolicy verificationCodePolicy,
            VerificationCodeProperties properties) {
        return new VerificationCodeService(cache, cryptoFacade, clock, verificationCodePolicy, properties);
    }

    @Bean
    public VerificationCodeRequestLimiter verificationCodeRequestLimiter(
            Cache cache, CryptoFacade cryptoFacade, VerificationCodeProperties properties) {
        return new VerificationCodeRequestLimiter(cache, cryptoFacade, properties);
    }

    @Bean
    public AuthenticationService authenticationService(
            LocalIdentityRepository repository,
            ExternalIdentityMapping identityMapping,
            PasswordAuthenticator passwordAuthenticator,
            LoginAttemptGuard lockoutGuard,
            VerificationCodeService verificationCodeService,
            VerificationCodeRequestLimiter verificationCodeRequestLimiter,
            CryptoFacade cryptoFacade,
            AuditRecorder auditRecorder) {
        return new AuthenticationService(
                repository,
                identityMapping,
                passwordAuthenticator,
                lockoutGuard,
                verificationCodeService,
                verificationCodeRequestLimiter,
                cryptoFacade,
                auditRecorder);
    }

    @Bean
    public ExternalAuthenticationProviders externalAuthenticationProviders(
            List<ExternalAuthenticationProvider> providers) {
        return new ExternalAuthenticationProviders(providers);
    }

    @Bean
    public VerificationCodeFlow verificationCodeFlow(
            CodeAuthentication codeAuthentication,
            List<VerificationCodeSender> senders,
            CaptchaService captchaService) {
        return new VerificationCodeFlow(codeAuthentication, senders, captchaService::verify);
    }
}