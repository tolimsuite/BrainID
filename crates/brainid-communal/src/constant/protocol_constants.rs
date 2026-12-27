pub const APP_CODE: &str = "appCode";
pub const APP_CODE_VARIABLE: &str = "{appCode}";
pub const AUTHORIZE_PATH: &str = "/connect";
pub const CONNECT_PATH: &str = "/connect";
pub const CONNECT_LOGIN_PATH: &str = "/connect/{appCode}/login";
pub const CONNECT_LOGOUT_PATH: &str = "/connect/logout";

pub mod oidc_endpoint_constants {
    pub const OIDC_AUTHORIZE_BASE_PATH: &str = "/connect/{appCode}";
    pub const OIDC_AUTHORIZE_PATH: &str = "/connect/{appCode}";
    pub const OAUTH2_AUTHORIZE_PATH: &str = "/connect/{appCode}";
    pub const WELL_KNOWN_OPENID_CONFIGURATION: &str =
        "/connect/{appCode}/.well-known/openid-configuration";
    pub const JWK_SET_ENDPOINT: &str = "/connect/{appCode}/jwks";
    pub const OIDC_CLIENT_REGISTRATION_ENDPOINT: &str = "/connect/{appCode}/register";
    pub const OIDC_LOGOUT_ENDPOINT: &str = "/connect/logout";
    pub const AUTHORIZATION_ENDPOINT: &str = "/connect/{appCode}/authorize";
    pub const AUTHORIZATION_CONSENT_ENDPOINT: &str = "/connect/{appCode}/authorize/consent";
    pub const TOKEN_ENDPOINT: &str = "/connect/{appCode}/token";
    pub const TOKEN_REVOCATION_ENDPOINT: &str = "/connect/{appCode}/revoke";
    pub const TOKEN_INTROSPECTION_ENDPOINT: &str = "/connect/{appCode}/introspect";
    pub const OIDC_USER_INFO_ENDPOINT: &str = "/connect/{appCode}/userinfo";
    pub const DEVICE_AUTHORIZATION_ENDPOINT: &str = "/connect/{appCode}/device_authorization";
    pub const DEVICE_VERIFICATION_ENDPOINT: &str = "/connect/{appCode}/device_verification";
}

pub mod form_endpoint_constants {
    pub const FORM_AUTHORIZE_BASE_PATH: &str = "/connect/{appCode}/form";
    pub const FORM_SSO_PATH: &str = "/connect/{appCode}/form/sso";
    pub const IDP_FORM_SSO_INITIATOR: &str = "/connect/{appCode}/form/initiator";
}

pub mod jwt_endpoint_constants {
    pub const JWT_AUTHORIZE_BASE_PATH: &str = "/connect/{appCode}/jwt";
    pub const JWT_SSO_PATH: &str = "/connect/{appCode}/jwt/sso";
    pub const JWT_SLO_PATH: &str = "/connect/{appCode}/jwt/slo";
    pub const IDP_JWT_SSO_INITIATOR: &str = "/connect/{appCode}/jwt/initiator";
}

pub mod cas_endpoint_constants {
    pub const CAS_AUTHORIZE_BASE_PATH: &str = "/connect/{appCode}/cas";
    pub const CAS_LOGIN_PATH: &str = "/connect/{appCode}/cas/login";
    pub const CAS_LOGOUT_PATH: &str = "/connect/{appCode}/cas/logout";
    pub const CAS_SERVICE_VALIDATE_PATH: &str = "/connect/{appCode}/cas/serviceValidate";
    pub const CAS_P3_SERVICE_VALIDATE_PATH: &str = "/connect/{appCode}/cas/p3/serviceValidate";
    pub const CAS_VALIDATE_PATH: &str = "/connect/{appCode}/cas/validate";
    pub const CAS_PROXY_PATH: &str = "/connect/{appCode}/cas/proxy";
    pub const CAS_PROXY_VALIDATE_PATH: &str = "/connect/{appCode}/cas/proxyValidate";
    pub const CAS_P3_PROXY_VALIDATE_PATH: &str = "/connect/{appCode}/cas/p3/proxyValidate";
}

pub mod saml_endpoint_constants {
    pub const SAML_AUTHORIZE_BASE_PATH: &str = "/connect/{appCode}/saml";
    pub const SAML_METADATA_PATH: &str = "/connect/{appCode}/saml/metadata";
    pub const SAML_SSO_PATH: &str = "/connect/{appCode}/saml/sso";
    pub const SAML_SLO_PATH: &str = "/connect/{appCode}/saml/slo";
    pub const SAML_SLO_INIT_PATH: &str = "/connect/{appCode}/saml/slo/init";
}
