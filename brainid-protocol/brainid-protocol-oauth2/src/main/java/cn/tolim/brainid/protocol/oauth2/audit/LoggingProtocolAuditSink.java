package cn.tolim.brainid.protocol.oauth2.audit;

import cn.tolim.brainid.communal.logger.fields.LogFields;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LoggingProtocolAuditSink implements ProtocolAuditSink {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingProtocolAuditSink.class);
    private static final String UNKNOWN = "unknown";

    @Override
    public void record(ProtocolAuditEvent event) {
        LogFields fields = LogFields.of()
                .with("event", event.code())
                .with("outcome", event.outcome())
                .with("clientId", valueOrUnknown(event.clientId()));
        if (event.subjectId() != null) {
            fields.with("subjectId", event.subjectId());
        }
        if (event.detail() != null) {
            fields.with("detail", event.detail());
        }
        LOGGER.info("{}", fields.text());
    }

    private static String valueOrUnknown(String value) {
        return value == null ? UNKNOWN : value;
    }
}