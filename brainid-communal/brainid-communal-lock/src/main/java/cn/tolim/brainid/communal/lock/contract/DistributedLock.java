package cn.tolim.brainid.communal.lock.contract;

import java.util.function.Supplier;

public interface DistributedLock {

    boolean tryLock(String key, long waitMs, long leaseMs);

    void unlock(String key);

    <T> T executeWithLock(String key, long waitMs, long leaseMs, Supplier<T> action);
}
