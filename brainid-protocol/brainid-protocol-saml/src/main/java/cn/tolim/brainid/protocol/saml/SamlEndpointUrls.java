package cn.tolim.brainid.protocol.saml;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_AUTHORIZE_BASE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_METADATA_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SLO_INIT_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SLO_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SSO_PATH;

import cn.tolim.brainid.core.context.ContextService;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.text.StringSubstitutor;

public final class SamlEndpointUrls {

  private SamlEndpointUrls() {}

  public static String entityId(String appCode) {
    return substitute(SAML_AUTHORIZE_BASE_PATH, appCode);
  }

  public static String metadataUrl(String appCode) {
    return substitute(SAML_METADATA_PATH, appCode);
  }

  public static String ssoUrl(String appCode) {
    return substitute(SAML_SSO_PATH, appCode);
  }

  public static String sloUrl(String appCode) {
    return substitute(SAML_SLO_PATH, appCode);
  }

  public static String sloInitUrl(String appCode) {
    return substitute(SAML_SLO_INIT_PATH, appCode);
  }

  private static String substitute(String path, String appCode) {
    Map<String, String> variables = new HashMap<>(4);
    variables.put(APP_CODE, appCode);
    return new StringSubstitutor(variables, "{", "}")
        .replace(ContextService.getPortalPublicBaseUrl() + path);
  }
}
