package cn.tolim.brainid.authentication.mfa.config;

import java.time.Clock;
import java.util.List;

import cn.tolim.brainid.core.authn.mfa.OneTimeCodes;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.persistence.MfaCredentialMapper;
import cn.tolim.brainid.authentication.mfa.persistence.MybatisMfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.persistence.MybatisRecoveryCodeRepository;
import cn.tolim.brainid.authentication.mfa.persistence.RecoveryCodeMapper;
import cn.tolim.brainid.authentication.mfa.repository.RecoveryCodeRepository;
import cn.tolim.brainid.authentication.mfa.service.RecoveryCodeService;
import cn.tolim.brainid.authentication.mfa.service.StepUpChallengeService;
import cn.tolim.brainid.authentication.mfa.totp.TotpMfaService;
import cn.tolim.brainid.authentication.mfa.totp.TotpSettings;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnChallengeStore;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialConverter;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnService;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnSettings;
import com.webauthn4j.WebAuthnAuthenticationManager;
import com.webauthn4j.WebAuthnRegistrationManager;
import com.webauthn4j.converter.util.ObjectConverter;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MfaProperties.class)
@MapperScan(basePackageClasses = RecoveryCodeMapper.class)
public class MfaConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RecoveryCodeRepository recoveryCodeRepository(RecoveryCodeMapper recoveryCodes) {
        return new MybatisRecoveryCodeRepository(recoveryCodes);
    }

    @Bean
    public RecoveryCodeService recoveryCodeService(
            RecoveryCodeRepository recoveryCodes, CryptoFacade cryptoFacade, Clock clock) {
        return new RecoveryCodeService(recoveryCodes, cryptoFacade.randomTokens(), cryptoFacade.digests(), clock);
    }

    @Bean
    public StepUpChallengeService stepUpChallengeService(OneTimeCodes oneTimeCodes) {
        return new StepUpChallengeService(oneTimeCodes);
    }

    @Bean
    public MfaCredentialRepository mfaCredentialRepository(MfaCredentialMapper credentials) {
        return new MybatisMfaCredentialRepository(credentials);
    }

    @Bean
    public TotpSettings totpSettings(MfaProperties properties) {
        return new TotpSettings(
                properties.totp().issuer(),
                properties.totp().window(),
                properties.totp().enrollmentLimit());
    }

    @Bean
    public TotpMfaService totpMfaService(
            MfaCredentialRepository credentialRepository,
            CryptoFacade cryptoFacade,
            Clock clock,
            TotpSettings totpSettings) {
        return new TotpMfaService(credentialRepository, cryptoFacade.totp(), clock, totpSettings);
    }

    @Bean
    public WebAuthnSettings webAuthnSettings(MfaProperties properties) {
        MfaProperties.WebAuthn webauthn = properties.webauthn();
        return new WebAuthnSettings(
                webauthn.rpId(),
                webauthn.rpName(),
                webauthn.origin(),
                webauthn.timeout(),
                webauthn.userVerificationRequired(),
                webauthn.challengeTtl());
    }

    @Bean
    public ObjectConverter webAuthnObjectConverter() {
        return new ObjectConverter();
    }

    @Bean
    public WebAuthnRegistrationManager webAuthnRegistrationManager(ObjectConverter webAuthnObjectConverter) {
        return WebAuthnRegistrationManager.createNonStrictWebAuthnRegistrationManager(webAuthnObjectConverter);
    }

    @Bean
    public WebAuthnAuthenticationManager webAuthnAuthenticationManager(ObjectConverter webAuthnObjectConverter) {
        return new WebAuthnAuthenticationManager(List.of(), webAuthnObjectConverter);
    }

    @Bean
    public WebAuthnCredentialConverter webAuthnCredentialConverter(ObjectConverter webAuthnObjectConverter) {
        return new WebAuthnCredentialConverter(webAuthnObjectConverter);
    }

    @Bean
    public WebAuthnChallengeStore webAuthnChallengeStore(
            Cache cache, CryptoFacade cryptoFacade, WebAuthnSettings webAuthnSettings) {
        return new WebAuthnChallengeStore(
                cache, cryptoFacade.digests(), cryptoFacade.randomTokens(), webAuthnSettings);
    }

    @Bean
    public WebAuthnService webAuthnService(
            MfaCredentialRepository credentialRepository,
            WebAuthnChallengeStore webAuthnChallengeStore,
            WebAuthnCredentialConverter webAuthnCredentialConverter,
            WebAuthnSettings webAuthnSettings,
            WebAuthnRegistrationManager webAuthnRegistrationManager,
            WebAuthnAuthenticationManager webAuthnAuthenticationManager,
            CryptoFacade cryptoFacade,
            Clock clock) {
        return new WebAuthnService(
                credentialRepository,
                webAuthnChallengeStore,
                webAuthnCredentialConverter,
                webAuthnSettings,
                webAuthnRegistrationManager,
                webAuthnAuthenticationManager,
                cryptoFacade.constantTime(),
                clock);
    }
}