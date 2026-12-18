package cn.tolim.brainid.protocol.oidc.jackson;

import cn.tolim.brainid.authentication.core.jackjson.AuthenticationJacksonModule;
import cn.tolim.brainid.support.security.authentication.SecurityPrincipalJacksonModule;
import java.util.List;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.jackson.OAuth2AuthorizationServerJacksonModule;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

public class OidcProtocolJacksonModule {
  public OidcProtocolJacksonModule() {}

  public static List<JacksonModule> getModules() {
    return List.of(
        new AuthenticationJacksonModule(),
        new OAuth2AuthorizationModule(),
        new OAuth2AuthorizationServerJacksonModule(),
        new SecurityPrincipalJacksonModule());
  }

  public static JsonMapper authorizationMapper(ClassLoader classLoader) {
    return JsonMapper.builder()
        .addModules(SecurityJacksonModules.getModules(classLoader, validator()))
        .addModules(getModules())
        .build();
  }

  private static BasicPolymorphicTypeValidator.Builder validator() {
    return BasicPolymorphicTypeValidator.builder()
        .allowIfSubType((context, type) -> type.getName().startsWith("cn.tolim.brainid."))
        .allowIfSubType((context, type) -> type.getName().startsWith("java.util."))
        .allowIfSubType((context, type) -> type.getName().startsWith("java.lang."))
        .allowIfSubType((context, type) -> type.getName().startsWith("java.time."))
        .allowIfSubType(OAuth2Authorization.class)
        .allowIfSubType(OAuth2Token.class)
        .allowIfSubType(AuthorizationGrantType.class)
        .allowIfSubType(
            org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType.class);
  }
}
