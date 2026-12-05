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

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class IpAccessFilter extends OncePerRequestFilter {

    private final IpRuleService ipRuleService;
    private final boolean enabled;
    private final boolean trustForwarded;

    public IpAccessFilter(IpRuleService ipRuleService,
                          @Value("${brainid.risk.ip-rules.enabled:true}") boolean enabled,
                          @Value("${brainid.risk.trust-forwarded:false}") boolean trustForwarded) {
        this.ipRuleService = ipRuleService;
        this.enabled = enabled;
        this.trustForwarded = trustForwarded;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        String path = BusinessPaths.path(request);
        if (!enabled || !BusinessPaths.isBusinessPath(path) || BusinessPaths.isExempt(path)) {
            filterChain.doFilter(request, response);
            return;
        }
        String instId = RequestInstId.resolve(request);
        String clientIp = ClientIp.resolve(request, trustForwarded);
        if (!ipRuleService.isAllowed(instId, clientIp)) {
            RiskProblemWriter.write(response, HttpStatus.FORBIDDEN, "IP_FORBIDDEN",
                    "The client address is not allowed by the IP access rules", null);
            return;
        }
        filterChain.doFilter(request, response);
    }
}