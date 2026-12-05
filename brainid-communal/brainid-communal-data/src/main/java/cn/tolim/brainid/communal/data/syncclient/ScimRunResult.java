package cn.tolim.brainid.communal.data.syncclient;

public record ScimRunResult(
        String connectionId,
        ScimResourceType resource,
        String status,
        int created,
        int updated,
        int skipped,
        int failed,
        String message) {
}