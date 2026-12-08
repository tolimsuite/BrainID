package cn.tolim.brainid.authentication.core.verification;

public enum VerificationCodeOutcome {

    VERIFIED,
    ABSENT,
    EXPIRED,
    MISMATCH,
    ATTEMPTS_EXHAUSTED
}