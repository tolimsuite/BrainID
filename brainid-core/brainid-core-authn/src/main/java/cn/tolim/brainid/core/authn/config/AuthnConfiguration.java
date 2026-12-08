package cn.tolim.brainid.core.authn.config;

import cn.tolim.brainid.core.authn.lockout.LockoutPolicy;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.mfa.OneTimeCodes;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.core.authn.password.PasswordAuthenticator;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthnProperties.class)
public class AuthnConfiguration {

    @Bean
    public PasswordPolicy passwordPolicy(AuthnProperties properties) {
        return new PasswordPolicy(properties.password().minLength(), properties.password().maxLength());
    }

    @Bean
    public PasswordAuthenticator passwordAuthenticator(CryptoFacade cryptoFacade) {
        return new PasswordAuthenticator(cryptoFacade.passwordHasher());
    }

    @Bean
    public LockoutPolicy lockoutPolicy(AuthnProperties properties) {
        return new LockoutPolicy(properties.lockout().maxAttempts(), properties.lockout().window());
    }

    @Bean
    public LoginAttemptGuard loginAttemptGuard(Cache cache, LockoutPolicy lockoutPolicy) {
        return new LoginAttemptGuard(cache, lockoutPolicy);
    }

    @Bean
    public VerificationCodePolicy verificationCodePolicy(AuthnProperties properties) {
        return new VerificationCodePolicy(
                properties.verificationCode().digits(), properties.verificationCode().ttl());
    }

    @Bean
    public OneTimeCodes oneTimeCodes(Cache cache, CryptoFacade cryptoFacade, VerificationCodePolicy policy) {
        return new OneTimeCodes(cache, cryptoFacade, policy);
    }
}