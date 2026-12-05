package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CibaRepository {

    void insert(CibaRequest cibaRequest);

    Optional<CibaRequest> findByAuthReqId(String authReqId);

    List<CibaRequest> findPendingByUserId(String userId);

    boolean markApproved(String id, String userId);

    boolean markDenied(String id);

    boolean markConsumed(String id);

    boolean markExpired(String id);

    void updatePoll(String id, Instant lastPoll, int intervalSeconds);
}