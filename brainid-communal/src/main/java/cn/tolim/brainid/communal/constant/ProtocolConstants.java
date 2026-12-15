package cn.tolim.brainid.communal.constant;

import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;

import lombok.Data;

public final class ProtocolConstants {

  public static final String APP_CODE = "appCode";

  public static final String APP_CODE_VARIABLE = "{" + APP_CODE + "}";

  public static final String AUTHORIZE_PATH = API_PATH + "/authorize";

  @Data
  public static class OidcEndpointConstants {

    public static final String OIDC_AUTHORIZE_BASE_PATH = AUTHORIZE_PATH + "/" + APP_CODE_VARIABLE;

    public static final String OIDC_AUTHORIZE_PATH = OIDC_AUTHORIZE_BASE_PATH + "/oidc";

    public static final String OAUTH2_AUTHORIZE_PATH = OIDC_AUTHORIZE_BASE_PATH + "/oauth2";

    public static final String WELL_KNOWN_OPENID_CONFIGURATION =
        OIDC_AUTHORIZE_PATH + "/.well-known/openid-configuration";

    public static final String JWK_SET_ENDPOINT = OIDC_AUTHORIZE_PATH + "/jwks";

    public static final String OIDC_CLIENT_REGISTRATION_ENDPOINT =
        OIDC_AUTHORIZE_PATH + "/connect/register";

    public static final String OIDC_LOGOUT_ENDPOINT = OIDC_AUTHORIZE_PATH + "/connect/logout";

    public static final String AUTHORIZATION_ENDPOINT = OAUTH2_AUTHORIZE_PATH + "/auth";

    public static final String AUTHORIZATION_CONSENT_ENDPOINT = AUTHORIZATION_ENDPOINT + "/consent";

    public static final String TOKEN_ENDPOINT = OAUTH2_AUTHORIZE_PATH + "/token";

    public static final String TOKEN_REVOCATION_ENDPOINT = OAUTH2_AUTHORIZE_PATH + "/revoke";

    public static final String TOKEN_INTROSPECTION_ENDPOINT = OAUTH2_AUTHORIZE_PATH + "/introspect";

    public static final String OIDC_USER_INFO_ENDPOINT = OAUTH2_AUTHORIZE_PATH + "/userinfo";

    public static final String DEVICE_AUTHORIZATION_ENDPOINT =
        OAUTH2_AUTHORIZE_PATH + "/device_authorization";

    public static final String DEVICE_VERIFICATION_ENDPOINT =
        OAUTH2_AUTHORIZE_PATH + "/device_verification";
  }

  @Data
  public static class FormEndpointConstants {

    public static final String FORM_AUTHORIZE_BASE_PATH =
        AUTHORIZE_PATH + "/form/" + APP_CODE_VARIABLE;

    public static final String FORM_SSO_PATH = FORM_AUTHORIZE_BASE_PATH + "/sso";

    public static final String IDP_FORM_SSO_INITIATOR = FORM_AUTHORIZE_BASE_PATH + "/initiator";
  }

  @Data
  public static class JwtEndpointConstants {

    public static final String JWT_AUTHORIZE_BASE_PATH =
        AUTHORIZE_PATH + "/jwt/" + APP_CODE_VARIABLE;

    public static final String JWT_SSO_PATH = JWT_AUTHORIZE_BASE_PATH + "/sso";

    public static final String JWT_SLO_PATH = JWT_AUTHORIZE_BASE_PATH + "/slo";

    public static final String IDP_JWT_SSO_INITIATOR = JWT_AUTHORIZE_BASE_PATH + "/initiator";
  }

  @Data
  public static class CasEndpointConstants {

    public static final String CAS_AUTHORIZE_BASE_PATH =
        AUTHORIZE_PATH + "/cas/" + APP_CODE_VARIABLE;

    public static final String CAS_LOGIN_PATH = CAS_AUTHORIZE_BASE_PATH + "/login";

    public static final String CAS_LOGOUT_PATH = CAS_AUTHORIZE_BASE_PATH + "/logout";

    public static final String CAS_SERVICE_VALIDATE_PATH =
        CAS_AUTHORIZE_BASE_PATH + "/serviceValidate";

    public static final String CAS_P3_SERVICE_VALIDATE_PATH =
        CAS_AUTHORIZE_BASE_PATH + "/p3/serviceValidate";

    public static final String CAS_VALIDATE_PATH = CAS_AUTHORIZE_BASE_PATH + "/validate";

    public static final String CAS_PROXY_PATH = CAS_AUTHORIZE_BASE_PATH + "/proxy";

    public static final String CAS_PROXY_VALIDATE_PATH =
        CAS_AUTHORIZE_BASE_PATH + "/proxyValidate";

    public static final String CAS_P3_PROXY_VALIDATE_PATH =
        CAS_AUTHORIZE_BASE_PATH + "/p3/proxyValidate";
  }

  @Data
  public static class SamlEndpointConstants {

    public static final String SAML_AUTHORIZE_BASE_PATH =
        AUTHORIZE_PATH + "/saml/" + APP_CODE_VARIABLE;

    public static final String SAML_METADATA_PATH = SAML_AUTHORIZE_BASE_PATH + "/metadata";

    public static final String SAML_SSO_PATH = SAML_AUTHORIZE_BASE_PATH + "/sso";

    public static final String SAML_SLO_PATH = SAML_AUTHORIZE_BASE_PATH + "/slo";

    public static final String SAML_SLO_INIT_PATH = SAML_AUTHORIZE_BASE_PATH + "/slo/init";
  }
}
