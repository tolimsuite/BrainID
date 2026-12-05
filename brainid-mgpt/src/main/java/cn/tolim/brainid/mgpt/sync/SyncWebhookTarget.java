package cn.tolim.brainid.mgpt.sync;

public record SyncWebhookTarget(
        String id,
        String instId,
        String service,
        String status,
        String tokenDigest) {
}