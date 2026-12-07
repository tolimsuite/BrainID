package cn.tolim.brainid.devicetrust;

import java.time.Instant;
import java.util.List;

public interface TrustedDeviceRepository {

    TrustedDevice findById(String instId, String userId, String id);

    TrustedDevice findByDeviceId(String instId, String userId, String deviceId);

    boolean existsTrusted(String deviceId);

    void insert(TrustedDevice device);

    void updateRegistration(String instId, String userId, String deviceId,
                            String name, String platform, Instant lastSeen);

    void touchLastSeen(String instId, String userId, String deviceId, Instant lastSeen);

    void revoke(String instId, String userId, String id, Instant revokedDate);

    int revokeAllTrusted(String instId, String userId, Instant revokedDate);

    List<TrustedDevice> pageByUser(String instId, String userId, int offset, int limit);

    long countByUser(String instId, String userId);

    List<TrustedDevice> pageByUser(String instId, String userId, String query, TrustState state,
                                   int offset, int limit);

    long countByUser(String instId, String userId, String query, TrustState state);
}