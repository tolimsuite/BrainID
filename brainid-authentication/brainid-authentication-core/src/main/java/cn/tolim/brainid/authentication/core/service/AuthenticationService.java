package cn.tolim.brainid.authentication.core.service;

import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.domain.AuthenticationMethod;
import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AccountDisabledException;
import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.authentication.core.error.AuthenticationFailedException;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeOutcome;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeRequestLimiter;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.password.PasswordHasher;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.password.PasswordAuthenticator;
import cn.tolim.brainid.core.authn.password.PasswordVerification;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AuthenticationService implements CodeAuthentication {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationService.class);

    private final LocalIdentityRepository repository;
    private final ExternalIdentityMapping identityMapping;
    private final PasswordAuthenticator passwordAuthenticator;
    private final PasswordHasher passwordHasher;
    private final LoginAttemptGuard lockoutGuard;
    private final VerificationCodeService verificationCodeService;
    private final VerificationCodeRequestLimiter requestLimiter;
    private final Digests digests;
    private final AuditRecorder audit;
    private final String dummyPasswordHash;

    public AuthenticationService(
            LocalIdentityRepository repository,
            ExternalIdentityMapping identityMapping,
            PasswordAuthenticator passwordAuthenticator,
            LoginAttemptGuard lockoutGuard,
            VerificationCodeService verificationCodeService,
            VerificationCodeRequestLimiter requestLimiter,
            CryptoFacade cryptoFacade,
            AuditRecorder audit) {
        this.repository = repository;
        this.identityMapping = identityMapping;
        this.passwordAuthenticator = passwordAuthenticator;
        this.lockoutGuard = lockoutGuard;
        this.verificationCodeService = verificationCodeService;
        this.requestLimiter = requestLimiter;
        this.passwordHasher = cryptoFacade.passwordHasher();
        this.digests = cryptoFacade.digests();
        this.audit = audit;
        this.dummyPasswordHash = passwordHasher.hash(cryptoFacade.randomTokens().base64Url(32));
    }

    public AuthenticationResult authenticatePassword(String loginName, String password) {
        LoginName normalizedLoginName = LoginName.of(loginName);
        String attemptKey = attemptKey(normalizedLoginName);
        lockoutGuard.ensureNotLocked(attemptKey);

        Optional<Account> account = repository.findAccountByLoginName(normalizedLoginName);
        Optional<PasswordCredential> credential = account.flatMap(value -> repository.findPasswordCredential(value.id()));
        PasswordVerification verification = credential
                .map(value -> passwordAuthenticator.verify(password, value.secretHash()))
                .orElseGet(() -> burnPassword(password));

        if (!verification.matched() || account.isEmpty()) {
            lockoutGuard.recordFailure(attemptKey);
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "subject",
                    digests.sha256Hex(normalizedLoginName.value()),
                    Map.of("method", "password", "reason", "INVALID_CREDENTIALS"));
            throw new AuthenticationFailedException();
        }

        Account authenticated = account.orElseThrow();
        if (authenticated.status() != AccountStatus.ACTIVE) {
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "account",
                    Long.toString(authenticated.id()),
                    Map.of("method", "password", "reason", "ACCOUNT_DISABLED"));
            throw new AccountDisabledException();
        }
        if (verification.needsRehash()) {
            repository.setPasswordCredential(authenticated.id(), passwordHasher.hash(password));
        }
        lockoutGuard.clear(attemptKey);
        recordAudit(AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "account",
                Long.toString(authenticated.id()), Map.of("method", "password"));
        return new AuthenticationResult(toRef(authenticated), AuthenticationMethod.PASSWORD);
    }

    public AuthenticationResult authenticateExternal(ExternalIdentity identity) {
        LocalAccountRef account;
        try {
            account = identityMapping.requireLinked(identity);
        } catch (UnauthorizedException e) {
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "subject",
                    digests.sha256Hex(identity.provider() + ":" + identity.externalId()),
                    Map.of("method", "external", "provider", identity.provider(), "reason", "UNLINKED"));
            throw new AuthenticationFailedException();
        }
        try {
            ensureEnabled(account);
        } catch (AccountDisabledException e) {
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "account",
                    Long.toString(account.id()),
                    Map.of("method", "external", "provider", identity.provider(), "reason", "ACCOUNT_DISABLED"));
            throw e;
        }
        recordAudit(AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "account",
                Long.toString(account.id()), Map.of("method", "external", "provider", identity.provider()));
        return new AuthenticationResult(account, externalMethod(identity));
    }

    public Optional<String> issueCode(CodeChannel channel, String subject) {
        String normalizedSubject = channel.normalizeSubject(subject);
        requestLimiter.acquire(channel, normalizedSubject);
        Optional<LocalAccountRef> account = identityMapping.findLinked(channel.externalIdentity(normalizedSubject))
                .filter(LocalAccountRef::enabled);
        // the code is stored for unbound subjects too so bound and unbound requests take the same cache path
        String code = verificationCodeService.issue(channel, normalizedSubject);
        return account.map(ignored -> code);
    }

    public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
        String normalizedSubject = channel.normalizeSubject(subject);
        VerificationCodeOutcome outcome = verificationCodeService.verify(channel, normalizedSubject, code);
        Optional<LocalAccountRef> account = identityMapping.findLinked(channel.externalIdentity(normalizedSubject));
        if (outcome != VerificationCodeOutcome.VERIFIED || account.isEmpty()) {
            String reason = outcome == VerificationCodeOutcome.VERIFIED
                    ? AuthenticationErrorCodes.CODE_SUBJECT_NOT_BOUND
                    : outcome.name();
            logRejectedCode(channel, normalizedSubject, reason);
            String targetId = account.map(value -> Long.toString(value.id()))
                    .orElseGet(() -> digests.sha256Hex(normalizedSubject));
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE,
                    account.isPresent() ? "account" : "subject", targetId,
                    Map.of("method", "verification_code", "channel", channel.provider(), "reason", reason));
            throw new AuthenticationFailedException();
        }
        LocalAccountRef authenticated = account.orElseThrow();
        try {
            ensureEnabled(authenticated);
        } catch (AccountDisabledException e) {
            recordAudit(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "account",
                    Long.toString(authenticated.id()),
                    Map.of("method", "verification_code", "channel", channel.provider(),
                            "reason", "ACCOUNT_DISABLED"));
            throw e;
        }
        LOGGER.info("verification code login succeeded {}", LogFields.of()
                .with("channel", channel.provider())
                .with("accountId", authenticated.id())
                .text());
        recordAudit(AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "account",
                Long.toString(authenticated.id()),
                Map.of("method", "verification_code", "channel", channel.provider()));
        return new AuthenticationResult(authenticated, channel.method());
    }

    private PasswordVerification burnPassword(String password) {
        passwordAuthenticator.verify(password, dummyPasswordHash);
        return new PasswordVerification(false, false);
    }

    private String attemptKey(LoginName loginName) {
        return digests.sha256Hex(loginName.value());
    }

    private void recordAudit(
            String eventCode, AuditOutcome outcome, String targetType, String targetId, Map<String, Object> details) {
        audit.record(eventCode, outcome, targetType, targetId, details);
    }

    private void logRejectedCode(CodeChannel channel, String normalizedSubject, String reason) {
        LOGGER.info("verification code login failed {}", LogFields.of()
                .with("channel", channel.provider())
                .with("reason", reason)
                .with("subjectKey", digests.sha256Hex(normalizedSubject))
                .text());
    }

    private static void ensureEnabled(LocalAccountRef account) {
        if (!account.enabled()) {
            throw new AccountDisabledException();
        }
    }

    private static AuthenticationMethod externalMethod(ExternalIdentity identity) {
        return switch (identity.provider()) {
            case "feishu" -> AuthenticationMethod.FEISHU;
            case "dingtalk" -> AuthenticationMethod.DINGTALK;
            default -> AuthenticationMethod.EXTERNAL;
        };
    }

    private static LocalAccountRef toRef(Account account) {
        return new LocalAccountRef(
                account.id(), account.loginName(), account.displayName(), account.status() == AccountStatus.ACTIVE);
    }
}