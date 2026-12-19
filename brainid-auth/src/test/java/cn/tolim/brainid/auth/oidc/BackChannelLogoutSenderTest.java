package cn.tolim.brainid.auth.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class BackChannelLogoutSenderTest {

  private static final String ISSUER = "https://sso.example.com";
  private static final String BACK_CHANNEL_EVENT =
      "http://schemas.openid.net/event/backchannel-logout";

  private RSAKey signingKey;
  private BackChannelLogoutSender sender;
  private RegisteredClientRepository clientRepository;
  private OAuth2AuthorizationService authorizationService;
  private SessionAuthorizationIndex sessionIndex;
  private InternalOidcProvider provider;

  @BeforeEach
  void setUp() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    signingKey =
        new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
            .privateKey((RSAPrivateKey) keyPair.getPrivate())
            .keyID("test-key")
            .build();
    InternalJwkSource jwkSource =
        new InternalJwkSource(mock(RedisOperations.class)) {
          @Override
          public RSAKey signingKey() {
            return BackChannelLogoutSenderTest.this.signingKey;
          }
        };
    clientRepository = mock(RegisteredClientRepository.class);
    authorizationService = mock(OAuth2AuthorizationService.class);
    sessionIndex = mock(SessionAuthorizationIndex.class);
    provider =
        new InternalOidcProvider(
            AuthorizationServerSettings.builder().issuer(ISSUER).build(),
            clientRepository,
            authorizationService,
            jwkSource,
            sessionIndex);
    sender = new BackChannelLogoutSender(provider);
  }

  @AfterEach
  void tearDown() {
    sender.destroy();
  }

  @Test
  void createsSignedLogoutTokenWithRequiredClaims() throws Exception {
    RegisteredClient client = client();
    OAuth2Authorization authorization = authorization(client);

    String token = sender.createLogoutToken(authorization, client, "sid-hash");

    SignedJWT jwt = SignedJWT.parse(token);
    assertThat(jwt.verify(new RSASSAVerifier(signingKey.toRSAPublicKey()))).isTrue();
    assertThat(jwt.getHeader().getType().toString()).isEqualTo("logout+jwt");
    assertThat(jwt.getHeader().getKeyID()).isEqualTo("test-key");
    JWTClaimsSet claims = jwt.getJWTClaimsSet();
    assertThat(claims.getIssuer()).isEqualTo(ISSUER);
    assertThat(claims.getAudience()).containsExactly("portal");
    assertThat(claims.getSubject()).isEqualTo("alice");
    assertThat(claims.getStringClaim("sid")).isEqualTo("sid-hash");
    assertThat(claims.getStringClaim("nonce")).isNull();
    assertThat(claims.getJWTID()).isNotBlank();
    assertThat(claims.getClaim("events")).isInstanceOf(Map.class);
    assertThat(((Map<?, ?>) claims.getClaim("events")).containsKey(BACK_CHANNEL_EVENT)).isTrue();
  }

  @Test
  void usesTheUserIdentifierAsSubjectWhenThePrincipalIsStored() throws Exception {
    RegisteredClient client = client();
    UserDetails userDetails =
        new UserDetails(
            "account-1", "alice", null, UserType.USER, true, true, true, true, List.of());
    OAuth2Authorization authorization =
        OAuth2Authorization.withRegisteredClient(client)
            .id("authorization-1")
            .principalName("alice")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .attribute(
                java.security.Principal.class.getName(),
                UsernamePasswordAuthenticationToken.authenticated(
                    userDetails, null, userDetails.getAuthorities()))
            .build();

    String token = sender.createLogoutToken(authorization, client, "sid-hash");

    assertThat(SignedJWT.parse(token).getJWTClaimsSet().getSubject()).isEqualTo("account-1");
  }

  @Test
  void hashesSessionIdTheSameWayAsTheAuthorizationServer() {
    assertThat(BackChannelLogoutSender.hashSessionId("abc"))
        .isEqualTo("ungWv48Bz-pBQUDeXa4iI7ADYaOWF3qctBD_YfIAFa0");
  }

  @Test
  void revokesAuthorizationWhenTheClientHasNoBackChannelLogoutUri() {
    RegisteredClient client = client();
    OAuth2Authorization authorization = authorization(client);
    String sessionId = "session-id";
    String sid = BackChannelLogoutSender.hashSessionId(sessionId);
    when(clientRepository.findById("internal-portal")).thenReturn(client);
    when(authorizationService.findById("authorization-1")).thenReturn(authorization);
    when(sessionIndex.authorizationIds(sid)).thenReturn(Set.of("authorization-1"));

    sender.dispatch(sessionId);

    verify(authorizationService).remove(authorization);
    verify(sessionIndex).clear(sid);
  }

  @Test
  void revokesAuthorizationWhenTheClientCannotBeResolved() {
    OAuth2Authorization authorization = authorization(client());
    String sessionId = "session-id";
    String sid = BackChannelLogoutSender.hashSessionId(sessionId);
    when(authorizationService.findById("authorization-1")).thenReturn(authorization);
    when(sessionIndex.authorizationIds(sid)).thenReturn(Set.of("authorization-1"));

    sender.dispatch(sessionId);

    verify(authorizationService).remove(authorization);
    verify(sessionIndex).clear(sid);
  }

  @Test
  void keepsAuthorizationAndIndexWhenBackChannelDeliveryFails() {
    RestClient restClient = mock(RestClient.class);
    RestClient.RequestBodyUriSpec requestSpec = mock(RestClient.RequestBodyUriSpec.class);
    RestClient.RequestBodySpec bodySpec = mock(RestClient.RequestBodySpec.class);
    RestClient.ResponseSpec responseSpec = mock(RestClient.ResponseSpec.class);
    when(restClient.post()).thenReturn(requestSpec);
    when(requestSpec.uri(anyString())).thenReturn(bodySpec);
    when(bodySpec.contentType(any(MediaType.class))).thenReturn(bodySpec);
    when(bodySpec.body(any())).thenReturn(bodySpec);
    when(bodySpec.retrieve()).thenReturn(responseSpec);
    when(responseSpec.toBodilessEntity())
        .thenThrow(new ResourceAccessException("connection refused"));
    BackChannelLogoutSender failingSender = new BackChannelLogoutSender(provider, restClient);
    try {
      RegisteredClient client = clientWithBackChannelLogoutUri();
      OAuth2Authorization authorization = authorization(client);
      String sessionId = "session-id";
      String sid = BackChannelLogoutSender.hashSessionId(sessionId);
      when(clientRepository.findById("internal-portal")).thenReturn(client);
      when(authorizationService.findById("authorization-1")).thenReturn(authorization);
      when(sessionIndex.authorizationIds(sid)).thenReturn(Set.of("authorization-1"));

      failingSender.dispatch(sessionId);

      verify(authorizationService, never()).remove(authorization);
      verify(sessionIndex, never()).remove(sid, "authorization-1");
      verify(sessionIndex, never()).clear(sid);
    } finally {
      failingSender.destroy();
    }
  }

  @Test
  void removesAuthorizationAfterSuccessfulBackChannelDelivery() {
    RestClient restClient = mock(RestClient.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
    BackChannelLogoutSender successfulSender = new BackChannelLogoutSender(provider, restClient);
    try {
      RegisteredClient client = clientWithBackChannelLogoutUri();
      OAuth2Authorization authorization = authorization(client);
      String sessionId = "session-id";
      String sid = BackChannelLogoutSender.hashSessionId(sessionId);
      when(clientRepository.findById("internal-portal")).thenReturn(client);
      when(authorizationService.findById("authorization-1")).thenReturn(authorization);
      when(sessionIndex.authorizationIds(sid)).thenReturn(Set.of("authorization-1"));

      successfulSender.dispatch(sessionId);

      verify(authorizationService).remove(authorization);
      verify(sessionIndex).remove(sid, "authorization-1");
      verify(sessionIndex).clear(sid);
    } finally {
      successfulSender.destroy();
    }
  }

  private static RegisteredClient client() {
    return RegisteredClient.withId("internal-portal")
        .clientId("portal")
        .clientSecret("{noop}secret")
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .redirectUri("https://id.example.com/login/oauth2/code/portal")
        .build();
  }

  private static RegisteredClient clientWithBackChannelLogoutUri() {
    return RegisteredClient.withId("internal-portal")
        .clientId("portal")
        .clientSecret("{noop}secret")
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .redirectUri("https://id.example.com/login/oauth2/code/portal")
        .clientSettings(
            ClientSettings.builder()
                .setting(
                    OidcProtocolConstants.ConfigurationSettingNames.Oidc.BACK_CHANNEL_LOGOUT_URI,
                    "https://id.example.com/logout/connect/back-channel/portal")
                .build())
        .build();
  }

  private static OAuth2Authorization authorization(RegisteredClient client) {
    return OAuth2Authorization.withRegisteredClient(client)
        .id("authorization-1")
        .principalName("alice")
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .build();
  }
}
