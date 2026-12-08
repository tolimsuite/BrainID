package cn.tolim.brainid.protocol.scim.repository;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface ScimUserAttributeRepository {

    Optional<String> findExternalId(long accountId);

    Map<Long, String> findExternalIds(Collection<Long> accountIds);

    Optional<Long> findAccountIdByExternalId(long tenantId, String externalId);

    void save(long tenantId, long accountId, String externalId);

    void remove(long accountId);
}