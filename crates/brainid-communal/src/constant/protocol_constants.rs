pub const APP_CODE: &str = "appCode";
pub const APP_CODE_VARIABLE: &str = "{appCode}";
pub const AUTHORIZE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize";

pub mod oidc_endpoint_constants {
    pub const OIDC_AUTHORIZE_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}";
    pub const OIDC_AUTHORIZE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc";
    pub const OAUTH2_AUTHORIZE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2";
    pub const WELL_KNOWN_OPENID_CONFIGURATION: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc/.well-known/openid-configuration";
    pub const JWK_SET_ENDPOINT: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc/jwks";
    pub const OIDC_CLIENT_REGISTRATION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc/connect/register";
    pub const OIDC_LOGOUT_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc/connect/logout";
    pub const AUTHORIZATION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/auth";
    pub const AUTHORIZATION_CONSENT_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/auth/consent";
    pub const TOKEN_ENDPOINT: &str = "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/token";
    pub const TOKEN_REVOCATION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/revoke";
    pub const TOKEN_INTROSPECTION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/introspect";
    pub const OIDC_USER_INFO_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/userinfo";
    pub const DEVICE_AUTHORIZATION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/device_authorization";
    pub const DEVICE_VERIFICATION_ENDPOINT: &str =
        "/apis/brainid.tolim.cn/v1/authorize/{appCode}/oauth2/device_verification";
}

pub mod form_endpoint_constants {
    pub const FORM_AUTHORIZE_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/form/{appCode}";
    pub const FORM_SSO_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/form/{appCode}/sso";
    pub const IDP_FORM_SSO_INITIATOR: &str =
        "/apis/brainid.tolim.cn/v1/authorize/form/{appCode}/initiator";
}

pub mod jwt_endpoint_constants {
    pub const JWT_AUTHORIZE_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}";
    pub const JWT_SSO_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/sso";
    pub const JWT_SLO_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/slo";
    pub const IDP_JWT_SSO_INITIATOR: &str =
        "/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/initiator";
}

pub mod cas_endpoint_constants {
    pub const CAS_AUTHORIZE_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}";
    pub const CAS_LOGIN_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/login";
    pub const CAS_LOGOUT_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/logout";
    pub const CAS_SERVICE_VALIDATE_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/serviceValidate";
    pub const CAS_P3_SERVICE_VALIDATE_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/p3/serviceValidate";
    pub const CAS_VALIDATE_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/validate";
    pub const CAS_PROXY_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/proxy";
    pub const CAS_PROXY_VALIDATE_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/proxyValidate";
    pub const CAS_P3_PROXY_VALIDATE_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/p3/proxyValidate";
}

pub mod saml_endpoint_constants {
    pub const SAML_AUTHORIZE_BASE_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}";
    pub const SAML_METADATA_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/metadata";
    pub const SAML_SSO_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/sso";
    pub const SAML_SLO_PATH: &str = "/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/slo";
    pub const SAML_SLO_INIT_PATH: &str =
        "/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/slo/init";
}
