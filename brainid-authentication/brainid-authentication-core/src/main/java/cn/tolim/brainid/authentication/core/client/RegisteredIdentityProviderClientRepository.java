package cn.tolim.brainid.authentication.core.client;

import java.util.Optional;

public interface RegisteredIdentityProviderClientRepository {

  <T extends IdentityProviderConfig> Optional<RegisteredIdentityProviderClient<T>> findByCode(
      String code);
}
