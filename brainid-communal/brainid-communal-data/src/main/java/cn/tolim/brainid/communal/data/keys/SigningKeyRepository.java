package cn.tolim.brainid.communal.data.keys;

import java.time.Instant;
import java.util.List;

public interface SigningKeyRepository {

    long count(String instId);

    List<SigningKey> page(String instId, int offset, int limit);

    SigningKey find(String instId, String id);

    SigningKey findByName(String instId, SigningKeyPurpose purpose, String name);

    SigningKey findActive(String instId, SigningKeyPurpose purpose);

    List<SigningKey> findPublished(String instId, SigningKeyPurpose purpose);

    SigningKey insert(SigningKey key);

    boolean activate(String instId, String id, Instant activatedDate);

    boolean retire(String instId, String id, Instant retiredDate);

    boolean retireActive(String instId, SigningKeyPurpose purpose, Instant retiredDate);

    boolean delete(String instId, String id);
}