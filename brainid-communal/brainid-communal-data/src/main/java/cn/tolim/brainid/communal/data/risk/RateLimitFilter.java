package cn.tolim.brainid.communal.data.risk;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 200)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String OPTIONS_METHOD = "OPTIONS";

    private final RateLimitRuleService rateLimitRuleService;
    private final RateLimitGuard rateLimitGuard;
    private final boolean trustForwarded;

    public RateLimitFilter(RateLimitRuleService rateLimitRuleService,
                           RateLimiter rateLimiter,
                           @Value("${brainid.risk.trust-forwarded:false}") boolean trustForwarded) {
        this.rateLimitRuleService = rateLimitRuleService;
        this.rateLimitGuard = new RateLimitGuard(rateLimiter);
        this.trustForwarded = trustForwarded;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        if (OPTIONS_METHOD.equals(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = BusinessPaths.path(request);
        if (BusinessPaths.isExempt(path)) {
            filterChain.doFilter(request, response);
            return;
        }
        RateLimitScope scope = RateLimitPathClassifier.classify(BusinessPaths.resourcePath(path));
        if (scope == null) {
            filterChain.doFilter(request, response);
            return;
        }
        String requestInstId = RequestInstId.resolve(request);
        RateLimitRule rule = rateLimitRuleService.resolve(scope, requestInstId);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }
        String identity = ClientIp.resolve(request, trustForwarded);
        RateLimitGuard.RateLimitDecision decision =
                rateLimitGuard.check(rule, requestInstId, identity, Instant.now());
        if (!decision.allowed()) {
            RiskProblemWriter.write(response, HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many requests. Retry after " + decision.retryAfterSeconds() + " seconds",
                    decision.retryAfterSeconds());
            return;
        }
        filterChain.doFilter(request, response);
    }
}