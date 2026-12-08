package cn.tolim.brainid.protocol.oauth2.client;

import java.time.Duration;
import java.util.Set;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.protocol.oauth2.config.OAuth2ProtocolProperties;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;

public final class ClientRegisteredClientRepository implements RegisteredClientRepository {

    private static final String AUTHORIZATION_CODE_GRANT = "authorization_code";

    private final ClientRepository clients;
    private final boolean requireAuthorizationConsent;

    public ClientRegisteredClientRepository(ClientRepository clients, OAuth2ProtocolProperties properties) {
        this.clients = clients;
        this.requireAuthorizationConsent = properties.requireConsent();
    }

    @Override
    public RegisteredClient findById(String id) {
        long clientId = ClientIds.parse(id);
        return clients.findById(clientId)
                .filter(client -> client.status() == ClientStatus.ACTIVE)
                .map(this::toRegisteredClient)
                .orElse(null);
    }

    @Override
    public RegisteredClient findByClientId(String clientId) {
        return clients.findByClientId(clientId)
                .filter(client -> client.status() == ClientStatus.ACTIVE)
                .map(this::toRegisteredClient)
                .orElse(null);
    }

    @Override
    public void save(RegisteredClient registeredClient) {
        throw new UnsupportedOperationException(
                "client registration is managed by the client registry; this repository is read-only");
    }

    private RegisteredClient toRegisteredClient(Client client) {
        boolean confidential = client.clientSecretHash() != null && !client.clientSecretHash().isBlank();
        RegisteredClient.Builder builder = RegisteredClient.withId(Long.toString(client.id()))
                .clientId(client.clientId())
                .clientName(client.name())
                .clientAuthenticationMethods(methods -> authenticationMethods(client, methods))
                .clientSettings(ClientSettings.builder()
                        .requireAuthorizationConsent(requireAuthorizationConsent)
                        // OAuth 2.1: every authorization code exchange is bound to a PKCE verifier
                        .requireProofKey(client.grantTypes().contains(AUTHORIZATION_CODE_GRANT))
                        .build())
                .tokenSettings(tokenSettings(client));
        if (confidential) {
            builder.clientSecret(client.clientSecretHash());
        }
        client.redirectUris().forEach(builder::redirectUri);
        // logout may only return to a registered client URI, so the registered redirect URIs are the allowlist
        client.redirectUris().forEach(builder::postLogoutRedirectUri);
        client.scopes().forEach(builder::scope);
        client.grantTypes().forEach(grantType -> builder.authorizationGrantType(grantType(client, grantType)));
        return builder.build();
    }

    private static void authenticationMethods(Client client, Set<ClientAuthenticationMethod> methods) {
        if (client.clientSecretHash() == null || client.clientSecretHash().isBlank()) {
            methods.add(ClientAuthenticationMethod.NONE);
            return;
        }
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_POST);
    }

    private static TokenSettings tokenSettings(Client client) {
        TokenSettings.Builder settings = TokenSettings.builder()
                .accessTokenFormat(OAuth2TokenFormat.SELF_CONTAINED)
                .accessTokenTimeToLive(Duration.ofSeconds(client.accessTokenTtlSeconds()))
                .reuseRefreshTokens(false)
                .idTokenSignatureAlgorithm(SignatureAlgorithm.RS256);
        if (client.refreshTokenTtlSeconds() != null) {
            settings.refreshTokenTimeToLive(Duration.ofSeconds(client.refreshTokenTtlSeconds()));
        }
        return settings.build();
    }

    private static AuthorizationGrantType grantType(Client client, String value) {
        return switch (value) {
            case "authorization_code" -> AuthorizationGrantType.AUTHORIZATION_CODE;
            case "refresh_token" -> AuthorizationGrantType.REFRESH_TOKEN;
            case "client_credentials" -> AuthorizationGrantType.CLIENT_CREDENTIALS;
            case "urn:ietf:params:oauth:grant-type:device_code" -> AuthorizationGrantType.DEVICE_CODE;
            default -> throw new IllegalStateException(
                    "client " + client.clientId() + " declares unsupported grant type " + value);
        };
    }
}