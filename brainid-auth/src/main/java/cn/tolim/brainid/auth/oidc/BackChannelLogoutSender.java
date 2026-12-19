package cn.tolim.brainid.auth.oidc;

import cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class BackChannelLogoutSender {

  private static final Logger logger = LoggerFactory.getLogger(BackChannelLogoutSender.class);

  private static final String BACK_CHANNEL_EVENT =
      "http://schemas.openid.net/event/backchannel-logout";
  private static final Duration TOKEN_TIME_TO_LIVE = Duration.ofMinutes(2);

  public BackChannelLogoutSender(InternalOidcProvider provider) {
    this(provider, createRestClient());
  }

  BackChannelLogoutSender(InternalOidcProvider provider, RestClient restClient) {
    this.provider = provider;
    this.restClient = restClient;
  }

  public void sendLogoutTokens(String sessionId) {
    executor.execute(() -> dispatch(sessionId));
  }

  @PreDestroy
  public void destroy() {
    executor.shutdownNow();
  }

  String createLogoutToken(
      OAuth2Authorization authorization, RegisteredClient client, String sessionId) {
    Instant now = Instant.now();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .issuer(provider.settings().getIssuer())
            .audience(client.getClientId())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(TOKEN_TIME_TO_LIVE)))
            .jwtID(UUID.randomUUID().toString())
            .claim("sid", sessionId)
            .claim("events", Map.of(BACK_CHANNEL_EVENT, Map.of()));
    Object principal = authorization.getAttribute(java.security.Principal.class.getName());
    if (principal instanceof Authentication authentication
        && authentication.getPrincipal() instanceof UserDetails userDetails) {
      claims.subject(userDetails.getId());
    } else if (StringUtils.hasText(authorization.getPrincipalName())) {
      claims.subject(authorization.getPrincipalName());
    }
    JWSHeader header =
        new JWSHeader.Builder(JWSAlgorithm.RS256)
            .type(new JOSEObjectType("logout+jwt"))
            .keyID(provider.jwkSource().signingKey().getKeyID())
            .build();
    SignedJWT jwt = new SignedJWT(header, claims.build());
    try {
      jwt.sign(new RSASSASigner(provider.jwkSource().signingKey()));
    } catch (JOSEException e) {
      throw new IllegalStateException(Messages.get("error.auth.oidc.logout_token_sign_failed"), e);
    }
    return jwt.serialize();
  }

  static String hashSessionId(String sessionId) {
    byte[] digest = CryptoFacade.sha256(sessionId.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }

  void dispatch(String sessionId) {
    String sid = hashSessionId(sessionId);
    try {
      Set<String> authorizationIds = provider.sessionIndex().authorizationIds(sid);
      boolean deliveredToAll = true;
      for (String authorizationId : authorizationIds) {
        if (sendToClient(sid, authorizationId)) {
          provider.sessionIndex().remove(sid, authorizationId);
        } else {
          deliveredToAll = false;
        }
      }
      if (deliveredToAll) {
        provider.sessionIndex().clear(sid);
      }
    } catch (RuntimeException e) {
      logger.error(Messages.get("log.auth.oidc.back_channel_dispatch_failed"), e);
    }
  }

  private boolean sendToClient(String sid, String authorizationId) {
    OAuth2Authorization authorization = provider.authorizationService().findById(authorizationId);
    if (authorization == null) {
      return true;
    }
    RegisteredClient client =
        provider.clientRepository().findById(authorization.getRegisteredClientId());
    if (client == null) {
      provider.authorizationService().remove(authorization);
      return true;
    }
    String logoutUri =
        client
            .getClientSettings()
            .getSetting(
                OidcProtocolConstants.ConfigurationSettingNames.Oidc.BACK_CHANNEL_LOGOUT_URI);
    if (!StringUtils.hasText(logoutUri)) {
      provider.authorizationService().remove(authorization);
      return true;
    }
    String logoutToken = createLogoutToken(authorization, client, sid);
    if (!post(logoutUri, logoutToken, client.getClientId())) {
      return false;
    }
    provider.authorizationService().remove(authorization);
    return true;
  }

  private boolean post(String logoutUri, String logoutToken, String clientId) {
    MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
    body.add("logout_token", logoutToken);
    try {
      restClient
          .post()
          .uri(logoutUri)
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(body)
          .retrieve()
          .toBodilessEntity();
      logger.info(Messages.get("log.auth.oidc.back_channel_sent", clientId));
      return true;
    } catch (RestClientException e) {
      logger.warn(Messages.get("log.auth.oidc.back_channel_failed", clientId), e);
      return false;
    }
  }

  private final ExecutorService executor =
      Executors.newSingleThreadExecutor(
          runnable -> {
            Thread thread = new Thread(runnable, "back-channel-logout");
            thread.setDaemon(true);
            return thread;
          });

  private final RestClient restClient;

  private final InternalOidcProvider provider;

  private static RestClient createRestClient() {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(2000);
    requestFactory.setReadTimeout(2000);
    return RestClient.builder().requestFactory(requestFactory).build();
  }
}
