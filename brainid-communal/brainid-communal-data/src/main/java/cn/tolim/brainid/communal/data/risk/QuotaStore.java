package cn.tolim.brainid.communal.data.risk;

import java.util.List;
import java.util.Optional;

public interface QuotaStore {

    Optional<Quota> findEnabled(String instId, String quotaKey);

    List<Quota> page(String instId, int offset, int limit);

    long count(String instId);

    Optional<Quota> find(String id, String instId);

    boolean exists(String instId, String quotaKey, String excludeId);

    void insert(Quota quota);

    boolean update(Quota quota);

    boolean delete(String id, String instId);
}