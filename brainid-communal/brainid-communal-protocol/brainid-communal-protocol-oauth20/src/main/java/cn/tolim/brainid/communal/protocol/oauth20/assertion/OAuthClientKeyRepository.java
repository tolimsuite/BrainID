package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OAuthClientKeyRepository {

    List<OAuthClientKey> listActive(String instId, String clientId);

    List<OAuthClientKey> page(String instId, String clientId, int offset, int limit);

    long count(String instId, String clientId);

    Optional<OAuthClientKey> find(String instId, String clientId, String id);

    void insert(OAuthClientKey key);

    boolean updateStatus(String instId, String clientId, String id,
                         OAuthClientKeyStatus status, Instant modifiedDate);

    boolean delete(String instId, String clientId, String id);
}