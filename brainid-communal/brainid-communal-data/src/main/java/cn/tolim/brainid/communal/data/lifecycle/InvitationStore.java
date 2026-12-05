package cn.tolim.brainid.communal.data.lifecycle;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InvitationStore {

    void insert(Invitation invitation);

    Optional<Invitation> findById(String id, String instId);

    Optional<Invitation> findByTokenHash(String tokenHash);

    boolean existsPending(String instId, String email, String orgId, Instant now);

    List<Invitation> page(String instId, String status, String email, int offset, int limit);

    long count(String instId, String status, String email);

    boolean markAccepted(String id, Instant acceptedAt);

    boolean markRevoked(String id, String instId);
}