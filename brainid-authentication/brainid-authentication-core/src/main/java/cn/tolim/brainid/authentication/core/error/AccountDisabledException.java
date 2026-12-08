package cn.tolim.brainid.authentication.core.error;

import cn.tolim.brainid.communal.core.error.ForbiddenException;

public final class AccountDisabledException extends ForbiddenException {

    public AccountDisabledException() {
        super(AuthenticationErrorCodes.ACCOUNT_DISABLED, "account is disabled");
    }
}