package cn.tolim.brainid.protocol.saml2;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.protocol.saml2.request.SamlRequestRecord;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestRepository;

public final class InMemorySamlRequestRepository implements SamlRequestRepository {

    private final Map<String, SamlRequestRecord> records = new LinkedHashMap<>();

    @Override
    public boolean insert(SamlRequestRecord record) {
        return records.putIfAbsent(record.id(), record) == null;
    }

    @Override
    public void saveIfAbsent(SamlRequestRecord record) {
        records.putIfAbsent(record.id(), record);
    }

    @Override
    public Optional<SamlRequestRecord> find(String id) {
        return Optional.ofNullable(records.get(id));
    }

    @Override
    public boolean consume(String id, Instant consumedAt) {
        SamlRequestRecord record = records.get(id);
        if (record == null || record.consumedAt() != null || !record.expiresAt().isAfter(consumedAt)) {
            return false;
        }
        records.put(id, new SamlRequestRecord(
                record.id(), record.clientId(), record.relayState(), record.expiresAt(), record.createdAt(), consumedAt));
        return true;
    }

    public int size() {
        return records.size();
    }
}