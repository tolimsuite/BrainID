package cn.tolim.brainid.communal.context.request;

public record RequestContext(String traceId, String clientIp, String subjectId) {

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
    }

    public RequestContext withClientIp(String clientIp) {
        return new RequestContext(traceId, requireText(clientIp, "clientIp"), subjectId);
    }

    public RequestContext withSubjectId(String subjectId) {
        return new RequestContext(traceId, clientIp, requireText(subjectId, "subjectId"));
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}