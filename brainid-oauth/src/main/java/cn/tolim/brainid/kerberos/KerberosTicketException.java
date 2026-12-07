package cn.tolim.brainid.kerberos;

public class KerberosTicketException extends RuntimeException {

    public KerberosTicketException(String message) {
        super(message);
    }

    public KerberosTicketException(String message, Throwable cause) {
        super(message, cause);
    }
}