package cn.tolim.brainid.protocol.saml2.persistence;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestRecord;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisSamlRequestRepository implements SamlRequestRepository {

    private static final String UNIQUE_VIOLATION = "23505";

    private final SamlRequestMapper requests;

    public MybatisSamlRequestRepository(SamlRequestMapper requests) {
        this.requests = requests;
    }

    @Override
    public boolean insert(SamlRequestRecord record) {
        try {
            return requests.insert(entity(record)) == 1;
        } catch (DuplicateKeyException e) {
            return false;
        } catch (PersistenceException e) {
            if (!isUniqueViolation(e)) {
                throw e;
            }
            return false;
        }
    }

    @Override
    public void saveIfAbsent(SamlRequestRecord record) {
        if (insert(record)) {
            return;
        }
        requireSameClient(record);
    }

    @Override
    public Optional<SamlRequestRecord> find(String id) {
        return Optional.ofNullable(requests.selectById(id)).map(MybatisSamlRequestRepository::record);
    }

    @Override
    public boolean consume(String id, Instant consumedAt) {
        int updated = requests.update(null, Wrappers.<SamlRequestEntity>lambdaUpdate()
                .set(SamlRequestEntity::getConsumedAt, consumedAt)
                .eq(SamlRequestEntity::getId, id)
                .isNull(SamlRequestEntity::getConsumedAt)
                .gt(SamlRequestEntity::getExpiresAt, consumedAt));
        return updated == 1;
    }

    private void requireSameClient(SamlRequestRecord record) {
        Optional<SamlRequestRecord> existing = find(record.id());
        if (existing.isEmpty() || existing.get().clientId() != record.clientId()) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID,
                    SamlStatus.REQUESTER,
                    "SAML request ID is already used by another client: " + record.id());
        }
    }

    private static SamlRequestEntity entity(SamlRequestRecord record) {
        SamlRequestEntity entity = new SamlRequestEntity();
        entity.setId(record.id());
        entity.setClientId(record.clientId());
        entity.setRelayState(record.relayState());
        entity.setExpiresAt(record.expiresAt());
        entity.setConsumedAt(record.consumedAt());
        entity.setCreatedAt(record.createdAt());
        return entity;
    }

    private static SamlRequestRecord record(SamlRequestEntity entity) {
        return new SamlRequestRecord(
                entity.getId(),
                entity.getClientId(),
                entity.getRelayState(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getConsumedAt());
    }

    private static boolean isUniqueViolation(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && UNIQUE_VIOLATION.equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}