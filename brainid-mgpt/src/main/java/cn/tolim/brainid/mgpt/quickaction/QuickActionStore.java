package cn.tolim.brainid.mgpt.quickaction;

import java.util.List;
import java.util.Optional;

public interface QuickActionStore {

    List<QuickAction> page(String instId, String userId, int limit, int offset);

    long count(String instId, String userId);

    Optional<QuickAction> find(String id, String instId, String userId);

    int maxSortIndex(String instId, String userId);

    QuickAction insert(QuickAction action);

    boolean update(QuickAction action);

    boolean delete(String id, String instId, String userId);
}