package cn.tolim.brainid.auth.configuration.security;

import cn.tolim.brainid.support.i18n.Messages;
import java.util.List;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

public class BuiltInOnlyRegisteredClientRepository implements RegisteredClientRepository {

  @Override
  public void save(RegisteredClient registeredClient) {
    throw new UnsupportedOperationException(
        Messages.get("error.protocol.oidc.persistence_not_supported"));
  }

  @Override
  public RegisteredClient findById(String id) {
    return clients.stream()
        .filter(client -> client.getId().equals(id))
        .findFirst()
        .orElse(null);
  }

  @Override
  public RegisteredClient findByClientId(String clientId) {
    return clients.stream()
        .filter(client -> client.getClientId().equals(clientId))
        .findFirst()
        .orElse(null);
  }

  private final List<RegisteredClient> clients;

  public BuiltInOnlyRegisteredClientRepository(List<RegisteredClient> clients) {
    this.clients = clients;
  }
}
