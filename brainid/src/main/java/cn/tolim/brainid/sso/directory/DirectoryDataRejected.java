package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.ResultCode;

// LDAP-specific failures that the communal services cannot express travel with their LDAP result code.
public final class DirectoryDataRejected extends RuntimeException {

    private final ResultCode resultCode;

    public DirectoryDataRejected(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    public ResultCode resultCode() {
        return resultCode;
    }
}