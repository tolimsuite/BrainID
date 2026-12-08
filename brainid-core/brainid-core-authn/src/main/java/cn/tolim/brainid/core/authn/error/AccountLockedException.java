package cn.tolim.brainid.core.authn.error;

import cn.tolim.brainid.communal.core.error.ForbiddenException;

public final class AccountLockedException extends ForbiddenException {

    public AccountLockedException() {
        super(AuthnErrorCodes.ACCOUNT_LOCKED, "account is locked");
    }
}