package cn.tolim.brainid.authentication.core.error;

import cn.tolim.brainid.communal.core.error.ValidationException;

public final class CaptchaRejectedException extends ValidationException {

    public CaptchaRejectedException() {
        super(AuthenticationErrorCodes.CAPTCHA_REJECTED, "captcha verification failed");
    }
}