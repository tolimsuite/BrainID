package cn.tolim.brainid.communal.protocol.oauth20.device;

import java.time.Instant;
import java.util.Optional;

public interface DeviceCodeRepository {

    void insert(DeviceCode deviceCode);

    Optional<DeviceCode> findByDeviceCodeHash(String deviceCodeHash);

    Optional<DeviceCode> findByUserCodeHash(String userCodeHash);

    boolean markApproved(String id, String userId);

    boolean markDenied(String id);

    boolean markConsumed(String id);

    boolean markExpired(String id);

    void updatePoll(String id, Instant lastPoll, int intervalSeconds);
}