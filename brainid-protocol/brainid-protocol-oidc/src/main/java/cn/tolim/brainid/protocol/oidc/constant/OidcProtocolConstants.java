package cn.tolim.brainid.protocol.oidc.constant;

import static cn.tolim.brainid.protocol.core.constant.ProtocolConstants.PROTOCOL_CACHE_PREFIX;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;

public class OidcProtocolConstants {

  public static final String OIDC_PROTOCOL_CACHE_PREFIX = PROTOCOL_CACHE_PREFIX + "oidc" + COLON;

  public static final OAuth2TokenType ID_TOKEN = new OAuth2TokenType("id_token");

  public static final String OIDC_ERROR_URI = "https://brainid.tolim.cn/docs/application/oidc/faq";

  public final class ConfigurationSettingNames {
    private static final String SETTINGS_NAMESPACE = "settings.";

    private ConfigurationSettingNames() {}

    public static final class Oidc {
      private static final String OIDC_SETTINGS_NAMESPACE = SETTINGS_NAMESPACE.concat("oidc.");

      public static final String BACK_CHANNEL_LOGOUT_URI =
          OIDC_SETTINGS_NAMESPACE.concat("back-channel-logout-uri");

      private Oidc() {}
    }

    public static final class Token {
      private static final String TOKEN_SETTINGS_NAMESPACE = SETTINGS_NAMESPACE.concat("token.");

      public static final String ID_TOKEN_CUSTOM_CLAIMS =
          TOKEN_SETTINGS_NAMESPACE.concat("id-token-custom-claims");

      private Token() {}
    }
  }
}
