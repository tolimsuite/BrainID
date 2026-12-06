package cn.tolim.brainid.sso.accounts;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryDeviceAccountStore implements DeviceAccountStore {

    private final Map<String, Map<String, DeviceAccount>> accountsByDevice =
            new ConcurrentHashMap<>();

    @Override
    public List<DeviceAccount> accounts(String deviceId) {
        Map<String, DeviceAccount> accounts = accountsByDevice.get(deviceId);
        return accounts == null ? List.of() : new ArrayList<>(accounts.values());
    }

    @Override
    public Optional<DeviceAccount> find(String deviceId, String sessionId) {
        Map<String, DeviceAccount> accounts = accountsByDevice.get(deviceId);
        return accounts == null
                ? Optional.empty() : Optional.ofNullable(accounts.get(sessionId));
    }

    @Override
    public void save(String deviceId, DeviceAccount account) {
        accountsByDevice
                .computeIfAbsent(deviceId, key -> new ConcurrentHashMap<>())
                .put(account.sessionId(), account);
    }

    @Override
    public void remove(String deviceId, String sessionId) {
        Map<String, DeviceAccount> accounts = accountsByDevice.get(deviceId);
        if (accounts == null) {
            return;
        }
        accounts.remove(sessionId);
        if (accounts.isEmpty()) {
            accountsByDevice.remove(deviceId, accounts);
        }
    }
}