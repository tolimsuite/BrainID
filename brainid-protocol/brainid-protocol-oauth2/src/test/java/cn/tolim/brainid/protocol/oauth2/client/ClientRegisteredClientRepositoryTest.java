package cn.tolim.brainid.protocol.oauth2.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.protocol.oauth2.config.OAuth2ProtocolProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;

class ClientRegisteredClientRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final StubClientRepository clients = new StubClientRepository();

    @Test
    void mapsTheStoredClientToARegisteredClient() {
        clients.add(client("reports-client", ClientStatus.ACTIVE,
                List.of("authorization_code", "refresh_token"), 900, 86_400));

        RegisteredClient registered = repository(false).findByClientId("reports-client");

        assertThat(registered).isNotNull();
        assertThat(registered.getId()).isEqualTo("7");
        assertThat(registered.getClientId()).isEqualTo("reports-client");
        assertThat(registered.getClientSecret()).isEqualTo("argon2id$stored-hash");
        assertThat(registered.getClientName()).isEqualTo("Reporting Portal");
        assertThat(registered.getRedirectUris()).containsExactly("https://portal.example.com/callback");
        assertThat(registered.getPostLogoutRedirectUris()).containsExactly("https://portal.example.com/callback");
        assertThat(registered.getScopes()).containsExactlyInAnyOrder("openid", "profile");
        assertThat(registered.getClientAuthenticationMethods()).containsExactlyInAnyOrder(
                ClientAuthenticationMethod.CLIENT_SECRET_BASIC,
                ClientAuthenticationMethod.CLIENT_SECRET_POST);
        assertThat(registered.getAuthorizationGrantTypes()).containsExactlyInAnyOrder(
                AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
        assertThat(registered.getTokenSettings().getAccessTokenTimeToLive()).isEqualTo(Duration.ofSeconds(900));
        assertThat(registered.getTokenSettings().getRefreshTokenTimeToLive()).isEqualTo(Duration.ofSeconds(86_400));
        assertThat(registered.getTokenSettings().getAccessTokenFormat()).isEqualTo(OAuth2TokenFormat.SELF_CONTAINED);
        assertThat(registered.getTokenSettings().isReuseRefreshTokens()).isFalse();
        assertThat(registered.getTokenSettings().getIdTokenSignatureAlgorithm()).isEqualTo(SignatureAlgorithm.RS256);
        assertThat(registered.getClientSettings().isRequireProofKey()).isTrue();
        assertThat(registered.getClientSettings().isRequireAuthorizationConsent()).isFalse();
    }

    @Test
    void doesNotRequireProofKeyForGrantTypesWithoutAuthorizationCode() {
        Client machineClient = new Client(9L, "machine-client", "argon2id$stored-hash", "Machine Client",
                List.of(), List.of("client_credentials"), List.of("reports.read"),
                List.of(), List.of(), 900, null, ClientStatus.ACTIVE, CREATED_AT, CREATED_AT, 0);
        clients.add(machineClient);

        RegisteredClient registered = repository(false).findByClientId("machine-client");

        assertThat(registered.getClientSettings().isRequireProofKey()).isFalse();
        assertThat(registered.getPostLogoutRedirectUris()).isEmpty();
    }

    @Test
    void authenticatesPublicClientsWithoutASecret() {
        Client publicClient = new Client(8L, "public-client", "", "Public Client",
                List.of("https://public.example.com/callback"), List.of("authorization_code"),
                List.of("openid"), List.of(), List.of(), 300, null, ClientStatus.ACTIVE,
                CREATED_AT, CREATED_AT, 0);
        clients.add(publicClient);

        RegisteredClient registered = repository(false).findByClientId("public-client");

        assertThat(registered.getClientSecret()).isNull();
        assertThat(registered.getClientAuthenticationMethods())
                .containsExactly(ClientAuthenticationMethod.NONE);
        assertThat(registered.getClientSettings().isRequireProofKey()).isTrue();
    }

    @Test
    void appliesTheConsentAndProofKeySettings() {
        clients.add(client("reports-client", ClientStatus.ACTIVE,
                List.of("authorization_code"), 900, null));
        Client publicClient = new Client(8L, "public-client", "", "Public Client",
                List.of("https://public.example.com/callback"), List.of("authorization_code"),
                List.of("openid"), List.of(), List.of(), 300, null, ClientStatus.ACTIVE,
                CREATED_AT, CREATED_AT, 0);
        clients.add(publicClient);

        RegisteredClient confidential = repository(true).findByClientId("reports-client");
        RegisteredClient publicRegistered = repository(true).findByClientId("public-client");

        assertThat(confidential.getClientSettings().isRequireAuthorizationConsent()).isTrue();
        assertThat(confidential.getClientSettings().isRequireProofKey()).isTrue();
        assertThat(publicRegistered.getClientSettings().isRequireProofKey()).isTrue();
        assertThat(publicRegistered.getTokenSettings().getRefreshTokenTimeToLive()).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void mapsEverySupportedGrantType() {
        clients.add(client("reports-client", ClientStatus.ACTIVE,
                List.of("authorization_code", "refresh_token", "client_credentials",
                        "urn:ietf:params:oauth:grant-type:device_code"), 900, 86_400));

        RegisteredClient registered = repository(false).findByClientId("reports-client");

        assertThat(registered.getAuthorizationGrantTypes()).containsExactlyInAnyOrder(
                AuthorizationGrantType.AUTHORIZATION_CODE,
                AuthorizationGrantType.REFRESH_TOKEN,
                AuthorizationGrantType.CLIENT_CREDENTIALS,
                AuthorizationGrantType.DEVICE_CODE);
    }

    @Test
    void rejectsAnUnsupportedGrantType() {
        clients.add(client("reports-client", ClientStatus.ACTIVE,
                List.of("authorization_code", "implicit"), 900, 86_400));

        assertThatIllegalStateException()
                .isThrownBy(() -> repository(false).findByClientId("reports-client"))
                .withMessage("client reports-client declares unsupported grant type implicit");
    }

    @Test
    void ignoresDisabledClients() {
        clients.add(client("reports-client", ClientStatus.DISABLED,
                List.of("authorization_code"), 900, 86_400));

        assertThat(repository(false).findByClientId("reports-client")).isNull();
        assertThat(repository(false).findById("7")).isNull();
    }

    @Test
    void findsByInternalId() {
        clients.add(client("reports-client", ClientStatus.ACTIVE,
                List.of("authorization_code"), 900, 86_400));

        RegisteredClient registered = repository(false).findById("7");

        assertThat(registered).isNotNull();
        assertThat(registered.getClientId()).isEqualTo("reports-client");
    }

    @Test
    void returnsNullForAnUnknownClientId() {
        assertThat(repository(false).findByClientId("missing-client")).isNull();
        assertThat(repository(false).findById("404")).isNull();
    }

    @Test
    void rejectsANonNumericRegisteredClientId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository(false).findById("reports-client"))
                .withMessage("registered client id is not a brainid client id: reports-client");
    }

    @Test
    void refusesToCreateOrUpdateClients() {
        RegisteredClient registered = RegisteredClient.withId("1")
                .clientId("reports-client")
                .clientSecret("argon2id$stored-hash")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("https://portal.example.com/callback")
                .scope("openid")
                .build();

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> repository(false).save(registered))
                .withMessage("client registration is managed by the client registry; this repository is read-only");
    }

    private ClientRegisteredClientRepository repository(boolean requireConsent) {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com", null, null, null, requireConsent, null);
        return new ClientRegisteredClientRepository(clients, properties);
    }

    private static Client client(
            String clientId, ClientStatus status, List<String> grantTypes, int accessTtl, Integer refreshTtl) {
        return new Client(7L, clientId, "argon2id$stored-hash", "Reporting Portal",
                List.of("https://portal.example.com/callback"), grantTypes,
                List.of("openid", "profile"), List.of(), List.of(), accessTtl, refreshTtl, status,
                CREATED_AT, CREATED_AT, 0);
    }

    private static final class StubClientRepository implements ClientRepository {

        private final Map<Long, Client> byId = new HashMap<>();

        void add(Client client) {
            byId.put(client.id(), client);
        }

        @Override
        public Optional<Client> findById(long id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Client> findByClientId(String clientId) {
            return byId.values().stream().filter(client -> client.clientId().equals(clientId)).findFirst();
        }

        @Override
        public List<Client> findActive() {
            return new ArrayList<>(byId.values());
        }

        @Override
        public Client create(NewClient client) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
            return Optional.empty();
        }

        @Override
        public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void revokeConsent(long clientId, String subjectId) {
            throw new UnsupportedOperationException();
        }
    }
}