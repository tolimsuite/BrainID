package cn.tolim.brainid.mgt.monitor.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpUtil;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogRecorder;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogRecorder.ApiRequestRecord;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

@Order(Ordered.HIGHEST_PRECEDENCE + 25)
public final class ApiRequestLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ApiRequestLogFilter.class);

    private static final String BOARD_PREFIX = ApiVersion.path("mgt/monitor/api-requests");
    private static final String LOG_PREFIX = ApiVersion.path("mgt/monitor/api-request-logs");
    private static final int MAX_REQUEST_CAPTURE_BYTES = 16 * 1024;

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
        ContentCachingRequestWrapper capturedRequest =
                isCapturableBody(request.getContentType()) ? new ContentCachingRequestWrapper(request, MAX_REQUEST_CAPTURE_BYTES) : null;
        HttpServletRequest requestToUse = capturedRequest == null ? request : capturedRequest;
        BoundedResponseWrapper capturedResponse = new BoundedResponseWrapper(response);
        long started = System.nanoTime();
        boolean failed = true;
        try {
            chain.doFilter(requestToUse, capturedResponse);
            failed = false;
        } finally {
            try {
                int status = failed ? 500 : capturedResponse.getStatus();
                String clientIp = RequestContexts.current().map(RequestContext::clientIp).orElse(null);
                String userId = RequestContexts.current().map(RequestContext::subjectId).orElse(null);
                String requestBody = capturedRequest == null ? null : requestBody(capturedRequest);
                String responseBody = failed ? null : responseBody(capturedResponse);
                String token = requestToken(request);
                recorder.record(new ApiRequestRecord(
                        request.getMethod(),
                        request.getRequestURI(),
                        status,
                        elapsedMillis(started),
                        clientIp,
                        requestBody,
                        responseBody,
                        token,
                        userId,
                        adminId(token)));
            } catch (RuntimeException e) {
                log.warn("failed to record api request path={}", request.getRequestURI(), e);
            }
        }
    }

    private static boolean shouldRecord(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return ApiVersion.isApiPath(uri)
                && !uri.startsWith(BOARD_PREFIX)
                && !uri.startsWith(LOG_PREFIX);
    }

    private static boolean isCapturableBody(String contentType) {
        return contentType != null
                && (contentType.startsWith("application/json")
                        || contentType.startsWith("application/x-www-form-urlencoded")
                        || contentType.startsWith("text/"));
    }

    private static String requestBody(ContentCachingRequestWrapper request) {
        byte[] content = request.getContentAsByteArray();
        if (content.length == 0) {
            return null;
        }
        return new String(content, 0, Math.min(content.length, MAX_REQUEST_CAPTURE_BYTES),
                StandardCharsets.UTF_8);
    }

    private static String responseBody(BoundedResponseWrapper response) {
        String contentType = response.getContentType();
        if (contentType == null
                || !(contentType.startsWith("application/json")
                        || contentType.startsWith("application/problem+json")
                        || contentType.startsWith("text/"))) {
            return null;
        }
        String body = response.capturedBody();
        return body.isBlank() ? null : body;
    }

    private static String requestToken(HttpServletRequest request) {
        String tokenName = SaManager.getConfig().getTokenName();
        String header = request.getHeader(tokenName);
        if (header != null && !header.isBlank()) {
            return header;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (tokenName.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    private static String adminId(String token) {
        if (token == null) {
            return null;
        }
        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            return loginId == null ? null : String.valueOf(loginId);
        } catch (SaTokenException e) {
            return null;
        }
    }

    private static long elapsedMillis(long started) {
        return (System.nanoTime() - started) / 1_000_000L;
    }
}