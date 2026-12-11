package cn.tolim.brainid.auth.configuration.security;

import java.util.List;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

public class BuiltInRegisteredClientRepository implements RegisteredClientRepository {

  @Override
  public void save(RegisteredClient registeredClient) {
    delegate.save(registeredClient);
  }

  @Override
  public RegisteredClient findById(String id) {
    return clients.stream()
        .filter(client -> client.getId().equals(id))
        .findFirst()
        .orElseGet(() -> delegate.findById(id));
  }

  @Override
  public RegisteredClient findByClientId(String clientId) {
    return clients.stream()
        .filter(client -> client.getClientId().equals(clientId))
        .findFirst()
        .orElseGet(() -> delegate.findByClientId(clientId));
  }

  private final List<RegisteredClient> clients;

  private final RegisteredClientRepository delegate;

  public BuiltInRegisteredClientRepository(
      List<RegisteredClient> clients, RegisteredClientRepository delegate) {
    this.clients = clients;
    this.delegate = delegate;
  }
}
