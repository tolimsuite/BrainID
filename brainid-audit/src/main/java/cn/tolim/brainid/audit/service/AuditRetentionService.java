package cn.tolim.brainid.audit.service;

import java.time.Instant;
import java.util.Objects;

import cn.tolim.brainid.audit.repository.AuditEventRepository;

public final class AuditRetentionService {

    private final AuditEventRepository repository;

    public AuditRetentionService(AuditEventRepository repository) {
        this.repository = repository;
    }

    public int purgeBefore(Instant cutoff) {
        Objects.requireNonNull(cutoff, "cutoff must not be null");
        return repository.purgeBefore(cutoff);
    }
}