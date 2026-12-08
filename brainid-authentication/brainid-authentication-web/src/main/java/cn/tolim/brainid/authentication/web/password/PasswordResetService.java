package cn.tolim.brainid.authentication.web.password;

import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AccountDisabledException;
import cn.tolim.brainid.authentication.core.error.AuthenticationFailedException;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeOutcome;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeService;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import cn.tolim.brainid.core.session.login.LoginSessions;

public final class PasswordResetService {

    private final VerificationCodeFlow verificationCodes;
    private final VerificationCodeService codeService;
    private final ExternalIdentityMapping identityMapping;
    private final AccountLifecycleService lifecycle;
    private final LoginSessions sessions;
    private final AuditRecorder audit;
    private final Digests digests;

    public PasswordResetService(
            VerificationCodeFlow verificationCodes,
            VerificationCodeService codeService,
            ExternalIdentityMapping identityMapping,
            AccountLifecycleService lifecycle,
            LoginSessions sessions,
            AuditRecorder audit,
            CryptoFacade cryptoFacade) {
        this.verificationCodes = verificationCodes;
        this.codeService = codeService;
        this.identityMapping = identityMapping;
        this.lifecycle = lifecycle;
        this.sessions = sessions;
        this.audit = audit;
        this.digests = cryptoFacade.digests();
    }

    public void requestCode(CodeChannel channel, String subject) {
        verificationCodes.requestCode(channel, subject);
    }

    public void reset(CodeChannel channel, String subject, String code, String newPassword) {
        String normalized = channel.normalizeSubject(subject);
        VerificationCodeOutcome outcome = codeService.verify(channel, normalized, code);
        Optional<LocalAccountRef> account = identityMapping.findLinked(channel.externalIdentity(normalized));
        if (outcome != VerificationCodeOutcome.VERIFIED || account.isEmpty()) {
            String reason = outcome == VerificationCodeOutcome.VERIFIED ? "SUBJECT_NOT_BOUND" : outcome.name();
            audit.record(AuditEventCodes.PASSWORD_RESET_FAILED, AuditOutcome.FAILURE,
                    account.isPresent() ? "account" : "subject",
                    account.map(ref -> Long.toString(ref.id()))
                            .orElseGet(() -> digests.sha256Hex(normalized)),
                    Map.of("channel", channel.provider(), "reason", reason));
            throw new AuthenticationFailedException();
        }
        LocalAccountRef resolved = account.orElseThrow();
        if (!resolved.enabled()) {
            audit.record(AuditEventCodes.PASSWORD_RESET_FAILED, AuditOutcome.FAILURE, "account",
                    Long.toString(resolved.id()),
                    Map.of("channel", channel.provider(), "reason", "ACCOUNT_DISABLED"));
            throw new AccountDisabledException();
        }
        lifecycle.adminResetPassword(resolved.id(), newPassword);
        sessions.kickout(Long.toString(resolved.id()));
        audit.record(AuditEventCodes.PASSWORD_RESET_SUCCEEDED, AuditOutcome.SUCCESS, "account",
                Long.toString(resolved.id()), Map.of("channel", channel.provider()));
    }
}