package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.ID_TOKEN;
import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lombok.Setter;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@SuppressWarnings({"AlibabaServiceOrDaoClassShouldEndWithImpl", "AlibabaClassNamingShouldBeCamel"})
public class RedisOAuth2AuthorizationService implements OAuth2AuthorizationService {

  private static final String ID_TO_AUTHORIZATION = "id_to_authorization:";

  private static final String STATE_TO_AUTHORIZATION = "state_to_authorization:";

  private static final String CODE_TO_AUTHORIZATION = "code_to_authorization:";

  private static final String ACCESS_TO_AUTHORIZATION = "access_to_authorization:";

  private static final String REFRESH_TO_AUTHORIZATION = "refresh_to_authorization:";

  private static final String ID_TO_CORRELATIONS = "id_to_correlations:";

  private static final String UID_TO_AUTHORIZATIONS = "uid_to_authorizations:";

  private static final String CID_TO_AUTHORIZATIONS = "cid_to_authorizations:";

  private final RedisOperations<String, String> redisOperations;

  private final RegisteredClientRepository clientRepository;

  @Setter private ObjectMapper objectMapper;

  @Setter private String prefix = OIDC_PROTOCOL_CACHE_PREFIX;

  public RedisOAuth2AuthorizationService(
      RedisOperations<String, String> redisOperations,
      RegisteredClientRepository clientRepository) {
    Assert.notNull(redisOperations, "redisOperations mut not be null");
    this.redisOperations = redisOperations;
    this.clientRepository = clientRepository;

    ClassLoader classLoader = RedisOAuth2AuthorizationService.class.getClassLoader();
    objectMapper =
        JsonMapper.builder()
            .addModules(
                SecurityJacksonModules.getModules(
                    classLoader,
                    BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType(OAuth2Authorization.class)
                        .allowIfSubType(org.springframework.security.oauth2.core.OAuth2Token.class)
                        .allowIfSubType(
                            org.springframework.security.oauth2.core.AuthorizationGrantType.class)
                        .allowIfSubType(
                            org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType
                                .class)))
            .addModules(OidcProtocolJacksonModule.getModules())
            .build();
  }

  @Override
  public void save(OAuth2Authorization authorization) {
    final String clientId = authorization.getRegisteredClientId();
    RegisteredClient registeredClient = clientRepository.findById(clientId);
    Assert.notNull(registeredClient, "Registered client must not be null");

    Duration codeTtl = registeredClient.getTokenSettings().getAuthorizationCodeTimeToLive();
    Duration accessTokenTtl = registeredClient.getTokenSettings().getAccessTokenTimeToLive();
    Duration refreshTokenTtl = registeredClient.getTokenSettings().getRefreshTokenTimeToLive();

    Duration idTokenTtl = Duration.of(30, ChronoUnit.MINUTES);
    Duration max =
        authorization.getRefreshToken() == null
            ? accessTokenTtl
            : Collections.max(Arrays.asList(accessTokenTtl, refreshTokenTtl));

    final String authorizationId = authorization.getId();
    final String idToAuthorizationKey = getIdToAuthorizationKey(authorizationId);
    final String cidToAuthorizationsKey = getCidToAuthorizations(clientId);

    redisOperations
        .opsForValue()
        .set(idToAuthorizationKey, write(authorization), max.getSeconds(), TimeUnit.SECONDS);

    redisOperations.opsForSet().add(cidToAuthorizationsKey, authorizationId);
    redisOperations.expire(cidToAuthorizationsKey, max);

    Set<String> correlationValues = new HashSet<>();

    Optional.ofNullable(authorization.getAttribute(OAuth2ParameterNames.STATE))
        .ifPresent(token -> {
          final String stateToAuthorizationKey = getStateToAuthorization((String) token);
          redisOperations
              .opsForValue()
              .set(
                  stateToAuthorizationKey, authorizationId, codeTtl.getSeconds(), TimeUnit.SECONDS);
          correlationValues.add(stateToAuthorizationKey);
        });

    Optional.ofNullable(authorization.getToken(OAuth2AuthorizationCode.class))
        .ifPresent(token -> {
          final String codeToAuthorizationKey =
              getCodeToAuthorization(token.getToken().getTokenValue());
          redisOperations
              .opsForValue()
              .set(codeToAuthorizationKey, authorizationId, codeTtl.getSeconds(), TimeUnit.SECONDS);
          correlationValues.add(codeToAuthorizationKey);
        });

    Optional.ofNullable(authorization.getAccessToken())
        .ifPresent(token -> {
          final String accessToAuthorization =
              getAccessTokenToAuthorization(token.getToken().getTokenValue());
          redisOperations
              .opsForValue()
              .set(
                  accessToAuthorization,
                  authorizationId,
                  accessTokenTtl.getSeconds(),
                  TimeUnit.SECONDS);
          correlationValues.add(accessToAuthorization);
        });

    Optional.ofNullable(authorization.getRefreshToken())
        .ifPresent(token -> {
          final String refreshToAuthorization =
              getRefreshTokenToAuthorization(token.getToken().getTokenValue());
          redisOperations
              .opsForValue()
              .set(
                  refreshToAuthorization,
                  authorizationId,
                  refreshTokenTtl.getSeconds(),
                  TimeUnit.SECONDS);
          correlationValues.add(refreshToAuthorization);
        });

    Optional.ofNullable(
            authorization.getToken(org.springframework.security.oauth2.core.oidc.OidcIdToken.class))
        .ifPresent(token -> {
          final String idTokenToAuthorization =
              getIdTokenToAuthorization(token.getToken().getTokenValue());
          redisOperations
              .opsForValue()
              .set(
                  idTokenToAuthorization,
                  authorizationId,
                  idTokenTtl.getSeconds(),
                  TimeUnit.SECONDS);
          correlationValues.add(idTokenToAuthorization);
        });
    if (!CollectionUtils.isEmpty(correlationValues)) {
      redisOperations
          .opsForSet()
          .add(getIdToCorrelations(authorizationId), correlationValues.toArray(String[]::new));
      redisOperations.expire(getIdToCorrelations(authorizationId), max);
    }
  }

  @Override
  public void remove(OAuth2Authorization authorization) {
    List<String> keysToRemove = new ArrayList<>();
    keysToRemove.add(getIdToAuthorizationKey(authorization.getId()));
    keysToRemove.add(getIdToCorrelations(authorization.getId()));
    Optional.ofNullable(
            redisOperations.opsForSet().members(getIdToCorrelations(authorization.getId())))
        .ifPresent(keysToRemove::addAll);
    redisOperations.delete(keysToRemove);

    final String clientId = authorization.getRegisteredClientId();
    redisOperations.opsForSet().remove(getCidToAuthorizations(clientId), authorization.getId());
  }

  @Override
  public OAuth2Authorization findById(String id) {
    return Optional.ofNullable(redisOperations.opsForValue().get(getIdToAuthorizationKey(id)))
        .map(this::parse)
        .orElse(null);
  }

  @Override
  public OAuth2Authorization findByToken(String token, OAuth2TokenType tokenType) {
    Assert.hasText(token, "token cannot be empty");
    if (tokenType == null) {
      return Optional.ofNullable(redisOperations.opsForValue().get(getStateToAuthorization(token)))
          .or(() ->
              Optional.ofNullable(redisOperations.opsForValue().get(getCodeToAuthorization(token))))
          .or(() ->
              Optional.ofNullable(
                  redisOperations.opsForValue().get(getAccessTokenToAuthorization(token))))
          .or(() ->
              Optional.ofNullable(
                  redisOperations.opsForValue().get(getRefreshTokenToAuthorization(token))))
          .map(this::findById)
          .orElse(null);
    } else if (OAuth2ParameterNames.STATE.equals(tokenType.getValue())) {
      return Optional.ofNullable(redisOperations.opsForValue().get(getStateToAuthorization(token)))
          .map(this::findById)
          .orElse(null);
    } else if (OAuth2ParameterNames.CODE.equals(tokenType.getValue())) {
      return Optional.ofNullable(redisOperations.opsForValue().get(getCodeToAuthorization(token)))
          .map(this::findById)
          .orElse(null);
    } else if (OAuth2TokenType.ACCESS_TOKEN.equals(tokenType)) {
      return Optional.ofNullable(
              redisOperations.opsForValue().get(getAccessTokenToAuthorization(token)))
          .map(this::findById)
          .orElse(null);
    } else if (OAuth2TokenType.REFRESH_TOKEN.equals(tokenType)) {
      return Optional.ofNullable(
              redisOperations.opsForValue().get(getRefreshTokenToAuthorization(token)))
          .map(this::findById)
          .orElse(null);
    } else if (ID_TOKEN.equals(tokenType)) {
      return Optional.ofNullable(
              redisOperations.opsForValue().get(getIdTokenToAuthorization(token)))
          .map(this::findById)
          .orElse(null);
    }
    return null;
  }

  private String getIdToAuthorizationKey(String authorizationId) {
    return prefix + ID_TO_AUTHORIZATION + authorizationId;
  }

  private String getStateToAuthorization(String state) {
    return prefix + STATE_TO_AUTHORIZATION + generateKey(state);
  }

  private String getCodeToAuthorization(String code) {
    return prefix + CODE_TO_AUTHORIZATION + generateKey(code);
  }

  private String getAccessTokenToAuthorization(String accessToken) {
    return prefix + ACCESS_TO_AUTHORIZATION + generateKey(accessToken);
  }

  private String getRefreshTokenToAuthorization(String refreshToken) {
    return prefix + REFRESH_TO_AUTHORIZATION + generateKey(refreshToken);
  }

  private String getIdTokenToAuthorization(String refreshToken) {
    return prefix + UID_TO_AUTHORIZATIONS + generateKey(refreshToken);
  }

  private String getIdToCorrelations(String authorizationId) {
    return prefix + ID_TO_CORRELATIONS + authorizationId;
  }

  public String getCidToAuthorizations(String clientId) {
    return prefix + CID_TO_AUTHORIZATIONS + clientId;
  }

  protected static String generateKey(String rawKey) {
    return CryptoFacade.sha256Hex(rawKey);
  }

  private String write(Object data) {
    try {
      return this.objectMapper.writeValueAsString(data);
    } catch (Exception ex) {
      throw new IllegalArgumentException(ex.getMessage(), ex);
    }
  }

  private OAuth2Authorization parse(String data) {
    try {
      return this.objectMapper.readValue(data, new TypeReference<>() {});
    } catch (Exception ex) {
      throw new IllegalArgumentException(ex.getMessage(), ex);
    }
  }
}
