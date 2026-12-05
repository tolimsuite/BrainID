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
import java.util.List;
import java.util.Locale;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 300)
public class WafFilter extends OncePerRequestFilter {

    static final int MAX_URL_LENGTH = 8192;

    // Conservative markers only; other encodings and unusual-but-legal URLs pass by design.
    private static final List<String> TRAVERSAL_MARKERS = List.of(
            "../", "..\\", "%2e%2e/", "%2e%2e%2f", "%2e%2e%5c", ".%2e/");
    private static final String NULL_BYTE_MARKER = "%00";

    private final boolean enabled;

    public WafFilter(@Value("${brainid.risk.waf.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = BusinessPaths.path(request);
        if (BusinessPaths.isExempt(path)) {
            filterChain.doFilter(request, response);
            return;
        }
        String query = request.getQueryString();
        String url = query == null ? path : path + "?" + query;
        if (rejected(url)) {
            RiskProblemWriter.write(response, HttpStatus.BAD_REQUEST, "WAF_REJECTED",
                    "The request was rejected by the web application firewall", null);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean rejected(String url) {
        if (url.length() > MAX_URL_LENGTH) {
            return true;
        }
        if (url.indexOf('\0') >= 0 || url.contains(NULL_BYTE_MARKER)) {
            return true;
        }
        String lowered = url.toLowerCase(Locale.ROOT);
        return TRAVERSAL_MARKERS.stream().anyMatch(lowered::contains);
    }
}