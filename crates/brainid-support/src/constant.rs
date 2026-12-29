pub const COLON: &str = ":";
pub const PATH_SEPARATOR: &str = "/";
pub const API_PATH: &str = "/apis/brainid.tolim.cn/v1";
pub const V1_API_PATH: &str = API_PATH;
pub const ROOT_NODE: &str = "root";
pub const ROOT_DEPT_NAME: &str = "BrainID";
pub const CONTEXT_ENDPOINT: &str = "/apis/brainid.tolim.cn/v1/brainid_context";
pub const CONTEXT_ENDPOINT_GROUP_NAME: &str = "System information";
pub const LOCAL: &str = "Local Login";
pub const BASIC: &str = "Basic";
pub const SOCIAL_SIGN_ON: &str = "Social Sign On";
pub const REMEMBER_ME: &str = "RememberMe";
pub const DESKTOP: &str = "Desktop";
pub const KERBEROS: &str = "Kerberos";
pub const SAML_TRUST: &str = "SAML v2.0 Trust";
pub const MS_AD_TRUST: &str = "MS AD Trust";
pub const CAS: &str = "CAS";
pub const WS_FEDERATION: &str = "WsFederation";
pub const JWT: &str = "Jwt";
pub const HTTP_HEADER: &str = "HttpHeader";
pub const DEFAULT_CSRF_COOKIE_NAME: &str = "__Host-Csrf-Cookie-9gw1t3s3";
pub const SESSION_COOKIE_NAME: &str = "__Secure-Session-Cookie-44wiygwj";
pub const REMEMBER_ME_COOKIE_NAME: &str = "__Secure-Remember-Me-3y3nu4gd";
pub const LOCALE_COOKIE_NAME: &str = "Locale-x122avmn";
pub const LAST_LOGIN_IDENTITY_COOKIE_NAME: &str = "Last-Login-Identity-f2zsb3nr";
pub const VISIT_ID_COOKIE_NAME: &str = "Visit-Id-o8x5anc1";
pub const DEFAULT_CSRF_HEADER_NAME: &str = "brainid-csrf";
pub const BRAINID_LOGIN_SECRET: &str = "BRAINID_LOGIN_SECRET";
pub const BRAINID_ENCRYPT_SECRET: &str = "BRAINID_ENCRYPT_SECRET";
pub const BRAINID_BIND_MFA_SECRET: &str = "BRAINID_BIND_MFA_SECRET";
pub const CAPTCHA_CODE_SESSION: &str = "BRAINID_LOGIN_CAPTCHA";
pub const FORGET_PASSWORD_TOKEN_ID: &str = "FORGET_PASSWORD_TOKEN_ID";
pub const SESSION_DETAILS: &str = "BRAINID_SESSION_DETAILS";
pub const SAVED_REQUEST: &str = "BRAINID_SECURITY_SAVED_REQUEST";
pub const DEFAULT_DATE_FORMATTER_PATTERN: &str = "yyyy-MM-dd";
pub const DEFAULT_DATE_TIME_FORMATTER_PATTERN: &str = "yyyy-MM-dd HH:mm:ss";
pub const DEFAULT_ADMIN_USERNAME: &str = "parsonbyte";
pub const SYSTEM_DEFAULT_USER_NAME: &str = "SYSTEM";
pub const FIRST_PARTY_APP_ID_PREFIX: &str = "first-party-";

fn home_directory() -> String {
    crate::config::var("HOME")
        .or_else(|_| crate::config::var("USERPROFILE"))
        .unwrap_or_default()
}

pub fn ipaddress_file_directory() -> String {
    format!("{}/.brainid/ip/", home_directory())
}

pub fn ipaddress_file_tar() -> String {
    format!("{}GeoLite2-City.tar.gz", ipaddress_file_directory())
}

pub fn ipaddress_file_path() -> String {
    format!("{}GeoLite2-City.mmdb", ipaddress_file_directory())
}

pub fn sha256_file_path() -> String {
    format!("{}GeoLite2-City.tar.gz.sha256", ipaddress_file_directory())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn exposes_shared_contract_constants() {
        assert_eq!(API_PATH, "/apis/brainid.tolim.cn/v1");
        assert_eq!(V1_API_PATH, API_PATH);
        assert_eq!(
            CONTEXT_ENDPOINT,
            "/apis/brainid.tolim.cn/v1/brainid_context"
        );
        assert_eq!(LOCALE_COOKIE_NAME, "Locale-x122avmn");
        assert_eq!(SESSION_COOKIE_NAME, "__Secure-Session-Cookie-44wiygwj");
        assert_eq!(DEFAULT_ADMIN_USERNAME, "parsonbyte");
        assert_eq!(format!("{FIRST_PARTY_APP_ID_PREFIX}uc"), "first-party-uc");
    }

    #[test]
    fn derives_ip_database_paths() {
        assert!(ipaddress_file_directory().ends_with("/.brainid/ip/"));
        assert!(ipaddress_file_tar().ends_with("GeoLite2-City.tar.gz"));
        assert!(ipaddress_file_path().ends_with("GeoLite2-City.mmdb"));
        assert!(sha256_file_path().ends_with("GeoLite2-City.tar.gz.sha256"));
    }
}
