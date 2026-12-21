package cn.tolim.brainid.auth.configuration;

import cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.Duration;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Component;

@Component
public class InternalClientRegistrations {

  public InternalClientRegistrations(
      SupportProperties supportProperties,
      AuthProperties authProperties,
      PasswordEncoder passwordEncoder) {
    this.clients =
        List.of(
            internalClient(
                "portal",
                supportProperties.getServer().getPortalPublicBaseUrl(),
                authProperties.getClients().getPortalSecret(),
                passwordEncoder),
            internalClient(
                "mgt",
                supportProperties.getServer().getMgtPublicBaseUrl(),
                authProperties.getClients().getMgtSecret(),
                passwordEncoder));
  }

  public List<RegisteredClient> getClients() {
    return clients;
  }

  private static RegisteredClient internalClient(
      String clientId, String baseUrl, String clientSecret, PasswordEncoder passwordEncoder) {
    if (StringUtils.isBlank(clientSecret)) {
      throw new IllegalStateException(Messages.get("error.auth.client.secret_missing", clientId));
    }
    if (StringUtils.isBlank(baseUrl)) {
      throw new IllegalStateException(Messages.get("error.auth.client.base_url_missing", clientId));
    }
    String normalizedBaseUrl = StringUtils.removeEnd(baseUrl, "/");
    ClientSettings.Builder clientSettings =
        ClientSettings.builder().requireAuthorizationConsent(false).requireProofKey(true);
    clientSettings.setting(
        OidcProtocolConstants.ConfigurationSettingNames.Oidc.BACK_CHANNEL_LOGOUT_URI,
        normalizedBaseUrl + "/logout/connect/back-channel/" + clientId);
    return RegisteredClient.withId("internal-" + clientId)
        .clientId(clientId)
        .clientName("BrainID " + clientId)
        .clientSecret(passwordEncoder.encode(clientSecret))
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
        .redirectUri(normalizedBaseUrl + "/login/oauth2/code/" + clientId)
        .postLogoutRedirectUri(normalizedBaseUrl + "/")
        .postLogoutRedirectUri(normalizedBaseUrl + "/403")
        .scope(OidcScopes.OPENID)
        .scope(OidcScopes.PROFILE)
        .scope(OidcScopes.EMAIL)
        .scope(OidcScopes.PHONE)
        .clientSettings(clientSettings.build())
        .tokenSettings(
            TokenSettings.builder()
                .accessTokenTimeToLive(Duration.ofMinutes(10))
                .refreshTokenTimeToLive(Duration.ofHours(8))
                .reuseRefreshTokens(false)
                .build())
        .build();
  }

  private final List<RegisteredClient> clients;
}
