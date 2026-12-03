package cn.tolim.brainid.communal.idempotent.store;

public abstract class IdempotentStore {

    public abstract boolean tryAcquire(String key, long timeoutSeconds);
}
