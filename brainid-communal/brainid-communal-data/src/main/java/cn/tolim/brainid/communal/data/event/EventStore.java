package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.data.audit.mask.SensitiveDataMasker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EventStore {

    private static final int REPLAY_LIMIT = 1000;

    private static final String HMAC_ALGORITHM = "HMAC-SHA256";

    private final EventRepository repository;
    private final Clock clock;
    private final SensitiveDataMasker sensitiveDataMasker;
    private final byte[] hashKey;
    private final TransactionTemplate transactionTemplate;

    public EventStore(EventRepository repository,
                      Clock clock,
                      PlatformTransactionManager transactionManager,
                      SensitiveDataMasker sensitiveDataMasker,
                      @Value("${brainid.event.hash.key:${brainid.crypto.reciprocal:}}") String hashKey) {
        if (hashKey == null || hashKey.isBlank()) {
            throw new IllegalStateException(
                    "brainid.event.hash.key is not configured and brainid.crypto.reciprocal is"
                            + " empty; the audit hash chain requires a key");
        }
        this.repository = repository;
        this.clock = clock;
        this.sensitiveDataMasker = sensitiveDataMasker;
        this.hashKey = hashKey.getBytes(StandardCharsets.UTF_8);
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public EventRecord append(String instId, String orgId, String actorId, String actorName,
                              String eventType, String aggregate, String aggregateId,
                              Map<String, Object> payload) {
        Instant occurredDate = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        // Secrets are masked before hashing so the chain never covers or stores the plaintext value.
        String payloadText = JsonText.object(sensitiveDataMasker.mask(payload));
        EventRecord event = transactionTemplate.execute(status -> {
            // The advisory lock spans this transaction so two nodes cannot read the same tail hash.
            repository.lockChain(instId);
            String previousHash = repository.latestHash(instId);
            long seq = repository.nextSeq();
            String hash = hash(previousHash, seq, instId, orgId, actorId, actorName, eventType,
                    aggregate, aggregateId, occurredDate, payloadText);
            EventRecord appended = new EventRecord(UUID.randomUUID().toString(), seq, instId,
                    orgId, actorId, actorName, eventType, aggregate, aggregateId, payloadText,
                    previousHash, hash, occurredDate);
            repository.insert(appended);
            return appended;
        });
        if (event == null) {
            throw new IllegalStateException("Audit event transaction returned no row for " + instId);
        }
        return event;
    }

    public EventPage<EventRecord> page(String instId, String eventType, String aggregate,
                                       Instant from, Instant to, Integer page, Integer size) {
        int pageNumber = EventPage.pageNumber(page);
        int pageSize = EventPage.pageSize(size);
        long total = repository.count(instId, eventType, aggregate, from, to);
        List<EventRecord> rows = repository.page(instId, eventType, aggregate, from, to,
                pageSize, (pageNumber - 1) * pageSize);
        return new EventPage<>(pageNumber, pageSize, total, rows);
    }

    public EventRecord get(String instId, String id) {
        EventRecord event = repository.findById(instId, id);
        if (event == null) {
            throw new NotFoundException("EVENT_NOT_FOUND", "Event was not found: " + id);
        }
        return event;
    }

    public List<EventRecord> range(String instId, String eventType, Instant from, Instant to) {
        return repository.range(instId, eventType, from, to, REPLAY_LIMIT);
    }

    public ChainVerification verifyChain(String instId) {
        String expectedPrevious = null;
        long checked = 0;
        for (EventRecord event : repository.chain(instId)) {
            boolean previousMatches = expectedPrevious == null
                    ? event.previousHash() == null
                    : expectedPrevious.equals(event.previousHash());
            String expectedHash = hash(event.previousHash(), event.seq(), event.instId(),
                    event.orgId(), event.actorId(), event.actorName(), event.eventType(),
                    event.aggregate(), event.aggregateId(), event.occurredDate(), event.payload());
            if (!previousMatches || !expectedHash.equals(event.hash())) {
                return new ChainVerification(false, checked, event.id(), event.seq(),
                        expectedHash, event.hash(), expectedPrevious, event.previousHash());
            }
            expectedPrevious = event.hash();
            checked++;
        }
        return new ChainVerification(true, checked, null, null, null, null, null, null);
    }

    private String hash(String previousHash, long seq, String instId, String orgId, String actorId,
                        String actorName, String eventType, String aggregate, String aggregateId,
                        Instant occurredDate, String payload) {
        String canonical = (previousHash == null ? "" : previousHash)
                + '|' + seq
                + '|' + instId
                + '|' + (orgId == null ? "" : orgId)
                + '|' + (actorId == null ? "" : actorId)
                + '|' + (actorName == null ? "" : actorName)
                + '|' + eventType
                + '|' + aggregate
                + '|' + aggregateId
                + '|' + occurredDate.toEpochMilli()
                + '|' + (payload == null ? "" : payload);
        return HexUtils.bytes2HexString(
                CryptoFacade.hmac(HMAC_ALGORITHM, hashKey, canonical.getBytes(StandardCharsets.UTF_8)));
    }
}