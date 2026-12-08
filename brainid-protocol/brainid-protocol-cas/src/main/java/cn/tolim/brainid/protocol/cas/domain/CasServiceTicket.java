package cn.tolim.brainid.protocol.cas.domain;

import java.time.Instant;
import java.util.Objects;

import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public record CasServiceTicket(String serviceUrl, ProtocolSubject subject, Instant issuedAt, Instant expiresAt) {

    public CasServiceTicket {
        Objects.requireNonNull(serviceUrl, "serviceUrl must not be null");
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(issuedAt, "issuedAt must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        if (!expiresAt.isAfter(issuedAt)) {
            throw new IllegalArgumentException(
                    "expiresAt must be after issuedAt but was " + expiresAt + " and " + issuedAt);
        }
    }
}