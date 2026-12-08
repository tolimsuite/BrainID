package cn.tolim.brainid.authentication.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.AuthenticationMethod;
import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.authentication.core.error.CaptchaRejectedException;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeChallenge;
import cn.tolim.brainid.authentication.core.verification.VerificationCodeChallengeVerifier;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import org.junit.jupiter.api.Test;

class VerificationCodeFlowTest {

    private static final LocalAccountRef ACCOUNT = new LocalAccountRef(1, "alice", "Alice", true);
    private static final AuthenticationResult RESULT =
            new AuthenticationResult(ACCOUNT, AuthenticationMethod.EMAIL_CODE);
    private static final VerificationCodeChallenge CHALLENGE =
            new VerificationCodeChallenge("challenge-1", "12");

    @Test
    void requestCodeSendsIssuedCodeToNormalizedSubject() {
        RecordingSender sender = new RecordingSender(CodeChannel.EMAIL);
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.of("123456"), RESULT);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of(sender));

        flow.requestCode(CodeChannel.EMAIL, " User@Example.com ");

        assertThat(sender.subject).isEqualTo("user@example.com");
        assertThat(sender.code).isEqualTo("123456");
        assertThat(authentication.issueCalls).isEqualTo(1);
    }

    @Test
    void requestCodeDoesNotSendWhenNoCodeIsIssued() {
        RecordingSender sender = new RecordingSender(CodeChannel.EMAIL);
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.empty(), RESULT);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of(sender));

        flow.requestCode(CodeChannel.EMAIL, "user@example.com");

        assertThat(sender.calls).isZero();
    }

    @Test
    void rejectsMissingSenderWithoutIssuingCode() {
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.of("123456"), RESULT);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of());

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> flow.requestCode(CodeChannel.EMAIL, "user@example.com"))
                .withMessage("no verification code sender for channel EMAIL");
        assertThat(authentication.issueCalls).isZero();
    }

    @Test
    void rejectsDuplicateSenders() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeFlow(
                        new FakeCodeAuthentication(Optional.empty(), RESULT),
                        List.of(new RecordingSender(CodeChannel.EMAIL), new RecordingSender(CodeChannel.EMAIL))))
                .withMessage("duplicate verification code sender for channel EMAIL");
    }

    @Test
    void delegatesCodeAuthentication() {
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.empty(), RESULT);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of());

        assertThat(flow.authenticateCode(CodeChannel.EMAIL, "user@example.com", "123456")).isSameAs(RESULT);
    }

    @Test
    void requestCodeVerifiesTheChallengeBeforeIssuing() {
        RecordingSender sender = new RecordingSender(CodeChannel.EMAIL);
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.of("123456"), RESULT);
        RecordingChallengeVerifier verifier = new RecordingChallengeVerifier(true);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of(sender), verifier);

        flow.requestCode(CodeChannel.EMAIL, " User@Example.com ", CHALLENGE);

        assertThat(verifier.challengeId).isEqualTo("challenge-1");
        assertThat(verifier.answer).isEqualTo("12");
        assertThat(authentication.issueCalls).isEqualTo(1);
        assertThat(sender.subject).isEqualTo("user@example.com");
        assertThat(sender.code).isEqualTo("123456");
    }

    @Test
    void requestCodeRejectsAFailedChallengeWithoutIssuingOrSending() {
        RecordingSender sender = new RecordingSender(CodeChannel.EMAIL);
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.of("123456"), RESULT);
        VerificationCodeFlow flow = new VerificationCodeFlow(
                authentication, List.of(sender), new RecordingChallengeVerifier(false));

        assertThatExceptionOfType(CaptchaRejectedException.class)
                .isThrownBy(() -> flow.requestCode(CodeChannel.EMAIL, "user@example.com", CHALLENGE))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.CAPTCHA_REJECTED);
                    assertThat(exception.getMessage()).isEqualTo("captcha verification failed");
                });
        assertThat(authentication.issueCalls).isZero();
        assertThat(sender.calls).isZero();
    }

    @Test
    void requestCodeRejectsMissingSenderBeforeVerifyingTheChallenge() {
        FakeCodeAuthentication authentication = new FakeCodeAuthentication(Optional.of("123456"), RESULT);
        RecordingChallengeVerifier verifier = new RecordingChallengeVerifier(true);
        VerificationCodeFlow flow = new VerificationCodeFlow(authentication, List.of(), verifier);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> flow.requestCode(CodeChannel.EMAIL, "user@example.com", CHALLENGE))
                .withMessage("no verification code sender for channel EMAIL");
        assertThat(verifier.verifyCalls).isZero();
        assertThat(authentication.issueCalls).isZero();
    }

    @Test
    void requestCodeFailsLoudlyWhenNoChallengeVerifierIsConfigured() {
        VerificationCodeFlow flow = new VerificationCodeFlow(
                new FakeCodeAuthentication(Optional.of("123456"), RESULT),
                List.of(new RecordingSender(CodeChannel.EMAIL)));

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> flow.requestCode(CodeChannel.EMAIL, "user@example.com", CHALLENGE))
                .withMessage("this verification code flow has no captcha verifier configured");
    }

    @Test
    void rejectsIncompleteChallenge() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeChallenge(" ", "12"))
                .withMessage("captcha id must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeChallenge("challenge-1", ""))
                .withMessage("captcha answer must not be blank");
    }

    private static final class FakeCodeAuthentication implements CodeAuthentication {

        private final Optional<String> issuedCode;
        private final AuthenticationResult result;
        private int issueCalls;

        private FakeCodeAuthentication(Optional<String> issuedCode, AuthenticationResult result) {
            this.issuedCode = issuedCode;
            this.result = result;
        }

        @Override
        public Optional<String> issueCode(CodeChannel channel, String subject) {
            issueCalls++;
            return issuedCode;
        }

        @Override
        public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
            return result;
        }
    }

    private static final class RecordingSender implements VerificationCodeSender {

        private final CodeChannel channel;
        private String subject;
        private String code;
        private int calls;

        private RecordingSender(CodeChannel channel) {
            this.channel = channel;
        }

        @Override
        public CodeChannel channel() {
            return channel;
        }

        @Override
        public void send(String normalizedSubject, String code) {
            this.subject = normalizedSubject;
            this.code = code;
            this.calls++;
        }
    }

    private static final class RecordingChallengeVerifier implements VerificationCodeChallengeVerifier {

        private final boolean outcome;
        private String challengeId;
        private String answer;
        private int verifyCalls;

        private RecordingChallengeVerifier(boolean outcome) {
            this.outcome = outcome;
        }

        @Override
        public boolean verify(String challengeId, String answer) {
            this.challengeId = challengeId;
            this.answer = answer;
            this.verifyCalls++;
            return outcome;
        }
    }
}