package cn.tolim.brainid.protocol.oauth2.support;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditEvent;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditSink;

public final class RecordingProtocolAuditSink implements ProtocolAuditSink {

    private final List<ProtocolAuditEvent> events = new CopyOnWriteArrayList<>();

    @Override
    public void record(ProtocolAuditEvent event) {
        events.add(event);
    }

    public List<ProtocolAuditEvent> events() {
        return List.copyOf(events);
    }

    public List<ProtocolAuditEvent> events(String code) {
        return events.stream().filter(event -> event.code().equals(code)).toList();
    }

    public void reset() {
        events.clear();
    }
}