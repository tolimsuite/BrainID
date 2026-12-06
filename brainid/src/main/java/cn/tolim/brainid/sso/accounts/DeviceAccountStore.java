package cn.tolim.brainid.sso.accounts;

import java.util.List;
import java.util.Optional;

public interface DeviceAccountStore {

    List<DeviceAccount> accounts(String deviceId);

    Optional<DeviceAccount> find(String deviceId, String sessionId);

    void save(String deviceId, DeviceAccount account);

    void remove(String deviceId, String sessionId);
}