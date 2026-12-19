package cn.tolim.brainid.protocol.oidc.authorization.client;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import java.util.Objects;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

public class OidcConfigRegisteredClientRepositoryWrapper implements RegisteredClientRepository {

  private final RegisteredClientRepository registeredClientRepository;

  public OidcConfigRegisteredClientRepositoryWrapper(
      RegisteredClientRepository registeredClientRepository) {
    Assert.notNull(registeredClientRepository, "registeredClientRepository cannot be null");
    this.registeredClientRepository = registeredClientRepository;
  }

  @Override
  public void save(RegisteredClient registeredClient) {
    registeredClientRepository.save(registeredClient);
  }

  @Override
  public RegisteredClient findById(String id) {
    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    String appId = context.getAppId();
    if (!String.valueOf(appId).equals(id)) {
      return null;
    }
    OidcProtocolConfig config =
        (OidcProtocolConfig) context.getConfig().get(OidcProtocolConfig.class.getName());
    if (Objects.isNull(config)) {
      return registeredClientRepository.findById(id);
    }
    return getRegisteredClient(config);
  }

  @Override
  public RegisteredClient findByClientId(String clientId) {
    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    if (!String.valueOf(context.getClientId()).equals(clientId)) {
      return null;
    }
    OidcProtocolConfig config =
        (OidcProtocolConfig) context.getConfig().get(OidcProtocolConfig.class.getName());
    if (Objects.isNull(config)) {
      return registeredClientRepository.findByClientId(clientId);
    }
    return getRegisteredClient(config);
  }

  private RegisteredClient getRegisteredClient(OidcProtocolConfig config) {
    return RegisteredClient.withId(config.getAppId())
        .clientId(config.getClientId())
        .clientIdIssuedAt(null)
        .clientSecret(config.getClientSecret())
        .clientSecretExpiresAt(null)
        .clientAuthenticationMethods(clientAuthenticationMethods -> {
          for (String key : config.getClientAuthMethods()) {
            clientAuthenticationMethods.add(new ClientAuthenticationMethod(key));
          }
        })
        .authorizationGrantTypes(authorizationGrantTypes -> {
          for (String key : config.getAuthGrantTypes()) {
            authorizationGrantTypes.add(new AuthorizationGrantType(key));
          }
        })
        .redirectUris(strings -> {
          if (!CollectionUtils.isEmpty(config.getRedirectUris())) {
            strings.addAll(config.getRedirectUris());
          }
        })
        .postLogoutRedirectUris(strings -> {
          if (!CollectionUtils.isEmpty(config.getPostLogoutRedirectUris())) {
            strings.addAll(config.getPostLogoutRedirectUris());
          }
        })
        .scopes(strings -> strings.addAll(config.getGrantScopes()))
        .clientSettings(
            ClientSettings.builder()
                .requireAuthorizationConsent(config.getRequireAuthConsent())
                .requireProofKey(config.getRequireProofKey())
                .tokenEndpointAuthenticationSigningAlgorithm(
                    SignatureAlgorithm.from(config.getTokenEndpointAuthSigningAlgorithm()))
                .build())
        .tokenSettings(
            TokenSettings.builder()
                .authorizationCodeTimeToLive(config.getAuthorizationCodeTimeToLive())
                .deviceCodeTimeToLive(config.getDeviceCodeTimeToLive())
                .refreshTokenTimeToLive(config.getRefreshTokenTimeToLive())
                .accessTokenTimeToLive(config.getAccessTokenTimeToLive())
                .idTokenSignatureAlgorithm(
                    SignatureAlgorithm.from(config.getIdTokenSignatureAlgorithm()))
                .accessTokenFormat(new OAuth2TokenFormat(config.getAccessTokenFormat()))
                .reuseRefreshTokens(config.getReuseRefreshToken())
                .build())
        .build();
  }
}
