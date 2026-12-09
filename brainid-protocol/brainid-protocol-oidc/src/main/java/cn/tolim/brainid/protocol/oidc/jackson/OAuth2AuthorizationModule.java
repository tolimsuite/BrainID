package cn.tolim.brainid.protocol.oidc.jackson;

import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationModule extends SimpleModule {

  public OAuth2AuthorizationModule() {
    super(OAuth2AuthorizationModule.class.getName(), new Version(1, 0, 0, null, null, null));
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {
    context.setMixIn(OAuth2Authorization.class, OAuth2AuthorizationMixin.class);
    context.setMixIn(OAuth2AuthorizationCode.class, OAuth2AuthorizationCodeMixin.class);
    context.setMixIn(OAuth2Authorization.Token.class, TokenMixin.class);
    context.setMixIn(OAuth2AccessToken.class, OAuth2AccessTokenMixin.class);
    context.setMixIn(OAuth2RefreshToken.class, OAuth2RefreshTokenMixin.class);
    context.setMixIn(AuthorizationGrantType.class, AuthorizationGrantTypeMixin.class);
    context.setMixIn(OAuth2AccessToken.TokenType.class, TokenTypeMixin.class);
    context.setMixIn(OidcIdToken.class, OidcIdTokenMixin.class);
  }
}
