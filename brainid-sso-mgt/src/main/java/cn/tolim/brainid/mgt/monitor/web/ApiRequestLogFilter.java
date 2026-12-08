package cn.tolim.brainid.mgt.monitor.web;

import java.io.IOException;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogRecorder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

@Order(Ordered.HIGHEST_PRECEDENCE + 25)
public final class ApiRequestLogFilter extends OncePerRequestFilter {

    private static final String BOARD_PREFIX = ApiVersion.path("mgt/monitor/api-requests");

    private final ApiRequestLogRecorder recorder;

    public ApiRequestLogFilter(ApiRequestLogRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!shouldRecord(request)) {
            chain.doFilter(request, response);
            return;
        }
        long started = System.nanoTime();
        boolean failed = true;
        try {
            chain.doFilter(request, response);
            failed = false;
        } finally {
            int status = failed ? 500 : response.getStatus();
            String clientIp = RequestContexts.current().map(RequestContext::clientIp).orElse(null);
            recorder.record(request.getMethod(), request.getRequestURI(), status, elapsedMillis(started), clientIp);
        }
    }

    private static boolean shouldRecord(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return ApiVersion.isApiPath(uri)
                && !uri.startsWith(BOARD_PREFIX)
                && !"OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    private static long elapsedMillis(long started) {
        return (System.nanoTime() - started) / 1_000_000L;
    }
}