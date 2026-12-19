package cn.tolim.brainid.support.security.oidc;

import cn.tolim.brainid.support.util.JsonUtils;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.client.oidc.authentication.logout.OidcLogoutToken;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionInformation;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public class RedisOidcSessionRegistry implements OidcSessionRegistry {

  private static final String ENTRY_KEY_PREFIX = "entry:";

  private static final String SID_INDEX_PREFIX = "sid:";

  private static final String SUBJECT_INDEX_PREFIX = "subject:";

  private final StringRedisTemplate redisTemplate;

  private final String keyPrefix;

  private final Duration ttl;

  public RedisOidcSessionRegistry(
      StringRedisTemplate redisTemplate, String keyPrefix, Duration ttl) {
    Assert.notNull(redisTemplate, "The redisTemplate cannot be null");
    Assert.hasText(keyPrefix, "The keyPrefix cannot be empty");
    Assert.notNull(ttl, "The ttl cannot be null");
    Assert.isTrue(!ttl.isZero() && !ttl.isNegative(), "The ttl must be positive");
    this.redisTemplate = redisTemplate;
    this.keyPrefix = keyPrefix.endsWith(":") ? keyPrefix : keyPrefix + ":";
    this.ttl = ttl;
  }

  @Override
  public void saveSessionInformation(OidcSessionInformation info) {
    Assert.notNull(info, "The session information cannot be null");
    StoredSession stored = StoredSession.from(info);
    StoredSession previous = readStored(stored.sessionId());
    if (previous != null) {
      removeIndexes(previous);
    }
    redisTemplate
        .opsForValue()
        .set(entryKey(stored.sessionId()), JsonUtils.writeValueAsString(stored), ttl);
    addIndexes(stored);
  }

  @Override
  public @Nullable OidcSessionInformation removeSessionInformation(String clientSessionId) {
    if (!StringUtils.hasText(clientSessionId)) {
      return null;
    }
    StoredSession stored = readStored(clientSessionId);
    if (stored == null) {
      return null;
    }
    removeStored(stored);
    return stored.toSessionInformation();
  }

  @Override
  public Iterable<OidcSessionInformation> removeSessionInformation(OidcLogoutToken logoutToken) {
    if (logoutToken == null) {
      return List.of();
    }
    Set<String> candidateIds = candidateIds(logoutToken);
    if (candidateIds.isEmpty()) {
      return List.of();
    }
    String issuer = logoutToken.getIssuer() == null ? null : logoutToken.getIssuer().toString();
    List<String> audience = logoutToken.getAudience();
    String subject = logoutToken.getSubject();
    String providerSessionId = logoutToken.getSessionId();
    List<OidcSessionInformation> removed = new ArrayList<>();
    for (String candidateId : candidateIds) {
      StoredSession stored = readStored(candidateId);
      if (stored == null) {
        continue;
      }
      if (!matches(stored, issuer, audience, subject, providerSessionId)) {
        continue;
      }
      removeStored(stored);
      removed.add(stored.toSessionInformation());
    }
    return removed;
  }

  public List<OidcSessionInformation> removeByProviderSessionId(String providerSessionId) {
    if (!StringUtils.hasText(providerSessionId)) {
      return List.of();
    }
    Set<String> candidateIds = redisTemplate.opsForSet().members(sidIndexKey(providerSessionId));
    if (candidateIds == null || candidateIds.isEmpty()) {
      return List.of();
    }
    List<OidcSessionInformation> removed = new ArrayList<>();
    for (String candidateId : candidateIds) {
      StoredSession stored = readStored(candidateId);
      if (stored == null || !providerSessionId.equals(stored.providerSessionId())) {
        continue;
      }
      removeStored(stored);
      removed.add(stored.toSessionInformation());
    }
    return removed;
  }

  public boolean rekeySession(String previousSessionId, String currentSessionId) {
    if (!StringUtils.hasText(previousSessionId)
        || !StringUtils.hasText(currentSessionId)
        || previousSessionId.equals(currentSessionId)) {
      return false;
    }
    StoredSession stored = readStored(previousSessionId);
    if (stored == null) {
      return false;
    }
    if (readStored(currentSessionId) != null) {
      // Spring Security registers after fixation, so the current mapping is authoritative.
      removeStored(stored);
      return false;
    }
    removeStored(stored);
    saveSessionInformation(stored.toSessionInformation().withSessionId(currentSessionId));
    return true;
  }

  private Set<String> candidateIds(OidcLogoutToken logoutToken) {
    String providerSessionId = logoutToken.getSessionId();
    String key;
    if (StringUtils.hasText(providerSessionId)) {
      key = sidIndexKey(providerSessionId);
    } else if (StringUtils.hasText(logoutToken.getSubject())) {
      key = subjectIndexKey(logoutToken.getSubject());
    } else {
      return Set.of();
    }
    Set<String> members = redisTemplate.opsForSet().members(key);
    return members == null ? Set.of() : members;
  }

  private boolean matches(
      StoredSession stored,
      @Nullable String issuer,
      @Nullable List<String> audience,
      @Nullable String subject,
      @Nullable String providerSessionId) {
    if (issuer == null
        || !issuer.equals(stored.issuer())
        || audience == null
        || stored.audience() == null
        || Collections.disjoint(audience, stored.audience())) {
      return false;
    }
    if (StringUtils.hasText(providerSessionId)) {
      return providerSessionId.equals(stored.providerSessionId());
    }
    return subject != null && subject.equals(stored.subject());
  }

  private void addIndexes(StoredSession stored) {
    if (StringUtils.hasText(stored.providerSessionId())) {
      String key = sidIndexKey(stored.providerSessionId());
      redisTemplate.opsForSet().add(key, stored.sessionId());
      redisTemplate.expire(key, ttl);
    }
    if (StringUtils.hasText(stored.subject())) {
      String key = subjectIndexKey(stored.subject());
      redisTemplate.opsForSet().add(key, stored.sessionId());
      redisTemplate.expire(key, ttl);
    }
  }

  private void removeIndexes(StoredSession stored) {
    if (StringUtils.hasText(stored.providerSessionId())) {
      redisTemplate.opsForSet().remove(sidIndexKey(stored.providerSessionId()), stored.sessionId());
    }
    if (StringUtils.hasText(stored.subject())) {
      redisTemplate.opsForSet().remove(subjectIndexKey(stored.subject()), stored.sessionId());
    }
  }

  private void removeStored(StoredSession stored) {
    redisTemplate.delete(entryKey(stored.sessionId()));
    removeIndexes(stored);
  }

  private @Nullable StoredSession readStored(String clientSessionId) {
    String key = entryKey(clientSessionId);
    String value = redisTemplate.opsForValue().get(key);
    if (!StringUtils.hasText(value)) {
      return null;
    }
    try {
      return JsonUtils.readValue(value, StoredSession.class);
    } catch (RuntimeException exception) {
      redisTemplate.delete(key);
      return null;
    }
  }

  private String entryKey(String clientSessionId) {
    return keyPrefix + ENTRY_KEY_PREFIX + clientSessionId;
  }

  private String sidIndexKey(String providerSessionId) {
    return keyPrefix + SID_INDEX_PREFIX + providerSessionId;
  }

  private String subjectIndexKey(String subject) {
    return keyPrefix + SUBJECT_INDEX_PREFIX + subject;
  }

  private record StoredSession(
      String sessionId,
      Map<String, String> authorities,
      @Nullable String subject,
      @Nullable String issuer,
      @Nullable List<String> audience,
      @Nullable String providerSessionId) {

    private static StoredSession from(OidcSessionInformation info) {
      OidcUser user = info.getPrincipal();
      return new StoredSession(
          info.getSessionId(),
          new LinkedHashMap<>(info.getAuthorities()),
          user.getSubject(),
          user.getIssuer() == null ? null : user.getIssuer().toString(),
          user.getAudience(),
          user.getClaimAsString("sid"));
    }

    private OidcSessionInformation toSessionInformation() {
      Map<String, Object> claims = new LinkedHashMap<>();
      if (StringUtils.hasText(issuer)) {
        claims.put("iss", issuer);
      }
      claims.put("sub", StringUtils.hasText(subject) ? subject : sessionId);
      if (audience != null && !audience.isEmpty()) {
        claims.put("aud", audience);
      }
      if (StringUtils.hasText(providerSessionId)) {
        claims.put("sid", providerSessionId);
      }
      Instant issuedAt = Instant.now();
      OidcIdToken idToken =
          new OidcIdToken("persisted-oidc-session", issuedAt, issuedAt.plusSeconds(1), claims);
      OidcUser principal = new DefaultOidcUser(List.of(), idToken);
      return new OidcSessionInformation(
          sessionId, Objects.requireNonNullElse(authorities, Map.of()), principal);
    }
  }
}
