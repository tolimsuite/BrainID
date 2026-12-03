package cn.tolim.brainid.communal.idempotent.store;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryIdempotentStore extends IdempotentStore {

    private final Set<String> keys = ConcurrentHashMap.newKeySet();
    private final List<String> acquiredKeys = Collections.synchronizedList(new ArrayList<>());

    @Override
    public boolean tryAcquire(String key, long timeoutSeconds) {
        acquiredKeys.add(key);
        return keys.add(key);
    }

    public List<String> acquiredKeys() {
        return acquiredKeys;
    }
}
