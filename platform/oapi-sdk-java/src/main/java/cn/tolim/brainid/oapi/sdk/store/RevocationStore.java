package cn.tolim.brainid.oapi.sdk.store;

/** TTL-based revocation list and logout jti deduplication store. */
public interface RevocationStore {
    void markRevokedSid(String sid, long ttlSeconds);

    boolean revokedSid(String sid);

    void markRevokedSubject(String subject, long ttlSeconds);

    boolean revokedSubject(String subject);

    void markRevokedJti(String jti, long ttlSeconds);

    boolean revokedJti(String jti);

    /**
     * Atomically records a logout token jti.
     *
     * @return {@code true} when this call marked the jti for the first time,
     *         {@code false} when it was already seen (duplicate).
     */
    boolean markJtiSeen(String jti, long ttlSeconds);

    default void revokeSid(String sid, long ttlSeconds) {
        markRevokedSid(sid, ttlSeconds);
    }

    default boolean isSidRevoked(String sid) {
        return revokedSid(sid);
    }

    default void revokeSubject(String subject, long ttlSeconds) {
        markRevokedSubject(subject, ttlSeconds);
    }

    default boolean isSubjectRevoked(String subject) {
        return revokedSubject(subject);
    }

    default void revokeJti(String jti, long ttlSeconds) {
        markRevokedJti(jti, ttlSeconds);
    }

    default boolean isJtiRevoked(String jti) {
        return revokedJti(jti);
    }
}
