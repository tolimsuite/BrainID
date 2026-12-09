package cn.tolim.brainid.protocol.jwt;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.JWT_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.protocol.jwt.jackson.JwtAuthorizationModule;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.time.Duration;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import lombok.Setter;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.util.Assert;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

public class RedisJwtAuthorizationService extends AbstractJwtAuthorizationService {
  private static final String CID_TO_AUTHORIZATIONS = "cid_to_authorizations:";
  private static final String UID_TO_AUTHORIZATIONS = "uid_to_authorizations:";
  private static final String ID_TO_AUTHORIZATION = "id_to_authorization:";
  private static final String ID_TO_CORRELATIONS = "id_to_correlations:";

  public RedisJwtAuthorizationService(
      RedisOperations<String, String> redisOperations,
      AutowireCapableBeanFactory beanFactory,
      ApplicationServiceLoader applicationServiceLoader) {
    super(applicationServiceLoader);
    Assert.notNull(redisOperations, "redisOperations mut not be null");
    this.redisOperations = redisOperations;
    ClassLoader classLoader = RedisJwtAuthorizationService.class.getClassLoader();
    objectMapper =
        JsonMapper.builder()
            .addModules(
                SecurityJacksonModules.getModules(
                    classLoader,
                    BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType(JwtAuthentication.class)))
            .addModule(new JwtAuthorizationModule())
            .build();
  }

  @Override
  public void save(JwtAuthentication token) {
    String authorizationId = token.getId();
    String uidToAuthorizationsKey = getIdTokenToAuthorization(authorizationId);
    String idToAuthorizationKey = getIdToAuthorizationKey(authorizationId);
    String idToCorrelationsKey = getIdToCorrelations(authorizationId);
    String cidToAuthorizationsKey = getCidToAuthorizations(token.getClientId());

    Duration timeToLive = Duration.between(token.getIssuedAt(), token.getExpiresAt());
    Set<String> correlationValues = new HashSet<>();

    correlationValues.add(cidToAuthorizationsKey);
    redisOperations.opsForSet().add(cidToAuthorizationsKey, authorizationId);
    redisOperations.expire(cidToAuthorizationsKey, timeToLive);

    correlationValues.add(idToAuthorizationKey);
    redisOperations.opsForValue().set(idToAuthorizationKey, write(token));
    redisOperations.expire(idToAuthorizationKey, timeToLive);

    correlationValues.add(uidToAuthorizationsKey);
    redisOperations.opsForValue().set(uidToAuthorizationsKey, token.getToken());
    redisOperations.expire(uidToAuthorizationsKey, timeToLive);

    correlationValues.add(idToCorrelationsKey);
    redisOperations.opsForSet().add(idToCorrelationsKey, correlationValues.toArray(String[]::new));
    redisOperations.expire(idToCorrelationsKey, timeToLive);
  }

  @Override
  public void remove(JwtAuthentication authorization) {
    String authorizationId = authorization.getId();
    String uidToAuthorizationsKey = getIdTokenToAuthorization(authorizationId);
    String idToAuthorizationKey = getIdToAuthorizationKey(authorizationId);
    String idToCorrelationsKey = getIdToCorrelations(authorizationId);
    String cidToAuthorizationsKey = getCidToAuthorizations(authorization.getClientId());
    redisOperations.delete(idToAuthorizationKey);
    redisOperations.delete(idToCorrelationsKey);
    redisOperations.delete(uidToAuthorizationsKey);
    redisOperations.opsForSet().remove(cidToAuthorizationsKey, authorization.getId());
  }

  @Override
  public JwtAuthentication findById(String id) {
    return Optional.ofNullable(redisOperations.opsForValue().get(getIdToAuthorizationKey(id)))
        .map(this::parse)
        .orElse(null);
  }

  @Override
  public JwtAuthentication findByToken(String token) {
    return Optional.ofNullable(redisOperations.opsForValue().get(getIdTokenToAuthorization(token)))
        .map(this::parse)
        .orElse(null);
  }

  private String getIdToCorrelations(String authorizationId) {
    return prefix + ID_TO_CORRELATIONS + authorizationId;
  }

  private String write(Object data) {
    try {
      return this.objectMapper.writeValueAsString(data);
    } catch (Exception ex) {
      throw new IllegalArgumentException(ex.getMessage(), ex);
    }
  }

  private JwtAuthentication parse(String data) {
    try {
      return this.objectMapper.readValue(data, new TypeReference<>() {});
    } catch (Exception ex) {
      throw new IllegalArgumentException(ex.getMessage(), ex);
    }
  }

  public String getCidToAuthorizations(String clientId) {
    return prefix + CID_TO_AUTHORIZATIONS + clientId;
  }

  private String getIdToAuthorizationKey(String authorizationId) {
    return prefix + ID_TO_AUTHORIZATION + authorizationId;
  }

  private String getIdTokenToAuthorization(String idToken) {
    return prefix + UID_TO_AUTHORIZATIONS + generateKey(idToken);
  }

  protected static String generateKey(String rawKey) {
    return CryptoFacade.sha256Hex(rawKey);
  }

  private final RedisOperations<String, String> redisOperations;

  @Setter private String prefix = JWT_PROTOCOL_CACHE_PREFIX;

  @Setter private ObjectMapper objectMapper;
}
