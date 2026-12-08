package cn.tolim.brainid.communal.context.request;

public record RequestContext(String traceId, String clientIp, String subjectId, String tenantId) {

    public RequestContext {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be blank");
        }
        if (clientIp != null && clientIp.isBlank()) {
            throw new IllegalArgumentException("clientIp must not be blank");
        }
        if (subjectId != null && subjectId.isBlank()) {
            throw new IllegalArgumentException("subjectId must not be blank");
        }
        if (tenantId != null && tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
    }

    public RequestContext withClientIp(String clientIp) {
        return new RequestContext(traceId, requireText(clientIp, "clientIp"), subjectId, tenantId);
    }

    public RequestContext withSubjectId(String subjectId) {
        return new RequestContext(traceId, clientIp, requireText(subjectId, "subjectId"), tenantId);
    }

    public RequestContext withTenantId(String tenantId) {
        return new RequestContext(traceId, clientIp, subjectId, requireText(tenantId, "tenantId"));
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}