package cn.tolim.brainid.protocol.ldap.error;

import cn.tolim.brainid.communal.core.error.DomainException;

public final class LdapDirectoryException extends DomainException {

    public LdapDirectoryException(String code, String message) {
        super(code, message);
    }

    public LdapDirectoryException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}