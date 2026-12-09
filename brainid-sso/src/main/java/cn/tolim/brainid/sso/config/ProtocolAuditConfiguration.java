package cn.tolim.brainid.sso.config;

import java.util.LinkedHashMap;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditEvent;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditOutcome;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditSink;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ProtocolAuditConfiguration {

    @Bean
    public ProtocolAuditSink protocolAuditSink(AuditRecorder audit) {
        return event -> audit.record(
                event.code(),
                event.outcome() == ProtocolAuditOutcome.SUCCEEDED
                        ? AuditOutcome.SUCCESS
                        : AuditOutcome.FAILURE,
                "application",
                event.clientId(),
                details(event));
    }

    private static Map<String, Object> details(ProtocolAuditEvent event) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (event.subjectId() != null) {
            details.put("subjectId", event.subjectId());
        }
        if (event.detail() != null) {
            details.put("detail", event.detail());
        }
        return details;
    }
}