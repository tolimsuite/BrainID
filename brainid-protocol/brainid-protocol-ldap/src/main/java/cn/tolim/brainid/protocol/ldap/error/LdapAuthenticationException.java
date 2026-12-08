package cn.tolim.brainid.protocol.ldap.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class LdapAuthenticationException extends UnauthorizedException {

    public LdapAuthenticationException() {
        super(LdapErrorCodes.AUTHENTICATION_FAILED, "ldap authentication failed");
    }
}