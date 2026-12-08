package cn.tolim.brainid.protocol.oauth2.audit;

public record ProtocolAuditEvent(
        String code,
        ProtocolAuditOutcome outcome,
        String clientId,
        String subjectId,
        String detail) {

    public ProtocolAuditEvent {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("audit event code must not be blank");
        }
        if (outcome == null) {
            throw new IllegalArgumentException("audit event outcome must not be null");
        }
    }
}