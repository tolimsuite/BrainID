package cn.tolim.brainid.authentication.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.InMemoryCache;
import cn.tolim.brainid.authentication.core.MutableClock;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AuthenticationFailedException;
import cn.tolim.brainid.authentication.core.error.VerificationCodeThrottledException;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeProperties;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeRequestLimiter;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.identity.InMemoryIdentityRepository;
import cn.tolim.brainid.communal.test.identity.RepositoryAccountDirectory;
import cn.tolim.brainid.core.authn.lockout.LockoutPolicy;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.core.authn.password.PasswordAuthenticator;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class CodeLoginLoggingTest {

    private static final String EMAIL = "pii-user@example.com";
    private static final String PHONE = "+8613800138000";
    private static final Instant NOW = Instant.parse("2026-02-03T04:05:06Z");

    private static CryptoFacade cryptoFacade;

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("cn.tolim.brainid.authentication.core");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final MutableClock clock = MutableClock.at(NOW);
    private final InMemoryCache cache = new InMemoryCache(clock);
    private final InMemoryIdentityRepository repository = new InMemoryIdentityRepository();

    private AuthenticationService service;
    private Level previousLevel;

    @BeforeAll
    static void setUpCrypto() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDownCrypto() {
        cryptoFacade.close();
    }

    @BeforeEach
    void setUp() {
        VerificationCodeProperties codeProperties =
                new VerificationCodeProperties(5, Duration.ofSeconds(60), 10, Duration.ofHours(1));
        VerificationCodeService verificationCodeService = new VerificationCodeService(
                cache, cryptoFacade, clock, new VerificationCodePolicy(6, Duration.ofMinutes(10)), codeProperties);
        service = new AuthenticationService(
                repository,
                new ExternalIdentityMapping(new RepositoryAccountDirectory(repository)),
                new PasswordAuthenticator(cryptoFacade.passwordHasher()),
                new LoginAttemptGuard(cache, new LockoutPolicy(5, Duration.ofMinutes(15))),
                verificationCodeService,
                new VerificationCodeRequestLimiter(cache, cryptoFacade, codeProperties),
                cryptoFacade,
                mock(AuditRecorder.class));
        Level elevated = moduleLogger.getLevel();
        moduleLogger.setLevel(Level.INFO);
        appender.start();
        moduleLogger.addAppender(appender);
        appender.list.clear();
        previousLevel = elevated;
    }

    @AfterEach
    void tearDown() {
        moduleLogger.detachAppender(appender);
        appender.stop();
        moduleLogger.setLevel(previousLevel);
    }

    @Test
    void recordsCodeLoginOutcomesWithoutCodesOrSubjects() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", EMAIL));
        String code = service.issueCode(CodeChannel.EMAIL, EMAIL).orElseThrow();
        String wrong = code.equals("000000") ? "000001" : "000000";

        assertThatExceptionOfType(AuthenticationFailedException.class)
                .isThrownBy(() -> service.authenticateCode(CodeChannel.EMAIL, EMAIL, wrong));
        service.authenticateCode(CodeChannel.EMAIL, EMAIL, code);
        assertThatExceptionOfType(VerificationCodeThrottledException.class)
                .isThrownBy(() -> service.issueCode(CodeChannel.EMAIL, EMAIL));

        Account smsAccount = repository.addAccount("bob", "Bob", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(smsAccount.id(), new ExternalIdentity("sms", PHONE));
        String smsCode = service.issueCode(CodeChannel.SMS, PHONE).orElseThrow();
        service.authenticateCode(CodeChannel.SMS, PHONE, smsCode);

        assertThat(formattedMessages())
                .isNotEmpty()
                .anyMatch(message -> message.contains("verification code login failed")
                        && message.contains("channel=email")
                        && message.contains("reason=MISMATCH"))
                .anyMatch(message -> message.contains("verification code login succeeded")
                        && message.contains("channel=email")
                        && message.contains("accountId=" + account.id()))
                .anyMatch(message -> message.contains("verification code login succeeded")
                        && message.contains("channel=sms"))
                .allSatisfy(message -> assertThat(message)
                        .doesNotContain(EMAIL, PHONE, code, smsCode));
    }

    private List<String> formattedMessages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}