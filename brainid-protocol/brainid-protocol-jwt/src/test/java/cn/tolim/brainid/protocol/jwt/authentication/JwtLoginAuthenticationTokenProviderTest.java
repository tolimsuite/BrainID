package cn.tolim.brainid.protocol.jwt.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import cn.tolim.brainid.protocol.jwt.JwtAuthorizationService;
import cn.tolim.brainid.protocol.jwt.token.JwtUtils;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.nimbusds.jwt.JWTClaimsSet;
import java.security.KeyPair;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

class JwtLoginAuthenticationTokenProviderTest {

  private final JwtLoginAuthenticationTokenProvider provider =
      new JwtLoginAuthenticationTokenProvider(mock(JwtAuthorizationService.class));

  @Test
  void supportsOnlyJwtLoginAuthenticationToken() {
    assertThat(provider.supports(JwtLoginAuthenticationToken.class)).isTrue();
    assertThat(provider.supports(JwtAuthenticationToken.class)).isFalse();
  }

  @Test
  void usesTheUserIdAsSubjectWhenUserIdSubjectTypeIsConfigured() throws Exception {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    org.springframework.context.ApplicationContext applicationContext =
        mock(org.springframework.context.ApplicationContext.class);
    org.mockito.Mockito.when(applicationContext.getBean(SupportProperties.class))
        .thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    JwtProtocolConfig config =
        JwtProtocolConfig.builder()
            .appId("app-id")
            .appName("App")
            .clientId("client-id")
            .clientSecret("client-secret")
            .appCode("app-code")
            .appTemplate("JWT")
            .redirectUrl("https://sp.example.com/sso")
            .bindingType(JwtBindingType.POST)
            .idTokenSubjectType(JwtIdTokenSubjectType.USER_ID)
            .idTokenTimeToLive("600")
            .jwtPrivateKey(cn.tolim.brainid.support.util.CertUtils.encodePem(keyPair.getPrivate()))
            .jwtPublicKey(cn.tolim.brainid.support.util.CertUtils.encodePem(keyPair.getPublic()))
            .build();
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            null,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    UsernamePasswordAuthenticationToken principal =
        UsernamePasswordAuthenticationToken.authenticated(user, null, AuthorityUtils.NO_AUTHORITIES);
    JwtLoginAuthenticationToken login =
        new JwtLoginAuthenticationToken(principal, null, config);
    login.setDetails(
        new WebAuthenticationDetails(
            "127.0.0.1",
            "session-id",
            new UserAgent(),
            GeoLocation.builder().ip("127.0.0.1").build(),
            new AuthenticationProvider("username_password", "Username password"),
            LocalDateTime.now()));

    JwtAuthenticationToken result =
        (JwtAuthenticationToken) provider.authenticate(login);

    JWTClaimsSet claims =
        JwtUtils.parserToken(result.getIdToken().getTokenValue(), config.getJwtPublicKey());
    assertThat(claims.getSubject()).isEqualTo("user-id");
  }
}
