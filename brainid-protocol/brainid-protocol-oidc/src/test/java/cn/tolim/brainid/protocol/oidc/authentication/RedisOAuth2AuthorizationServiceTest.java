package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;

@SuppressWarnings("unchecked")
class RedisOAuth2AuthorizationServiceTest {

  private static final String CLIENT_ID = "registered-client-id";

  private static final String AUTHORIZATION_ID = "authorization-id";

  private static final String STATE = "state-value";

  private static final String CODE = "code-value";

  private static final String ACCESS_TOKEN = "access-token";

  private static final String OLD_REFRESH_TOKEN = "old-refresh-token";

  private static final String NEW_REFRESH_TOKEN = "new-refresh-token";

  private static final String ID_TO_AUTHORIZATION =
      OIDC_PROTOCOL_CACHE_PREFIX + "id_to_authorization:" + AUTHORIZATION_ID;

  private final RedisOperations<String, String> redisOperations = mock(RedisOperations.class);

  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);

  private final SetOperations<String, String> setOperations = mock(SetOperations.class);

  private final RegisteredClientRepository clientRepository = mock(RegisteredClientRepository.class);

  private final RedisOAuth2AuthorizationService service =
      new RedisOAuth2AuthorizationService(redisOperations, clientRepository);

  private final OAuth2Authorization authorization = createAuthorization();

  @BeforeEach
  void setUp() {
    when(redisOperations.opsForValue()).thenReturn(valueOperations);
    when(redisOperations.opsForSet()).thenReturn(setOperations);
    when(clientRepository.findById(CLIENT_ID)).thenReturn(registeredClient());
  }

  @Test
  void saveRoundTripsThroughFindById() {
    String payload = saveAndCapturePayload();

    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload);
    OAuth2Authorization restored = service.findById(AUTHORIZATION_ID);

    assertThat(restored).isNotNull();
    assertThat(restored.getId()).isEqualTo(AUTHORIZATION_ID);
    assertThat(restored.getRegisteredClientId()).isEqualTo(CLIENT_ID);
    assertThat(restored.getPrincipalName()).isEqualTo("alice");
    assertThat((Object) restored.getAttribute(OAuth2ParameterNames.STATE)).isEqualTo(STATE);
    assertThat(restored.getToken(OAuth2AuthorizationCode.class).getToken().getTokenValue())
        .isEqualTo(CODE);
    assertThat(restored.getAccessToken().getToken().getTokenValue()).isEqualTo(ACCESS_TOKEN);
  }

  @Test
  void saveBackfillsPasswordFactorForLegacyAuthorization() {
    LocalDateTime authenticationTime = LocalDateTime.of(2026, 1, 1, 8, 0);
    OAuth2Authorization legacyAuthorization = legacyAuthorization(authenticationTime);

    service.save(legacyAuthorization);

    ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
    verify(valueOperations)
        .set(eq(ID_TO_AUTHORIZATION), payload.capture(), anyLong(), eq(TimeUnit.SECONDS));
    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload.getValue());
    OAuth2Authorization restored = service.findById(AUTHORIZATION_ID);
    assertPasswordFactorBackfilled(restored, authenticationTime);
  }

  @Test
  void findByIdBackfillsPasswordFactorForStoredLegacyAuthorization() throws Exception {
    LocalDateTime authenticationTime = LocalDateTime.of(2026, 1, 1, 8, 0);
    OAuth2Authorization legacyAuthorization = legacyAuthorization(authenticationTime);
    String payload =
        OidcProtocolJacksonModule.authorizationMapper(getClass().getClassLoader())
            .writeValueAsString(legacyAuthorization);
    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload);

    OAuth2Authorization restored = service.findById(AUTHORIZATION_ID);

    assertPasswordFactorBackfilled(restored, authenticationTime);
  }

  private OAuth2Authorization legacyAuthorization(LocalDateTime authenticationTime) {
    UserDetails principal =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
    authentication.setDetails(
        new WebAuthenticationDetails(
            "127.0.0.1",
            "session-id",
            null,
            null,
            AuthenticationProvider.USERNAME_PASSWORD,
            authenticationTime));
    return OAuth2Authorization.from(authorization)
        .attribute(Principal.class.getName(), authentication)
        .build();
  }

  private static void assertPasswordFactorBackfilled(
      OAuth2Authorization restored, LocalDateTime authenticationTime) {
    Authentication restoredAuthentication = restored.getAttribute(Principal.class.getName());
    assertThat(restoredAuthentication.getAuthorities())
        .filteredOn(FactorGrantedAuthority.class::isInstance)
        .singleElement()
        .satisfies(
            authority -> {
              FactorGrantedAuthority factorAuthority = (FactorGrantedAuthority) authority;
              assertThat(factorAuthority.getAuthority())
                  .isEqualTo(FactorGrantedAuthority.PASSWORD_AUTHORITY);
              assertThat(factorAuthority.getIssuedAt())
                  .isEqualTo(authenticationTime.atZone(ZoneId.systemDefault()).toInstant());
            });
  }

  @Test
  void saveStoresCorrelationKeys() {
    service.save(authorization);

    verify(valueOperations)
        .set(eq(stateKey()), eq(AUTHORIZATION_ID), anyLong(), eq(TimeUnit.SECONDS));
    verify(valueOperations)
        .set(eq(codeKey()), eq(AUTHORIZATION_ID), anyLong(), eq(TimeUnit.SECONDS));
    verify(valueOperations)
        .set(
            eq(OIDC_PROTOCOL_CACHE_PREFIX + "access_to_authorization:" + sha(ACCESS_TOKEN)),
            eq(AUTHORIZATION_ID),
            anyLong(),
            eq(TimeUnit.SECONDS));
    verify(setOperations)
        .add(
            eq(OIDC_PROTOCOL_CACHE_PREFIX + "id_to_correlations:" + AUTHORIZATION_ID),
            any(String[].class));
  }

  @Test
  void retainsIdTokenLogoutHintForTheBrowserSessionLifetime() {
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    OidcIdToken idToken =
        new OidcIdToken(
            "id-token", issuedAt, issuedAt.plusSeconds(300), Map.of("sub", "alice"));
    OAuth2Authorization withIdToken =
        OAuth2Authorization.from(authorization).token(idToken).build();

    service.save(withIdToken);

    ArgumentCaptor<Long> idTokenTtl = ArgumentCaptor.forClass(Long.class);
    verify(valueOperations)
        .set(
            eq(OIDC_PROTOCOL_CACHE_PREFIX + "uid_to_authorizations:" + sha("id-token")),
            eq(AUTHORIZATION_ID),
            idTokenTtl.capture(),
            eq(TimeUnit.SECONDS));
    assertThat(idTokenTtl.getValue()).isEqualTo(Duration.ofDays(7).toSeconds());

    ArgumentCaptor<Long> authorizationTtl = ArgumentCaptor.forClass(Long.class);
    verify(valueOperations)
        .set(
            eq(ID_TO_AUTHORIZATION),
            any(String.class),
            authorizationTtl.capture(),
            eq(TimeUnit.SECONDS));
    assertThat(authorizationTtl.getValue()).isEqualTo(Duration.ofDays(7).toSeconds());
  }

  @Test
  void findsAuthorizationByState() {
    String payload = saveAndCapturePayload();
    when(valueOperations.get(stateKey())).thenReturn(AUTHORIZATION_ID);
    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload);

    OAuth2Authorization found =
        service.findByToken(STATE, new OAuth2TokenType(OAuth2ParameterNames.STATE));

    assertThat(found).isNotNull();
    assertThat(found.getId()).isEqualTo(AUTHORIZATION_ID);
  }

  @Test
  void findsAuthorizationByCode() {
    String payload = saveAndCapturePayload();
    when(valueOperations.get(codeKey())).thenReturn(AUTHORIZATION_ID);
    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload);

    OAuth2Authorization found =
        service.findByToken(CODE, new OAuth2TokenType(OAuth2ParameterNames.CODE));

    assertThat(found).isNotNull();
    assertThat(found.getId()).isEqualTo(AUTHORIZATION_ID);
  }

  @Test
  void findsAuthorizationByAccessToken() {
    String payload = saveAndCapturePayload();
    when(valueOperations.get(
            OIDC_PROTOCOL_CACHE_PREFIX + "access_to_authorization:" + sha(ACCESS_TOKEN)))
        .thenReturn(AUTHORIZATION_ID);
    when(valueOperations.get(ID_TO_AUTHORIZATION)).thenReturn(payload);

    OAuth2Authorization found = service.findByToken(ACCESS_TOKEN, OAuth2TokenType.ACCESS_TOKEN);

    assertThat(found).isNotNull();
    assertThat(found.getId()).isEqualTo(AUTHORIZATION_ID);
  }

  @Test
  void removeDeletesAuthorizationStateAndCorrelations() {
    when(setOperations.members(
            OIDC_PROTOCOL_CACHE_PREFIX + "id_to_correlations:" + AUTHORIZATION_ID))
        .thenReturn(Set.of(stateKey(), codeKey()));

    service.remove(authorization);

    ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
    verify(redisOperations).delete(keys.capture());
    assertThat(keys.getValue())
        .contains(
            ID_TO_AUTHORIZATION,
            OIDC_PROTOCOL_CACHE_PREFIX + "id_to_correlations:" + AUTHORIZATION_ID,
            stateKey(),
            codeKey());
    verify(setOperations)
        .remove(
            eq(OIDC_PROTOCOL_CACHE_PREFIX + "cid_to_authorizations:" + CLIENT_ID),
            eq(AUTHORIZATION_ID));
  }

  @Test
  void saveRemovesRefreshTokenCorrelationFromPreviousRotation() {
    String correlationsKey =
        OIDC_PROTOCOL_CACHE_PREFIX + "id_to_correlations:" + AUTHORIZATION_ID;
    String oldRefreshTokenKey =
        OIDC_PROTOCOL_CACHE_PREFIX + "refresh_to_authorization:" + sha(OLD_REFRESH_TOKEN);
    String newRefreshTokenKey =
        OIDC_PROTOCOL_CACHE_PREFIX + "refresh_to_authorization:" + sha(NEW_REFRESH_TOKEN);
    when(setOperations.members(correlationsKey))
        .thenReturn(Set.of(stateKey(), codeKey(), oldRefreshTokenKey));

    service.save(createAuthorization(NEW_REFRESH_TOKEN));

    ArgumentCaptor<Object[]> removedCorrelations = ArgumentCaptor.forClass(Object[].class);
    verify(setOperations).remove(eq(correlationsKey), removedCorrelations.capture());
    assertThat(removedCorrelations.getValue()).containsExactly(oldRefreshTokenKey);

    ArgumentCaptor<Collection<String>> deletedKeys = ArgumentCaptor.forClass(Collection.class);
    verify(redisOperations).delete(deletedKeys.capture());
    assertThat(deletedKeys.getValue()).containsExactly(oldRefreshTokenKey);
    verify(valueOperations)
        .set(eq(newRefreshTokenKey), eq(AUTHORIZATION_ID), anyLong(), eq(TimeUnit.SECONDS));
  }

  private String saveAndCapturePayload() {
    service.save(authorization);
    ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
    verify(valueOperations)
        .set(eq(ID_TO_AUTHORIZATION), payload.capture(), anyLong(), eq(TimeUnit.SECONDS));
    return payload.getValue();
  }

  private static String stateKey() {
    return OIDC_PROTOCOL_CACHE_PREFIX + "state_to_authorization:" + sha(STATE);
  }

  private static String codeKey() {
    return OIDC_PROTOCOL_CACHE_PREFIX + "code_to_authorization:" + sha(CODE);
  }

  private static String sha(String value) {
    return CryptoFacade.sha256Hex(value);
  }

  private static RegisteredClient registeredClient() {
    return RegisteredClient.withId(CLIENT_ID)
        .clientId("client-id")
        .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .redirectUri("https://app.example.com/callback")
        .scope("openid")
        .tokenSettings(TokenSettings.builder().build())
        .build();
  }

  private static OAuth2Authorization createAuthorization() {
    return createAuthorization(null);
  }

  private static OAuth2Authorization createAuthorization(String refreshToken) {
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    OAuth2Authorization.Builder authorization =
        OAuth2Authorization.withRegisteredClient(registeredClient())
        .id(AUTHORIZATION_ID)
        .principalName("alice")
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .authorizedScopes(Set.of("openid"))
        .token(new OAuth2AuthorizationCode(CODE, issuedAt, issuedAt.plusSeconds(300)))
        .accessToken(
            new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                ACCESS_TOKEN,
                issuedAt,
                issuedAt.plusSeconds(300),
                Set.of("openid")))
        .attribute(OAuth2ParameterNames.STATE, STATE);
    if (refreshToken != null) {
      authorization.refreshToken(
          new OAuth2RefreshToken(refreshToken, issuedAt, issuedAt.plusSeconds(3600)));
    }
    return authorization.build();
  }
}
