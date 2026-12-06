package cn.tolim.brainid.sso.kerberos;

public class KerberosLoginException extends RuntimeException {

    public KerberosLoginException(String message) {
        super(message);
    }
}