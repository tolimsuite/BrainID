package cn.tolim.brainid.communal.data.idm.privacy;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface GdprRequestStore {

    void insert(GdprRequest request);

    GdprRequest findById(String id, String instId);

    boolean existsPending(String instId, String userId, GdprRequestType type);

    boolean complete(String id, String instId, Instant completedDate, String detail);

    List<GdprRequest> pageByUser(String instId, String userId, int offset, int limit);

    long countByUser(String instId, String userId);

    List<GdprRequest> page(String instId, String userId, GdprRequestType type,
                           GdprRequestStatus status, Set<String> orgIds, int offset, int limit);

    long count(String instId, String userId, GdprRequestType type,
               GdprRequestStatus status, Set<String> orgIds);
}