package cn.tolim.brainid.authentication.core.verification;

@FunctionalInterface
public interface VerificationCodeChallengeVerifier {

    boolean verify(String challengeId, String answer);

    static VerificationCodeChallengeVerifier unconfigured() {
        return (challengeId, answer) -> {
            throw new IllegalStateException("this verification code flow has no captcha verifier configured");
        };
    }
}