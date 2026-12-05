package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Set;

@Component
@Order(EventAuditFilter.ORDER)
public class EventAuditFilter extends OncePerRequestFilter {

    // Runs before the authentication filters so rejected calls are audited too.
    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 300;

    static final String OPEN_API_INST_ID_ATTRIBUTE = "brainid.openapi.instId";

    private static final String ANONYMOUS = "anonymous";

    private static final String UNKNOWN_INSTANCE = "unknown";

    private static final Set<String> IGNORED_METHODS = Set.of("GET", "OPTIONS");

    private final AuditEventDispatcher dispatcher;
    private final AuditActorResolver actorResolver;
    private final String anonymousInstId;

    public EventAuditFilter(AuditEventDispatcher dispatcher,
                            AuditActorResolver actorResolver,
                            @Value("${brainid.event.anonymous-instid:}") String anonymousInstId) {
        this.dispatcher = dispatcher;
        this.actorResolver = actorResolver;
        this.anonymousInstId = anonymousInstId;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!audits(request.getMethod(), path)) {
            filterChain.doFilter(request, response);
            return;
        }
        long startedNanos = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            record(request, response, path, startedNanos);
        }
    }

    private void record(HttpServletRequest request, HttpServletResponse response, String path,
                        long startedNanos) {
        AuditActor actor = actorResolver.resolve(request);
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("method", request.getMethod());
        payload.put("path", path);
        payload.put("status", response.getStatus());
        payload.put("durationMs", (System.nanoTime() - startedNanos) / 1_000_000L);
        dispatcher.publish(instanceOf(actor, request), null,
                actor.id() == null ? ANONYMOUS : actor.id(),
                actor.name() == null ? ANONYMOUS : actor.name(),
                "API_CALL", "http", aggregateId(request.getMethod(), path), payload);
    }

    private static String aggregateId(String method, String path) {
        // The column holds 64 characters; the payload keeps the full request path.
        String value = method + ' ' + path;
        return value.length() <= 64 ? value : value.substring(0, 64);
    }

    private String instanceOf(AuditActor actor, HttpServletRequest request) {
        if (actor.instId() != null && !actor.instId().isBlank()) {
            return actor.instId();
        }
        Object attribute = request.getAttribute(OPEN_API_INST_ID_ATTRIBUTE);
        if (attribute instanceof String instId && !instId.isBlank()) {
            return instId;
        }
        return anonymousInstId.isBlank() ? UNKNOWN_INSTANCE : anonymousInstId;
    }

    static boolean audits(String method, String path) {
        // Actuator, API documentation, and static resources live outside the API prefix.
        return !IGNORED_METHODS.contains(method) && path.startsWith(ApiVersion.PREFIX);
    }
}