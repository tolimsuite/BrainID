package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.ID_TOKEN;
import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lombok.Setter;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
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

  /** RP-initiated logout may use an expired ID Token hint for the browser session's lifetime. */
  private static final Duration ID_TOKEN_HINT_TTL = Duration.ofDays(7);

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

    objectMapper =
        OidcProtocolJacksonModule.authorizationMapper(
            RedisOAuth2AuthorizationService.class.getClassLoader());
  }

  @Override
  public void save(OAuth2Authorization authorization) {
    authorization = withAuthenticationFactor(authorization);
    final String clientId = authorization.getRegisteredClientId();
    RegisteredClient registeredClient = clientRepository.findById(clientId);
    Assert.notNull(registeredClient, "Registered client must not be null");

    Duration codeTtl = registeredClient.getTokenSettings().getAuthorizationCodeTimeToLive();
    Duration accessTokenTtl = registeredClient.getTokenSettings().getAccessTokenTimeToLive();
    Duration refreshTokenTtl = registeredClient.getTokenSettings().getRefreshTokenTimeToLive();

    Duration idTokenTtl = ID_TOKEN_HINT_TTL;
    Duration max =
        authorization.getRefreshToken() == null
            ? Collections.max(Arrays.asList(accessTokenTtl, idTokenTtl))
            : Collections.max(Arrays.asList(accessTokenTtl, refreshTokenTtl, idTokenTtl));

    final String authorizationId = authorization.getId();
    final String idToAuthorizationKey = getIdToAuthorizationKey(authorizationId);
    final String cidToAuthorizationsKey = getCidToAuthorizations(clientId);
    final String idToCorrelationsKey = getIdToCorrelations(authorizationId);
    final Set<String> previousCorrelations =
        Optional.ofNullable(redisOperations.opsForSet().members(idToCorrelationsKey))
            .orElseGet(Set::of);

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
          .add(idToCorrelationsKey, correlationValues.toArray(String[]::new));
      redisOperations.expire(idToCorrelationsKey, max);
    }

    Set<String> staleCorrelations = new HashSet<>(previousCorrelations);
    staleCorrelations.removeAll(correlationValues);
    if (!staleCorrelations.isEmpty()) {
      redisOperations
          .opsForSet()
          .remove(idToCorrelationsKey, staleCorrelations.toArray());
      redisOperations.delete(staleCorrelations);
    }
    if (correlationValues.isEmpty()) {
      redisOperations.delete(idToCorrelationsKey);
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
        .map(RedisOAuth2AuthorizationService::withAuthenticationFactor)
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

  private static OAuth2Authorization withAuthenticationFactor(OAuth2Authorization authorization) {
    Authentication authentication = authorization.getAttribute(Principal.class.getName());
    if (!(authentication instanceof UsernamePasswordAuthenticationToken token)
        || !token.isAuthenticated()
        || token.getAuthorities().stream().anyMatch(FactorGrantedAuthority.class::isInstance)) {
      return authorization;
    }
    List<GrantedAuthority> authorities = new ArrayList<>(token.getAuthorities());
    authorities.add(factorGrantedAuthority(token.getDetails()));
    UsernamePasswordAuthenticationToken enriched =
        UsernamePasswordAuthenticationToken.authenticated(
            token.getPrincipal(), token.getCredentials(), authorities);
    enriched.setDetails(token.getDetails());
    return OAuth2Authorization.from(authorization)
        .attribute(Principal.class.getName(), enriched)
        .build();
  }

  private static FactorGrantedAuthority factorGrantedAuthority(Object details) {
    if (details instanceof WebAuthenticationDetails webDetails
        && webDetails.getAuthenticationTime() != null) {
      Instant issuedAt =
          webDetails.getAuthenticationTime().atZone(ZoneId.systemDefault()).toInstant();
      return FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY)
          .issuedAt(issuedAt)
          .build();
    }
    return FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
  }
}
