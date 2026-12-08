package cn.tolim.brainid.protocol.oauth2.support;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;

public final class InMemoryClientRepository implements ClientRepository {

    private final Map<Long, Client> clientsById = new ConcurrentHashMap<>();
    private final Map<String, ClientConsent> consents = new ConcurrentHashMap<>();
    private final AtomicLong consentIds = new AtomicLong();

    public void add(Client client) {
        clientsById.put(client.id(), client);
    }

    @Override
    public Optional<Client> findById(long id) {
        return Optional.ofNullable(clientsById.get(id));
    }

    @Override
    public Optional<Client> findByClientId(String clientId) {
        return clientsById.values().stream()
                .filter(client -> client.clientId().equals(clientId))
                .findFirst();
    }

    @Override
    public List<Client> findActive() {
        return List.copyOf(clientsById.values());
    }

    @Override
    public Client create(NewClient client) {
        throw new UnsupportedOperationException("the protocol tests only read registered clients");
    }

    @Override
    public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
        return Optional.ofNullable(consents.get(key(clientId, subjectId)));
    }

    @Override
    public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
        ClientConsent consent = new ClientConsent(
                consentIds.incrementAndGet(), clientId, subjectId, scopes, Instant.now(), 0);
        consents.put(key(clientId, subjectId), consent);
        return consent;
    }

    @Override
    public void revokeConsent(long clientId, String subjectId) {
        consents.remove(key(clientId, subjectId));
    }

    private static String key(long clientId, String subjectId) {
        return clientId + ":" + subjectId;
    }
}