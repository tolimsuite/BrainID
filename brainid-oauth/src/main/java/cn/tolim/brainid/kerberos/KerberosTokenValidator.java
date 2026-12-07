package cn.tolim.brainid.kerberos;

public interface KerberosTokenValidator {

    KerberosPrincipalName validate(byte[] token);
}