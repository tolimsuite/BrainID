package cn.tolim.brainid.protocol.cas.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClientRegistryCasServiceCatalogTest {

    private final InMemoryClientRepository repository = new InMemoryClientRepository();

    private CryptoFacade crypto;
    private CasServiceCatalog catalog;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        catalog = new ClientRegistryCasServiceCatalog(new ClientRegistry(repository, crypto));
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void matchesExactRegisteredServiceUrlIncludingQuery() {
        repository.add(client(1, ClientStatus.ACTIVE, "https://app.example.com/callback?tenant=acme"));

        assertThat(catalog.isRegistered(serviceUrl("https://app.example.com/callback?tenant=acme"))).isTrue();
    }

    @Test
    void rejectsServiceUrlThatDiffersByQuery() {
        repository.add(client(1, ClientStatus.ACTIVE, "https://app.example.com/callback"));

        assertThat(catalog.isRegistered(serviceUrl("https://app.example.com/callback?tenant=acme"))).isFalse();
        assertThat(catalog.isRegistered(serviceUrl("https://app.example.com/callback"))).isTrue();
    }

    @Test
    void rejectsServiceUrlFromAnotherHostOrPath() {
        repository.add(client(1, ClientStatus.ACTIVE, "https://app.example.com/callback"));

        assertThat(catalog.isRegistered(serviceUrl("https://evil.example.com/callback"))).isFalse();
        assertThat(catalog.isRegistered(serviceUrl("https://app.example.com/other"))).isFalse();
    }

    @Test
    void ignoresServicesOfDisabledClients() {
        repository.add(client(1, ClientStatus.DISABLED, "https://app.example.com/callback"));

        assertThat(catalog.isRegistered(serviceUrl("https://app.example.com/callback"))).isFalse();
    }

    private static CasServiceUrl serviceUrl(String value) {
        return CasServiceUrl.parse(value).orElseThrow();
    }

    private static Client client(long id, ClientStatus status, String serviceUrl) {
        return new Client(
                id,
                "client-" + id,
                "argon2id$synthetic-hash",
                "Client " + id,
                List.of(serviceUrl),
                List.of("authorization_code"),
                List.of("openid"),
                List.of(),
                List.of(),
                900,
                null,
                status,
                Instant.EPOCH,
                Instant.EPOCH,
                0);
    }

    private static final class InMemoryClientRepository implements ClientRepository {

        private final List<Client> clients = new ArrayList<>();

        void add(Client client) {
            clients.add(client);
        }

        @Override
        public Optional<Client> findById(long id) {
            return clients.stream().filter(client -> client.id() == id).findFirst();
        }

        @Override
        public Optional<Client> findByClientId(String clientId) {
            return clients.stream().filter(client -> client.clientId().equals(clientId)).findFirst();
        }

        @Override
        public List<Client> findActive() {
            return clients.stream().filter(client -> client.status() == ClientStatus.ACTIVE).toList();
        }

        @Override
        public Client create(NewClient client) {
            throw new UnsupportedOperationException("not used by this test");
        }

        @Override
        public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
            return Optional.empty();
        }

        @Override
        public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
            throw new UnsupportedOperationException("not used by this test");
        }

        @Override
        public void revokeConsent(long clientId, String subjectId) {
            throw new UnsupportedOperationException("not used by this test");
        }
    }
}