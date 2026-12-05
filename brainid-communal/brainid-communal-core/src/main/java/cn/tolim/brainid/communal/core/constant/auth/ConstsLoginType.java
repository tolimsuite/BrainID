package cn.tolim.brainid.communal.core.constant.auth;

public class ConstsLoginType {

    public static final String LOCAL = "Local Login";

    public static final String BASIC = "Basic";

    public static final String SOCIALSIGNON = "Social Sign On";

    public static final String REMEBER_ME = "RemeberMe";

    public static final String DESKTOP = "Desktop";

    public static final String KERBEROS = "Kerberos";

    public static final String SAMLTRUST = "SAML v2.0 Trust";

    public static final String MSADTRUST = "MS AD Trust";

    public static final String CAS = "CAS";

    public static final String WSFEDERATION = "WsFederation";

    public static final String JWT = "Jwt";

    public static final String HTTPHEADER = "HttpHeader";

    public static final String CONGRESS = "Congress";


    public static final class TwoFactor {
        public static final String TWO_FACTOR_TOTP = "TwoFactorTotp";
        public static final String TWO_FACTOR_EMAIL = "TwoFactorEmail";
        public static final String TWO_FACTOR_MOBILE = "TwoFactorMobile";
        public static final String TWO_FACTOR_HOTP = "TwoFactorHotp";
        public static final String TWO_FACTOR_RSA = "TwoFactorRsa";
        public static final String TWO_FACTOR_CAP = "TwoFactorCap";
        public static final String TWO_FACTOR_RECOVERY = "TwoFactorRecovery";
    }
}
