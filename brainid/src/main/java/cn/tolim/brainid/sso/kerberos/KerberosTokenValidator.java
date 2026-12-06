package cn.tolim.brainid.sso.kerberos;

public interface KerberosTokenValidator {

    KerberosPrincipalName validate(byte[] token);
}