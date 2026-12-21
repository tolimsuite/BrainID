package cn.tolim.brainid.support.constant;

import java.time.format.DateTimeFormatter;

public interface BrainIdConstants {

  String COLON = ":";

  String PATH_SEPARATOR = "/";

  String API_PATH = "/apis/brainid.tolim.cn/v1";

  String V1_API_PATH = API_PATH;

  String ROOT_NODE = "root";

  String ROOT_DEPT_NAME = "BrainID";

  String CONTEXT_ENDPOINT = API_PATH + "/brainid_context";

  String CONTEXT_ENDPOINT_GROUP_NAME = "System information";

  String LOCAL = "Local Login";

  String BASIC = "Basic";

  String SOCIAL_SIGN_ON = "Social Sign On";

  String REMEMBER_ME = "RememberMe";

  String DESKTOP = "Desktop";

  String KERBEROS = "Kerberos";

  String SAML_TRUST = "SAML v2.0 Trust";

  String MS_AD_TRUST = "MS AD Trust";

  String CAS = "CAS";

  String WS_FEDERATION = "WsFederation";

  String JWT = "Jwt";

  String HTTP_HEADER = "HttpHeader";

  String DEFAULT_CSRF_COOKIE_NAME = "__Host-Csrf-Cookie-9gw1t3s3";

  String SESSION_COOKIE_NAME = "__Secure-Session-Cookie-44wiygwj";

  String REMEMBER_ME_COOKIE_NAME = "__Secure-Remember-Me-3y3nu4gd";

  String LOCALE_COOKIE_NAME = "Locale-x122avmn";

  String LAST_LOGIN_IDENTITY_COOKIE_NAME = "Last-Login-Identity-f2zsb3nr";

  String VISIT_ID_COOKIE_NAME = "Visit-Id-o8x5anc1";

  String DEFAULT_CSRF_HEADER_NAME = "brainid-csrf";

  String BRAINID_LOGIN_SECRET = "BRAINID_LOGIN_SECRET";

  String BRAINID_ENCRYPT_SECRET = "BRAINID_ENCRYPT_SECRET";

  String BRAINID_BIND_MFA_SECRET = "BRAINID_BIND_MFA_SECRET";

  String CAPTCHA_CODE_SESSION = "BRAINID_LOGIN_CAPTCHA";

  String FORGET_PASSWORD_TOKEN_ID = "FORGET_PASSWORD_TOKEN_ID";

  String SESSION_DETAILS = "BRAINID_SESSION_DETAILS";

  String SAVED_REQUEST = "SPRING_SECURITY_SAVED_REQUEST";

  String DEFAULT_DATE_FORMATTER_PATTERN = "yyyy-MM-dd";

  String DEFAULT_DATE_TIME_FORMATTER_PATTERN = "yyyy-MM-dd HH:mm:ss";

  DateTimeFormatter DEFAULT_DATE_TIME_FORMATTER =
      DateTimeFormatter.ofPattern(DEFAULT_DATE_TIME_FORMATTER_PATTERN);

  String IPADDRESS_FILE_DIRECTORY = System.getProperty("user.home") + "/.brainid/ip/";

  String IPADDRESS_FILE_TAR = IPADDRESS_FILE_DIRECTORY + "GeoLite2-City.tar.gz";

  String IPADDRESS_FILE_PATH = IPADDRESS_FILE_DIRECTORY + "GeoLite2-City.mmdb";

  String SHA256_FILE_PATH = IPADDRESS_FILE_DIRECTORY + "GeoLite2-City.tar.gz.sha256";

  String DEFAULT_ADMIN_USERNAME = "parsonbyte";

  String SYSTEM_DEFAULT_USER_NAME = "SYSTEM";
}
