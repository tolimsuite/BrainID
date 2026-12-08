package cn.tolim.brainid.authentication.core.error;

import cn.tolim.brainid.communal.core.error.TooManyRequestsException;

public final class VerificationCodeThrottledException extends TooManyRequestsException {

    public VerificationCodeThrottledException() {
        super(AuthenticationErrorCodes.VERIFICATION_CODE_THROTTLED, "verification code request is throttled");
    }
}