package cn.tolim.brainid.support.security.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.oauth2.client.oidc.authentication.logout.OidcLogoutToken;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionInformation;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

class RedisOidcSessionRegistryTest {

  private static final String ISSUER = "https://sso.example.com";

  private static final String PORTAL = "portal";

  private final Map<String, String> values = new HashMap<>();

  private final Map<String, Set<String>> sets = new HashMap<>();

  private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);

  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);

  private final SetOperations<String, String> setOperations = mock(SetOperations.class);

  private final RedisOidcSessionRegistry registry =
      new RedisOidcSessionRegistry(redisTemplate, "test:oidc", Duration.ofHours(1));

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(redisTemplate.opsForSet()).thenReturn(setOperations);
    when(valueOperations.get(anyString()))
        .thenAnswer(invocation -> values.get(invocation.getArgument(0, String.class)));
    doAnswer(
            invocation -> {
              values.put(invocation.getArgument(0), invocation.getArgument(1));
              return null;
            })
        .when(valueOperations)
        .set(anyString(), anyString(), any(Duration.class));
    when(setOperations.members(anyString()))
        .thenAnswer(
            invocation -> {
              Set<String> members = sets.get(invocation.getArgument(0, String.class));
              return members == null ? null : new HashSet<>(members);
            });
    when(setOperations.add(anyString(), any(String[].class)))
        .thenAnswer(
            invocation -> {
              Set<String> members =
                  sets.computeIfAbsent(invocation.getArgument(0), key -> new HashSet<>());
              Object[] arguments = invocation.getArguments();
              for (int index = 1; index < arguments.length; index++) {
                members.add((String) arguments[index]);
              }
              return (long) (arguments.length - 1);
            });
    when(setOperations.remove(anyString(), any(Object[].class)))
        .thenAnswer(
            invocation -> {
              Set<String> members = sets.get(invocation.getArgument(0, String.class));
              Object[] arguments = invocation.getArguments();
              long removed = 0;
              if (members != null) {
                for (int index = 1; index < arguments.length; index++) {
                  Object removal = arguments[index];
                  if (members.remove(removal)) {
                    removed++;
                  }
                }
              }
              return removed;
            });
    when(redisTemplate.delete(anyString()))
        .thenAnswer(invocation -> values.remove(invocation.getArgument(0, String.class)) != null);
    when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(true);
  }

  @Test
  void persistsAndRemovesSessionByClientSessionId() {
    OidcSessionInformation session = session("client-1", "provider-1", "alice");

    registry.saveSessionInformation(session);

    assertThat(values).containsKey("test:oidc:entry:client-1");
    assertThat(sets.get("test:oidc:sid:provider-1")).containsExactly("client-1");

    OidcSessionInformation restored = registry.removeSessionInformation("client-1");

    assertThat(restored).isNotNull();
    assertThat(restored.getSessionId()).isEqualTo("client-1");
    assertThat(restored.getAuthorities()).containsEntry("X-CSRF-TOKEN", "csrf-token");
    assertThat(restored.getPrincipal().getClaimAsString("sid")).isEqualTo("provider-1");
    assertThat(restored.getPrincipal().getSubject()).isEqualTo("alice");
    assertThat(restored.getPrincipal().getAudience()).containsExactly(PORTAL);
    assertThat(values).isEmpty();
  }

  @Test
  void removesOnlySessionsMatchingTheLogoutTokenSessionId() {
    registry.saveSessionInformation(session("client-1", "provider-1", "alice"));
    registry.saveSessionInformation(session("client-2", "provider-2", "bob"));

    List<OidcSessionInformation> removed =
        toList(registry.removeSessionInformation(logoutToken("provider-1", null)));

    assertThat(removed).extracting(OidcSessionInformation::getSessionId).containsExactly("client-1");
    assertThat(values).containsKey("test:oidc:entry:client-2");
  }

  @Test
  void rekeysTheMappingAfterSessionIdChanges() {
    registry.saveSessionInformation(session("client-old", "provider-1", "alice"));

    assertThat(registry.rekeySession("client-old", "client-new")).isTrue();

    assertThat(values)
        .doesNotContainKey("test:oidc:entry:client-old")
        .containsKey("test:oidc:entry:client-new");
    assertThat(sets.get("test:oidc:sid:provider-1")).containsExactly("client-new");
    OidcSessionInformation restored = registry.removeSessionInformation("client-new");
    assertThat(restored).isNotNull();
    assertThat(restored.getSessionId()).isEqualTo("client-new");
    assertThat(restored.getAuthorities()).containsEntry("X-CSRF-TOKEN", "csrf-token");
  }

  @Test
  void doesNotRekeyWhenThePreviousSessionMappingIsMissing() {
    assertThat(registry.rekeySession("missing", "client-new")).isFalse();
  }

  @Test
  void keepsTheCurrentMappingWhenTheCurrentSessionIsAlreadyRegistered() {
    registry.saveSessionInformation(session("client-old", "provider-old", "alice"));
    registry.saveSessionInformation(session("client-new", "provider-new", "alice"));

    assertThat(registry.rekeySession("client-old", "client-new")).isFalse();

    assertThat(values).doesNotContainKey("test:oidc:entry:client-old");
    assertThat(values).containsKey("test:oidc:entry:client-new");
    assertThat(sets.get("test:oidc:sid:provider-new")).containsExactly("client-new");
    assertThat(sets.get("test:oidc:sid:provider-old")).doesNotContain("client-old");
    OidcSessionInformation restored = registry.removeSessionInformation("client-new");
    assertThat(restored).isNotNull();
    assertThat(restored.getPrincipal().getClaimAsString("sid")).isEqualTo("provider-new");
  }

  @Test
  void matchesTheSubjectWhenTheLogoutTokenHasNoSessionId() {
    registry.saveSessionInformation(session("client-1", "provider-1", "alice"));
    registry.saveSessionInformation(session("client-2", "provider-2", "bob"));

    List<OidcSessionInformation> removed =
        toList(registry.removeSessionInformation(logoutToken(null, "alice")));

    assertThat(removed).extracting(OidcSessionInformation::getSessionId).containsExactly("client-1");
    assertThat(values).containsKey("test:oidc:entry:client-2");
  }

  @Test
  void ignoresLogoutTokensWithADifferentAudience() {
    registry.saveSessionInformation(session("client-1", "provider-1", "alice"));
    OidcLogoutToken token =
        OidcLogoutToken.withTokenValue("logout-token")
            .issuer(ISSUER)
            .jti("logout-id")
            .audience(List.of("mgt"))
            .subject("alice")
            .sessionId("provider-1")
            .build();

    assertThat(toList(registry.removeSessionInformation(token))).isEmpty();
    assertThat(values).containsKey("test:oidc:entry:client-1");
  }

  @Test
  void removesAllClientSessionsForTheProviderSessionId() {
    registry.saveSessionInformation(session("client-1", "provider-1", "alice"));
    registry.saveSessionInformation(session("client-2", "provider-1", "alice"));
    registry.saveSessionInformation(session("client-3", "provider-2", "bob"));

    List<OidcSessionInformation> removed =
        registry.removeByProviderSessionId("provider-1");

    assertThat(removed)
        .extracting(OidcSessionInformation::getSessionId)
        .containsExactlyInAnyOrder("client-1", "client-2");
    assertThat(values).containsOnlyKeys("test:oidc:entry:client-3");
  }

  private static OidcLogoutToken logoutToken(String sessionId, String subject) {
    var builder =
        OidcLogoutToken.withTokenValue("logout-token")
            .issuer(ISSUER)
            .jti("logout-id")
            .audience(List.of(PORTAL))
            .subject(subject);
    if (sessionId != null) {
      builder.sessionId(sessionId);
    }
    return builder.build();
  }

  private static OidcSessionInformation session(
      String clientSessionId, String providerSessionId, String subject) {
    Map<String, Object> claims = new HashMap<>();
    claims.put("iss", ISSUER);
    claims.put("aud", List.of(PORTAL));
    claims.put("sub", subject);
    claims.put("sid", providerSessionId);
    Instant issuedAt = Instant.now();
    OidcIdToken idToken =
        new OidcIdToken("id-token", issuedAt, issuedAt.plusSeconds(60), claims);
    return new OidcSessionInformation(
        clientSessionId,
        Map.of("X-CSRF-TOKEN", "csrf-token"),
        new DefaultOidcUser(List.of(), idToken));
  }

  private static List<OidcSessionInformation> toList(Iterable<OidcSessionInformation> sessions) {
    List<OidcSessionInformation> result = new ArrayList<>();
    sessions.forEach(result::add);
    return result;
  }
}
