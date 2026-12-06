package cn.tolim.brainid.communal.data.identityprovider;

import java.util.List;
import java.util.Optional;

public interface IdentityProviderConfigStore {

    Optional<IdentityProviderConfig> find(String instId, IdentityProviderType type);

    List<IdentityProviderConfig> list(String instId, int limit, int offset);

    long count(String instId);

    IdentityProviderConfig upsert(IdentityProviderConfig config);
}