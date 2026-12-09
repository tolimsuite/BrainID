package cn.tolim.brainid.authentication.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.MutableClock;
import cn.tolim.brainid.authentication.core.domain.AuthenticationMethod;
import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AccountDisabledException;
import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.authentication.core.error.AuthenticationFailedException;
import cn.tolim.brainid.authentication.core.error.VerificationCodeThrottledException;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeProperties;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeRequestLimiter;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import cn.tolim.brainid.communal.test.identity.InMemoryIdentityRepository;
import cn.tolim.brainid.communal.test.identity.RepositoryAccountDirectory;
import cn.tolim.brainid.core.authn.error.AccountLockedException;
import cn.tolim.brainid.core.authn.error.AuthnErrorCodes;
import cn.tolim.brainid.core.authn.lockout.LockoutPolicy;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.core.authn.password.PasswordAuthenticator;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthenticationServiceTest {

    private static final String PASSWORD = "correct horse battery staple";
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 3;
    private static final int MAX_CODE_ATTEMPTS = 3;
    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final Duration CODE_COOLDOWN = Duration.ofSeconds(60);
    private static final Instant NOW = Instant.parse("2026-02-03T04:05:06Z");

    private static CryptoFacade cryptoFacade;
    private static String encodedPassword;

    private MutableClock clock;
    private InMemoryCache cache;
    private AuditRecorder audit;
    private InMemoryIdentityRepository repository;
    private LoginAttemptGuard lockoutGuard;
    private VerificationCodeService verificationCodeService;
    private AuthenticationService service;

    @BeforeAll
    static void setUpCrypto() {
        cryptoFacade = CryptoFacade.create();
        encodedPassword = cryptoFacade.passwordHasher().hash(PASSWORD);
    }

    @AfterAll
    static void tearDownCrypto() {
        cryptoFacade.close();
    }

    @BeforeEach
    void setUp() {
        clock = MutableClock.at(NOW);
        cache = new InMemoryCache(clock);
        audit = mock(AuditRecorder.class);
        repository = new InMemoryIdentityRepository();
        lockoutGuard = new LoginAttemptGuard(cache, new LockoutPolicy(MAX_ATTEMPTS, WINDOW));
        VerificationCodeProperties codeProperties = new VerificationCodeProperties(
                MAX_CODE_ATTEMPTS, CODE_COOLDOWN, 10, Duration.ofHours(1));
        verificationCodeService = new VerificationCodeService(
                cache, cryptoFacade, clock, new VerificationCodePolicy(6, CODE_TTL), codeProperties);
        service = new AuthenticationService(
                repository,
                new ExternalIdentityMapping(new RepositoryAccountDirectory(repository)),
                new PasswordAuthenticator(cryptoFacade.passwordHasher()),
                lockoutGuard,
                verificationCodeService,
                new VerificationCodeRequestLimiter(cache, cryptoFacade, codeProperties),
                cryptoFacade,
                audit);
    }

    @Test
    void authenticatesPasswordForActiveAccount() {
        Account account = accountWithPassword("alice", AccountStatus.ACTIVE);

        AuthenticationResult result = service.authenticatePassword(" Alice ", PASSWORD);

        assertThat(result.method()).isEqualTo(AuthenticationMethod.PASSWORD);
        assertThat(result.account().id()).isEqualTo(account.id());
        assertThat(result.account().loginName()).isEqualTo("alice");
        assertThat(result.account().enabled()).isTrue();
        assertThat(lockoutGuard.failures(attemptKey("alice"))).isZero();
    }

    @Test
    void rejectsWrongPasswordAndRecordsFailure() {
        accountWithPassword("alice", AccountStatus.ACTIVE);

        assertAuthenticationFailed(() -> service.authenticatePassword("alice", "wrong password"));

        assertThat(lockoutGuard.failures(attemptKey("alice"))).isEqualTo(1);
    }

    @Test
    void locksAccountAfterConfiguredFailures() {
        accountWithPassword("alice", AccountStatus.ACTIVE);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            assertAuthenticationFailed(() -> service.authenticatePassword("alice", "wrong password"));
        }

        assertThatExceptionOfType(AccountLockedException.class)
                .isThrownBy(() -> service.authenticatePassword("alice", PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.ACCOUNT_LOCKED));
    }

    @Test
    void rejectsUnknownLoginName() {
        assertAuthenticationFailed(() -> service.authenticatePassword("ghost", PASSWORD));

        assertThat(lockoutGuard.failures(attemptKey("ghost"))).isEqualTo(1);
    }

    @Test
    void rejectsAccountWithoutPasswordCredential() {
        repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);

        assertAuthenticationFailed(() -> service.authenticatePassword("alice", PASSWORD));

        assertThat(lockoutGuard.failures(attemptKey("alice"))).isEqualTo(1);
    }

    @Test
    void rejectsDisabledAccountWithCorrectPassword() {
        accountWithPassword("alice", AccountStatus.DISABLED);

        assertAccountDisabled(() -> service.authenticatePassword("alice", PASSWORD));
    }

    @Test
    void authenticatesLinkedFeishuIdentity() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        ExternalIdentity identity = new ExternalIdentity("feishu", "ou_1");
        repository.bindExternalIdentity(account.id(), identity);

        AuthenticationResult result = service.authenticateExternal(identity);

        assertThat(result.method()).isEqualTo(AuthenticationMethod.FEISHU);
        assertThat(result.account().id()).isEqualTo(account.id());
    }

    @Test
    void rejectsUnlinkedExternalIdentity() {
        assertAuthenticationFailed(() -> service.authenticateExternal(new ExternalIdentity("feishu", "unknown")));
    }

    @Test
    void rejectsExternalIdentityForDisabledAccount() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.DISABLED);
        ExternalIdentity identity = new ExternalIdentity("feishu", "ou_1");
        repository.bindExternalIdentity(account.id(), identity);

        assertAccountDisabled(() -> service.authenticateExternal(identity));
    }

    @Test
    void mapsUnknownExternalProviderToExternalMethod() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        ExternalIdentity identity = new ExternalIdentity("custom", "subject-1");
        repository.bindExternalIdentity(account.id(), identity);

        assertThat(service.authenticateExternal(identity).method()).isEqualTo(AuthenticationMethod.EXTERNAL);
    }

    @Test
    void issuesCodeOnlyForLinkedActiveAccount() {
        Account active = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(active.id(), new ExternalIdentity("email", "user@example.com"));
        Account disabled = repository.addAccount("disabled", "Disabled", AccountStatus.DISABLED);
        repository.bindExternalIdentity(disabled.id(), new ExternalIdentity("email", "disabled@example.com"));

        String code = service.issueCode(CodeChannel.EMAIL, " User@Example.com ").orElseThrow();

        assertThat(code).hasSize(6).containsOnlyDigits();
        assertThat(service.issueCode(CodeChannel.EMAIL, "missing@example.com")).isEmpty();
        assertThat(service.issueCode(CodeChannel.EMAIL, "disabled@example.com")).isEmpty();
    }

    @Test
    void authenticatesEmailCodeAndConsumesIt() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", "user@example.com"));
        String code = service.issueCode(CodeChannel.EMAIL, "User@Example.com").orElseThrow();

        AuthenticationResult result = service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code);

        assertThat(result.method()).isEqualTo(AuthenticationMethod.EMAIL_CODE);
        assertThat(result.account().id()).isEqualTo(account.id());
        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code));
    }

    @Test
    void keepsCodeUsableUntilTheConfiguredAttemptsAreSpent() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", "user@example.com"));
        String code = service.issueCode(CodeChannel.EMAIL, "user@example.com").orElseThrow();

        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", wrongCode(code)));
        assertThat(service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code).account().id())
                .isEqualTo(account.id());
    }

    @Test
    void exhaustsCodeAfterTheConfiguredAttempts() {
        String code = issueForBoundEmail();
        String wrong = wrongCode(code);
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", wrong));
        }

        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code));
    }

    @Test
    void auditsSuccessfulCodeLogin() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", "user@example.com"));
        String code = service.issueCode(CodeChannel.EMAIL, "user@example.com").orElseThrow();

        service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code);

        verify(audit).record(
                eq(AuditEventCodes.LOGIN_SUCCEEDED),
                eq(AuditOutcome.SUCCESS),
                eq("account"),
                eq(Long.toString(account.id())),
                anyMap());
    }

    @Test
    void auditsRejectedCodeLogin() {
        String code = issueForBoundEmail();

        assertAuthenticationFailed(() -> service.authenticateCode(
                CodeChannel.EMAIL, "user@example.com", wrongCode(code)));

        verify(audit).record(
                eq(AuditEventCodes.LOGIN_FAILED),
                eq(AuditOutcome.FAILURE),
                eq("account"),
                any(),
                anyMap());
    }

    @Test
    void authenticatesSmsCode() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.ACTIVE);
        String phone = "+8613800138000";
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("sms", phone));
        String code = service.issueCode(CodeChannel.SMS, " " + phone + " ").orElseThrow();

        AuthenticationResult result = service.authenticateCode(CodeChannel.SMS, phone, code);

        assertThat(result.method()).isEqualTo(AuthenticationMethod.SMS_CODE);
        assertThat(result.account().id()).isEqualTo(account.id());
    }

    @Test
    void rejectsCodeForUnlinkedSubject() {
        String subject = "ghost@example.com";
        String code = verificationCodeService.issue(CodeChannel.EMAIL, subject);

        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, subject, code));
    }

    @Test
    void rejectsCodeForDisabledAccount() {
        Account account = repository.addAccount("alice", "Alice", AccountStatus.DISABLED);
        String email = "user@example.com";
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", email));
        String code = verificationCodeService.issue(CodeChannel.EMAIL, email);

        assertAccountDisabled(() -> service.authenticateCode(CodeChannel.EMAIL, email, code));
    }

    @Test
    void failsWithTheSameErrorForWrongCodesAndUnboundSubjects() {
        String code = issueForBoundEmail();
        String unboundCode = verificationCodeService.issue(CodeChannel.EMAIL, "ghost@example.com");

        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", wrongCode(code)));
        assertAuthenticationFailed(
                () -> service.authenticateCode(CodeChannel.EMAIL, "ghost@example.com", unboundCode));
    }

    @Test
    void throttlesRepeatedCodeRequestsForTheSameSubject() {
        issueForBoundEmail();

        assertThatExceptionOfType(VerificationCodeThrottledException.class)
                .isThrownBy(() -> service.issueCode(CodeChannel.EMAIL, "user@example.com"))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.VERIFICATION_CODE_THROTTLED);
                    assertThat(exception.getMessage()).isEqualTo("verification code request is throttled");
                });
    }

    @Test
    void allowsResendAfterTheCooldown() {
        issueForBoundEmail();
        clock.advance(CODE_COOLDOWN);

        assertThat(service.issueCode(CodeChannel.EMAIL, "user@example.com")).isPresent();
    }

    @Test
    void throttlesUnboundSubjectsTheSameWayAsBoundOnes() {
        service.issueCode(CodeChannel.EMAIL, "ghost@example.com");

        assertThatExceptionOfType(VerificationCodeThrottledException.class)
                .isThrownBy(() -> service.issueCode(CodeChannel.EMAIL, "ghost@example.com"));
    }

    @Test
    void rejectsExpiredCode() {
        String code = issueForBoundEmail();
        clock.advance(CODE_TTL);

        assertAuthenticationFailed(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", code));
    }

    @Test
    void rejectsBlankSubject() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.issueCode(CodeChannel.EMAIL, " "))
                .withMessage("subject must not be blank");
    }

    private String issueForBoundEmail() {
        Account account = repository.addAccount("bound", "Bound", AccountStatus.ACTIVE);
        repository.bindExternalIdentity(account.id(), new ExternalIdentity("email", "user@example.com"));
        return service.issueCode(CodeChannel.EMAIL, "user@example.com").orElseThrow();
    }

    private Account accountWithPassword(String loginName, AccountStatus status) {
        Account account = repository.addAccount(loginName, "Alice", status);
        repository.setPasswordCredential(account.id(), encodedPassword);
        return account;
    }

    private String attemptKey(String loginName) {
        return cryptoFacade.digests().sha256Hex(loginName);
    }

    private static String wrongCode(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private static void assertAuthenticationFailed(ThrowingCallable callable) {
        assertThatExceptionOfType(AuthenticationFailedException.class)
                .isThrownBy(callable)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.AUTHENTICATION_FAILED);
                    assertThat(exception.getMessage()).isEqualTo("authentication failed");
                });
    }

    private static void assertAccountDisabled(ThrowingCallable callable) {
        assertThatExceptionOfType(AccountDisabledException.class)
                .isThrownBy(callable)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.ACCOUNT_DISABLED);
                    assertThat(exception.getMessage()).isEqualTo("account is disabled");
                });
    }
}