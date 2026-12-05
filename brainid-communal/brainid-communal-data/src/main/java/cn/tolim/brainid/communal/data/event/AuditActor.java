package cn.tolim.brainid.communal.data.event;

public record AuditActor(String id, String name, String instId) {

    public static final AuditActor NONE = new AuditActor(null, null, null);
}