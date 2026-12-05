package cn.tolim.brainid.mgpt.sync;

public interface SyncWebhookTargetStore {

    SyncWebhookTarget find(String instId, String id);

    SyncWebhookTarget findById(String id);

    boolean saveTokenDigest(String instId, String id, String tokenDigest);
}