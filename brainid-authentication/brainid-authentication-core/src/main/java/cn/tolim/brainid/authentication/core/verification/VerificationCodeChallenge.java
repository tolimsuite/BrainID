package cn.tolim.brainid.authentication.core.verification;

public record VerificationCodeChallenge(String id, String answer) {

    public VerificationCodeChallenge {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("captcha id must not be blank");
        }
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("captcha answer must not be blank");
        }
    }
}