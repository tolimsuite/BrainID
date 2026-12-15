package cn.tolim.brainid.communal.constant;

import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

public final class AppConstants {

  public static final String APP_PATH = API_PATH + "/app";

  public static final String APP_CACHE_NAME_PREFIX = "app" + COLON;

  public static final String APP_GROUP_CACHE_NAME_PREFIX = "app_group" + COLON;

  public static final String APP_CACHE_NAME = APP_CACHE_NAME_PREFIX + "basic";

  public static final String APP_ACCOUNT_CACHE_NAME = APP_CACHE_NAME_PREFIX + "account";

  public static final String OIDC_CONFIG_CACHE_NAME = APP_CACHE_NAME_PREFIX + "oidc";

  public static final String APP_CERT_CACHE_NAME = APP_CACHE_NAME_PREFIX + "cert";

  public static final String FORM_CONFIG_CACHE_NAME = APP_CACHE_NAME_PREFIX + "form";

  public static final String JWT_CONFIG_CACHE_NAME = APP_CACHE_NAME_PREFIX + "jwt";

  public static final String CAS_CONFIG_CACHE_NAME = APP_CACHE_NAME_PREFIX + "cas";

  public static final String SAML_CONFIG_CACHE_NAME = APP_CACHE_NAME_PREFIX + "saml";
}
