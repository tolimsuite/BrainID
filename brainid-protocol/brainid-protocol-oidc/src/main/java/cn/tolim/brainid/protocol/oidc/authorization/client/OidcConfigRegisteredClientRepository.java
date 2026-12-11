package cn.tolim.brainid.protocol.oidc.authorization.client;

import cn.tolim.brainid.communal.entity.app.po.AppOidcConfigPO;
import cn.tolim.brainid.communal.repository.app.AppOidcConfigRepository;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Objects;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.util.CollectionUtils;

public class OidcConfigRegisteredClientRepository implements RegisteredClientRepository {

  private final AppOidcConfigRepository appOidcConfigRepository;

  public OidcConfigRegisteredClientRepository(AppOidcConfigRepository appOidcConfigRepository) {
    this.appOidcConfigRepository = appOidcConfigRepository;
  }

  @Override
  public void save(RegisteredClient registeredClient) {
    throw new UnsupportedOperationException(
        Messages.get("error.protocol.oidc.persistence_not_supported"));
  }

  @Override
  public RegisteredClient findById(String id) {

    AppOidcConfigPO config = appOidcConfigRepository.getByAppId(id);
    if (Objects.isNull(config)) {
      return null;
    }
    return getRegisteredClient(config);
  }

  @Override
  public RegisteredClient findByClientId(String clientId) {

    AppOidcConfigPO config = appOidcConfigRepository.getByClientId(clientId);
    if (Objects.isNull(config)) {
      return null;
    }
    return getRegisteredClient(config);
  }

  private RegisteredClient getRegisteredClient(AppOidcConfigPO config) {
    return RegisteredClient.withId(String.valueOf(config.getAppId()))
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
