package cn.tolim.brainid.authentication.core.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.MutableClock;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.authentication.core.error.CaptchaRejectedException;
import cn.tolim.brainid.authentication.core.service.AuthenticationService;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeChallenge;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeProperties;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.captcha.service.CaptchaService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import cn.tolim.brainid.communal.test.identity.InMemoryIdentityRepository;
import cn.tolim.brainid.communal.test.identity.RepositoryAccountDirectory;
import cn.tolim.brainid.core.authn.config.AuthnConfiguration;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class AuthenticationConfigurationTest {

    private static final Instant NOW = Instant.parse("2026-02-03T04:05:06Z");
    private static final VerificationCodeChallenge CHALLENGE =
            new VerificationCodeChallenge("challenge-1", "12");

    private static CryptoFacade cryptoFacade;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AuthenticationConfiguration.class, AuthnConfiguration.class, TestBeans.class);

    @BeforeAll
    static void setUpCrypto() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDownCrypto() {
        cryptoFacade.close();
    }

    @Test
    void wiresTheCodeLoginBeans() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(VerificationCodeService.class)).isNotNull();
            assertThat(context.getBean(AuthenticationService.class)).isNotNull();
            assertThat(context.getBean(VerificationCodeFlow.class)).isNotNull();
        });
    }

    @Test
    void bindsVerificationCodeSettings() {
        runner.withPropertyValues(
                        "brainid.authentication.code.max-attempts=2",
                        "brainid.authentication.code.resend-cooldown=30s")
                .run(context -> {
                    VerificationCodeProperties properties = context.getBean(VerificationCodeProperties.class);

                    assertThat(properties.maxAttempts()).isEqualTo(2);
                    assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
                });
    }

    @Test
    void sendsCodesOnlyAfterTheCaptchaChallengeIsAccepted() {
        runner.run(context -> {
            CaptchaService captchaService = context.getBean(CaptchaService.class);
            when(captchaService.verify("challenge-1", "12")).thenReturn(true);
            RecordingSender sender = context.getBean(RecordingSender.class);
            bindEmail(context.getBean(InMemoryIdentityRepository.class));

            context.getBean(VerificationCodeFlow.class)
                    .requestCode(CodeChannel.EMAIL, " User@Example.com ", CHALLENGE);

            verify(captchaService).verify("challenge-1", "12");
            assertThat(sender.subject).isEqualTo("user@example.com");
            assertThat(sender.code).hasSize(6).containsOnlyDigits();
        });
    }

    @Test
    void rejectsTheRequestWhenTheCaptchaChallengeFails() {
        runner.run(context -> {
            RecordingSender sender = context.getBean(RecordingSender.class);
            bindEmail(context.getBean(InMemoryIdentityRepository.class));

            assertThatExceptionOfType(CaptchaRejectedException.class)
                    .isThrownBy(() -> context.getBean(VerificationCodeFlow.class)
                            .requestCode(CodeChannel.EMAIL, "user@example.com", CHALLENGE))
                    .satisfies(exception ->
                            assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.CAPTCHA_REJECTED));
            assertThat(sender.calls).isZero();
        });
    }

    private static void bindEmail(InMemoryIdentityRepository repository) {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", "user@example.com"));
    }

    @Configuration(proxyBeanMethods = false)
    static class TestBeans {

        private final MutableClock clock = MutableClock.at(NOW);

        @Bean
        public Clock clock() {
            return clock;
        }

        @Bean
        public Cache cache(Clock clock) {
            return new InMemoryCache(clock);
        }

        @Bean(destroyMethod = "")
        public CryptoFacade cryptoFacade() {
            return cryptoFacade;
        }

        @Bean
        public CaptchaService captchaService() {
            return mock(CaptchaService.class);
        }

        @Bean
        public AuditRecorder auditRecorder() {
            return mock(AuditRecorder.class);
        }

        @Bean
        public RecordingSender recordingSender() {
            return new RecordingSender();
        }

        @Bean
        public InMemoryIdentityRepository identityRepository() {
            return new InMemoryIdentityRepository();
        }

        @Bean
        public LocalAccountDirectory localAccountDirectory(InMemoryIdentityRepository repository) {
            return new RepositoryAccountDirectory(repository);
        }
    }

    static final class RecordingSender implements VerificationCodeSender {

        private String subject;
        private String code;
        private int calls;

        @Override
        public CodeChannel channel() {
            return CodeChannel.EMAIL;
        }

        @Override
        public void send(String normalizedSubject, String code) {
            this.subject = normalizedSubject;
            this.code = code;
            this.calls++;
        }
    }
}