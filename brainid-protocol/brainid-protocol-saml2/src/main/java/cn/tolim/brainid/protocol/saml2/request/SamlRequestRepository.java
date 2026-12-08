package cn.tolim.brainid.protocol.saml2.request;

import java.time.Instant;
import java.util.Optional;

public interface SamlRequestRepository {

    // Inserts the record only when its ID is unused, so request IDs stay single-use across creations.
    boolean insert(SamlRequestRecord record);

    void saveIfAbsent(SamlRequestRecord record);

    Optional<SamlRequestRecord> find(String id);

    boolean consume(String id, Instant consumedAt);
}