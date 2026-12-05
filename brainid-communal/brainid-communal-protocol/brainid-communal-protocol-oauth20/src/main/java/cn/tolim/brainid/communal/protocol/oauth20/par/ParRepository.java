package cn.tolim.brainid.communal.protocol.oauth20.par;

import java.util.Optional;

public interface ParRepository {

    void insert(ParEntry entry);

    Optional<ParEntry> findByRequestUri(String requestUri);

    boolean markConsumed(String id);
}