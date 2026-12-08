package cn.tolim.brainid.communal.captcha.error;

import cn.tolim.brainid.communal.captcha.domain.CaptchaType;
import cn.tolim.brainid.communal.core.error.ValidationException;

public final class CaptchaTypeDisabledException extends ValidationException {

    public CaptchaTypeDisabledException(CaptchaType type) {
        super(CaptchaErrorCodes.CAPTCHA_TYPE_DISABLED, "captcha type " + type + " is disabled");
    }
}