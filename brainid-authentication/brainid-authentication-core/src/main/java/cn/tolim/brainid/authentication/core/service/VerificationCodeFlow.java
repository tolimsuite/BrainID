package cn.tolim.brainid.authentication.core.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.CaptchaRejectedException;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeChallenge;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeChallengeVerifier;

public final class VerificationCodeFlow {

    private final CodeAuthentication codeAuthentication;
    private final Map<CodeChannel, VerificationCodeSender> senders;
    private final VerificationCodeChallengeVerifier challengeVerifier;

    public VerificationCodeFlow(CodeAuthentication codeAuthentication, List<VerificationCodeSender> senders) {
        this(codeAuthentication, senders, VerificationCodeChallengeVerifier.unconfigured());
    }

    public VerificationCodeFlow(
            CodeAuthentication codeAuthentication,
            List<VerificationCodeSender> senders,
            VerificationCodeChallengeVerifier challengeVerifier) {
        this.codeAuthentication = codeAuthentication;
        this.senders = senders.stream().collect(Collectors.toUnmodifiableMap(
                VerificationCodeSender::channel, Function.identity(), VerificationCodeFlow::duplicateSender));
        this.challengeVerifier = challengeVerifier;
    }

    public void requestCode(CodeChannel channel, String subject) {
        send(sender(channel), channel, subject);
    }

    public void requestCode(CodeChannel channel, String subject, VerificationCodeChallenge challenge) {
        VerificationCodeSender sender = sender(channel);
        if (!challengeVerifier.verify(challenge.id(), challenge.answer())) {
            throw new CaptchaRejectedException();
        }
        send(sender, channel, subject);
    }

    public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
        return codeAuthentication.authenticateCode(channel, subject, code);
    }

    private void send(VerificationCodeSender sender, CodeChannel channel, String subject) {
        codeAuthentication.issueCode(channel, subject)
                .ifPresent(code -> sender.send(channel.normalizeSubject(subject), code));
    }

    private VerificationCodeSender sender(CodeChannel channel) {
        VerificationCodeSender sender = senders.get(channel);
        if (sender == null) {
            throw new IllegalStateException("no verification code sender for channel " + channel);
        }
        return sender;
    }

    private static VerificationCodeSender duplicateSender(
            VerificationCodeSender first, VerificationCodeSender second) {
        throw new IllegalArgumentException(
                "duplicate verification code sender for channel " + first.channel());
    }
}