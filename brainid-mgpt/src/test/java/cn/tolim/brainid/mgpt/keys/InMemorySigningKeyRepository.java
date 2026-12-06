package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class InMemorySigningKeyRepository implements SigningKeyRepository {

    private final Map<String, SigningKey> rows = new LinkedHashMap<>();

    @Override
    public long count(String instId) {
        return rows.values().stream().filter(key -> key.instId().equals(instId)).count();
    }

    @Override
    public List<SigningKey> page(String instId, int offset, int limit) {
        return rows.values().stream()
                .filter(key -> key.instId().equals(instId))
                .sorted(Comparator.comparing(SigningKey::createdDate).reversed()
                        .thenComparing(SigningKey::id))
                .skip(offset)
                .limit(limit)
                .toList();
    }

    @Override
    public SigningKey find(String instId, String id) {
        SigningKey key = rows.get(id);
        return key != null && key.instId().equals(instId) ? key : null;
    }

    @Override
    public SigningKey findByName(String instId, SigningKeyPurpose purpose, String name) {
        return rows.values().stream()
                .filter(key -> key.instId().equals(instId)
                        && key.purpose() == purpose
                        && key.name().equals(name))
                .findFirst()
                .orElse(null);
    }

    @Override
    public SigningKey findActive(String instId, SigningKeyPurpose purpose) {
        return rows.values().stream()
                .filter(key -> key.instId().equals(instId)
                        && key.purpose() == purpose
                        && key.status() == SigningKeyStatus.ACTIVE)
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<SigningKey> findPublished(String instId, SigningKeyPurpose purpose) {
        return rows.values().stream()
                .filter(key -> key.instId().equals(instId)
                        && key.purpose() == purpose
                        && key.status() != SigningKeyStatus.REVOKED)
                .sorted(Comparator.comparing(SigningKey::createdDate).thenComparing(SigningKey::id))
                .toList();
    }

    @Override
    public SigningKey insert(SigningKey key) {
        requireNameAvailable(key.instId(), key.purpose(), key.name());
        if (key.status() == SigningKeyStatus.ACTIVE
                && findActive(key.instId(), key.purpose()) != null) {
            throw new ConflictException("SIGNING_KEY_CONFLICT",
                    "An active signing key already exists for purpose " + key.purpose().value());
        }
        rows.put(key.id(), key);
        return key;
    }

    @Override
    public boolean activate(String instId, String id, Instant activatedDate) {
        SigningKey key = rows.get(id);
        if (key == null || !key.instId().equals(instId)
                || key.status() != SigningKeyStatus.RETIRED) {
            return false;
        }
        SigningKey active = findActive(instId, key.purpose());
        if (active != null) {
            throw new ConflictException("SIGNING_KEY_ACTIVE_CONFLICT",
                    "Another signing key is already active for purpose " + key.purpose().value());
        }
        rows.put(id, new SigningKey(key.id(), key.instId(), key.name(), key.purpose(),
                key.algorithm(), key.publicKey(), key.privateKeyCiphertext(),
                SigningKeyStatus.ACTIVE, key.createdBy(), key.createdDate(), activatedDate,
                key.retiredDate()));
        return true;
    }

    @Override
    public boolean retire(String instId, String id, Instant retiredDate) {
        SigningKey key = rows.get(id);
        if (key == null || !key.instId().equals(instId)
                || key.status() != SigningKeyStatus.ACTIVE) {
            return false;
        }
        rows.put(id, withStatus(key, SigningKeyStatus.RETIRED, retiredDate));
        return true;
    }

    @Override
    public boolean retireActive(String instId, SigningKeyPurpose purpose, Instant retiredDate) {
        SigningKey active = findActive(instId, purpose);
        if (active == null) {
            return false;
        }
        rows.put(active.id(), withStatus(active, SigningKeyStatus.RETIRED, retiredDate));
        return true;
    }

    @Override
    public boolean delete(String instId, String id) {
        SigningKey key = rows.get(id);
        if (key == null || !key.instId().equals(instId)) {
            return false;
        }
        if (key.status() == SigningKeyStatus.ACTIVE) {
            return false;
        }
        rows.remove(id);
        return true;
    }

    void seed(SigningKey key) {
        requireNameAvailable(key.instId(), key.purpose(), key.name());
        rows.put(key.id(), key);
    }

    List<SigningKey> findAll() {
        return List.copyOf(rows.values());
    }

    private void requireNameAvailable(String instId, SigningKeyPurpose purpose, String name) {
        if (findByName(instId, purpose, name) != null) {
            throw new ConflictException("SIGNING_KEY_CONFLICT",
                    "A signing key named " + name + " already exists");
        }
    }

    private static SigningKey withStatus(SigningKey key, SigningKeyStatus status,
                                         Instant retiredDate) {
        return new SigningKey(key.id(), key.instId(), key.name(), key.purpose(),
                key.algorithm(), key.publicKey(), key.privateKeyCiphertext(), status,
                key.createdBy(), key.createdDate(), key.activatedDate(), retiredDate);
    }
}