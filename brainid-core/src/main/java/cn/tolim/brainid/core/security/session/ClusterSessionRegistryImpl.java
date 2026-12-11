package cn.tolim.brainid.core.security.session;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import lombok.Getter;
import org.apache.commons.collections4.CollectionUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.MapSession;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.session.security.SpringSessionBackedSessionRegistry;
import org.springframework.util.Assert;

@SuppressWarnings("unchecked")
public class ClusterSessionRegistryImpl<T extends org.springframework.session.Session>
    extends SpringSessionBackedSessionRegistry<T> {

  @Override
  public void removeSessionInformation(String sessionId) {
    sessionRepository.deleteById(sessionId);
  }

  @Override
  public List<Object> getAllPrincipals() {
    if (sessionRepository instanceof RedisIndexedSessionRepository) {

      Set<String> names = getAllPrincipalNames();

      List<String> sessionIds = new ArrayList<>();

      for (String s : names) {
        sessionIds.addAll(getSessionIds(s));
      }

      List<Session> sessions = getSessionList(sessionIds);
      return new ArrayList<>(sessions);
    }
    return super.getAllPrincipals();
  }

  @NonNull
  public List<Session> getSessionList(List<String> sessionIds) {
    List<Session> list = new ArrayList<>();
    Map<String, MapSession> sessions;
    sessions = getSessions(sessionIds);
    for (MapSession session : sessions.values()) {

      if (Objects.isNull(session) || session.isExpired()) {
        continue;
      }
      try {

        SecurityContext securityContext = session.getAttribute(SPRING_SECURITY_CONTEXT);

        Authentication authentication = securityContext.getAuthentication();
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserDetails userDetails) {
          Session sessionDetails = getSession(session, userDetails, authentication);
          list.add(sessionDetails);
        }
      } catch (NullPointerException ignored) {
      }
    }

    return list;
  }

  @NonNull
  private static Session getSession(
      MapSession session, UserDetails userDetails, Authentication authentication) {
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    Session sessionDetails = new Session(userDetails.getId(), userDetails.getUsername());

    Instant instant = session.getLastAccessedTime();
    ZoneId zoneId = ZoneId.systemDefault();

    LocalDateTime lastRequestTime = instant.atZone(zoneId).toLocalDateTime();
    sessionDetails.setLastRequestTime(lastRequestTime);

    sessionDetails.setAuthenticationTime(details.getAuthenticationTime());

    sessionDetails.setAuthenticationProvider(details.getAuthenticationProvider().getType());

    sessionDetails.setUserType(userDetails.getUserType());

    sessionDetails.setGeoLocation(details.getGeoLocation());

    sessionDetails.setUserAgent(details.getUserAgent());

    sessionDetails.setSessionId(session.getId());
    return sessionDetails;
  }

  public List<Object> getSessionList(String username) {
    Assert.notNull(username, Messages.get("error.core.session.username_required"));

    Boolean hasKey = sessionRedisOperations().hasKey(getPrincipalKey(username));
    if (Boolean.FALSE.equals(hasKey)) {
      return new ArrayList<>();
    }
    return new ArrayList<>(getSessionList(getSessionIds(username).stream().toList()));
  }

  private Map<String, MapSession> getSessions(List<String> sessionIds) {
    Map<String, MapSession> result = new HashMap<>(16);
    List<Object> pipelineResult =
        sessionRedisOperations()
            .executePipelined(
                (RedisCallback<Object>)
                    connection -> {
                      connection.openPipeline();
                      for (Object sessionId : sessionIds) {
                        String key = getSessionKeyPrefix() + sessionId;
                        connection.hashCommands().hGetAll(key.getBytes());
                      }
                      return null;
                    });
    for (int i = 0; i < pipelineResult.size(); i++) {
      Object obj = pipelineResult.get(i);
      String id = sessionIds.get(i);
      if (obj instanceof Map && ((Map<Object, Object>) obj).size() > 0) {
        MapSession session = loadSession(id, (Map<Object, Object>) obj);
        result.put(session.getId(), session);
      }
    }
    return result;
  }

  private MapSession loadSession(String id, Map<Object, Object> objects) {
    MapSession loaded = new MapSession(id);
    for (Map.Entry<Object, Object> entry : objects.entrySet()) {
      String key = (String) entry.getKey();
      if (CREATION_TIME_KEY.equals(key)) {
        loaded.setCreationTime(Instant.ofEpochMilli((long) entry.getValue()));
      } else if (MAX_INACTIVE_INTERVAL_KEY.equals(key)) {
        loaded.setMaxInactiveInterval(Duration.ofSeconds((int) entry.getValue()));
      } else if (LAST_ACCESSED_TIME_KEY.equals(key)) {
        loaded.setLastAccessedTime(Instant.ofEpochMilli((long) entry.getValue()));
      } else if (key.startsWith(ATTRIBUTE_PREFIX)) {
        loaded.setAttribute(key.substring(ATTRIBUTE_PREFIX.length()), entry.getValue());
      }
    }
    return loaded;
  }

  String getPrincipalKey(String principalName) {
    return getPrincipalKeyPrefix() + principalName;
  }

  String getPrincipalKeyPrefix() {
    return getNamespace()
        + COLON
        + "index"
        + COLON
        + FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME
        + COLON;
  }

  String getSessionKeyPrefix() {
    return getNamespace() + COLON + "sessions:";
  }

  Set<String> getAllPrincipalNames() {
    Set<String> keys = new HashSet<>();
    ((RedisIndexedSessionRepository) sessionRepository)
        .getSessionRedisOperations()
        .execute(
            (RedisCallback<Object>)
                connection -> {
                  Cursor<byte[]> cursor =
                      connection
                          .keyCommands()
                          .scan(
                              ScanOptions.scanOptions()
                                  .match(getPrincipalKey("*"))
                                  .count(1000)
                                  .build());
                  while (cursor.hasNext()) {
                    String key = new String(cursor.next()).replaceAll(getPrincipalKeyPrefix(), "");
                    keys.add(key);
                  }
                  return keys;
                });
    return keys;
  }

  Set<String> getSessionIds(String indexValue) {
    String principalKey = getPrincipalKey(indexValue);
    Set<Object> members = sessionRedisOperations().boundSetOps(principalKey).members();
    if (CollectionUtils.isNotEmpty(members)) {
      return members.stream().map(Object::toString).collect(Collectors.toSet());
    }
    return new HashSet<>();
  }

  private RedisOperations<String, Object> sessionRedisOperations() {
    return ((RedisIndexedSessionRepository) sessionRepository).getSessionRedisOperations();
  }

  static final String CREATION_TIME_KEY = "creationTime";

  static final String LAST_ACCESSED_TIME_KEY = "lastAccessedTime";

  static final String MAX_INACTIVE_INTERVAL_KEY = "maxInactiveInterval";

  static final String ATTRIBUTE_PREFIX = "sessionAttr:";

  private static final String SPRING_SECURITY_CONTEXT = "SPRING_SECURITY_CONTEXT";

  @Getter private final String namespace;

  private final FindByIndexNameSessionRepository<?> sessionRepository;

  public ClusterSessionRegistryImpl(
      FindByIndexNameSessionRepository<T> sessionRepository, String namespace) {
    super(sessionRepository);
    this.sessionRepository = sessionRepository;
    this.namespace = namespace;
  }
}
