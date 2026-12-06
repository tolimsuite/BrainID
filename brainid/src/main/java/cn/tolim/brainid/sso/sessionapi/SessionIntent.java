package cn.tolim.brainid.sso.sessionapi;

import java.io.Serializable;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SessionIntent implements Serializable {

    private static final long serialVersionUID = -8825276272788321071L;

    static final int MAX_FAILURES = 5;

    public enum Status {
        PENDING("pending"),
        ESTABLISHED("established"),
        LOCKED("locked");

        private final String wire;

        Status(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }
    }

    public enum FactorStatus {
        PENDING("pending"),
        VERIFIED("verified");

        private final String wire;

        FactorStatus(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }
    }

    public record FactorAttempt(FactorStatus status, Instant expiresAt) implements Serializable {

        private static final long serialVersionUID = 2962769401897336487L;
    }

    private final String sessionId;
    private final String tokenHash;
    private final Instant expiresAt;
    private final Map<SessionFactor, FactorAttempt> factors = new LinkedHashMap<>();
    private Status status = Status.PENDING;
    private String userId;
    private String username;
    private String instId;
    private int failures;
    private String establishedSessionId;
    private Instant establishedExpiresAt;

    SessionIntent(String sessionId, String tokenHash, Instant expiresAt) {
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public String sessionId() {
        return sessionId;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public Status status() {
        return status;
    }

    public boolean isEstablished() {
        return status == Status.ESTABLISHED;
    }

    public boolean isLocked() {
        return status == Status.LOCKED;
    }

    public boolean hasUser() {
        return userId != null;
    }

    public String userId() {
        return userId;
    }

    public String username() {
        return username;
    }

    public String instId() {
        return instId;
    }

    void bindUser(String userId, String username, String instId) {
        if (this.userId != null) {
            throw new IllegalStateException(
                    "The session intent is already bound to user " + this.userId);
        }
        this.userId = userId;
        this.username = username;
        this.instId = instId;
    }

    public int failures() {
        return failures;
    }

    void recordFailure() {
        failures++;
        if (failures >= MAX_FAILURES) {
            status = Status.LOCKED;
        }
    }

    void resetFailures() {
        failures = 0;
    }

    Map<SessionFactor, FactorAttempt> factors() {
        return Collections.unmodifiableMap(factors);
    }

    FactorAttempt factor(SessionFactor factor) {
        return factors.get(factor);
    }

    List<SessionFactor> pendingFactors() {
        return factors.entrySet().stream()
                .filter(entry -> entry.getValue().status() == FactorStatus.PENDING)
                .map(Map.Entry::getKey)
                .toList();
    }

    List<SessionFactor> verifiedFactors() {
        return factors.entrySet().stream()
                .filter(entry -> entry.getValue().status() == FactorStatus.VERIFIED)
                .map(Map.Entry::getKey)
                .toList();
    }

    void setFactor(SessionFactor factor, FactorStatus factorStatus, Instant factorExpiresAt) {
        factors.put(factor, new FactorAttempt(factorStatus, factorExpiresAt));
    }

    void markEstablished(String establishedSessionId, Instant establishedExpiresAt) {
        this.status = Status.ESTABLISHED;
        this.establishedSessionId = establishedSessionId;
        this.establishedExpiresAt = establishedExpiresAt;
    }

    public String establishedSessionId() {
        return establishedSessionId;
    }

    public Instant establishedExpiresAt() {
        return establishedExpiresAt;
    }
}