package cn.tolim.brainid.communal.web.headers;

public final class WebHeaders {

    public static final String TRACE_ID = "X-Request-Id";
    public static final String TRACEPARENT = "traceparent";
    public static final String FORWARDED_FOR = "X-Forwarded-For";

    private WebHeaders() {
    }
}