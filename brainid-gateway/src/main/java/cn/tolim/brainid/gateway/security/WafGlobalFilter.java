package cn.tolim.brainid.gateway.security;

import cn.tolim.brainid.gateway.correlation.CorrelationHeaders;
import cn.tolim.brainid.gateway.error.GatewayProblemFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class WafGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger LOGGER = LoggerFactory.getLogger(WafGlobalFilter.class);

    private final WafProperties properties;

    private final WafRuleSet ruleSet;

    private final GatewayProblemFactory problemFactory;

    public WafGlobalFilter(WafProperties properties, GatewayProblemFactory problemFactory) {
        this.properties = properties;
        this.ruleSet = new WafRuleSet(properties);
        this.problemFactory = problemFactory;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!properties.isEnabled()) {
            return chain.filter(exchange);
        }
        ServerHttpRequest request = exchange.getRequest();
        String correlationId = request.getHeaders().getFirst(CorrelationHeaders.CORRELATION_ID);
        WafRuleSet.Verdict verdict = ruleSet.inspect(
                request.getMethod().name(),
                request.getURI().getRawPath(),
                request.getURI().getRawQuery(),
                request.getHeaders().getFirst("User-Agent"),
                request.getHeaders().getFirst("Referer"),
                contentLength(request));
        if (!verdict.blocked()) {
            return chain.filter(exchange);
        }
        LOGGER.warn("WAF blocked a request: rule={}, method={}, path={}, correlationId={}",
                verdict.rule(), request.getMethod().name(), request.getURI().getRawPath(),
                correlationId);
        byte[] body = problemFactory.encode(HttpStatus.FORBIDDEN.value(), "REQUEST_BLOCKED",
                "Request blocked",
                "The request was rejected by the web application firewall", correlationId);
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    private static long contentLength(ServerHttpRequest request) {
        String value = request.getHeaders().getFirst("Content-Length");
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}