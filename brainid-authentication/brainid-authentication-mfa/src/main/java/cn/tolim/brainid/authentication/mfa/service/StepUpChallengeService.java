package cn.tolim.brainid.authentication.mfa.service;

import cn.tolim.brainid.core.authn.mfa.OneTimeCodes;
import cn.tolim.brainid.authentication.mfa.domain.MfaFactor;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.error.MfaVerificationException;

public final class StepUpChallengeService {

    private static final String SUBJECT_PREFIX = "mfa:step-up:";

    private final OneTimeCodes oneTimeCodes;

    public StepUpChallengeService(OneTimeCodes oneTimeCodes) {
        this.oneTimeCodes = oneTimeCodes;
    }

    public String issue(long accountId) {
        return oneTimeCodes.issue(subject(accountId));
    }

    public boolean verify(long accountId, String code) {
        return oneTimeCodes.verify(subject(accountId), code);
    }

    public void requireVerified(long accountId, MfaFactor factor, String code) {
        if (!verify(accountId, code)) {
            throw new MfaVerificationException(MfaErrorCodes.MFA_CODE_INVALID, factor);
        }
    }

    private static String subject(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
        return SUBJECT_PREFIX + accountId;
    }
}