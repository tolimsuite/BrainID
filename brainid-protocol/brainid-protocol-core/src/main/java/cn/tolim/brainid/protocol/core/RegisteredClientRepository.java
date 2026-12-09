package cn.tolim.brainid.protocol.core;

import org.jspecify.annotations.Nullable;

public interface RegisteredClientRepository<T extends RegisteredClient> {

  void save(T client);

  @Nullable T findById(String id);

  @Nullable T findByClientId(String clientId);
}
