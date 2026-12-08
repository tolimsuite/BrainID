package cn.tolim.brainid.protocol.oauth2.audit;

public interface ProtocolAuditSink {

    void record(ProtocolAuditEvent event);
}