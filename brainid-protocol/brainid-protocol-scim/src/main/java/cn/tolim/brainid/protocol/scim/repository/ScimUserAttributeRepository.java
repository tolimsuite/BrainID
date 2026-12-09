package cn.tolim.brainid.protocol.scim.repository;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface ScimUserAttributeRepository {

    Optional<String> findExternalId(long accountId);

    Map<Long, String> findExternalIds(Collection<Long> accountIds);

    Optional<Long> findAccountIdByExternalId(String externalId);

    void save(long accountId, String externalId);

    void remove(long accountId);
}